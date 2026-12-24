package com.ascension.combat.client.ultimate;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.client.AddedLight;
import com.ascension.combat.internal.CombatClientConfig;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

/**
 * A little blood, dark, where an ultimate or a finisher kills: drops that fly, and the stains they leave for a few seconds. As much as the {@code blood}
 * setting says, and none from what has none ({@code #ascension_combat:bloodless}). Places and numbers only, a few dozen at most.
 */
final class Blood {

    static final TagKey<EntityType<?>> BLOODLESS = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "bloodless"));

    private static final int MOST_DROPS = 150;
    private static final int MOST_STAINS = 60;
    private static final int STAIN_LIFE = 120;
    private static final int COLOUR = 0x5E0B0E;
    private static final ResourceLocation PICTURE = ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "textures/effect/ultimate/blood.png");

    private static final class Drop {
        private Vec3 at;
        private Vec3 speed;
        private final float size;
        private int age;

        private Drop(Vec3 at, Vec3 speed, float size) {
            this.at = at;
            this.speed = speed;
            this.size = size;
        }
    }

    private static final class Stain {
        private final Vec3 at;
        private final float size;
        private final int cell;
        private final int light;
        private int age;

        private Stain(Vec3 at, float size, int cell, int light) {
            this.at = at;
            this.size = size;
            this.cell = cell;
            this.light = light;
        }
    }

    private static final List<Drop> DROPS = new ArrayList<>();
    private static final List<Stain> STAINS = new ArrayList<>();
    private static final RandomSource RANDOM = RandomSource.create();

    private Blood() {
    }

    static void clear() {
        DROPS.clear();
        STAINS.clear();
    }

    static boolean isEmpty() {
        return DROPS.isEmpty() && STAINS.isEmpty();
    }

    static boolean has(Entity entity) {
        return !entity.getType().is(BLOODLESS);
    }

    /** @param way which way most of it goes, and how fast, in blocks a tick */
    static void spill(Vec3 at, Vec3 way, double spread, int count) {
        int some = (int) Math.round(1.7 * count * CombatClientConfig.INSTANCE.blood.get());
        for (int i = 0; i < some && DROPS.size() < MOST_DROPS; i++) {
            Vec3 speed = way.scale(0.35 + 0.9 * RANDOM.nextDouble()).add(RANDOM.nextGaussian() * spread, RANDOM.nextGaussian() * spread * 0.8 + spread, RANDOM.nextGaussian() * spread);
            DROPS.add(new Drop(at, speed, 0.010f + 0.022f * RANDOM.nextFloat() * RANDOM.nextFloat()));
        }
    }

    static void tick(ClientLevel level) {
        STAINS.removeIf(stain -> ++stain.age >= STAIN_LIFE);
        DROPS.removeIf(drop -> {
            Vec3 next = drop.at.add(drop.speed);
            BlockPos in = BlockPos.containing(next);
            BlockState state = level.getBlockState(in);
            if (!state.isAir()) {
                VoxelShape shape = state.getCollisionShape(level, in);
                double top = shape.isEmpty() ? -1.0 : in.getY() + shape.max(Direction.Axis.Y);
                if (next.y <= top) {
                    if (drop.speed.y < 0.0 && drop.at.y >= top - 0.4 && level.getBlockState(in.above()).getCollisionShape(level, in.above()).isEmpty()) {
                        if (STAINS.size() >= MOST_STAINS) {
                            STAINS.removeFirst();
                        }
                        Vec3 at = new Vec3(next.x, top + 0.012 + 0.001 * RANDOM.nextInt(8), next.z);
                        STAINS.add(new Stain(at, drop.size * (6.0f + 8.0f * RANDOM.nextFloat()), RANDOM.nextInt(4), Show.light(level, at.add(0.0, 0.4, 0.0), 0.0f)));
                    }
                    return true;
                }
            }
            drop.at = next;
            drop.speed = drop.speed.scale(0.97).add(0.0, -0.055, 0.0);
            return ++drop.age > 50;
        });
    }

    static void draw(Show.Frame f) {
        if (isEmpty()) {
            return;
        }
        VertexConsumer out = f.buffers().getBuffer(AddedLight.lit(PICTURE));
        for (Stain stain : STAINS) {
            float left = 1.0f - Show.ramp(stain.age + f.partial(), STAIN_LIFE - 40, STAIN_LIFE);
            float wide = stain.size * Mth.clamp(0.4f + stain.age * 0.2f, 0.0f, 1.0f);
            quad(out, f, stain.at.subtract(f.eye()), new Vec3(wide, 0.0, 0.0), new Vec3(0.0, 0.0, wide), stain.cell, 0.85f * left, stain.light);
        }
        for (Drop drop : DROPS) {
            Vec3 at = drop.at.add(drop.speed.scale(f.partial())).subtract(f.eye());
            Vec3 along = drop.speed.scale(0.45);
            Vec3 across = along.cross(at);
            if (across.lengthSqr() > 1.0e-8 && at.lengthSqr() > 1.4) { // right before the lens it would be a patch as large as a head
                Vec3 longer = along.normalize().scale(drop.size + along.length() * 0.5);
                quad(out, f, at, across.normalize().scale(drop.size), longer, 3, 0.95f, Show.light(f.level(), drop.at, 0.0f));
            }
        }
    }

    private static void quad(VertexConsumer out, Show.Frame f, Vec3 at, Vec3 right, Vec3 over, int cell, float thick, int light) {
        Vector3f facing = f.pose().normal().transform(new Vector3f(0.0f, 1.0f, 0.0f));
        int colour = Math.round(Mth.clamp(thick, 0.0f, 1.0f) * 255.0f) << 24 | COLOUR;
        float u = (cell % 2) * 0.5f;
        float v = (cell / 2) * 0.5f;
        for (int i = 0; i < 4; i++) {
            double x = i == 1 || i == 2 ? 1.0 : -1.0;
            double y = i >= 2 ? 1.0 : -1.0;
            Vector3f p = f.pose().pose().transformPosition(new Vector3f((float) (at.x + right.x * x + over.x * y), (float) (at.y + right.y * x + over.y * y),
                    (float) (at.z + right.z * x + over.z * y)));
            out.addVertex(p.x(), p.y(), p.z(), colour, u + (x > 0.0 ? 0.5f : 0.0f), v + (y > 0.0 ? 0.0f : 0.5f), OverlayTexture.NO_OVERLAY, light, facing.x(), facing.y(), facing.z());
        }
    }
}
