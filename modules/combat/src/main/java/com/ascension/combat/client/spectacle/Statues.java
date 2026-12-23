package com.ascension.combat.client.spectacle;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.internal.CombatClientConfig;
import com.ascension.combat.internal.net.SpectaclePayload;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import com.ascension.combat.internal.spectacle.SpectacleCue;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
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
    private static final float GILDED_TICKS = 9.0f;
    /** How long after its time a statue whose end never arrived is let go. */
    private static final float LOST_TICKS = 10.0f;
    private static final double SEEN_TO_SQR = 64.0 * 64.0;

    /** Dark to bright: bronze in the folds, pale gold on the edges. */
    private static final int[][] GOLD = {{84, 38, 6}, {158, 88, 14}, {222, 150, 36}, {252, 208, 98}, {255, 247, 206}};

    /** Everything drawn in one picture. {@code solid} is whole quads; {@code gleaming} those of them with no hole, which a gleam can slide over. */
    private record Part(ResourceLocation gold, float[] solid, float[] gleaming) {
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
            statue.releasedAt = now;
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
                statue.releasedAt = now;
            }
            if (statue.releasedAt >= 0.0f && now > statue.releasedAt + Math.max(RELEASE_TICKS, statue.wings ? GoldWings.RISE_TICKS : 0.0f)) {
                release(statue);
                it.remove();
            }
        }
    }

    private static void release(Statue statue) {
        if (statue.parts != null) {
            statue.parts.forEach(part -> Minecraft.getInstance().getTextureManager().release(part.gold));
            statue.parts = null;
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

    /** For half a second after, the gold runs off the living player. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    static void afterDrawn(RenderLivingEvent.Post event) {
        if (ours || STATUES.isEmpty()) {
            return;
        }
        Statue statue = STATUES.get(event.getEntity().getId());
        if (statue == null || statue.releasedAt < 0.0f) {
            return;
        }
        float left = 1.0f - (SpectacleClient.now(event.getPartialTick()) - statue.releasedAt) / GILDED_TICKS;
        if (left > 0.0f) {
            again(event.getRenderer(), event.getEntity(), event.getPartialTick(), event.getPoseStack(),
                    Gilding.light(event.getMultiBufferSource(), 0.95f * left * left));
        }
    }

    private static <T extends LivingEntity> void again(LivingEntityRenderer<T, ?> renderer, T entity, float partial, PoseStack pose, MultiBufferSource into) {
        ours = true;
        try {
            renderer.render(entity, entity.getViewYRot(partial), partial, pose, into, LightTexture.FULL_BRIGHT);
        } finally {
            ours = false;
        }
    }

    private static void draw(Statue statue, PoseStack.Pose pose, MultiBufferSource buffers, float now) {
        float age = now - statue.bornAt;
        float flash = SpectacleMath.clamp(1.0f - age / 8.0f);
        int shine = Radiance.shade(0.24f + 0.03f * Mth.sin(age * 0.2f) + 0.76f * flash * flash);
        for (Part part : statue.parts) {
            send(part.solid, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(part.gold)), -1);
            send(part.solid, pose, buffers.getBuffer(Radiance.added(part.gold)), shine);
        }
        // The gleam is one picture stretched over the whole statue, so it crosses from the arm to the chest without a break.
        float slide = age * 0.028f;
        VertexConsumer gleam = buffers.getBuffer(RenderType.eyes(Radiance.SHEEN));
        int shade = Radiance.shade(0.85f);
        for (Part part : statue.parts) {
            float[] all = part.gleaming;
            for (int i = 0; i < all.length; i += VERTEX) {
                gleam.addVertex(pose, all[i], all[i + 1], all[i + 2]).setColor(shade)
                        .setUv((all[i] + all[i + 2] * 0.7f) * 0.4f, all[i + 1] * 0.4f - slide)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, all[i + 5], all[i + 6], all[i + 7]);
            }
        }
    }

    private static void send(float[] all, PoseStack.Pose pose, VertexConsumer buffer, int colour) {
        for (int i = 0; i < all.length; i += VERTEX) {
            buffer.addVertex(pose, all[i], all[i + 1], all[i + 2]).setColor(colour).setUv(all[i + 3], all[i + 4])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, all[i + 5], all[i + 6], all[i + 7]);
        }
    }

    // --- the light round it ---

    static void renderLight(ClientLevel level, PoseStack stack, MultiBufferSource.BufferSource buffers, Camera camera, float now) {
        Vec3 eye = camera.getPosition();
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

    /** Writes down what a renderer draws, one tape for each way of drawing. */
    private static final class Recorder implements MultiBufferSource {
        private final Map<RenderType, Tape> tapes = new LinkedHashMap<>();

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            return Gilding.picture(type).isEmpty() ? Gilding.Nowhere.INSTANCE : this.tapes.computeIfAbsent(type, any -> new Tape());
        }
    }

    private static final class Tape implements VertexConsumer {
        private final FloatArrayList all = new FloatArrayList();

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
        for (Mould mould : moulds.values()) {
            if (!mould.solid.isEmpty()) {
                ResourceLocation gold = ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "statue/" + slot + "_" + parts.size());
                Minecraft.getInstance().getTextureManager().register(gold, new DynamicTexture(inGold(mould)));
                parts.add(new Part(gold, mould.solid.toFloatArray(), mould.gleaming.toFloatArray()));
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
