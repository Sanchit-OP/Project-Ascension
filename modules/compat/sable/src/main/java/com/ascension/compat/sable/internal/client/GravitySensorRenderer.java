package com.ascension.compat.sable.internal.client;

import com.ascension.compat.sable.AscensionCompatSable;
import com.ascension.compat.sable.internal.GravitySensorBlock;
import com.ascension.compat.sable.internal.GravitySensorBlockEntity;
import com.ascension.compat.sable.internal.SableContent;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * What moves on a Gravity Sensor: the drop of quicksilver in its dish, or the weight on its spring. Everything else is in the world's mesh.
 * It is worked out from the world's gravity, the clock and the ship's tilt while it is looked at. Nothing is stored and nothing ticks.
 *
 * <p>Shapes, sizes and the places in the pictures are those of {@code tools/generate-ship-art.py}. Polished parts find their colour by the way
 * they face the eye, in the picture of a polished ball, so what they mirror glides over them as one walks round. Units are sixteenths.
 */
@EventBusSubscriber(modid = AscensionCompatSable.MOD_ID, value = Dist.CLIENT)
public final class GravitySensorRenderer implements BlockEntityRenderer<GravitySensorBlockEntity> {

    private static final ResourceLocation PARTS = sprite("parts");
    private static final ResourceLocation CLEAR = sprite("clear");
    /** Beyond this many blocks the dish is a few pixels wide. */
    private static final int SEEN_FROM = 40;
    private static final double NEAR = 7.0;
    private static final int PAINT = 7;

    // the instrument
    private static final float CX = 8.0F;

    // quicksilver
    private static final float DISH = 1.15F;
    private static final float DISH_Z = 7.45F;
    private static final float HOLE = 3.7F;
    private static final float BALL = 1.25F;
    private static final float POOL = 2.30F;
    private static final float FLOATS_AT = 3.2F;
    private static final float[] MERCURY = {0.5F, 0.4375F, 0.5F};
    private static final float[] DISH_SHADOW = {0.25F, 0.0F, 0.125F};

    // the plumb weight
    private static final float DIAL = 2.2F;
    private static final float DIAL_Z = 7.0F;
    private static final float HOOK = 12.05F;
    private static final float[][] WEIGHT = {{0, 0}, {.16F, .22F}, {.62F, 1.25F}, {1.02F, 2.05F}, {1.22F, 2.5F}, {1.25F, 2.85F}, {1.16F, 3.05F}, {.80F, 3.15F},
            {.66F, 3.3F}, {.66F, 3.45F}, {.30F, 3.55F}, {.22F, 3.8F}, {0, 3.9F}};
    private static final float[] BRASS = {0.75F, 0.0F, 0.25F};
    private static final float[] STEEL = {0.25F, 0.0F, 0.25F};
    private static final float[] DIAL_SHADOW = {0.375F, 0.0F, 0.125F};
    private static final float[] LAMP = {0.375F, 0.125F, 0.09375F};

    private final boolean plumb;
    // worked with from picture to picture, on the render thread only, so that drawing makes no garbage
    private final float[][] ringA = new float[33][5];
    private final float[][] ringB = new float[33][5];
    private final Vector3f at = new Vector3f();
    private final Vector3f way = new Vector3f();
    private final Vector3f eye = new Vector3f();
    private final Vector3f right = new Vector3f();
    private final Vector3f up = new Vector3f();
    private final Vector3f down = new Vector3f();
    private final Vector3d heavy = new Vector3d();
    private final Quaternionf turn = new Quaternionf();
    private final Matrix3f spin = new Matrix3f();

    private GravitySensorRenderer(BlockEntityRendererProvider.Context context) {
        plumb = Minecraft.getInstance().getResourceManager()
                .getResource(ResourceLocation.fromNamespaceAndPath(AscensionCompatSable.MOD_ID, "look_plumb.txt")).isPresent();
    }

    @SubscribeEvent
    public static void onRegister(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(SableContent.GRAVITY_SENSOR_ENTITY.get(), GravitySensorRenderer::new);
    }

    private static ResourceLocation sprite(String part) {
        return ResourceLocation.fromNamespaceAndPath(AscensionCompatSable.MOD_ID, "block/gravity_sensor_" + part);
    }

    @Override
    public int getViewDistance() {
        return SEEN_FROM;
    }

