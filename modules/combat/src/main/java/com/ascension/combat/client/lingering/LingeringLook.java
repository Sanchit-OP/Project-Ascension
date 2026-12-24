package com.ascension.combat.client.lingering;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.api.lingering.LingeringBeatEvent;
import com.ascension.combat.client.AddedLight;
import com.ascension.combat.client.dev.Meter;
import com.ascension.combat.internal.net.LingeringBeatPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

import org.joml.Vector3f;

/**
 * How damage over time looks, for every kind of it: at each beat two or three small motes in the kind's colour leave the body, and the body takes a faint
 * breath of that colour for a fifth of a second. Between two beats there is nothing at all. The enemy stays itself.
 *
 * <p>It knows beats and nothing else, so setting it again cannot be seen. There is one pool of motes for everything on screen, of a fixed size, and
 * beyond {@link #SEEN_FROM} blocks nothing is drawn: ten enemies cost what the pool costs. Ids and positions only, gone with the level (ADR-0007).
 */
public final class LingeringLook {

    /** The two looks offered to Sanchit on 2026-12-24. Dev films switch between them; the game shows {@link #look}. */
    public enum Look {
        /** Motes that rise, and the breath of colour. */
        RISING,
        /** Drops that run down, and no colour on the body. */
        FALLING
    }

    public static Look look = Look.RISING;

    private static final double SEEN_FROM = 32.0;
    private static final int MOST = 48;
    static final int BREATH_TICKS = 4;
    /** From this height on it is a boss, more or less. */
    private static final float BIG = 2.8f;

    private static final ResourceLocation MOTE = picture("mote");
    private static final ResourceLocation DROP = picture("drop");

    private static final float[] X = new float[MOST];
    private static final float[] Y = new float[MOST];
    private static final float[] Z = new float[MOST];
    private static final float[] RISE = new float[MOST];
    private static final float[] SIZE = new float[MOST];
    private static final int[] BORN = new int[MOST];
    private static final int[] LIFE = new int[MOST];
    private static final int[] COLOR = new int[MOST];
    /** Where the motes' own numbers are counted from: whole blocks far from the origin leave a float no room for a tenth of one. */
    private static Vec3 from = Vec3.ZERO;
    private static int alive;

    /** By network id: the tick the breath began, and its colour below. */
    private static final Int2LongOpenHashMap BREATHS = new Int2LongOpenHashMap();
    private static final RandomSource RANDOM = RandomSource.create();
    private static int clock;

    private LingeringLook() {
    }

