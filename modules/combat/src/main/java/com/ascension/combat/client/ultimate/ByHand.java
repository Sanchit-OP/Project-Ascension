package com.ascension.combat.client.ultimate;

import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.client.body.Bodies;
import com.ascension.combat.client.rune.RuneKit;
import com.ascension.combat.client.spectacle.Likeness;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.finisher.FinishStyle;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A finisher that moves more than one body: the mob falls, hangs or comes apart as the move has it and not as the game would, and the weapon may leave the
 * hand. From the moment the mob's body is the move's, the game's own is not drawn, and a likeness of it lies where {@link #lies} says.
 */
abstract class ByHand extends Show {

    static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
    static final Vec3 DOWN = new Vec3(0.0, -1.0, 0.0);
    /** From the way a blade and its edge point to how an item sits in a hand: {@code Skeleton}'s own blade and edge, back. */
    private static final Quaternionf IN_HAND = inHand();
    /** How high up a mob on two legs its neck is, and the middle of its head. */
    static final double NECK = 0.735;
    static final double HEAD = 0.86;

    /** Where something is, and how it is turned: a body stands on {@code at}; a weapon is held there, its blade is its top and its edge its front. */
    record Lie(Vec3 at, Quaternionf turn) {

        /** @param front square to {@code up}; both one long */
        static Lie of(Vec3 at, Vec3 up, Vec3 front) {
            return new Lie(at, new Matrix3f(up.cross(front).toVector3f(), up.toVector3f(), front.toVector3f()).getNormalizedRotation(new Quaternionf()));
        }

        Lie towards(Lie other, float t) {
            return new Lie(at.lerp(other.at, t), new Quaternionf(turn).slerp(other.turn, t));
        }

        /** A way or a place of its own (right is minus x, y up, z forward), in the world. */
        Vec3 way(double x, double y, double z) {
            return new Vec3(turn.transform(new Vector3f((float) x, (float) y, (float) z)));
        }

        Vec3 place(double x, double y, double z) {
            return at.add(way(x, y, z));
        }

        Lie moved(Vec3 by) {
            return new Lie(at.add(by), turn);
        }

        /** Turned in the world about a place of its own that stays, or goes to {@code to}. */
        Lie rolled(Vec3 own, Vec3 to, Vec3 axis, float angle) {
            Quaternionf now = new Quaternionf().rotationAxis(angle, axis.toVector3f()).mul(turn);
            return new Lie(to.subtract(new Vec3(now.transform(own.toVector3f()))), now);
        }
    }

    final FinishStyle style;
    final ItemStack weapon;
    final int colour;
    final float wide;
    final float tall;
    /** On two legs: it falls over its feet. Whatever is as long as it is high rolls on its side. */
    final boolean upright;
    final boolean bleeds;
    /** Where the caster stood when it began. */
    final Vec3 from;
    final Dust dust = new Dust();
    Ground ground;
    private @Nullable Likeness likeness;
    /** Something saved it: the game has its body back. */
    private boolean spared;

    ByHand(FinishStyle style, int caster, Entity mob, boolean mine, float amount, WeaponShape shape, ItemStack weapon, Vec3 from, Vec3 look, int path) {
        super(caster, mob.getId(), mine, amount, shape, from, mob.position(), look);
        this.style = style;
        this.weapon = weapon.copy();
        this.from = from;
        this.colour = path < 0 || path >= RunePath.values().length ? 0xDCE4F0 : RuneKit.ramp(RunePath.values()[path], 2) & 0xFFFFFF;
        this.wide = mob.getBbWidth();
        this.tall = mob.getBbHeight();
        this.upright = tall > 1.45f * wide;
        this.bleeds = Blood.has(mob);
    }

    private static Quaternionf inHand() {
        float sits = (float) Math.toRadians(10.0);
        float c = (float) Math.cos(sits);
        float s = (float) Math.sin(sits);
        return new Matrix3f(new Vector3f(-1.0f, 0.0f, 0.0f), new Vector3f(0.0f, c, -s), new Vector3f(0.0f, -s, -c)).transpose().getNormalizedRotation(new Quaternionf());
    }

    @Override
    int length() {
        return Math.max(style.kill + 22, style.length);
    }

    @Override
    boolean holds() {
        return age < style.length;
    }

    @Override
    boolean hasShot() {
        return age < style.length - 3;
    }

    @Override
    ResourceLocation motion() {
        return Bodies.Act.named("finish_" + style.id());
    }

    // --- its body ---

    /** Where its body is, once that is no longer the game's business; null until then. */
    abstract @Nullable Lie lies(float now);

    @Override
    boolean hides(int entity, float partial) {
        return entity == target && !spared && lies(age + partial) != null;
    }

    /** As it stands there, looking at whoever does this. */
    Lie standing(Vec3 at) {
        return Lie.of(at, UP, way.scale(-1.0));
    }

    /** How far above the ground its middle is when it lies there. */
    double thick() {
        return upright ? 0.075 * tall : 0.36 * wide;
    }

    /** Falls as things do, slowly and then fast, and gives a little when it is down. */
    static Lie falling(Lie stood, Lie down, float now, float from, float till) {
        float t = ramp(now, from, till);
        Lie lie = stood.towards(down, t * t);
        float after = now - till;
        return after <= 0.0f || after > 5.0f ? lie : lie.moved(UP.scale(0.05 * Math.sin(Math.PI * after / 5.0)));
    }

