package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.weapon.WeaponShape;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** One ultimate being shown, from the key press to the last spark. Keeps numbers of entities and places, never entities (ADR-0007). */
abstract class Show {

    /** What one of these needs to draw a frame. {@code age} is in ticks since it began. */
    record Frame(ClientLevel level, PoseStack.Pose pose, MultiBufferSource buffers, Camera camera, Vec3 eye, float partial, float age) {
    }

    final int caster;
    final int target;
    /** Whether it is this client's own player who used it. */
    final boolean mine;
    /** How many loose pieces to show: fewer for somebody else's. */
    final float amount;
    final WeaponShape shape;
    /** Level, from the caster to where it strikes. */
    final Vec3 way;
    final Vec3 across;
    final RandomSource random = RandomSource.create();
    final Sparks sparks = new Sparks();
    /** Where it strikes: the target's place for as long as it follows it. */
    Vec3 centre;
    Vec3 before;
    int age;

    Show(int caster, int target, boolean mine, float amount, WeaponShape shape, Vec3 from, Vec3 centre, Vec3 look) {
        this.caster = caster;
        this.target = target;
        this.mine = mine;
        this.amount = amount;
        this.shape = shape;
        this.centre = centre;
        this.before = centre;
        Vec3 level = new Vec3(centre.x - from.x, 0.0, centre.z - from.z);
        if (level.lengthSqr() < 0.25) {
            level = new Vec3(look.x, 0.0, look.z);
        }
        this.way = level.lengthSqr() < 1.0e-4 ? new Vec3(0.0, 0.0, 1.0) : level.normalize();
        this.across = new Vec3(-way.z, 0.0, way.x);
    }

    /** In ticks. */
    abstract int length();

    abstract void tick(ClientLevel level);

    abstract void draw(Frame frame);

    /** It is over, or was broken off: whatever it changed on this client goes back. */
    void end(ClientLevel level) {
    }

    /** How far the caster's own view is thrown, in degrees, at most two. */
    float kick(float now) {
        return 0.0f;
    }

    /** One of the enemies is about to be cut; only Nobody Saw has these. */
    void cut(Entity foe, int index) {
    }

    void follow(ClientLevel level) {
        before = centre;
        Entity entity = target < 0 ? null : level.getEntity(target);
        if (entity != null) {
            centre = entity.position();
        }
    }

    Vec3 centre(float partial) {
        return before.lerp(centre, partial);
    }

    int count(int full) {
        return Math.max(1, Math.round(full * amount));
    }

    /** The light at a place, with what the thing itself gives off, 0 to 1. */
    static int light(ClientLevel level, Vec3 at, float own) {
        int there = LevelRenderer.getLightColor(level, BlockPos.containing(at));
        return LightTexture.pack(Math.max(LightTexture.block(there), Math.round(15.0f * Mth.clamp(own, 0.0f, 1.0f))), LightTexture.sky(there));
    }

    static float ramp(float age, float from, float to) {
        return Mth.clamp((age - from) / (to - from), 0.0f, 1.0f);
    }

    static float smooth(float t) {
        return t * t * (3.0f - 2.0f * t);
    }
}
