package com.ascension.combat.client.magic;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.internal.net.StarCallPayload;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Starfall: a ring as wide as the star reaches lies on the ground, and a second one closes inside it, so the time left can be read off it. A dark stone comes
 * in at a slant with light only in its cracks. Where it lands the ground breaks upward out to the ring and is down again within a third of a second; a star
 * chart stays on the ground for two seconds more.
 *
 * <p>The ground is looked at once, when the star is called. Everything after that is numbers.
 */
final class StarfallLook {

    private static final int MOST = 12;
    /** From the landing on. */
    private static final float MARK_TICKS = 42.0f;
    private static final float LINE_LIFT = 0.035f;
    /** The stone is seen for this many ticks before it lands, and comes this far in each. */
    private static final float SEEN_TICKS = 9.0f;
    private static final float SPEED = 1.9f;
    private static final int ROUND = 56;
    /** The splinters' edges glow for this long. */
    private static final float LIT_TICKS = 8.0f;
    private static final ResourceLocation STONE = ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "textures/effect/magic/stone.png");

    /** The star chart: places in a ring of one, and which are joined. No sign and no letter, whichever way it is turned. */
    private static final float[][] CHART = {{-0.86f, 0.14f}, {-0.30f, -0.34f}, {-0.10f, 0.42f}, {0.38f, -0.12f}, {0.88f, 0.20f}, {0.52f, -0.62f}};
    private static final int[][] JOINED = {{0, 1}, {1, 2}, {1, 3}, {3, 4}, {3, 5}};

    /** A splinter of the ground: where it stands, which way it leans, how high and wide it is, and how long it stays. */
    private record Splinter(float x, float z, float leanX, float leanZ, float tall, float wide, float stays, float turn) {
    }

    private static final class Star {
        private final Vec3 where;
        private final float radius;
        private final float bornAt;
        private final float falls;
        private final float amount;
        private final Vector3f comesFrom;
        private final float turned;
        private final int light;
        private final float[] ground;
        private final int side;
        private final List<Splinter> splinters = new ArrayList<>();

        private Star(ClientLevel level, StarCallPayload call, float now, float amount, Vec3 eye) {
            this.where = call.where();
            this.radius = Mth.clamp(call.radius(), 0.5f, 12.0f);
            this.bornAt = now;
            this.falls = Math.max(1, call.ticks());
            this.amount = amount;
            this.light = LevelRenderer.getLightColor(level, BlockPos.containing(where.x, where.y + 0.5, where.z));
            RandomSource random = RandomSource.create(BlockPos.containing(where).asLong() * 31L + (long) now);
            this.turned = random.nextFloat() * Mth.TWO_PI;
            // From one side of whoever looks, and a little from behind the enemy: never through their eyes.
            float toStar = (float) Math.atan2(where.z - eye.z, where.x - eye.x);
            float angle = toStar + (random.nextBoolean() ? 1.0f : -1.0f) * (0.85f + 0.3f * random.nextFloat());
            this.comesFrom = new Vector3f(Mth.cos(angle) * 0.62f, 1.0f, Mth.sin(angle) * 0.62f).normalize();
            this.side = Mth.ceil(radius) * 2 + 3;
            this.ground = new float[side * side];
            look(level);
            int count = Math.round(18 * (0.4f + 0.6f * amount));
            for (int i = 0; i < count; i++) {
                float out = 0.30f + 0.62f * Mth.sqrt((i + 0.5f) / count);
                float around = i * 2.39996f + random.nextFloat() * 0.5f;
                float cos = Mth.cos(around);
                float sin = Mth.sin(around);
                float scale = radius / 3.0f;
                // High by the middle and soon gone, low by the ring and there a little longer.
                splinters.add(new Splinter(cos * out * radius, sin * out * radius, cos * 0.45f, sin * 0.45f,
                        (1.25f - 0.75f * out) * scale * (0.75f + 0.5f * random.nextFloat()), (0.15f + 0.09f * random.nextFloat()) * scale,
                        out > 0.72f ? 5.0f : 2.6f, random.nextFloat() * Mth.TWO_PI));
            }
        }

        /** The height of the ground under each block of the ring, from {@link #where}. */
        private void look(ClientLevel level) {
            int startX = Mth.floor(where.x) - side / 2;
            int startZ = Mth.floor(where.z) - side / 2;
            int startY = Mth.floor(where.y);
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int i = 0; i < ground.length; i++) {
                for (int y = startY + 1; y > startY - 5; y--) {
                    BlockState state = level.getBlockState(at.set(startX + i % side, y, startZ + i / side));
                    VoxelShape shape = state.isAir() ? null : state.getCollisionShape(level, at);
                    if (shape != null && !shape.isEmpty()) {
                        ground[i] = (float) (y + shape.max(Direction.Axis.Y) - where.y);
                        break;
                    }
                }
            }
        }

        private float ground(float x, float z) {
            int column = Mth.floor(where.x + x) - (Mth.floor(where.x) - side / 2);
            int row = Mth.floor(where.z + z) - (Mth.floor(where.z) - side / 2);
            return ground[Mth.clamp(row, 0, side - 1) * side + Mth.clamp(column, 0, side - 1)] + LINE_LIFT;
        }
    }

    private static final List<Star> STARS = new ArrayList<>();

    private StarfallLook() {
    }

    static void clear() {
        STARS.clear();
    }

    static boolean isEmpty() {
        return STARS.isEmpty();
    }

    static void call(ClientLevel level, StarCallPayload call, float now, float amount) {
        Vec3 eye = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (amount <= 0.0f || call.where().distanceToSqr(eye) > MagicLooks.SEEN_FROM_SQR) {
            return;
        }
        if (STARS.size() >= MOST) {
            STARS.remove(0);
        }
        STARS.add(new Star(level, call, now, amount, eye));
    }

    static void tick(float now) {
        STARS.removeIf(star -> now >= star.bornAt + star.falls + MARK_TICKS);
    }

    static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, float now) {
        // First what is solid, then all the light.
        VertexConsumer solid = null;
        for (Star star : STARS) {
            float landed = now - star.bornAt - star.falls;
            if (landed > -SEEN_TICKS && landed < 10.0f) {
                solid = solid == null ? buffers.getBuffer(RenderType.entityCutoutNoCull(STONE)) : solid;
                if (landed < 0.0f) {
                    stone(pose, solid, camera, star, landed);
                } else {
                    splinters(pose, solid, camera, star, landed);
                }
            }
        }
        if (solid != null) {
            buffers.endBatch();
        }
        for (Star star : STARS) {
            LightLines lines = new LightLines(buffers, pose, camera, star.where);
            float age = now - star.bornAt;
            float landed = age - star.falls;
            float strong = 0.35f + 0.65f * star.amount;
            if (landed < 0.0f) {
                float in = Math.min(1.0f, age / 3.0f) * strong;
                ring(lines, star, star.radius, 0.06f, in * 0.85f);
                ring(lines, star, star.radius * Mth.lerp(age / star.falls, 0.96f, 0.10f), 0.055f, in);
                chart(lines, star, Math.min(1.0f, age / 6.0f), 0.55f * strong);
                if (landed > -SEEN_TICKS) {
                    trail(lines, star, landed, strong);
                }
                continue;
            }
            float left = 1.0f - landed / MARK_TICKS;
            ring(lines, star, star.radius, 0.06f, strong * Math.max(0.42f * left, 0.9f * (1.0f - landed / 6.0f)));
            chart(lines, star, 1.0f, strong * Math.max(0.5f * left, 0.8f * (1.0f - landed / 6.0f)));
            if (landed < 6.0f) {
                float gone = landed / 6.0f;
                float out = 1.0f - (1.0f - gone) * (1.0f - gone);
                ring(lines, star, star.radius * (0.15f + 0.85f * out), 0.20f * (1.0f - gone) + 0.03f, strong * (1.0f - gone));
                float middle = star.ground(0.0f, 0.0f);
                lines.flatDot(0.0f, middle + 0.01f, 0.0f, star.radius * 0.62f, LightLines.EDGE, strong * 0.75f * (1.0f - gone));
                lines.flatDot(0.0f, middle + 0.02f, 0.0f, star.radius * 0.34f, LightLines.CORE, strong * 0.85f * (1.0f - gone) * (1.0f - gone));
            }
            if (landed < LIT_TICKS) {
                edges(lines, star, landed, strong);
            }
        }
    }

    private static void ring(LightLines lines, Star star, float radius, float half, float alpha) {
        for (int pass = 0; pass < 2; pass++) {
            float wide = pass == 0 ? half * 3.2f + 0.02f : half;
            int color = pass == 0 ? LightLines.EDGE : LightLines.CORE;
            float seen = pass == 0 ? alpha * 0.55f : alpha;
            float x0 = radius;
            float z0 = 0.0f;
            float y0 = star.ground(x0, z0);
            for (int i = 1; i <= ROUND; i++) {
                float angle = i * Mth.TWO_PI / ROUND;
                float x1 = Mth.cos(angle) * radius;
                float z1 = Mth.sin(angle) * radius;
                float y1 = star.ground(x1, z1);
                lines.flat(x0, y0 + pass * 0.004f, z0, x1, y1 + pass * 0.004f, z1, wide, color, seen);
                x0 = x1;
                y0 = y1;
                z0 = z1;
            }
        }
    }

    /** The star chart, drawn on by {@code drawn} from its first place to its last. */
    private static void chart(LightLines lines, Star star, float drawn, float alpha) {
        float cos = Mth.cos(star.turned) * star.radius;
        float sin = Mth.sin(star.turned) * star.radius;
        for (int pass = 0; pass < 2; pass++) {
            int color = pass == 0 ? LightLines.EDGE : LightLines.CORE;
            for (int i = 0; i < JOINED.length; i++) {
                float part = Mth.clamp(drawn * JOINED.length - i, 0.0f, 1.0f);
                if (part <= 0.0f) {
                    break;
                }
                float[] a = CHART[JOINED[i][0]];
                float[] b = CHART[JOINED[i][1]];
                int steps = 4;
                for (int s = 0; s < steps; s++) {
                    float from = Math.min(part, s / (float) steps);
                    float to = Math.min(part, (s + 1) / (float) steps);
                    float ax = Mth.lerp(from, a[0], b[0]);
                    float az = Mth.lerp(from, a[1], b[1]);
                    float bx = Mth.lerp(to, a[0], b[0]);
                    float bz = Mth.lerp(to, a[1], b[1]);
                    float x0 = ax * cos - az * sin;
                    float z0 = ax * sin + az * cos;
                    float x1 = bx * cos - bz * sin;
                    float z1 = bx * sin + bz * cos;
                    lines.flat(x0, star.ground(x0, z0), z0, x1, star.ground(x1, z1), z1, pass == 0 ? 0.10f : 0.030f, color, pass == 0 ? alpha * 0.6f : alpha);
                }
            }
            for (int i = 0; i < CHART.length; i++) {
                if (drawn * CHART.length >= i) {
                    float x = CHART[i][0] * cos - CHART[i][1] * sin;
                    float z = CHART[i][0] * sin + CHART[i][1] * cos;
                    lines.flatDot(x, star.ground(x, z) + 0.006f, z, pass == 0 ? 0.17f : 0.08f, color, alpha * 1.4f);
                }
            }
        }
    }

    // ---- the stone

    /** Twelve corners of a rough ball, and the twenty faces between them. */
    private static final float[][] CORNERS = corners();
    private static final int[][] FACES = {{0, 11, 5}, {0, 5, 1}, {0, 1, 7}, {0, 7, 10}, {0, 10, 11}, {1, 5, 9}, {5, 11, 4}, {11, 10, 2}, {10, 7, 6}, {7, 1, 8},
        {3, 9, 4}, {3, 4, 2}, {3, 2, 6}, {3, 6, 8}, {3, 8, 9}, {4, 9, 5}, {2, 4, 11}, {6, 2, 10}, {8, 6, 7}, {9, 8, 1}};
    /** The edges that are cracked. */
    private static final int[][] CRACKS = {{0, 5}, {5, 9}, {9, 3}, {5, 4}, {4, 2}, {2, 10}, {10, 7}, {7, 8}, {0, 7}, {6, 3}, {1, 8}};

    private static float[][] corners() {
        float g = 1.618f;
        float[][] out = {{-1, g, 0}, {1, g, 0}, {-1, -g, 0}, {1, -g, 0}, {0, -1, g}, {0, 1, g}, {0, -1, -g}, {0, 1, -g}, {g, 0, -1}, {g, 0, 1}, {-g, 0, -1}, {-g, 0, 1}};
        RandomSource random = RandomSource.create(77L);
        for (float[] corner : out) {
            float size = (0.80f + 0.36f * random.nextFloat()) / 1.9f;
            for (int axis = 0; axis < 3; axis++) {
                corner[axis] *= size;
            }
        }
        return out;
    }

    private static float size(Star star) {
        return 0.17f * star.radius + 0.08f;
    }

    private static Quaternionf turn(Star star, float landed) {
        return new Quaternionf().rotateAxis(landed * 0.32f + star.turned, 0.6f, 0.2f, 0.77f);
    }

    /** Where the stone is, from {@link Star#where}, this long before it lands. */
    private static Vector3f place(Star star, float landed) {
        float way = -landed * SPEED;
        return new Vector3f(star.comesFrom.x * way, star.comesFrom.y * way + size(star) * 0.4f, star.comesFrom.z * way);
    }

    private static void stone(PoseStack pose, VertexConsumer out, Camera camera, Star star, float landed) {
        Vector3f at = place(star, landed);
        Vec3 eye = camera.getPosition();
        pose.pushPose();
        pose.translate(star.where.x - eye.x + at.x, star.where.y - eye.y + at.y, star.where.z - eye.z + at.z);
        pose.mulPose(turn(star, landed));
        float size = size(star);
        pose.scale(size, size, size);
        PoseStack.Pose last = pose.last();
        for (int[] face : FACES) {
            triangle(out, last, CORNERS[face[0]], CORNERS[face[1]], CORNERS[face[2]], star.light);
        }
        pose.popPose();
    }

    private static void trail(LightLines lines, Star star, float landed, float strong) {
        Vector3f at = place(star, landed);
        float in = Math.min(1.0f, (landed + SEEN_TICKS) / 2.0f) * strong;
        float size = size(star);
        Vector3f back = new Vector3f(star.comesFrom).mul(size * 7.0f).add(at);
        lines.line(at.x, at.y, at.z, back.x, back.y, back.z, size * 1.5f, size * 0.3f, LightLines.EDGE, 0.55f * in, 0.0f);
        Vector3f shorter = new Vector3f(star.comesFrom).mul(size * 3.6f).add(at);
        lines.line(at.x, at.y, at.z, shorter.x, shorter.y, shorter.z, size * 0.7f, size * 0.1f, LightLines.CORE, 0.6f * in, 0.0f);
        Quaternionf turn = turn(star, landed);
        Vector3f a = new Vector3f();
        Vector3f b = new Vector3f();
        for (int pass = 0; pass < 2; pass++) {
            for (int[] crack : CRACKS) {
                turn.transform(a.set(CORNERS[crack[0]])).mul(size * 1.03f).add(at);
                turn.transform(b.set(CORNERS[crack[1]])).mul(size * 1.03f).add(at);
                float half = size * (pass == 0 ? 0.13f : 0.045f);
                lines.line(a.x, a.y, a.z, b.x, b.y, b.z, half, half, pass == 0 ? LightLines.EDGE : LightLines.CORE, in * (pass == 0 ? 0.6f : 1.0f),
                        in * (pass == 0 ? 0.6f : 1.0f));
            }
        }
    }

    // ---- the ground that breaks

    /** How far out of the ground a splinter stands, 0 to 1. */
    private static float risen(Splinter one, float landed) {
        float up = Math.min(1.0f, landed / 1.4f);
        float down = Mth.clamp((landed - one.stays) / 3.2f, 0.0f, 1.0f);
        return (1.0f - (1.0f - up) * (1.0f - up)) * (1.0f - down * down);
    }

    private static void splinters(PoseStack pose, VertexConsumer out, Camera camera, Star star, float landed) {
        Vec3 eye = camera.getPosition();
        pose.pushPose();
        pose.translate(star.where.x - eye.x, star.where.y - eye.y, star.where.z - eye.z);
        PoseStack.Pose last = pose.last();
        float[][] foot = new float[3][3];
        float[] tip = new float[3];
        for (Splinter one : star.splinters) {
            float high = risen(one, landed) * one.tall;
            if (high <= 0.02f) {
                continue;
            }
            float ground = star.ground(one.x, one.z) - LINE_LIFT - 0.06f;
            tip[0] = one.x + one.leanX * high;
            tip[1] = ground + high;
            tip[2] = one.z + one.leanZ * high;
            for (int i = 0; i < 3; i++) {
                float angle = one.turn + i * Mth.TWO_PI / 3.0f;
                foot[i][0] = one.x + Mth.cos(angle) * one.wide;
                foot[i][1] = ground;
                foot[i][2] = one.z + Mth.sin(angle) * one.wide;
            }
            for (int i = 0; i < 3; i++) {
                triangle(out, last, foot[(i + 1) % 3], foot[i], tip, star.light);
            }
        }
        pose.popPose();
    }

    /** Light along the edges of each splinter, strongest as it breaks out of the ground. */
    private static void edges(LightLines lines, Star star, float landed, float strong) {
        float alpha = strong * Math.min(1.0f, 1.5f * (1.0f - landed / LIT_TICKS));
        for (int pass = 0; pass < 2; pass++) {
            for (Splinter one : star.splinters) {
                float high = risen(one, landed) * one.tall;
                if (high <= 0.05f) {
                    continue;
                }
                float ground = star.ground(one.x, one.z) - LINE_LIFT;
                float half = pass == 0 ? 0.075f : 0.022f;
                float seen = alpha * (pass == 0 ? 0.6f : 1.0f);
                for (int i = 0; i < 3; i++) {
                    float angle = one.turn + i * Mth.TWO_PI / 3.0f;
                    lines.line(one.x + Mth.cos(angle) * one.wide * 1.04f, ground, one.z + Mth.sin(angle) * one.wide * 1.04f, one.x + one.leanX * high,
                            ground - 0.05f + high, one.z + one.leanZ * high, half, half * 0.4f, pass == 0 ? LightLines.EDGE : LightLines.CORE, seen, seen);
                }
            }
        }
    }

    /** A flat face with its own light on it; the drawing is made of fours, so the last corner is there twice. */
    private static void triangle(VertexConsumer out, PoseStack.Pose pose, float[] a, float[] b, float[] c, int light) {
        float ux = b[0] - a[0];
        float uy = b[1] - a[1];
        float uz = b[2] - a[2];
        float vx = c[0] - a[0];
        float vy = c[1] - a[1];
        float vz = c[2] - a[2];
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float size = Math.max(1.0e-6f, (float) Math.sqrt(nx * nx + ny * ny + nz * nz));
        // Whichever way round the corners were given, the face looks away from the middle of what it belongs to, near enough: up, for a splinter.
        float way = nx * (a[0] + b[0] + c[0]) + ny * (a[1] + b[1] + c[1]) + nz * (a[2] + b[2] + c[2]) < 0.0f ? -1.0f / size : 1.0f / size;
        corner(out, pose, a, 0.05f, 0.05f, light, nx * way, ny * way, nz * way);
        corner(out, pose, b, 0.95f, 0.10f, light, nx * way, ny * way, nz * way);
        corner(out, pose, c, 0.45f, 0.95f, light, nx * way, ny * way, nz * way);
        corner(out, pose, c, 0.45f, 0.95f, light, nx * way, ny * way, nz * way);
    }

    private static void corner(VertexConsumer out, PoseStack.Pose pose, float[] at, float u, float v, int light, float nx, float ny, float nz) {
        out.addVertex(pose, at[0], at[1], at[2]).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