    @Override
    final void tick(ClientLevel level) {
        if (ground == null) {
            ground = new Ground(level, centre, 5.0);
        }
        before = centre;
        if (age <= style.kill && lies(age) == null) {
            follow(level);
        }
        if (age == style.kill + 3 && level.getEntity(target) instanceof LivingEntity living && living.isAlive() && living.getHealth() > 0.0f) {
            spared = true;
        }
        happens(level);
        dust.tick(level);
    }

    /** What happens in this tick. */
    abstract void happens(ClientLevel level);

    @Override
    final void draw(Frame f) {
        Lie lie = spared ? null : lies(f.age());
        if (lie != null) {
            if (likeness == null && f.level().getEntity(target) instanceof LivingEntity mob) {
                likeness = Likeness.of(mob, null, false, f.partial());
            }
            float gone = smooth(ramp(f.age(), length() - 6.0f, length()));
            body(f, gone > 0.0f ? lie.moved(DOWN.scale(gone * 0.5 * Math.min(wide, 1.2f))) : lie);
        }
        light(f);
        sparks.draw(f.buffers(), f.pose(), f.eye(), f.partial());
        dust.draw(f);
    }

    /** Everything but its body. */
    abstract void light(Frame f);

    void body(Frame f, Lie lie) {
        part(f, lie);
    }

    /** What of it lies on one side of a cut, or all of it. Its own places: from between its feet, in blocks. */
    final void part(Frame f, Lie lie, Likeness.Side... kept) {
        if (likeness == null) {
            return;
        }
        PoseStack stack = at(f, lie);
        likeness.draw(f.buffers(), stack.last(), Vec3.ZERO, new Vec3(0.0, 0.0, 1.0), light(f.level(), lie.place(0.0, 0.5 * tall, 0.0).add(0.0, 0.4, 0.0), 0.0f), new Likeness.Look(1.0f, 0, 0.0f, kept));
    }

    private static PoseStack at(Frame f, Lie lie) {
        PoseStack stack = new PoseStack();
        stack.last().pose().set(f.pose().pose());
        stack.last().normal().set(f.pose().normal());
        Vec3 at = lie.at.subtract(f.eye());
        stack.translate(at.x, at.y, at.z);
        stack.mulPose(lie.turn);
        return stack;
    }

    // --- the weapon out of their hand ---

    /** Where it is in the hand at a moment of the last few ticks or of the next, and how it is turned; null if nothing moves their body on this client. */
    @Nullable Lie inHand(float then) {
        Bodies.Held held = held(then);
        return held == null ? null : Lie.of(held.grip(), held.point().subtract(held.grip()).normalize(), held.edge());
    }

    /** The very thing they held, wherever it is now. */
    final void loose(Frame f, @Nullable Lie lie) {
        if (lie == null) {
            return;
        }
        PoseStack stack = at(f, lie);
        stack.mulPose(IN_HAND);
        stack.scale(0.9375f, 0.9375f, 0.9375f);
        Minecraft.getInstance().getItemRenderer().renderStatic(null, weapon, leftHanded ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                leftHanded, stack, f.buffers(), f.level(), light(f.level(), lie.at.add(0.0, 0.3, 0.0), 0.0f), OverlayTexture.NO_OVERLAY, 0);
    }

    // --- their feet ---

    /** Where they stand at a moment. */
    Vec3 feet(float then) {
        Vec3 feet = stood(then);
        return feet == null ? from : feet;
    }

    /**
     * Their own client walks them there, on the level and at most so far in a tick; at a wall or an edge they stop. Everybody else sees them walk as they
     * always do. Their legs are the motion's.
     */
    void walk(ClientLevel level, Vec3 goal, double fast) {
        if (!mine || !(level.getEntity(caster) instanceof LivingEntity self)) {
            return;
        }
        Vec3 to = goal.subtract(self.position()).multiply(1.0, 0.0, 1.0);
        double far = to.length();
        Vec3 step = far < 0.02 ? Vec3.ZERO : to.scale(Math.min(fast, far) / far);
        if (far >= 0.02) {
            AABB next = self.getBoundingBox().move(step);
            if (!self.onGround() || !level.noCollision(self, next.setMinY(next.minY + 0.6)) || level.noCollision(self, next.expandTowards(0.0, -1.2, 0.0))) {
                step = Vec3.ZERO;
            }
        }
        self.setDeltaMovement(step.x, self.getDeltaMovement().y, step.z);
    }

    void look(ClientLevel level, Vec3 to, float quick) {
        if (mine && level.getEntity(caster) instanceof LivingEntity self) {
            float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
            self.setYRot(self.getYRot() + net.minecraft.util.Mth.wrapDegrees(yaw - self.getYRot()) * quick);
            self.setXRot(self.getXRot() + (4.0f - self.getXRot()) * quick);
        }
    }

    // --- small things ---

    void puffs(ClientLevel level, Vec3 at, int many, double out, float large) {
        int earth = Dust.of(level, at, ground);
        for (int i = 0; i < count(many); i++) {
            double turn = random.nextDouble() * 2.0 * Math.PI;
            Vec3 to = new Vec3(Math.cos(turn), 0.0, Math.sin(turn));
            dust.add(level, at.add(to.scale(0.25)).add(0.0, 0.12, 0.0), to.scale(out * (0.4 + random.nextDouble())).add(0.0, 0.02, 0.0), 0.2f, large, 16 + random.nextInt(10), earth, random);
        }
    }

    /** One push of the view that dies away. */
    static float push(float now, float at, float most, float lasts) {
        float since = now - at;
        if (since < 0.0f || since > lasts) {
            return 0.0f;
        }
        float left = 1.0f - since / lasts;
        return most * left * left * net.minecraft.util.Mth.cos(since * 1.9f);
    }
}
