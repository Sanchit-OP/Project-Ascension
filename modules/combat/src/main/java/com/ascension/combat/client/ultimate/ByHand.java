package com.ascension.combat.client.ultimate;

import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.client.body.Bodies;
import com.ascension.combat.client.rune.RuneKit;
import com.ascension.combat.client.spectacle.Likeness;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.finisher.FinishStyle;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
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
    private static final double SHOULDER = 0.705;
    /** How long its body lies there, in ticks, and for how many of them it sinks. */
    private static final int LIES = 30;
    private static final int SINKS = 9;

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
    /** How high up its neck is, and the middle of its head, in blocks. */
    final double neck;
    final double head;
    /** Where the caster stood when it began. */
    final Vec3 from;
    final Dust dust = new Dust();
    Ground ground;
    private @Nullable Likeness likeness;
    /** How far each of its arms is from hanging down, in radians: right, left. Null if it has none. */
    private float @Nullable [] arms;
    /** Half as wide as its body is without them. */
    private float ribs;
    /** The game draws no shadow of whom it takes for unseen, and there is nobody where that shadow would be. */
    private boolean veiled;
    /** How far its body has sunk into the ground by now. */
    double sunk;
    private int lit;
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
        this.neck = (mob instanceof Creeper ? 0.665 : 0.78) * tall; // a creeper has no shoulders, and a big head
        this.head = (mob instanceof Creeper ? 0.81 : 0.895) * tall;
    }

    private static Quaternionf inHand() {
        float sits = (float) Math.toRadians(10.0);
        float c = (float) Math.cos(sits);
        float s = (float) Math.sin(sits);
        return new Matrix3f(new Vector3f(-1.0f, 0.0f, 0.0f), new Vector3f(0.0f, c, -s), new Vector3f(0.0f, -s, -c)).transpose().getNormalizedRotation(new Quaternionf());
    }

    @Override
    int length() {
        return style.kill + LIES;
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

    /** Until this frame's mobs are drawn. */
    void veil(LivingEntity mob) {
        if (!mob.isInvisible()) {
            mob.setInvisible(true);
            veiled = true;
        }
    }

    private void unveil(ClientLevel level) {
        if (veiled && level.getEntity(target) instanceof LivingEntity mob) {
            mob.setInvisible(false);
        }
        veiled = false;
    }

    /** As it stands there, looking at whoever does this. */
    Lie standing(Vec3 at) {
        return Lie.of(at, UP, way.scale(-1.0));
    }

    /** How far above the ground its middle is when it lies there. */
    double thick() {
        return upright ? 0.075 * tall : 0.36 * wide;
    }

    /**
     * How something on four legs lies: rolled over to the side of the empty hand, so that whoever does this, and what they hold, are seen before it.
     *
     * @param under what of it lies there, as far before its middle as {@code ahead}, in its own widths
     */
    Lie rolledOver(Vec3 under, double ahead) {
        double hand = leftHanded ? -1.0 : 1.0;
        return Lie.of(under.add(across.scale(0.5 * tall * hand)).add(way.scale(ahead * wide)), across.scale(-hand), way.scale(-1.0));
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
        unveil(level);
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
        if (!Bodies.areMoved() && level.getEntity(caster) instanceof LivingEntity body) {
            for (int stroke : strokes()) {
                if (age == stroke) {
                    body.swing(InteractionHand.MAIN_HAND, false);
                }
            }
        }
        dust.tick(level);
    }

    /** When they strike, for a game in which nothing moves their body: the game's own swing then, so that a hand does what is seen to happen. */
    int[] strokes() {
        return new int[0];
    }

    @Override
    void fells(ClientLevel level) {
        if (age >= style.kill && !spared) {
            QuietEnd.of(level, target, true);
        }
        Lie lie = age == length() - SINKS && !spared ? lies(age) : null;
        if (lie != null) {
            QuietEnd.dust(level, lie.place(0.0, 0.5 * tall, 0.0), upright ? 0.6 * tall : wide, 7);
        }
    }

    /** What happens in this tick. */
    abstract void happens(ClientLevel level);

    @Override
    final void draw(Frame f) {
        unveil(f.level());
        Lie lie = spared ? null : lies(f.age());
        if (lie != null) {
            if (likeness == null && f.level().getEntity(target) instanceof LivingEntity mob) {
                likeness = Likeness.of(mob, null, false, f.partial());
                arms = arms(mob, likeness);
            }
            sunk = smooth(ramp(f.age(), length() - SINKS, length())) * (upright ? 0.30 * tall + 0.15 : 0.75 * wide + 0.2);
            lit = light(f.level(), lie.place(0.0, 0.5 * tall, 0.0).add(0.0, 0.4, 0.0), 0.0f);
            body(f, sunk > 0.0 ? lie.moved(DOWN.scale(sunk)) : lie);
        }
        light(f);
        sparks.draw(f.buffers(), f.pose(), f.eye(), f.partial());
        dust.draw(f);
    }

    /** Everything but its body. */
    abstract void light(Frame f);

    void body(Frame f, Lie lie) {
        limp(f, lie, 1.0f, true);
    }

    /** How far each arm is held up. What holds them out before itself as it comes, does not do so any longer once it lies there. */
    private float @Nullable [] arms(LivingEntity mob, Likeness of) {
        if (!upright || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(mob) instanceof LivingEntityRenderer<?, ?> renderer)
                || !(renderer.getModel() instanceof HumanoidModel<?>)) {
            return null;
        }
        // Such a body is eight parts wide and thirty-two high, and a cap or its hair stands a little above that; some are drawn larger than others.
        ribs = of.top() / 32.75f * 4.12f;
        float[] held = new float[2];
        for (int i = 0; i < 2; i++) {
            // Out where only an arm is: a cap and its hair are wider than the body, and stand above it.
            Vec3 middle = of.middle(new Likeness.Side(i == 0 ? 1.0f : -1.0f, 0.0f, 0.0f, 1.55f * ribs));
            if (middle == null) {
                return null;
            }
            held[i] = (float) Math.atan2(middle.z, SHOULDER * tall - middle.y);
        }
        return held;
    }

    /**
     * All of it, or without its head, and its arms fall to its sides.
     *
     * @param t how far they have fallen, 0 to 1
     */
    final void limp(Frame f, Lie lie, float t, boolean head) {
        float neck = (float) this.neck;
        if (arms == null) {
            if (head) {
                part(f, lie);
            } else {
                part(f, lie, Likeness.Side.below(neck));
            }
            return;
        }
        // The inner side of a raised arm lies exactly where its body ends, and its hands hang lower than its shoulders: what stands out before the trunk is left out.
        Likeness.Side right = new Likeness.Side(1.0f, 0.0f, 0.0f, -ribs);
        Likeness.Side left = new Likeness.Side(-1.0f, 0.0f, 0.0f, -ribs);
        float hips = 0.41f * tall;
        part(f, lie, right, left, Likeness.Side.below(hips));
        part(f, lie, right, left, Likeness.Side.above(hips), Likeness.Side.below(neck), new Likeness.Side(0.0f, 0.0f, -1.0f, -0.11f * tall));
        if (head) {
            head(f, lie);
            for (float x = -1.0f; x < 2.0f; x += 2.0f) {
                part(f, lie, Likeness.Side.above(rim()), Likeness.Side.below(neck), new Likeness.Side(0.0f, 0.0f, -1.0f, -0.18f * tall), new Likeness.Side(x, 0.0f, 0.0f, ribs),
                        new Likeness.Side(-x, 0.0f, 0.0f, -1.42f * ribs));
            }
        }
        Vec3 shoulder = new Vec3(0.0, SHOULDER * tall, 0.0);
        for (int i = 0; i < 2; i++) {
            Likeness.Side out = new Likeness.Side(i == 0 ? 1.0f : -1.0f, 0.0f, 0.0f, ribs);
            float down = Math.max(0.0f, arms[i] - 0.10f) * t;
            Lie arm = down <= 0.0f ? lie : lie.rolled(shoulder, lie.place(0.0, shoulder.y, 0.0), lie.way(1.0, 0.0, 0.0), down);
            // Between the body and the outer half of an arm a cap's rim hangs down beside the shoulder: that is the head's.
            Likeness.Side outer = new Likeness.Side(out.x(), 0.0f, 0.0f, 1.42f * ribs);
            Likeness.Side inner = new Likeness.Side(-out.x(), 0.0f, 0.0f, -1.42f * ribs);
            Likeness.Side before = new Likeness.Side(0.0f, 0.0f, 1.0f, 0.18f * tall);
            part(f, arm, outer, Likeness.Side.below(neck));
            part(f, arm, out, inner, Likeness.Side.below(rim()));
            part(f, arm, out, inner, Likeness.Side.above(rim()), Likeness.Side.below(neck), before);
            part(f, arm, out, Likeness.Side.above(neck), before);
        }
    }

    /** Its head alone, with whatever it wears on it; not the hands it holds up beside it. */
    final void head(Frame f, Lie lie) {
        Likeness.Side above = Likeness.Side.above((float) neck);
        if (arms == null) {
            part(f, lie, above);
            return;
        }
        Likeness.Side back = new Likeness.Side(0.0f, 0.0f, -1.0f, -0.18f * tall);
        part(f, lie, above, back, new Likeness.Side(1.0f, 0.0f, 0.0f, -ribs), new Likeness.Side(-1.0f, 0.0f, 0.0f, -ribs));
        for (float x = -1.0f; x < 2.0f; x += 2.0f) {
            part(f, lie, above, back, new Likeness.Side(x, 0.0f, 0.0f, ribs));
        }
    }

    /** How far down a cap reaches. */
    private float rim() {
        return 0.715f * tall;
    }

    /** What of it lies on one side of a cut, or all of it. Its own places: from between its feet, in blocks. */
    final void part(Frame f, Lie lie, Likeness.Side... kept) {
        if (likeness == null) {
            return;
        }
        PoseStack stack = at(f, lie);
        likeness.draw(f.buffers(), stack.last(), Vec3.ZERO, new Vec3(0.0, 0.0, 1.0), lit, new Likeness.Look(1.0f, 0, 0.0f, kept));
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

    /** The view of something so big that it would stand before any other: from behind them, over the shoulder. */
    UltimateCamera.Shot broad(Vec3 feet, int side) {
        return new UltimateCamera.Shot(feet.add(way.scale(-2.2)).add(across.scale(side * (1.7 + 0.35 * wide))).add(0.0, 1.55, 0.0), feet.add(way.scale(0.9)).add(0.0, 1.35, 0.0));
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
