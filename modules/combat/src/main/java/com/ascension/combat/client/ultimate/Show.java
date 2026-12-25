package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.AddedLight;
import com.ascension.combat.client.body.Bodies;
import com.ascension.combat.client.spectacle.Radiance;
import com.ascension.combat.client.weapon.WeaponShape;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** One ultimate being shown, from the key press to the last spark. Keeps numbers of entities and places, never entities (ADR-0007). */
abstract class Show {

    /** What one of these needs to draw a frame. {@code age} is in ticks since it began. */
    record Frame(ClientLevel level, PoseStack.Pose pose, MultiBufferSource buffers, Camera camera, Vec3 eye, float partial, float age) {

        /** The same, for what a ship has carried along since it was put into the world. */
        Frame carriedBy(Vec3 way) {
            return way.lengthSqr() < 1.0E-6 ? this : new Frame(level, pose, buffers, camera, eye.subtract(way), partial, age);
        }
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
    /** How far from its target it was laid, once that is known. */
    private Vec3 beside;
    int age;
    /** From the hand to the point of what the caster holds, in blocks. */
    float grip = 0.8f;
    boolean leftHanded;
    /** Where the caster was in each of the last ticks, the newest first. */
    private final Vec3[] steps = new Vec3[8];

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

    /** Once a tick: whoever falls by it now is told to {@link QuietEnd}. */
    void fells(ClientLevel level) {
    }

    /** It is over, or was broken off: whatever it changed on this client goes back. */
    void end(ClientLevel level) {
    }

    /** How far the caster's own view is thrown, in degrees, at most {@link #mostKick}. */
    float kick(float now) {
        return 0.0f;
    }

    float mostKick() {
        return 2.0f;
    }

    // --- the caster's own body and view ---

    /** What their body does ({@code assets/<namespace>/body_motion}), or null when it is left to the game. */
    @Nullable ResourceLocation motion() {
        return null;
    }

    Bodies.Act act(float now, float around) {
        return new Bodies.Act(motion(), now, grip, around);
    }

    /** Which way they do it: level, one long. */
    Vec3 facing() {
        return way;
    }

    /** Whether the caster stands still for it now, and cannot turn either. */
    boolean holds() {
        return false;
    }

    /** Turns the player's own head to it, so that they look at it when their view comes home. */
    void face(ClientLevel level) {
        if (age < 7 && level.getEntity(caster) instanceof LivingEntity self) {
            float to = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
            self.setYRot(self.getYRot() + Mth.wrapDegrees(to - self.getYRot()) * 0.45f);
            self.setXRot(self.getXRot() + (-4.0f - self.getXRot()) * 0.45f);
        }
    }

    /** Whether the game's own picture of this mob is not to be drawn now. */
    boolean hides(int entity, float partial) {
        return false;
    }

    /** Whether it has a view of its own to show the caster now. */
    boolean hasShot() {
        return false;
    }

    /**
     * What the caster sees of themselves.
     *
     * @param feet where they stand
     * @param side 1 from their right, -1 from their left: whichever has room
     */
    UltimateCamera.Shot shot(float now, Vec3 feet, int side) {
        throw new IllegalStateException();
    }

    /** The moments at which its views need room. */
    float[] lookingAhead() {
        return new float[] {8.0f, 24.0f};
    }

    /** Remembers where the caster is, once a tick. */
    void step(ClientLevel level) {
        Entity entity = level.getEntity(caster);
        System.arraycopy(steps, 0, steps, 1, steps.length - 1);
        steps[0] = entity != null ? entity.position() : steps[1];
    }

    /** Where they stood at a moment of the last few ticks, or null if that is not known. */
    @Nullable Vec3 stood(float then) {
        float ago = Math.max(0.0f, age + 1 - then);
        int newer = Math.min(steps.length - 1, (int) ago);
        int older = Math.min(steps.length - 1, newer + 1);
        return steps[newer] == null ? null : steps[older] == null ? steps[newer] : steps[newer].lerp(steps[older], ago - (int) ago);
    }

    /** The weapon in their hand at a moment of the last few ticks, in the world; null if nothing moves their body on this client. */
    @Nullable Bodies.Held held(float then) {
        Vec3 feet = Bodies.areMoved() && motion() != null ? stood(then) : null;
        Bodies.Held held = feet == null ? null : Bodies.held(act(then, 0.0f), facing(), leftHanded);
        return held == null ? null : held.from(feet);
    }

    /**
     * What an edge leaves in the air: a band of light from where the weapon was up to where it is, brightest at its newest, upon a darker one that is seen against the day.
     *
     * @param settled 0 while the edge is moving, 1 once it has come to rest: then the light goes out at that end too
     */
    void sweep(Frame f, float from, float to, int colour, float strength, float settled) {
        sweep(f, this::held, from, to, 1.08, colour, strength, settled);
    }