    @Override
    public void render(GravitySensorBlockEntity sensor, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (sensor.getLevel() == null) {
            return;
        }
        float gravity = (float) Math.min(1.0, GravitySensorBlock.gravity(sensor.getLevel()));
        BlockPos pos = sensor.getBlockPos();
        // every plate keeps its own time, so that a row of them does not move like one
        float time = (sensor.getLevel().getGameTime() % 72000L + partialTick) / 20.0F + (pos.asLong() * 31 & 1023) * 0.37F;
        float facing = -sensor.getBlockState().getValue(GravitySensorBlock.FACING).toYRot();
        pullOf(sensor, partialTick, facing);

        pose.pushPose();
        pose.translate(0.5F, 0.0F, 0.5F);
        pose.mulPose(turn.rotationY(facing * Mth.DEG_TO_RAD));
        pose.translate(-0.5F, 0.0F, -0.5F);
        pose.scale(0.0625F, 0.0625F, 0.0625F);
        // the shining paint under it is mirrored too, so it is never quite dark
        int lit = LightTexture.pack(Math.max(PAINT, LightTexture.block(light)), LightTexture.sky(light));
        Sheet solid = new Sheet(buffers, RenderType.entitySolid(InventoryMenu.BLOCK_ATLAS), PARTS, lit);
        PoseStack.Pose last = pose.last();
        last.pose().transformPosition(at.set(CX, plumb ? 7.0F : 2.0F, plumb ? DIAL_Z : DISH_Z));
        boolean near = at.lengthSquared() < NEAR * NEAR;
        look();
        if (plumb) {
            weight(last, solid, gravity, time, near);
        } else {
            drop(last, solid, gravity, time, near);
        }
        Sheet clear = new Sheet(buffers, RenderType.entityTranslucentCull(InventoryMenu.BLOCK_ATLAS), CLEAR, light);
        shadow(last, clear);
        if (plumb) {
            lamps(last, clear, Math.round(15.0F * gravity));
        }
        pose.popPose();
    }

    // ---------------------------------------------------------------- quicksilver
    private void drop(PoseStack.Pose pose, Sheet to, float gravity, float time, boolean near) {
        int rings = near ? 12 : 7;
        int sides = near ? 28 : 14;
        float x = CX;
        float z = DISH_Z;
        if (gravity <= 0.0F) {
            float y = FLOATS_AT + 0.22F * Mth.sin(time * 0.53F);
            x += 0.75F * Mth.sin(time * 0.31F) + 0.25F * Mth.sin(time * 0.83F);
            z += 0.75F * Mth.sin(time * 0.27F + 1.3F) + 0.25F * Mth.sin(time * 0.71F);
            float tall = 1.0F + 0.055F * Mth.sin(time * 1.9F);
            float wide = 1.0F / Mth.sqrt(tall);
            for (int i = 0; i <= rings; i++) {
                float tilt = Mth.PI * i / rings;
                ring(pose, x, y + BALL * tall * Mth.cos(tilt), z, BALL * wide * Mth.sin(tilt), tilt, sides, MERCURY, i);
                emit(to, i, sides);
            }
            shadowAt(x, z, 1.75F, DISH + 0.012F);
            return;
        }
        float r = BALL + POOL * gravity;
        float h = BALL * BALL * BALL / (r * r);
        // towards the ship's low side, as far as the dish lets it
        float room = HOLE - r - 0.05F;
        float lean = Mth.sqrt(down.x * down.x + down.z * down.z);
        if (lean > 1.0E-4F) {
            float go = Math.min(room, 6.0F * lean / Math.max(0.2F, -down.y)) / lean;
            x += down.x * go;
            z += down.z * go;
        }
        float bend = 1.0F + 1.5F * gravity;
        float breath = 1.0F + 0.012F * Mth.sin(time * 1.3F);
        for (int i = 0; i <= rings; i++) {
            float k = (float) i / rings;
            float steep = (float) Math.pow(k, bend);
            ring(pose, x, DISH + 0.02F + h * breath * Mth.sqrt(1.0F - steep * steep), z, r * k, 88.0F * Mth.DEG_TO_RAD * steep, sides, MERCURY, i);
            emit(to, i, sides);
        }
        shadowAt(x, z, r * 1.45F, DISH + 0.012F);
    }