    private static ResourceLocation picture(String name) {
        return ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "textures/effect/lingering/" + name + ".png");
    }

    public static void register(IEventBus modBus, IEventBus gameBus) {
        BREATHS.defaultReturnValue(-1L);
        modBus.addListener((EntityRenderersEvent.AddLayers event) -> LingeringTint.addToEveryMob(event));
        gameBus.addListener((ClientTickEvent.Post event) -> tick());
        gameBus.addListener(LingeringLook::onRender);
        gameBus.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> clear());
        gameBus.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel().isClientSide()) {
                clear();
            }
        });
    }

    private static void clear() {
        alive = 0;
        BREATHS.clear();
    }

    public static void receive(LingeringBeatPayload beat) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        Entity target = level == null || mc.player == null ? null : level.getEntity(beat.targetId());
        if (target == null) {
            return;
        }
        NeoForge.EVENT_BUS.post(new LingeringBeatEvent(target, beat.kind().value(), beat.amount(), beat.byId() == mc.player.getId()));
        double away = target.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition());
        if (away > SEEN_FROM * SEEN_FROM || target.isInvisible() || target == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
            return;
        }
        int color = beat.kind().value().color();
        if (look == Look.RISING) {
            BREATHS.put(target.getId(), (long) clock << 32 | color);
        }
        boolean near = away < SEEN_FROM * SEEN_FROM / 4.0 && alive < MOST / 2;
        int motes = near ? 2 + RANDOM.nextInt(2) + (target.getBbHeight() > BIG ? 3 : 0) : 1;
        for (int i = 0; i < motes; i++) {
            leave(target, mc.gameRenderer.getMainCamera().getPosition(), color);
        }
    }

    /** One mote comes off the side of the body that faces the camera, or off its flank. */
    private static void leave(Entity target, Vec3 camera, int color) {
        if (alive >= MOST) {
            return;
        }
        if (alive == 0) {
            from = camera;
        }
        int i = alive++;
        float tall = target.getBbHeight();
        // The bodies of the big ones reach out of their boxes, so their motes start well in front of them.
        boolean big = tall > BIG;
        float wide = target.getBbWidth() * (big ? 0.85f : 0.5f) + 0.04f;
        double angle = Math.atan2(camera.z - target.getZ(), camera.x - target.getX()) + (RANDOM.nextDouble() - 0.5) * Math.PI * (big ? 0.5 : 0.9);
        X[i] = (float) (target.getX() + Math.cos(angle) * wide - from.x);
        Y[i] = (float) (target.getY() + tall * (0.35 + 0.5 * RANDOM.nextDouble()) - from.y);
        Z[i] = (float) (target.getZ() + Math.sin(angle) * wide - from.z);
        float grown = Mth.clamp(Mth.sqrt(tall / 1.9f), 0.8f, 2.4f);
        SIZE[i] = 0.036f * grown * (0.8f + 0.4f * RANDOM.nextFloat());
        RISE[i] = (look == Look.RISING ? 0.028f : -0.034f) * grown * (0.8f + 0.4f * RANDOM.nextFloat());
        BORN[i] = clock;
        LIFE[i] = 13 + RANDOM.nextInt(6);
        COLOR[i] = color;
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) {
            return;
        }
        clock++;
        for (int i = alive - 1; i >= 0; i--) {
            if (clock - BORN[i] > LIFE[i]) {
                int last = --alive;
                X[i] = X[last];
                Y[i] = Y[last];
                Z[i] = Z[last];
                RISE[i] = RISE[last];
                SIZE[i] = SIZE[last];
                BORN[i] = BORN[last];
                LIFE[i] = LIFE[last];
                COLOR[i] = COLOR[last];
            }
        }
        if (!BREATHS.isEmpty()) {
            BREATHS.values().removeIf(breath -> clock - (int) (breath >> 32) > BREATH_TICKS);
        }
    }

    static boolean nobodyBreathes() {
        return BREATHS.isEmpty();
    }

    /** The light the breath lays on this body at this moment, or 0 for none. It is as strong as the skin is light, and the bosses' skins are nearly black. */
    static int breath(int entityId, float tall, float partial) {
        long breath = BREATHS.get(entityId);
        if (breath < 0L) {
            return 0;
        }
        float age = (clock - (int) (breath >> 32) + partial) / BREATH_TICKS;
        return age >= 1.0f ? 0 : dimmed((int) breath, (tall > BIG ? 0.75f : 0.34f) * Mth.sin(age * Mth.PI));
    }

    private static int dimmed(int color, float by) {
        return 0xFF000000 | (int) ((color >> 16 & 255) * by) << 16 | (int) ((color >> 8 & 255) * by) << 8 | (int) ((color & 255) * by);
    }

    private static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || alive == 0) {
            return;
        }
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        Meter.piece("motes", buffers);
        Camera camera = event.getCamera();
        float partial = Mth.clamp(event.getPartialTick().getGameTimeDeltaPartialTick(false), 0.0f, 1.0f);
        PoseStack.Pose pose = event.getPoseStack().last();
        float ox = (float) (from.x - camera.getPosition().x);
        float oy = (float) (from.y - camera.getPosition().y);
        float oz = (float) (from.z - camera.getPosition().z);
        Vector3f left = camera.getLeftVector();
        Vector3f up = camera.getUpVector();
        VertexConsumer out = buffers.getBuffer(AddedLight.shade(look == Look.RISING ? MOTE : DROP));
        for (int i = 0; i < alive; i++) {
            float age = clock - BORN[i] + partial;
            float gone = age / (LIFE[i] + 1.0f);
            // Quick off the body, then slower; whole at once, and thinner and smaller towards the end.
            float way = RISE[i] * LIFE[i] * (1.0f - (1.0f - gone) * (1.0f - gone));
            float seen = Math.min(1.0f, age / 1.5f) * Math.min(1.0f, (1.0f - gone) * 2.2f);
            float size = SIZE[i] * (0.6f + 0.4f * Math.min(1.0f, (1.0f - gone) * 2.0f));
            quad(out, pose, X[i] + ox, Y[i] + way + oy, Z[i] + oz, left, up, size, look == Look.RISING ? size : size * 1.7f,
                    (int) (235.0f * seen) << 24 | COLOR[i]);
        }
        buffers.endBatch();
        Meter.piece(null, buffers);
    }

    private static void quad(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, Vector3f left, Vector3f up, float wide, float tall, int color) {
        for (int corner = 0; corner < 4; corner++) {
            float s = corner == 0 || corner == 3 ? 1.0f : -1.0f;
            float t = corner < 2 ? -1.0f : 1.0f;
            out.addVertex(pose, x + left.x * s * wide + up.x * t * tall, y + left.y * s * wide + up.y * t * tall, z + left.z * s * wide + up.z * t * tall)
                    .setColor(color).setUv(s * 0.5f + 0.5f, 0.5f - t * 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                    .setNormal(pose, 0.0f, 1.0f, 0.0f);
        }
    }
}
