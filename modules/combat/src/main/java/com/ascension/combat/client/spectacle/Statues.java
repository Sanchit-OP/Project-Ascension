package com.ascension.combat.client.spectacle;

import com.ascension.combat.client.AddedLight;
import com.ascension.combat.client.dev.Meter;
import com.ascension.combat.AscensionCombat;
import com.ascension.combat.internal.CombatClientConfig;
import com.ascension.combat.internal.net.SpectaclePayload;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import com.ascension.combat.internal.spectacle.SpectacleCue;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.ascension.combat.client.weapon.Facing;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.lwjgl.opengl.GL11;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A player in stasis is a golden statue that shines (docs/progression/combat-spectacle.md): Zonia's Hourglass, and Guardian's Wing with its wings round it.
 *
 * <p>The first time the player would be drawn, everything their renderer draws is written down instead: body, armour, what they hold, whatever another
 * mod hangs on them. From then on that is what is drawn, so the pose is the very one they were caught in. Each picture it uses is copied once and cast
 * in gold: what was dark becomes bronze and what was bright becomes nearly white, so every plate and strap still reads. The statue is a solid thing first;
 * the light is laid over it and round it.
 *
 * <p>Keeps a player's network id, a place and numbers. The gold pictures are handed back to the game when the statue is gone, or when the level is.
 */
final class Statues {

    private static final int MOST = 8;
    private static final int VERTEX = 8;
    private static final int QUAD = VERTEX * 4;
    private static final int LARGEST_PICTURE = 2048;
    private static final float RELEASE_TICKS = 11.0f;
    /** How long the gold takes to run off the living player, from the head down. */
    private static final float GILDED_TICKS = 10.0f;
    /** Working space, so that nothing is made each frame: place and direction of every corner. Only the render thread draws. */
    private static float[] placed = new float[0];
    private static final Vector3f NORMAL = new Vector3f();
    /** How large a scale of it that falls is, in dots of the picture. */
    private static final int SCALE = 6;
    /** How ragged its edge is: the share of a piece's time that is chance, and the size of a flake in dots of the picture. */
    private static final float RAGGED = 0.24f;
    private static final int FLAKE = 2;
    private static final int EDGE = 0xFFCEF7FF;
    /** How long after its time a statue whose end never arrived is let go. */
    private static final float LOST_TICKS = 10.0f;
    private static final double SEEN_TO_SQR = 64.0 * 64.0;

    /** Dark to bright: bronze in the folds, pale gold on the edges. */
    private static final int[][] GOLD = {{84, 38, 6}, {158, 88, 14}, {222, 150, 36}, {252, 208, 98}, {255, 247, 206}};

    /** Everything drawn in one picture. {@code solid} is whole quads; {@code gleaming} those of them with no hole, which a gleam can slide over. */
    private record Part(Object source, DynamicTexture picture, ResourceLocation gold, float[] solid, float[] gleaming) {
    }

    private static final class Statue {
        private final int slot;
        private final Vec3 at;
        private final float bornAt;
        private final float endsAt;
        private final boolean wings;
        private final GroundLight light = new GroundLight();
        private List<Part> parts;
        private float bodyYaw;
        private float height = 1.8f;
        private float releasedAt = -1.0f;
        /** For each part, when each dot of its picture goes: 0 is at once, 255 last. Worked out when the gold starts to run. */
        private List<byte[]> goes;

        private Statue(int slot, Vec3 at, float bornAt, float endsAt, boolean wings) {
            this.slot = slot;
            this.at = at;
            this.bornAt = bornAt;
            this.endsAt = endsAt;
            this.wings = wings;
        }
    }

    private static final Map<Integer, Statue> STATUES = new HashMap<>();
    /** Set while a player is being drawn for us, so that our own listeners leave that drawing alone. */
    private static boolean ours;

    private Statues() {
    }

    static boolean isEmpty() {
        return STATUES.isEmpty();
    }

    static boolean holds(int entityId) {
        Statue statue = STATUES.get(entityId);
        return statue != null && statue.releasedAt < 0.0f;
    }

