package com.ascension.combat.client.ultimate;

import static com.ascension.combat.client.ultimate.Show.ramp;
import static com.ascension.combat.client.ultimate.Show.smooth;

import com.ascension.combat.internal.finisher.Finishers;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/**
 * Whoever falls by a finisher or by an ultimate goes quietly: the body lies there, sinks into the ground with a little dust of it, and is gone, without the
 * game's white cloud. That cloud is told by the server once somebody has been dead for {@link #CLOUD} ticks, about a mob this client then no longer has. The
 * server's own mob, what it drops and what it was worth are as they always are. Entities' numbers only, and none longer than a second (ADR-0007).
 */
final class QuietEnd {

    private static final int MOST = 48;
    /** When the game makes its cloud, in ticks since the death; what comes from the server may come a little early or late. */
    private static final int CLOUD = 20;
    private static final int SINKS = 8;
    private static final int GONE = CLOUD - 4;

    /** Those the game draws, which sink here. */
    private static final IntArrayList BODIES = new IntArrayList();
    /** Those whose body a finisher draws by itself for as long as it likes. */
    private static final IntArrayList DRAWN = new IntArrayList();
    private static final Dust DUST = new Dust();
    private static final RandomSource RANDOM = RandomSource.create();

    private QuietEnd() {
    }

    static boolean isEmpty() {
        return BODIES.isEmpty() && DRAWN.isEmpty() && DUST.isEmpty();
    }

    static void clear() {
        BODIES.clear();
        DRAWN.clear();
        DUST.clear();
    }

    /** @param drawn whether somebody else draws its body */
    static void of(ClientLevel level, int id, boolean drawn) {
        if (level.getEntity(id) instanceof LivingEntity mob && isFalling(mob)) {
            add(mob, drawn);
        }
    }

    /** Everybody who falls just now, so far from there: it was the blow that did it. */
    static void within(ClientLevel level, Vec3 middle, double radius) {
        for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(middle, 2.0 * radius, 12.0, 2.0 * radius), QuietEnd::isFalling)) {
            add(mob, false);
        }
    }

    private static void add(LivingEntity mob, boolean drawn) {
        if (BODIES.size() + DRAWN.size() < MOST && !BODIES.contains(mob.getId()) && !DRAWN.contains(mob.getId())) {
            (drawn ? DRAWN : BODIES).add(mob.getId());
        }
    }

    /** A boss has an end of its own, and a player comes back. */
    private static boolean isFalling(LivingEntity mob) {
        return mob.isDeadOrDying() && mob.deathTime < SINKS && !(mob instanceof Player) && !mob.getType().is(Finishers.IMMUNE) && !mob.getType().is(Tags.EntityTypes.BOSSES);
    }

    static void tick(ClientLevel level) {
        BODIES.removeIf((int id) -> isOver(level, id, true));
        DRAWN.removeIf((int id) -> isOver(level, id, false));
        DUST.tick(level);
    }

    private static boolean isOver(ClientLevel level, int id, boolean dust) {
        if (!(level.getEntity(id) instanceof LivingEntity mob) || !mob.isDeadOrDying()) {
            return true;
        }
        if (dust && mob.deathTime == SINKS) {
            dust(level, mob.position(), mob.getBbWidth(), 5);
        }
        if (mob.deathTime < GONE) {
            return false;
        }
        level.removeEntity(id, Entity.RemovalReason.DISCARDED);
        return true;
    }

    /** What rises round something that sinks: low, in the colour of the ground. */
    static void dust(ClientLevel level, Vec3 at, double wide, int many) {
        Ground ground = new Ground(level, at, 1.5 + wide);
        int earth = Dust.of(level, at, ground);
        for (int i = 0; i < many; i++) {
            double turn = 2.0 * Math.PI * (i + RANDOM.nextDouble()) / many;
            Vec3 to = new Vec3(Math.cos(turn), 0.0, Math.sin(turn));
            Vec3 from = at.add(to.scale(0.45 * wide));
            DUST.add(level, new Vec3(from.x, ground.at(from.x, from.z) + 0.08, from.z), to.scale(0.025 + 0.02 * RANDOM.nextDouble()).add(0.0, 0.008, 0.0), 0.15f,
                    (float) (0.45 + 0.25 * Math.min(wide, 2.0)), 14 + RANDOM.nextInt(8), earth, RANDOM);
        }
    }

    /** How far into the ground this one has sunk. */
    static float depth(LivingEntity mob, float partial) {
        return BODIES.contains(mob.getId()) ? smooth(ramp(mob.deathTime + partial, SINKS, GONE)) * (0.75f * mob.getBbWidth() + 0.15f) : 0.0f;
    }

    static void draw(Show.Frame f) {
        DUST.draw(f);
    }
}