    // ---------------------------------------------------------------- the weight
    private void weight(PoseStack.Pose pose, Sheet to, float gravity, float time, boolean near) {
        int sides = near ? 18 : 9;
        float x;
        float y;
        float z;
        if (gravity <= 0.0F) {
            x = CX + 1.0F * Mth.sin(time * 0.31F) + 0.3F * Mth.sin(time * 0.83F);
            y = 5.6F + 0.5F * Mth.sin(time * 0.43F);
            z = DIAL_Z + 1.0F * Mth.sin(time * 0.27F + 1.3F) + 0.3F * Mth.sin(time * 0.71F);
            turn.rotationXYZ(0.45F * Mth.sin(time * 0.37F), time * 0.2F, 0.45F * Mth.sin(time * 0.29F + 0.8F));
        } else {
            // it hangs the way the world pulls, whatever the ship's deck does, and is never quite still
            down.add(0.030F * Mth.sin(time * 1.9F), 0.0F, 0.022F * Mth.sin(time * 1.63F + 0.7F));
            float lean = Mth.sqrt(down.x * down.x + down.z * down.z);
            if (lean > 0.55F) {
                down.x *= 0.55F / lean;
                down.z *= 0.55F / lean;
            }
            down.y = -Mth.sqrt(Math.max(0.3F, 1.0F - down.x * down.x - down.z * down.z));
            down.normalize();
            float reach = HOOK - 2.75F - 3.6F * (float) Math.pow(1.0F - gravity, 1.3);
            x = CX + down.x * reach;
            y = HOOK + down.y * reach;
            z = DIAL_Z + down.z * reach;
            turn.rotationTo(0.0F, -1.0F, 0.0F, down.x, down.y, down.z);
        }
        turn.get(spin);
        for (int i = 0; i < WEIGHT.length; i++) {                // from the ring at its top down to the point
            float[] here = WEIGHT[WEIGHT.length - 1 - i];
            float[] above = WEIGHT[WEIGHT.length - 1 - Math.max(0, i - 1)];
            float[] below = WEIGHT[WEIGHT.length - 1 - Math.min(WEIGHT.length - 1, i + 1)];
            turnedRing(pose, x, y, z, here[0], here[1], (float) Mth.atan2(above[1] - below[1], below[0] - above[0]), sides, i);
            emit(to, i, sides);
        }
        spring(pose, to, gravity, x, y, z, near ? 8 : 5);
        shadowAt(x, z, 1.6F + 0.25F * (y - 2.7F), DIAL + 0.05F);
    }

    private void spring(PoseStack.Pose pose, Sheet to, float gravity, float x, float y, float z, int around) {
        way.set(0.0F, 3.85F, 0.0F).mul(spin);
        float bx = x + way.x;
        float by = y + way.y;
        float bz = z + way.z;
        float slack = gravity <= 0.0F ? 0.8F : 0.0F;
        int turns = 7;
        int steps = turns * around;
        for (int i = 0; i <= steps; i++) {
            float k = (float) i / steps;
            float wind = Mth.TWO_PI * turns * k;
            float wide = 0.42F * Math.min(1.0F, 8.0F * Math.min(k, 1.0F - k));
            float bow = slack * Mth.sin(Mth.PI * k);
            float out = Mth.cos(wind);
            float side = Mth.sin(wind);
            float px = Mth.lerp(k, CX, bx) + bow + wide * out;
            float py = Mth.lerp(k, HOOK, by);
            float pz = Mth.lerp(k, DIAL_Z, bz) + bow * 0.7F + wide * side;
            for (int j = 0; j <= 4; j++) {
                float a = Mth.HALF_PI * j;
                float flat = Mth.cos(a);
                float high = Mth.sin(a);
                put(pose, (i & 1) == 0 ? ringA[j] : ringB[j], px + 0.09F * flat * out, py + 0.09F * high, pz + 0.09F * flat * side, flat * out, high, flat * side, STEEL);
            }
            emit(to, i, 4);
        }
    }

    private void lamps(PoseStack.Pose pose, Sheet to, int burning) {
        for (int i = 0; i < burning; i++) {
            float a = (-90.0F + (i - 7) * 21.4F) * Mth.DEG_TO_RAD;
            sheet(pose, to, CX + 5.27F * Mth.cos(a), 2.93F, DIAL_Z + 5.27F * Mth.sin(a), 1.2F, LAMP, LightTexture.FULL_BRIGHT);
        }
    }

    // ---------------------------------------------------------------- drawing
    /** The world's pull as this plate feels it, one long: straight down, or slanted aboard a ship that is. */
    private void pullOf(GravitySensorBlockEntity sensor, float partialTick, float facing) {
        heavy.set(0.0, -1.0, 0.0);
        ClientSubLevel ship = Sable.HELPER.getContainingClient(sensor);
        if (ship != null) {
            ship.renderPose(partialTick).orientation().transformInverse(heavy);
        }
        heavy.rotateY(-facing * Mth.DEG_TO_RAD);
        down.set((float) heavy.x, (float) heavy.y, (float) heavy.z);
    }

    /** From where the eye is and how the camera is held: which way is towards it, to its right and up. */
    private void look() {
        eye.set(at).negate().normalize();
        Minecraft.getInstance().gameRenderer.getMainCamera().getUpVector().cross(eye, right).normalize();
        eye.cross(right, up);
    }

