package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.weapon.WeaponShape;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Short lines of light that fly, fall and go out. Drawn and not particles, so they follow their own flight and a shader pack draws them as it draws a spider's eyes. */
final class Sparks {

    private static final int MOST = 180;

    private static final class Spark {
        private Vec3 at;
        private Vec3 speed;
        private final float life;
        private final float width;
        private final int colour;
        private final float weight;
        private float age;

        private Spark(Vec3 at, Vec3 speed, float life, float width, int colour, float weight) {
            this.at = at;
            this.speed = speed;
            this.life = life;
            this.width = width;
            this.colour = colour;
            this.weight = weight;
        }
    }

    private final List<Spark> all = new ArrayList<>();

    /** {@code weight}: how fast it falls, in blocks a tick each tick; below nought it rises. */
    void add(Vec3 at, Vec3 speed, float life, float width, int colour, float weight) {
        if (all.size() < MOST) {
            all.add(new Spark(at, speed, life, width, colour, weight));
        }
    }

    boolean isEmpty() {
        return all.isEmpty();
    }

    void tick() {
        all.removeIf(spark -> ++spark.age >= spark.life);
        for (Spark spark : all) {
            spark.at = spark.at.add(spark.speed);
            spark.speed = spark.speed.scale(0.94).add(0.0, -spark.weight, 0.0);
        }
    }

    void draw(MultiBufferSource buffers, PoseStack.Pose pose, Vec3 camera, float partial) {
        for (Spark spark : all) {
            float left = 1.0f - (spark.age + partial) / spark.life;
            Vec3 at = spark.at.add(spark.speed.scale(partial)).subtract(camera);
            Vec3 tail = spark.speed.lengthSqr() < 0.0025 ? spark.speed.normalize().scale(0.05) : spark.speed;
            Lights.line(buffers, pose, Lights.STREAK, at.subtract(tail.scale(0.9)), at.add(tail.scale(0.5)), spark.width * Mth.sqrt(Math.max(0.0f, left)),
                    WeaponShape.hot(spark.colour, 1.15f * left));
        }
    }
}
