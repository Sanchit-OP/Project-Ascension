package com.ascension.combat.client.ultimate;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.client.AddedLight;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Dust of whatever the ground is made of: soft puffs that roll out, slow down, swell and thin away. Lit by the world, unlike everything of light here. */
final class Dust {

    private static final int MOST = 90;
    private static final ResourceLocation PICTURE = ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "textures/effect/ultimate/dust.png");

    private static final class Puff {
        private Vec3 at;
        private Vec3 speed;
        private final float small;
        private final float large;
        private final float life;
        private final float roll;
        private final int colour;
        private final int cell;
        private int light;
        private float age;

        private Puff(Vec3 at, Vec3 speed, float small, float large, float life, float roll, int colour, int cell) {
            this.at = at;
            this.speed = speed;
            this.small = small;
            this.large = large;
            this.life = life;
            this.roll = roll;
            this.colour = colour;
            this.cell = cell;
        }
    }

    private final List<Puff> puffs = new ArrayList<>();

    /** The colour of the ground here, paler, as dust is. */
    static int of(ClientLevel level, Vec3 at, Ground ground) {
        BlockPos under = BlockPos.containing(at.x, at.y - 0.2, at.z);
        BlockState state = ground.block(level, at.x, at.z);
        // Under grass is earth, and it is the earth that flies.
        int own = state.isAir() ? 0x8A8478 : state.is(BlockTags.DIRT) ? 0x6B4D33 : state.getMapColor(level, under).col;
        int red = (3 * (own >> 16 & 255) + 2 * 0xA0) / 5;
        int green = (3 * (own >> 8 & 255) + 2 * 0x94) / 5;
        int blue = (3 * (own & 255) + 2 * 0x84) / 5;
        return red << 16 | green << 8 | blue;
    }

    void add(ClientLevel level, Vec3 at, Vec3 speed, float small, float large, float life, int colour, RandomSource random) {
        if (puffs.size() < MOST) {
            Puff puff = new Puff(at, speed, small, large, life, random.nextFloat() * 6.28f, colour, random.nextInt(4));
            puff.light = Show.light(level, at.add(0.0, 0.5, 0.0), 0.0f);
            puffs.add(puff);
        }
    }

    void clear() {
        puffs.clear();
    }

    boolean isEmpty() {
        return puffs.isEmpty();
    }

    void tick(ClientLevel level) {
        puffs.removeIf(puff -> ++puff.age >= puff.life);
        for (Puff puff : puffs) {
            puff.at = puff.at.add(puff.speed);
            puff.speed = puff.speed.multiply(0.88, 0.90, 0.88).add(0.0, 0.0012, 0.0);
            if ((int) puff.age % 5 == 0) {
                puff.light = Show.light(level, puff.at.add(0.0, 0.5, 0.0), 0.0f);
            }
        }
    }

    void draw(Show.Frame f) {
        if (puffs.isEmpty()) {
            return;
        }
        VertexConsumer out = f.buffers().getBuffer(AddedLight.lit(PICTURE));
        Vector3f left = f.camera().getLeftVector();
        Vector3f over = f.camera().getUpVector();
        Vector3f facing = f.pose().normal().transform(new Vector3f(0.0f, 1.0f, 0.0f));
        for (Puff puff : puffs) {
            float t = (puff.age + f.partial()) / puff.life;
            float size = Mth.lerp(1.0f - (1.0f - t) * (1.0f - t), puff.small, puff.large);
            float thick = Mth.clamp(t * 8.0f, 0.0f, 1.0f) * (1.0f - t) * (1.0f - t * 0.3f) * 0.78f;
            Vec3 at = puff.at.add(puff.speed.scale(f.partial())).subtract(f.eye());
            // Never a wall of grey before the eyes of whoever stands in it.
            thick *= Mth.clamp((float) at.length() / (1.2f * size) - 0.5f, 0.0f, 1.0f);
            if (thick < 0.02f) {
                continue;
            }
            float roll = puff.roll + 0.25f * t * (puff.cell % 2 == 0 ? 1.0f : -1.0f);
            float cos = Mth.cos(roll) * size;
            float sin = Mth.sin(roll) * size;
            int colour = Math.round(thick * 255.0f) << 24 | puff.colour;
            float u = (puff.cell % 2) * 0.5f;
            float v = (puff.cell / 2) * 0.5f;
            for (int i = 0; i < 4; i++) {
                float x = i == 1 || i == 2 ? 1.0f : -1.0f;
                float y = i >= 2 ? 1.0f : -1.0f;
                float a = x * cos - y * sin;
                float b = x * sin + y * cos;
                Vector3f p = f.pose().pose().transformPosition(new Vector3f((float) at.x - left.x() * a + over.x() * b, (float) at.y - left.y() * a + over.y() * b,
                        (float) at.z - left.z() * a + over.z() * b));
                out.addVertex(p.x(), p.y(), p.z(), colour, u + (x > 0.0f ? 0.5f : 0.0f), v + (y > 0.0f ? 0.0f : 0.5f), OverlayTexture.NO_OVERLAY, puff.light, facing.x(), facing.y(), facing.z());
            }
        }
    }
}