    private float shadowX;
    private float shadowY;
    private float shadowZ;
    private float shadowWide;

    private void shadowAt(float x, float z, float wide, float y) {
        shadowX = x;
        shadowY = y;
        shadowZ = z;
        shadowWide = wide;
    }

    private void shadow(PoseStack.Pose pose, Sheet to) {
        sheet(pose, to, shadowX, shadowY, shadowZ, shadowWide, plumb ? DIAL_SHADOW : DISH_SHADOW, to.light);
    }

    private void sheet(PoseStack.Pose pose, Sheet to, float x, float y, float z, float wide, float[] cell, int light) {
        for (int i = 0; i < 4; i++) {
            int east = i >> 1;
            int south = (i + 1 >> 1) & 1;
            pose.pose().transformPosition(at.set(x + (east * 2 - 1) * wide, y, z + (south * 2 - 1) * wide));
            to.corner(at.x, at.y, at.z, cell[0] + cell[2] * east, cell[1] + cell[2] * south, light);
        }
    }

    /** A level ring round (x, z) whose surface faces {@code tilt} away from straight up. */
    private void ring(PoseStack.Pose pose, float x, float y, float z, float r, float tilt, int sides, float[] ball, int index) {
        float out = Mth.sin(tilt);
        float high = Mth.cos(tilt);
        for (int j = 0; j <= sides; j++) {
            float a = Mth.TWO_PI * j / sides;
            float cos = Mth.cos(a);
            float sin = Mth.sin(a);
            put(pose, (index & 1) == 0 ? ringA[j] : ringB[j], x + r * cos, y, z + r * sin, out * cos, high, out * sin, ball);
        }
    }

    /** The same on the weight's own axis, which may lean. */
    private void turnedRing(PoseStack.Pose pose, float x, float y, float z, float r, float h, float tilt, int sides, int index) {
        float out = Mth.sin(tilt);
        float high = Mth.cos(tilt);
        for (int j = 0; j <= sides; j++) {
            float a = Mth.TWO_PI * j / sides;
            float cos = Mth.cos(a);
            float sin = Mth.sin(a);
            way.set(out * cos, high, out * sin).mul(spin);
            float nx = way.x;
            float ny = way.y;
            float nz = way.z;
            way.set(r * cos, h, r * sin).mul(spin);
            put(pose, (index & 1) == 0 ? ringA[j] : ringB[j], x + way.x, y + way.y, z + way.z, nx, ny, nz, BRASS);
        }
    }

    /** One corner: where it is, and where in the ball's picture its colour lies. */
    private void put(PoseStack.Pose pose, float[] to, float x, float y, float z, float nx, float ny, float nz, float[] ball) {
        pose.pose().transformPosition(at.set(x, y, z));
        pose.normal().transform(way.set(nx, ny, nz)).normalize();
        float a = way.dot(right);
        float b = way.dot(up);
        float rim = way.dot(eye) < 0.0F ? 0.97F / Math.max(1.0E-4F, Mth.sqrt(a * a + b * b)) : 0.97F;
        to[0] = at.x;
        to[1] = at.y;
        to[2] = at.z;
        to[3] = ball[0] + ball[2] * (0.5F + 0.5F * a * rim);
        to[4] = ball[1] + ball[2] * (0.5F - 0.5F * b * rim);
    }

    /** The faces between ring {@code index} and the one before it. */
    private void emit(Sheet to, int index, int sides) {
        if (index == 0) {
            return;
        }
        float[][] here = (index & 1) == 0 ? ringA : ringB;
        float[][] before = (index & 1) == 0 ? ringB : ringA;
        for (int j = 0; j < sides; j++) {
            to.corner(before[j]);
            to.corner(before[j + 1]);
            to.corner(here[j + 1]);
            to.corner(here[j]);
        }
    }

    /** One of the two pictures and where its corners go. All faces count as level ones: their light and shade is in the picture. */
    private record Sheet(VertexConsumer to, TextureAtlasSprite sprite, int light) {

        Sheet(MultiBufferSource buffers, RenderType type, ResourceLocation name, int light) {
            this(buffers.getBuffer(type), Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(name), light);
        }

        void corner(float[] c) {
            corner(c[0], c[1], c[2], c[3], c[4], light);
        }

        void corner(float x, float y, float z, float u, float v, int light) {
            to.addVertex(x, y, z, 0xFFFFFFFF, sprite.getU(u), sprite.getV(v), OverlayTexture.NO_OVERLAY, light, 0.0F, 1.0F, 0.0F);
        }
    }
}
