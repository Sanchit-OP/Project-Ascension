package com.ascension.combat.api.lingering;

import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.Event;

/**
 * Fired on the client's game bus when a beat of damage over time has landed on something this player can see. For whoever shows numbers.
 */
public final class LingeringBeatEvent extends Event {

    private final Entity target;
    private final LingeringKind kind;
    private final float amount;
    private final boolean mine;

    public LingeringBeatEvent(Entity target, LingeringKind kind, float amount, boolean mine) {
        this.target = target;
        this.kind = kind;
        this.amount = amount;
        this.mine = mine;
    }

    public Entity target() {
        return target;
    }

    public LingeringKind kind() {
        return kind;
    }

    /** What the target lost, after its defence. */
    public float amount() {
        return amount;
    }

    /** Whether this client's own player set it. */
    public boolean mine() {
        return mine;
    }
}
