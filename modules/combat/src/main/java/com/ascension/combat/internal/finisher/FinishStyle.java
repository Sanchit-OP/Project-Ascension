package com.ascension.combat.internal.finisher;

import com.ascension.combat.AscensionCombat;
import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;

/** The ways to finish a mob, by what is in the hand (docs/progression/combat-spectacle.md section 14). All times in ticks from the key press. */
public enum FinishStyle {
    /** A pose, one step through it with the cut, and only when they have straightened up again does it fall. */
    SWORD(3.0, 19, 33, 39),
    /** Axes: its leg is hooked away, a foot on its back, the axe goes up slowly and comes down, and stays standing there until they take it again. */
    HEADSMAN(3.0, 10, 31, 54),
    /** Maces: its legs are swept away, a foot on it, the mace held out over it in one hand; and the hand opens. */
    NAIL(3.0, 10, 32, 50),
    /** Bows: straight up into the sky, and they turn round and walk. Three steps later the arrow comes down through it behind them. */
    WITHOUT_LOOKING(8.0, 12, 37, 50),
    /** Spears: thrown; it hangs on the spear in the ground. They walk up without hurry, set a foot against it and pull the spear out. */
    PINNED(4.5, 12, 39, 48),
    /** Sickles: low past it with one cut, the blade held out flat while it drips; it walks three more steps before it comes apart. */
    THREE_STEPS(3.0, 10, 34, 48),
    /** Magic, from afar: lifted, and taken to pieces. */
    UNMAKE(8.0, 16, 16, 24);

    private static final TagKey<Item> UNMAKES = tag("unmaking");
    private static final TagKey<Item> AXES = tag("finisher_axe");
    private static final TagKey<Item> MACES = tag("finisher_mace");
    private static final TagKey<Item> SPEARS = tag("finisher_spear");
    private static final TagKey<Item> SICKLES = tag("finisher_sickle");

    /** From how far away. */
    public final double reach;
    /** From this tick on a blow no longer breaks it off. */
    public final int sure;
    /** It dies. */
    public final int kill;
    /** They are free again. */
    public final int length;

    FinishStyle(double reach, int sure, int kill, int length) {
        this.reach = reach;
        this.sure = sure;
        this.kill = kill;
        this.length = length;
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, path));
    }

    /** @param mage whether their main rune path is Aetherwright, who takes things to pieces whatever is in the hand; except a bow */
    static FinishStyle of(ItemStack weapon, boolean mage) {
        if (weapon.getItem() instanceof ProjectileWeaponItem) {
            return WITHOUT_LOOKING;
        }
        return mage || weapon.is(UNMAKES) ? UNMAKE : weapon.is(AXES) ? HEADSMAN : weapon.is(MACES) ? NAIL : weapon.is(SPEARS) ? PINNED : weapon.is(SICKLES) ? THREE_STEPS : SWORD;
    }

    /** As the server sends it. */
    public static FinishStyle of(int number) {
        return number < 0 || number >= values().length ? SWORD : values()[number];
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
