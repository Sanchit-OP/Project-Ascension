package com.ascension.combat.internal.growth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * The one thing about a player's growth that is stored: which tree nodes they have taken
 * (docs/progression/growth.md section 9). Everything else is worked out from it and the player's
 * advancements whenever it changes ({@link PlayerGrowth#refresh}), so a total can never drift from
 * what earned it.
 *
 * <p>Attached to the player, saved, and kept through death ({@link GrowthAttachments#GROWTH}).
 * Kept in the order taken, which is the order {@code /ascension growth show} lists them in.
 */
public final class GrowthState {

    /**
     * The edition of the web these nodes were taken in. Raised when so much of it means something else that everyone's points go back once, for free
     * ({@link #handBack}). 1: as first built. 2: the north arm turned to Magic Power (2026-12-24).
     */
    static final int EDITION = 2;

    /** Before there were editions the nodes were saved as a bare list. */
    private static final Codec<GrowthState> FIRST = ResourceLocation.CODEC.listOf().xmap(taken -> new GrowthState(1, taken), GrowthState::takenInOrder);

    public static final Codec<GrowthState> CODEC = Codec.withAlternative(RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("edition").forGetter(state -> state.edition),
            ResourceLocation.CODEC.listOf().fieldOf("taken").forGetter(GrowthState::takenInOrder)).apply(instance, GrowthState::new)), FIRST);

    private final Set<ResourceLocation> taken;
    private int edition;

    public GrowthState() {
        this(EDITION, List.of());
    }

    private GrowthState(int edition, List<ResourceLocation> taken) {
        this.edition = edition;
        this.taken = new LinkedHashSet<>(taken);
    }

    /** Gives back the points of nodes taken in an older edition, once. True if there were any. */
    boolean handBack() {
        if (edition >= EDITION) {
            return false;
        }
        edition = EDITION;
        boolean any = !taken.isEmpty();
        taken.clear();
        return any;
    }

    public Set<ResourceLocation> taken() {
        return Set.copyOf(taken);
    }

    /** Taken nodes in the order taken. */
    public List<ResourceLocation> takenInOrder() {
        return List.copyOf(taken);
    }

    public boolean has(ResourceLocation node) {
        return taken.contains(node);
    }

    void take(ResourceLocation node) {
        taken.add(node);
    }

    /** Drops nodes the data no longer defines, giving their points back. True if any were dropped. */
    boolean retainOnly(Set<ResourceLocation> known) {
        return taken.retainAll(known);
    }

    void clear() {
        taken.clear();
    }
}
