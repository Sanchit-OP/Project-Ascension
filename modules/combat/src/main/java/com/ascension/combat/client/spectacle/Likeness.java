package com.ascension.combat.client.spectacle;

import com.ascension.combat.client.AddedLight;
import com.ascension.combat.client.body.Bodies;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Somebody as they were drawn at one moment, in one pose, with all they wear and hold: kept as corners, and drawn again wherever it is wanted, whole or only
 * what lies on one side of a cut. Numbers and pictures' names only, never the entity (ADR-0007).
 */
public final class Likeness {

    /** Of one corner: where it is, its place in the picture, the way it faces. Seen from the feet, facing south. */
    private static final int CORNER = 8;
    private static final int MOST_CORNERS = 8;

    /** What is kept: everything for which {@code x * p.x + y * p.y + z * p.z >= from}, with x to the body's right, y up and z forward, in blocks from the feet. */
    public record Side(float x, float y, float z, float from) {

        public static Side above(float height) {
            return new Side(0.0f, 1.0f, 0.0f, height);
        }

        public static Side below(float height) {
            return new Side(0.0f, -1.0f, 0.0f, -height);
        }
    }

    /**
     * @param own    how much of its own colour is left, 1 for all of it, 0 for black
     * @param colour of the light that stands along its outline
     * @param rim    how strong that light is
     * @param sides  what is kept of it; everything if there are none
     */
    public record Look(float own, int colour, float rim, Side... sides) {
    }

    private record Tape(RenderType type, ResourceLocation picture, float[] corners, int[] colours) {
    }

    private static boolean taking;

    private final List<Tape> tapes;
    /** Where the cuts went through in the last {@link #draw}: two ends each, seen from the camera. */
    private final List<Vec3> edges = new ArrayList<>();

    // one face while it is cut
    private float[] face = new float[MOST_CORNERS * CORNER];
    private float[] rest = new float[MOST_CORNERS * CORNER];

    private Likeness(List<Tape> tapes) {
        this.tapes = tapes;
    }

    /** Whether somebody is being drawn for this now, and not for the screen. */
    public static boolean isTaking() {
        return taking;
    }