    /** Where a weapon is at a moment, or null when nobody knows. */
    interface Path {
        @Nullable Bodies.Held at(float moment);
    }

    /** @param outer how far out it reaches, 1 being the weapon's point */
    void sweep(Frame f, Path path, float from, float to, double outer, int colour, float strength, float settled) {
        sweep(f, path, from, to, 0.35, outer, colour, strength, settled);
    }

    /** @param inner how far in it begins: from the head of an axe, or from the hand along a whole blade */
    void sweep(Frame f, Path path, float from, float to, double inner, double outer, int colour, float strength, float settled) {
        if (to <= from || strength <= 0.02f) {
            return;
        }
        int bits = 24;
        Bodies.Held[] arc = new Bodies.Held[bits + 1];
        for (int i = 0; i <= bits; i++) {
            arc[i] = path.at(Mth.lerp((float) i / bits, from, to));
            if (arc[i] == null) {
                return;
            }
        }
        VertexConsumer dark = f.buffers().getBuffer(AddedLight.shade(Lights.WHITE));
        for (int i = 0; i < bits; i++) {
            band(dark, f, arc[i], arc[i + 1], inner + 0.10, outer + 0.08, shade(strength * along(i, bits, settled)), shade(strength * along(i + 1, bits, settled)), colour & 0xFFFFFF);
        }
        if (f.buffers() instanceof MultiBufferSource.BufferSource kept) {
            kept.endBatch(); // as Lights.shade does, and for the same reason
        }
        VertexConsumer light = f.buffers().getBuffer(AddedLight.of(Lights.WHITE));
        for (int i = 0; i < bits; i++) {
            band(light, f, arc[i], arc[i + 1], inner, outer, WeaponShape.hot(colour, strength * along(i, bits, settled)),
                    WeaponShape.hot(colour, strength * along(i + 1, bits, settled)), 0xFF000000);
        }
    }

    private static float along(int i, int bits, float settled) {
        float t = (float) i / bits;
        return (float) Math.pow(t, 1.5) * (1.0f - settled * ramp(t, 0.62f, 1.0f));
    }

    private static int shade(float strength) {
        return Math.round(Mth.clamp(0.75f * strength, 0.0f, 0.8f) * 255.0f) << 24 | 0x08060A;
    }

    /** One piece of it, between two moments: nothing at the inner end, full at the outer. */
    private static void band(VertexConsumer out, Frame f, Bodies.Held then, Bodies.Held now, double inner, double outer, int thenColour, int nowColour, int nothing) {
        Vec3 a = then.grip().lerp(then.point(), inner).subtract(f.eye());
        Vec3 b = then.grip().lerp(then.point(), outer).subtract(f.eye());
        Vec3 c = now.grip().lerp(now.point(), outer).subtract(f.eye());
        Vec3 d = now.grip().lerp(now.point(), inner).subtract(f.eye());
        for (int face = 0; face < 2; face++) {
            vertex(out, f, face == 0 ? a : d, nothing);
            vertex(out, f, face == 0 ? b : c, face == 0 ? thenColour : nowColour);
            vertex(out, f, face == 0 ? c : b, face == 0 ? nowColour : thenColour);
            vertex(out, f, face == 0 ? d : a, nothing);
        }
    }

    private static void vertex(VertexConsumer out, Frame f, Vec3 at, int colour) {
        Radiance.vertex(out, f.pose(), (float) at.x, (float) at.y, (float) at.z, 0.5f, 0.5f, colour);
    }

    /** The world grows darker, so that light upon it is seen: a dark sheet before the eyes, over everything drawn so far. */
    static void darken(Frame f, float strength) {
        darken(f, 0x05060C, strength);
    }

    static void darken(Frame f, int colour, float strength) {
        if (strength <= 0.02f) {
            return;
        }
        Vec3 forward = new Vec3(f.camera().getLookVector());
        Vec3 right = new Vec3(f.camera().getLeftVector()).scale(-1.2);
        Lights.shade(f.buffers(), f.pose(), Lights.WHITE, forward.scale(0.3), right, new Vec3(f.camera().getUpVector()).scale(1.2), colour, strength);
    }

    /** One of the enemies is about to be cut; only Nobody Saw has these. */
    void cut(Entity foe, int index) {
    }

    void follow(ClientLevel level) {
        before = centre;
        Entity entity = target < 0 ? null : level.getEntity(target);
        if (entity != null) {
            if (beside == null) {
                Vec3 off = centre.subtract(entity.position());
                beside = off.horizontalDistance() < 0.8 ? Vec3.ZERO : off; // less is only what this client has not heard of yet
            }
            centre = entity.position().add(beside);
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
