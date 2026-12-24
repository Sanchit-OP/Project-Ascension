package com.ascension.combat.client.ultimate;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** The ground broken open: slabs of what it is really made of, tilted up round a place. Nothing in the world is changed; it is drawn, and sinks back. */
final class Slabs {

    /** {@code out}: the way it leans. {@code lean}: how far, once it is up. {@code late}: ticks after the first. */
    private record Slab(Vec3 at, double out, float lean, float wide, float tall, float deep, float late, TextureAtlasSprite picture, float u, float v, int light) {
    }

    private final List<Slab> slabs = new ArrayList<>();

    Slabs(ClientLevel level, Ground ground, int count, float near, float far, float size, RandomSource random) {
        for (int i = 0; i < count; i++) {
            double way = 2.0 * Math.PI * (i + 0.7 * random.nextDouble()) / count;
            double distance = Mth.lerp(random.nextFloat(), near, far);
            double x = ground.middle.x + Math.cos(way) * distance;
            double z = ground.middle.z + Math.sin(way) * distance;
            double y = ground.at(x, z);
            BlockPos under = BlockPos.containing(x, y - 0.1, z);
            BlockState state = level.getBlockState(under);
            if (state.isAir() || state.getRenderShape() != RenderShape.MODEL) {
                continue;
            }
            float big = size * (0.7f + 0.6f * random.nextFloat());
            slabs.add(new Slab(new Vec3(x, y, z), way, 0.45f + 0.5f * random.nextFloat(), 0.55f * big, 0.75f * big, 0.2f * big, (float) (distance - near) * 0.8f,
                    Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(state), random.nextFloat() * 0.4f, random.nextFloat() * 0.2f,
                    LevelRenderer.getLightColor(level, under.above())));
        }
    }

    /** What flies off as it breaks: the game's own crumbs of the same blocks. */
    static void crumbs(ClientLevel level, Ground ground, float near, float far, int count, double speed, RandomSource random) {
        for (int i = 0; i < count; i++) {
            double way = random.nextDouble() * 2.0 * Math.PI;
            double distance = Mth.lerp(random.nextFloat(), near, far);
            double x = ground.middle.x + Math.cos(way) * distance;
            double z = ground.middle.z + Math.sin(way) * distance;
            double y = ground.at(x, z);
            BlockState state = level.getBlockState(BlockPos.containing(x, y - 0.1, z));
            if (!state.isAir()) {
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), x, y + 0.15, z, Math.cos(way) * speed * random.nextDouble(),
                        speed * (0.8 + 1.4 * random.nextDouble()), Math.sin(way) * speed * random.nextDouble());
            }
        }
    }

    /** {@code age}: ticks since it broke. {@code gone}: 0 while it stands, 1 when it has sunk. */
    void draw(MultiBufferSource buffers, PoseStack.Pose pose, Vec3 camera, float age, float gone) {
        if (gone >= 1.0f || slabs.isEmpty()) {
            return;
        }
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        for (Slab slab : slabs) {
            float t = Mth.clamp((age - slab.late) / 3.0f, 0.0f, 1.0f);
            if (t <= 0.0f) {
                continue;
            }
            float up = 1.0f - (1.0f - t) * (1.0f - t) - gone * gone;
            float lean = slab.lean * (0.6f + 0.4f * t);
            Vec3 outward = new Vec3(Math.cos(slab.out), 0.0, Math.sin(slab.out));
            Vec3 tall = new Vec3(outward.x * Mth.sin(lean), Mth.cos(lean), outward.z * Mth.sin(lean)).scale(slab.tall);
            Vec3 wide = new Vec3(-outward.z, 0.0, outward.x).scale(slab.wide / 2.0);
            Vec3 deep = tall.cross(wide).normalize().scale(slab.deep / 2.0);
            Vec3 foot = slab.at.subtract(camera).add(0.0, slab.tall * (up - 1.0) - 0.08, 0.0);
            // Broken off unevenly: its top is narrower than its foot and stands askew.
            Vec3 head = foot.add(tall).add(wide.scale(slab.u - 0.2));
            Vec3 thin = wide.scale(0.55);
            face(out, pose, slab, foot.subtract(wide).add(deep), foot.add(wide).add(deep), head.add(thin).add(deep), head.subtract(thin).add(deep), deep);
            face(out, pose, slab, foot.add(wide).subtract(deep), foot.subtract(wide).subtract(deep), head.subtract(thin).subtract(deep), head.add(thin).subtract(deep), deep.scale(-1.0));
            face(out, pose, slab, foot.add(wide).add(deep), foot.add(wide).subtract(deep), head.add(thin).subtract(deep), head.add(thin).add(deep), wide);
            face(out, pose, slab, foot.subtract(wide).subtract(deep), foot.subtract(wide).add(deep), head.subtract(thin).add(deep), head.subtract(thin).subtract(deep), wide.scale(-1.0));
            face(out, pose, slab, head.subtract(thin).add(deep), head.add(thin).add(deep), head.add(thin).subtract(deep), head.subtract(thin).subtract(deep), tall);
        }
    }

    private static void face(VertexConsumer out, PoseStack.Pose pose, Slab slab, Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 facing) {
        Vector3f n = pose.normal().transform(facing.normalize().toVector3f());
        float u0 = slab.picture.getU(slab.u);
        float u1 = slab.picture.getU(slab.u + 0.55f);
        float v0 = slab.picture.getV(slab.v);
        float v1 = slab.picture.getV(slab.v + 0.75f);
        corner(out, pose, slab, a, u0, v1, n);
        corner(out, pose, slab, b, u1, v1, n);
        corner(out, pose, slab, c, u1, v0, n);
        corner(out, pose, slab, d, u0, v0, n);
    }

    private static void corner(VertexConsumer out, PoseStack.Pose pose, Slab slab, Vec3 at, float u, float v, Vector3f n) {
        Vector3f p = pose.pose().transformPosition(at.toVector3f());
        out.addVertex(p.x(), p.y(), p.z(), -1, u, v, OverlayTexture.NO_OVERLAY, slab.light, n.x(), n.y(), n.z());
    }
}