    static void clear() {
        STATUES.values().forEach(Statues::release);
        STATUES.clear();
    }

    static void begin(ClientLevel level, SpectaclePayload cue, boolean own, float now) {
        boolean fresh = cue.strength() > 0.0f;
        if (HeartwoodDraw.classic()) {
            asBefore(level, cue.position(), 1.0f);
            return;
        }
        Statue old = STATUES.remove(cue.subjectId());
        if (old != null) {
            release(old);
        }
        int slot = freeSlot();
        if (slot < 0) {
            return;
        }
        // Somebody who came upon it half way sees it standing, not being made.
        float bornAt = fresh ? now : now - 100.0f;
        boolean wings = cue.cue() == SpectacleCue.SECOND_LIFE_BEGIN;
        STATUES.put(cue.subjectId(), new Statue(slot, cue.position(), bornAt, now + cue.count(), wings));
        if (fresh) {
            float share = own ? 1.0f : CombatClientConfig.INSTANCE.otherPlayersEffects.get().floatValue();
            throwSparks(level.random, cue.subjectId(), cue.position(), Math.round(54 * share));
            SpectacleClient.play(level, cue.position(), SpectacleContent.STASIS_BEGIN.get(), 1.0f, 1.0f);
        }
        Minecraft.getInstance().getSoundManager().play(new StasisHum(cue.subjectId(), cue.position()));
    }

    static void end(ClientLevel level, int entityId, Vec3 at, float now) {
        Statue statue = STATUES.get(entityId);
        if (statue == null) {
            if (HeartwoodDraw.classic()) {
                asBefore(level, at, 1.4f);
            }
        } else if (statue.releasedAt < 0.0f) {
            letGo(statue, now);
            SpectacleClient.play(level, statue.at, SpectacleContent.STASIS_END.get(), 1.0f, 1.0f);
        }
    }

    /** What stasis looked and sounded like until 2026-12-23, for the pictures that compare the two in a dev client. */
    private static void asBefore(ClientLevel level, Vec3 at, float pitch) {
        for (int i = 0; i < 40; i++) {
            level.addParticle(ParticleTypes.TOTEM_OF_UNDYING, at.x + level.random.nextGaussian() * 0.4, at.y + 1.8 + level.random.nextGaussian() * 0.6,
                    at.z + level.random.nextGaussian() * 0.4, level.random.nextGaussian() * 0.08, level.random.nextGaussian() * 0.08,
                    level.random.nextGaussian() * 0.08);
        }
        SpectacleClient.play(level, at, SoundEvents.TOTEM_USE, 1.0f, pitch);
    }

    private static int freeSlot() {
        for (int slot = 0; slot < MOST; slot++) {
            int wanted = slot;
            if (STATUES.values().stream().noneMatch(statue -> statue.slot == wanted)) {
                return slot;
            }
        }
        return -1;
    }