    /** @param act the pose, or null for the one they are in */
    @SuppressWarnings("unchecked") // the renderer the game itself has for exactly this entity
    public static Likeness of(LivingEntity who, @Nullable Bodies.Act act, boolean unseen, float partial) {
        EntityRenderer<? super LivingEntity> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(who);
        if (!(renderer instanceof LivingEntityRenderer<?, ?>)) {
            return new Likeness(List.of());
        }
        Map<RenderType, Writer> written = new LinkedHashMap<>();
        MultiBufferSource into = type -> Gilding.picture(type).isEmpty() ? Gilding.Nowhere.INSTANCE : written.computeIfAbsent(type, any -> new Writer());
        boolean was = who.isInvisible();
        taking = true;
        Bodies.pose(who.getId(), act);
        who.setInvisible(unseen);
        try {
            PoseStack pose = new PoseStack();
            pose.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(partial, who.yBodyRotO, who.yBodyRot)));
            Vec3 off = renderer.getRenderOffset(who, partial);
            pose.translate(off.x, off.y, off.z);
            renderer.render(who, who.getViewYRot(partial), partial, pose, into, LightTexture.FULL_BRIGHT);
        } finally {
            who.setInvisible(was);
            Bodies.pose(-1, null);
            taking = false;
        }
        List<Tape> tapes = new ArrayList<>();
        written.forEach((type, writer) -> tapes.add(new Tape(type, Gilding.picture(type).orElseThrow(), writer.corners.toFloatArray(), writer.colours.toIntArray())));
        return new Likeness(tapes);
    }

    /**
     * @param feet   where it stands, seen from the camera
     * @param facing level and one long
     * @return where the cuts of {@code look} went through it, two ends each, for a light to be laid along them
     */
    public List<Vec3> draw(MultiBufferSource buffers, PoseStack.Pose pose, Vec3 feet, Vec3 facing, int light, Look look) {
        edges.clear();
        for (Tape tape : tapes) {
            if (look.own > 0.0f) {
                send(tape, buffers.getBuffer(tape.type), pose, feet, facing, light, look, true);
            }
            if (look.rim > 0.02f) {
                send(tape, buffers.getBuffer(AddedLight.withHoles(tape.picture)), pose, feet, facing, LightTexture.FULL_BRIGHT, look, false);
            }
        }
        return edges;
    }

    /** The middle of whatever of it lies within all of these, from its feet: x to the body's right, y up and z forward. Null if there is nothing. */
    public @Nullable Vec3 middle(Side... sides) {
        double x = 0.0;
        double y = 0.0;
        double z = 0.0;
        int many = 0;
        for (Tape tape : tapes) {
            float[] all = tape.corners;
            next:
            for (int o = 0; o < all.length; o += CORNER) {
                for (Side side : sides) {
                    if (-all[o] * side.x + all[o + 1] * side.y + all[o + 2] * side.z < side.from) {
                        continue next;
                    }
                }
                x -= all[o];
                y += all[o + 1];
                z += all[o + 2];
                many++;
            }
        }
        return many == 0 ? null : new Vec3(x / many, y / many, z / many);
    }

    /** How high it reaches, from its feet. */
    public float top() {
        float top = 0.0f;
        for (Tape tape : tapes) {
            for (int o = 0; o < tape.corners.length; o += CORNER) {
                top = Math.max(top, tape.corners[o + 1]);
            }
        }
        return top;
    }

    private void send(Tape tape, VertexConsumer out, PoseStack.Pose pose, Vec3 feet, Vec3 facing, int light, Look look, boolean solid) {
        float fx = (float) facing.x;
        float fz = (float) facing.z;
        float ax = (float) feet.x;
        float ay = (float) feet.y;
        float az = (float) feet.z;
        float[] all = tape.corners;
        for (int quad = 0; quad + 4 * CORNER <= all.length; quad += 4 * CORNER) {
            System.arraycopy(all, quad, face, 0, 4 * CORNER);
            int corners = 4;
            for (Side side : look.sides) {
                corners = keep(corners, side, solid, ax, ay, az, fx, fz);
            }
            if (corners < 3) {
                continue;
            }
            int colour = solid ? dimmed(tape.colours[quad / CORNER], look.own) : 0;
            // As fans of four corners: a face that was cut may have five or six.
            for (int i = 1; i + 1 < corners; i += 2) {
                corner(out, pose, 0, ax, ay, az, fx, fz, light, look, solid, colour);
                corner(out, pose, i, ax, ay, az, fx, fz, light, look, solid, colour);
                corner(out, pose, i + 1, ax, ay, az, fx, fz, light, look, solid, colour);
                corner(out, pose, Math.min(i + 2, corners - 1), ax, ay, az, fx, fz, light, look, solid, colour);
            }
        }
    }

    private void corner(VertexConsumer out, PoseStack.Pose pose, int i, float ax, float ay, float az, float fx, float fz, int light, Look look, boolean solid, int colour) {
        int o = i * CORNER;
        float x = ax + face[o + 2] * fx + face[o] * fz;
        float y = ay + face[o + 1];
        float z = az + face[o + 2] * fz - face[o] * fx;
        float nx = face[o + 7] * fx + face[o + 5] * fz;
        float ny = face[o + 6];
        float nz = face[o + 7] * fz - face[o + 5] * fx;
        if (!solid) {
            float toEye = Math.abs((nx * x + ny * y + nz * z) / Math.max(0.01f, Mth.sqrt(x * x + y * y + z * z)));
            float edge = 1.0f - Math.min(1.0f, toEye);
            colour = faint(look.colour, look.rim * (0.22f + 0.78f * edge * edge));
        }
        out.addVertex(pose, x, y, z).setColor(colour).setUv(face[o + 3], face[o + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    /** Cuts the face along one plane, and says how many corners are left of it. */
    private int keep(int corners, Side side, boolean remember, float ax, float ay, float az, float fx, float fz) {
        int left = 0;
        Vec3 crossed = null;
        for (int i = 0; i < corners; i++) {
            int a = i * CORNER;
            int b = (i + 1) % corners * CORNER;
            float here = over(a, side);
            float next = over(b, side);
            if (here >= 0.0f && left < MOST_CORNERS) {
                System.arraycopy(face, a, rest, left++ * CORNER, CORNER);
            }
            if (here >= 0.0f != next >= 0.0f && left < MOST_CORNERS) {
                float t = here / (here - next);
                int o = left++ * CORNER;
                for (int k = 0; k < CORNER; k++) {
                    rest[o + k] = Mth.lerp(t, face[a + k], face[b + k]);
                }
                if (remember) {
                    Vec3 at = new Vec3(ax + rest[o + 2] * fx + rest[o] * fz, ay + rest[o + 1], az + rest[o + 2] * fz - rest[o] * fx);
                    if (crossed != null && crossed.distanceToSqr(at) > 0.0004 && edges.size() < 320) {
                        edges.add(crossed);
                        edges.add(at);
                    }
                    crossed = at;
                }
            }
        }
        float[] swap = face;
        face = rest;
        rest = swap;
        return left;
    }

    private float over(int o, Side side) {
        return -face[o] * side.x + face[o + 1] * side.y + face[o + 2] * side.z - side.from; // facing south, its right is to the west
    }

    private static int dimmed(int colour, float own) {
        return colour & 0xFF000000 | Math.round((colour >> 16 & 255) * own) << 16 | Math.round((colour >> 8 & 255) * own) << 8 | Math.round((colour & 255) * own);
    }

    private static int faint(int colour, float strength) {
        return 0xFF000000 | dimmed(colour & 0xFFFFFF, Mth.clamp(strength, 0.0f, 1.0f));
    }

    /** Writes down what a renderer draws in one way. */
    private static final class Writer implements VertexConsumer {
        private final FloatArrayList corners = new FloatArrayList();
        private final IntArrayList colours = new IntArrayList();

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            corners.add(x);
            corners.add(y);
            corners.add(z);
            for (int i = 3; i < CORNER; i++) {
                corners.add(0.0f);
            }
            colours.add(-1);
            return this;
        }

        private void set(int field, float value) {
            corners.set(corners.size() - CORNER + field, value);
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            colours.set(colours.size() - 1, alpha << 24 | red << 16 | green << 8 | blue);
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
}