    private static void throwSparks(RandomSource random, int entityId, Vec3 feet, int count) {
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double speed = 0.12 + 0.34 * random.nextDouble();
            Vec3 way = new Vec3(Math.cos(angle) * speed, (random.nextDouble() - 0.35) * 0.34, Math.sin(angle) * speed);
            GiltMote.held(entityId, feet.add(way.x * 1.2, 0.2 + 1.6 * random.nextDouble(), way.z * 1.2), way);
        }
    }

    static void tick(ClientLevel level, float now) {
        for (Iterator<Map.Entry<Integer, Statue>> it = STATUES.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Statue> entry = it.next();
            Statue statue = entry.getValue();
            if (statue.releasedAt < 0.0f && (now > statue.endsAt + LOST_TICKS || level.getEntity(entry.getKey()) == null)) {
                letGo(statue, now);
            }
            if (statue.goes != null) {
                run(level, statue, level.getEntity(entry.getKey()), (now + 1.0f - statue.releasedAt) / GILDED_TICKS);
            }
            if (statue.releasedAt >= 0.0f && now > statue.releasedAt + Math.max(RELEASE_TICKS, statue.wings ? GoldWings.RISE_TICKS : 0.0f)) {
                release(statue);
                it.remove();
            }
        }
    }

    private static void letGo(Statue statue, float now) {
        statue.releasedAt = now;
        if (statue.parts != null) {
            statue.goes = statue.parts.stream().map(part -> order(part, statue.height)).toList();
        }
    }

    /** One step of the gold running off: flakes of each picture fall away, those nearest the head first, with a bright edge before the bare player. */
    private static void run(ClientLevel level, Statue statue, Entity player, float share) {
        for (int i = 0; i < statue.parts.size(); i++) {
            NativeImage gold = statue.parts.get(i).picture.getPixels();
            byte[] goes = statue.goes.get(i);
            if (gold == null) {
                continue;
            }
            int gone = Math.round(share * 255.0f);
            int width = gold.getWidth();
            for (int at = 0; at < goes.length; at++) {
                int when = goes[at] & 255;
                if (when <= gone + 22 && gold.getPixelRGBA(at % width, at / width) != 0) {
                    gold.setPixelRGBA(at % width, at / width, when <= gone ? 0 : EDGE);
                }
            }
            statue.parts.get(i).picture.upload();
        }
        if (player != null && share < 1.0f) {
            double height = statue.height * (1.0 - share);
            for (int i = 0; i < 5; i++) {
                double angle = level.random.nextDouble() * Math.PI * 2.0;
                level.addParticle(SpectacleContent.GILT_MOTE.get(), player.getX() + Math.cos(angle) * 0.4, player.getY() + height + 0.2 * level.random.nextDouble(),
                        player.getZ() + Math.sin(angle) * 0.4, Math.cos(angle) * 0.03, -0.05, Math.sin(angle) * 0.03);
            }
        } else if (share >= 1.0f) {
            statue.goes = null;
        }
    }

    /** When each dot of a part's picture goes, by how high on the body it sits and a little chance. */
    private static byte[] order(Part part, float height) {
        NativeImage gold = part.picture.getPixels();
        if (gold == null) {
            return new byte[0];
        }
        int width = gold.getWidth();
        int tall = gold.getHeight();
        byte[] goes = new byte[width * tall];
        java.util.Arrays.fill(goes, (byte) 255);
        float[] all = part.solid;
        for (int i = 0; i + QUAD <= all.length; i += QUAD) {
            int b = i + VERTEX;
            int d = i + 3 * VERTEX;
            float u0 = all[i + 3] * width;
            float v0 = all[i + 4] * tall;
            float bu = all[b + 3] * width - u0;
            float bv = all[b + 4] * tall - v0;
            float du = all[d + 3] * width - u0;
            float dv = all[d + 4] * tall - v0;
            float area = bu * dv - bv * du;
            float low = Math.min(u0, Math.min(u0 + bu, Math.min(u0 + du, u0 + bu + du)));
            float high = Math.max(u0, Math.max(u0 + bu, Math.max(u0 + du, u0 + bu + du)));
            float top = Math.min(v0, Math.min(v0 + bv, Math.min(v0 + dv, v0 + bv + dv)));
            float bottom = Math.max(v0, Math.max(v0 + bv, Math.max(v0 + dv, v0 + bv + dv)));
            for (int y = Math.max(0, (int) top); y < Math.min(tall, Math.ceil(bottom)); y++) {
                for (int x = Math.max(0, (int) low); x < Math.min(width, Math.ceil(high)); x++) {
                    float s = 0.5f;
                    float t = 0.5f;
                    if (Math.abs(area) > 1.0e-4f) {
                        s = SpectacleMath.clamp(((x + 0.5f - u0) * dv - (y + 0.5f - v0) * du) / area);
                        t = SpectacleMath.clamp(((y + 0.5f - v0) * bu - (x + 0.5f - u0) * bv) / area);
                    }
                    float up = all[i + 1] + s * (all[b + 1] - all[i + 1]) + t * (all[d + 1] - all[i + 1]);
                    // Whole scales of it, each with a crumbling rim: by the dot alone it looks like bad reception.
                    int row = y / SCALE;
                    float chance = 0.72f * chance((x + (row & 1) * SCALE / 2) / SCALE, row) + 0.28f * chance(x / FLAKE + 977, y / FLAKE);
                    float when = (1.0f - RAGGED) * (1.0f - SpectacleMath.clamp(up / (height * 1.1f))) + RAGGED * chance;
                    int at = y * width + x;
                    goes[at] = (byte) Math.min(goes[at] & 255, Math.round(when * 254.0f));
                }
            }
        }
        return goes;
    }

    /** The same number between nought and one for the same place, every time. */
    private static float chance(int x, int y) {
        int mixed = x * 73856093 ^ y * 19349663;
        return ((mixed ^ mixed >>> 13) * 0x5BD1E995 >>> 24) / 255.0f;
    }

    private static void release(Statue statue) {
        if (statue.parts != null) {
            statue.parts.forEach(part -> Minecraft.getInstance().getTextureManager().release(part.gold));
            statue.parts = null;
            statue.goes = null;
        }
    }

    // --- the body ---

    /** In place of a player in stasis, their statue. */
    @SuppressWarnings({"rawtypes", "unchecked"}) // the renderer is handed back exactly the entity it was given
    static void beforeDrawn(RenderLivingEvent.Pre event) {
        if (ours || STATUES.isEmpty()) {
            return;
        }
        LivingEntity player = event.getEntity();
        Statue statue = STATUES.get(player.getId());
        if (statue == null || statue.releasedAt >= 0.0f) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
            return; // Better Combat draws a player's own arms this way during a swing, and nothing else of them: that is no statue
        }
        if (statue.parts == null) {
            Recorder recorder = new Recorder();
            again(event.getRenderer(), player, event.getPartialTick(), new PoseStack(), recorder);
            statue.parts = cast(recorder, statue.slot);
            statue.bodyYaw = Mth.rotLerp(event.getPartialTick(), player.yBodyRotO, player.yBodyRot);
            statue.height = player.getBbHeight();
        }
        if (statue.parts.isEmpty()) {
            return; // nothing of theirs shows: an invisible player stays one
        }
        draw(statue, event.getPoseStack().last(), event.getMultiBufferSource(), SpectacleClient.now(event.getPartialTick()));
        event.setCanceled(true);
    }

    /** For half a second after, the gold runs off the living player: what is left of it is drawn over them, in whatever pose they are in by now. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    static void afterDrawn(RenderLivingEvent.Post event) {
        if (ours || STATUES.isEmpty()) {
            return;
        }
        Statue statue = STATUES.get(event.getEntity().getId());
        if (statue == null || statue.goes == null) {
            return;
        }
        again(event.getRenderer(), event.getEntity(), event.getPartialTick(), event.getPoseStack(), new Recast(event.getMultiBufferSource(), statue.parts));
    }

    private static <T extends LivingEntity> void again(LivingEntityRenderer<T, ?> renderer, T entity, float partial, PoseStack pose, MultiBufferSource into) {
        ours = true;
        Facing.everyFace(into instanceof Recorder); // a statue is looked at from all sides later
        try {
            renderer.render(entity, entity.getViewYRot(partial), partial, pose, into, LightTexture.FULL_BRIGHT);
        } finally {
            Facing.everyFace(false);
            ours = false;
        }
    }

    private static void draw(Statue statue, PoseStack.Pose pose, MultiBufferSource buffers, float now) {
        float age = now - statue.bornAt;
        float flash = SpectacleMath.clamp(1.0f - age / 8.0f);
        int shine = Radiance.shade(0.24f + 0.03f * Mth.sin(age * 0.2f) + 0.76f * flash * flash);
        measured("the gold", buffers);
        for (Part part : statue.parts) {
            place(part.solid, pose);
            send(part.solid, buffers.getBuffer(RenderType.entityCutoutNoCull(part.gold)), -1);
            send(part.solid, buffers.getBuffer(Radiance.added(part.gold)), shine);
        }
        // The gleam is one picture stretched over the whole statue, so it crosses from the arm to the chest without a break.
        measured("its gleam", buffers);
        float slide = age * 0.028f;
        VertexConsumer gleam = buffers.getBuffer(AddedLight.of(Radiance.SHEEN));
        int shade = Radiance.shade(0.85f);
        for (Part part : statue.parts) {
            float[] all = part.gleaming;
            place(all, pose);
            for (int i = 0, o = 0; i < all.length; i += VERTEX, o += 6) {
                gleam.addVertex(placed[o], placed[o + 1], placed[o + 2], shade, (all[i] + all[i + 2] * 0.7f) * 0.4f, all[i + 1] * 0.4f - slide,
                        OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT, placed[o + 3], placed[o + 4], placed[o + 5]);
            }
        }
        measured(null, buffers);
    }

    private static void measured(String piece, MultiBufferSource buffers) {
        if (buffers instanceof MultiBufferSource.BufferSource own) {
            Meter.piece(piece, own);
        }
    }

    /** Works out where every corner is and which way it looks, once for all the passes over it: a player in a full set has some twenty thousand. */
    private static void place(float[] all, PoseStack.Pose pose) {
        int needed = all.length / VERTEX * 6;
        if (placed.length < needed) {
            placed = new float[needed];
        }
        Matrix4f at = pose.pose();
        for (int i = 0, o = 0; i < all.length; i += VERTEX, o += 6) {
            float x = all[i];
            float y = all[i + 1];
            float z = all[i + 2];
            placed[o] = at.m00() * x + at.m10() * y + at.m20() * z + at.m30();
            placed[o + 1] = at.m01() * x + at.m11() * y + at.m21() * z + at.m31();
            placed[o + 2] = at.m02() * x + at.m12() * y + at.m22() * z + at.m32();
            pose.transformNormal(all[i + 5], all[i + 6], all[i + 7], NORMAL);
            placed[o + 3] = NORMAL.x();
            placed[o + 4] = NORMAL.y();
            placed[o + 5] = NORMAL.z();
        }
    }

    private static void send(float[] all, VertexConsumer buffer, int colour) {
        for (int i = 0, o = 0; i < all.length; i += VERTEX, o += 6) {
            buffer.addVertex(placed[o], placed[o + 1], placed[o + 2], colour, all[i + 3], all[i + 4], OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT,
                    placed[o + 3], placed[o + 4], placed[o + 5]);
        }
    }

    // --- the light round it ---

    static void renderLight(ClientLevel level, PoseStack stack, MultiBufferSource.BufferSource buffers, Camera camera, float now) {
        Vec3 eye = camera.getPosition();
        Meter.piece(STATUES.isEmpty() ? null : "light round the statue", buffers);
        for (Statue statue : STATUES.values()) {
            if (statue.at.distanceToSqr(eye) > SEEN_TO_SQR) {
                continue;
            }
            PoseStack.Pose pose = stack.last();
            float age = now - statue.bornAt;
            float grown = SpectacleMath.easeOut(SpectacleMath.clamp(age / 7.0f));
            float flash = SpectacleMath.clamp(1.0f - age / 8.0f);
            float gone = statue.releasedAt < 0.0f ? 0.0f : SpectacleMath.clamp((now - statue.releasedAt) / RELEASE_TICKS);
            float left = (1.0f - gone) * (1.0f - gone);
            float swell = 1.0f + 0.7f * SpectacleMath.easeOut(gone);
            float breath = 0.94f + 0.06f * Mth.sin(age * 0.16f);
            float size = statue.height / 1.8f;
            Vec3 feet = statue.at.subtract(eye);
            Vec3 middle = feet.add(0.0, statue.height * 0.58, 0.0);

            // Seen from near, as the player's own camera does, the light would drown the gold it comes from.
            float share = 0.45f + 0.55f * SpectacleMath.clamp(((float) middle.length() - 3.0f) / 3.5f);
            statue.light.render(level, buffers, pose, eye, statue.at.add(0.0, 1.0, 0.0), 5.0f, (1.05f * breath + 0.9f * flash) * grown * left, now);
            Radiance.facing(buffers, pose, camera, Radiance.HALO, middle, 1.55f * size * grown * swell, 0.0f, (0.6f * breath + 0.4f * flash) * left * share, 0.55f);
            Radiance.facing(buffers, pose, camera, Radiance.HALO, middle, 3.3f * size * grown * swell, 0.0f, (0.26f + 0.5f * flash) * left * share, 0.9f);
            Radiance.facing(buffers, pose, camera, Radiance.RAYS, middle, 2.3f * size * grown * swell, age * 0.005f, 0.85f * left * share, 0.6f);
            Radiance.facing(buffers, pose, camera, Radiance.RAYS_FINE, middle, 2.9f * size * grown * swell, 1.0f - age * 0.0035f, 0.6f * breath * left * share, 0.7f);
            Vec3 floor = feet.add(0.0, 0.03, 0.0);
            Radiance.floor(buffers, pose, statue.wings ? Radiance.RING : Radiance.DIAL, floor, 1.6f * size * grown * swell, statue.wings ? age * 0.01f : 0.0f,
                    0.95f * left);
            Radiance.curtain(buffers, pose, floor, 1.48f * size * grown * swell, (0.85f + 1.1f * flash) * size * grown, 0.1f + 0.5f * gone, age * 0.002f,
                    (0.62f * breath + 0.38f * flash) * left);
            if (statue.wings) {
                GoldWings.render(buffers, stack, feet, statue.bodyYaw, size, age, statue.releasedAt < 0.0f ? -1.0f : now - statue.releasedAt);
            }
        }
    }

    // --- casting ---

    /** Takes what a renderer draws and draws it in the gold of a statue already cast, laid a hair in front. What has no gold is left out. */
    private record Recast(MultiBufferSource buffers, List<Part> parts) implements MultiBufferSource {
        @Override
        public VertexConsumer getBuffer(RenderType type) {
            ResourceLocation picture = Gilding.picture(type).orElse(null);
            if (picture == null) {
                return Gilding.Nowhere.INSTANCE;
            }
            if (Minecraft.getInstance().getTextureManager().getTexture(picture) instanceof TextureAtlas atlas) {
                return new Quads(atlas, this);
            }
            return goldOf(picture);
        }

        private VertexConsumer goldOf(Object source) {
            for (Part part : this.parts) {
                if (part.source.equals(source)) {
                    return Gilding.plain(this.buffers.getBuffer(RenderType.entityCutoutNoCullZOffset(part.gold)));
                }
            }
            return Gilding.Nowhere.INSTANCE;
        }
    }

    /** Four corners at a time, because only then is it known which picture of the atlas they belong to. */
    private static final class Quads extends Tape {
        private final TextureAtlas atlas;
        private final Recast to;
        private TextureAtlasSprite sprite;

        private Quads(TextureAtlas atlas, Recast to) {
            this.atlas = atlas;
            this.to = to;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            super.setNormal(x, y, z); // the last thing said of a corner
            if (this.all.size() < QUAD) {
                return this;
            }
            float[] quad = this.all.toFloatArray();
            this.all.clear();
            this.sprite = spriteAt(this.atlas, this.sprite, (quad[3] + quad[3 + 2 * VERTEX]) / 2.0f, (quad[4] + quad[4 + 2 * VERTEX]) / 2.0f);
            if (this.sprite != null) {
                VertexConsumer gold = this.to.goldOf(this.sprite.contents());
                for (int i = 0; i < QUAD; i += VERTEX) {
                    gold.addVertex(quad[i], quad[i + 1], quad[i + 2], -1, (quad[i + 3] - this.sprite.getU0()) / (this.sprite.getU1() - this.sprite.getU0()),
                            (quad[i + 4] - this.sprite.getV0()) / (this.sprite.getV1() - this.sprite.getV0()), OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT,
                            quad[i + 5], quad[i + 6], quad[i + 7]);
                }
            }
            return this;
        }
    }

    /** Writes down what a renderer draws, one tape for each way of drawing. */
    private static final class Recorder implements MultiBufferSource {
        private final Map<RenderType, Tape> tapes = new LinkedHashMap<>();

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            return Gilding.picture(type).isEmpty() ? Gilding.Nowhere.INSTANCE : this.tapes.computeIfAbsent(type, any -> new Tape());
        }
    }

    private static class Tape implements VertexConsumer {
        final FloatArrayList all = new FloatArrayList();

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            this.all.add(x);
            this.all.add(y);
            this.all.add(z);
            for (int i = 3; i < VERTEX; i++) {
                this.all.add(0.0f);
            }
            return this;
        }

        private void set(int field, float value) {
            this.all.set(this.all.size() - VERTEX + field, value);
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            set(3, u);
            set(4, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            set(5, x);
            set(6, y);
            set(7, z);
            return this;
        }
    }

    /** What is drawn in one picture, before and after it is cast. */
    private static final class Mould {
        private final NativeImage from;
        private final boolean fromIsOurs;
        private final int width;
        private final int height;
        private final FloatArrayList solid = new FloatArrayList();
        private final FloatArrayList gleaming = new FloatArrayList();

        private Mould(NativeImage from, boolean fromIsOurs, int width, int height) {
            this.from = from;
            this.fromIsOurs = fromIsOurs;
            this.width = width;
            this.height = height;
        }

        private void add(float[] quad) {
            this.solid.addElements(this.solid.size(), quad);
            if (isWhole(quad)) {
                this.gleaming.addElements(this.gleaming.size(), quad);
            }
        }

        private boolean isWhole(float[] quad) {
            float u0 = Math.min(quad[3], quad[3 + 2 * VERTEX]);
            float u1 = Math.max(quad[3], quad[3 + 2 * VERTEX]);
            float v0 = Math.min(quad[4], quad[4 + 2 * VERTEX]);
            float v1 = Math.max(quad[4], quad[4 + 2 * VERTEX]);
            for (int x = (int) (u0 * this.width + 0.1f); x < u1 * this.width - 0.1f; x++) {
                for (int y = (int) (v0 * this.height + 0.1f); y < v1 * this.height - 0.1f; y++) {
                    if (x < 0 || y < 0 || x >= this.width || y >= this.height || (this.from.getPixelRGBA(x, y) >>> 24) < 128) {
                        return false;
                    }
                }
            }
            return true;
        }
    }

    private static List<Part> cast(Recorder recorder, int slot) {
        Map<Object, Mould> moulds = new LinkedHashMap<>();
        for (Map.Entry<RenderType, Tape> entry : recorder.tapes.entrySet()) {
            ResourceLocation picture = Gilding.picture(entry.getKey()).orElseThrow();
            AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(picture);
            float[] all = entry.getValue().all.toFloatArray();
            TextureAtlasSprite sprite = null;
            for (int i = 0; i + QUAD <= all.length; i += QUAD) {
                float[] quad = java.util.Arrays.copyOfRange(all, i, i + QUAD);
                Mould mould;
                if (texture instanceof TextureAtlas atlas) {
                    float u = (quad[3] + quad[3 + 2 * VERTEX]) / 2.0f;
                    float v = (quad[4] + quad[4 + 2 * VERTEX]) / 2.0f;
                    sprite = spriteAt(atlas, sprite, u, v);
                    if (sprite == null) {
                        continue;
                    }
                    for (int corner = 0; corner < QUAD; corner += VERTEX) {
                        quad[corner + 3] = (quad[corner + 3] - sprite.getU0()) / (sprite.getU1() - sprite.getU0());
                        quad[corner + 4] = (quad[corner + 4] - sprite.getV0()) / (sprite.getV1() - sprite.getV0());
                    }
                    var contents = sprite.contents();
                    mould = moulds.computeIfAbsent(contents, any -> new Mould(contents.getOriginalImage(), false, contents.width(), contents.height()));
                } else {
                    mould = moulds.computeIfAbsent(picture, any -> readBack(texture));
                }
                if (mould.from != null) {
                    mould.add(quad);
                }
            }
        }
        List<Part> parts = new ArrayList<>();
        for (Map.Entry<Object, Mould> entry : moulds.entrySet()) {
            Mould mould = entry.getValue();
            if (!mould.solid.isEmpty()) {
                ResourceLocation gold = ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "statue/" + slot + "_" + parts.size());
                DynamicTexture picture = new DynamicTexture(inGold(mould));
                Minecraft.getInstance().getTextureManager().register(gold, picture);
                parts.add(new Part(entry.getKey(), picture, gold, mould.solid.toFloatArray(), mould.gleaming.toFloatArray()));
            }
            if (mould.fromIsOurs) {
                mould.from.close();
            }
        }
        return parts;
    }

    private static TextureAtlasSprite spriteAt(TextureAtlas atlas, TextureAtlasSprite last, float u, float v) {
        if (last != null && covers(last, u, v)) {
            return last;
        }
        for (TextureAtlasSprite sprite : atlas.getTextures().values()) {
            if (covers(sprite, u, v)) {
                return sprite;
            }
        }
        return null;
    }

    private static boolean covers(TextureAtlasSprite sprite, float u, float v) {
        return u >= sprite.getU0() && u <= sprite.getU1() && v >= sprite.getV0() && v <= sprite.getV1();
    }

    /** A skin may have come from anywhere, so its picture is asked back from the graphics card. */
    private static Mould readBack(AbstractTexture texture) {
        RenderSystem.bindTexture(texture.getId());
        int width = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int height = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        if (width <= 0 || height <= 0 || width > LARGEST_PICTURE || height > LARGEST_PICTURE) {
            return new Mould(null, false, 0, 0);
        }
        NativeImage image = new NativeImage(width, height, false);
        image.downloadTexture(0, false);
        return new Mould(image, true, width, height);
    }

    private static NativeImage inGold(Mould mould) {
        int[] seen = new int[256];
        int count = 0;
        for (int y = 0; y < mould.height; y++) {
            for (int x = 0; x < mould.width; x++) {
                int pixel = mould.from.getPixelRGBA(x, y);
                if (pixel >>> 24 >= 26) {
                    seen[brightness(pixel)]++;
                    count++;
                }
            }
        }
        // Each picture is stretched over the whole of the gold: a black cloak and a white one both come out as metal with folds in it.
        int dark = rank(seen, count * 0.04f);
        int bright = Math.max(rank(seen, count * 0.96f), dark + 1);
        boolean plain = bright - dark < 14;
        NativeImage gold = new NativeImage(mould.width, mould.height, true);
        for (int y = 0; y < mould.height; y++) {
            for (int x = 0; x < mould.width; x++) {
                int pixel = mould.from.getPixelRGBA(x, y);
                if (pixel >>> 24 < 26) {
                    continue;
                }
                float share = plain ? 0.6f : SpectacleMath.clamp((float) (brightness(pixel) - dark) / (bright - dark));
                float at = (0.2f + 0.72f * share) * (GOLD.length - 1);
                int step = Math.min((int) at, GOLD.length - 2);
                float part = at - step;
                int red = Math.round(Mth.lerp(part, GOLD[step][0], GOLD[step + 1][0]));
                int green = Math.round(Mth.lerp(part, GOLD[step][1], GOLD[step + 1][1]));
                int blue = Math.round(Mth.lerp(part, GOLD[step][2], GOLD[step + 1][2]));
                gold.setPixelRGBA(x, y, 0xFF000000 | blue << 16 | green << 8 | red);
            }
        }
        return gold;
    }

    private static int brightness(int abgr) {
        return ((abgr & 255) * 77 + (abgr >> 8 & 255) * 151 + (abgr >> 16 & 255) * 28) >> 8;
    }

    private static int rank(int[] seen, float wanted) {
        int passed = 0;
        for (int value = 0; value < seen.length; value++) {
            passed += seen[value];
            if (passed > wanted) {
                return value;
            }
        }
        return seen.length - 1;
    }
}
