package com.ascension.combat.client.rune;

import static com.ascension.combat.internal.ultimate.UltimateRules.FALLING_SKY_ITSELF;
import static com.ascension.combat.internal.ultimate.UltimateRules.FALLING_SKY_OF_MAGIC;
import static com.ascension.combat.internal.ultimate.UltimateRules.HOLD_HERE_OF_ARMOR;
import static com.ascension.combat.internal.ultimate.UltimateRules.HOLD_HERE_OF_HEALTH;
import static com.ascension.combat.internal.ultimate.UltimateRules.LAST_WORD_OF_ATTACK;
import static com.ascension.combat.internal.ultimate.UltimateRules.NOBODY_SAW_OF_ATTACK;
import static com.ascension.combat.internal.ultimate.UltimateRules.NOBODY_SAW_OF_LETHALITY;

import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.api.stat.CombatStat;
import com.ascension.combat.api.stat.CombatStats;
import com.ascension.combat.internal.ultimate.UltimateMove;
import com.ascension.combat.internal.ultimate.UltimateRules;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.entity.player.Player;

/**
 * What a rune path's ultimate does, for the card beside the path on the rune screen: its name, one sentence, what it grows with and what it is worth with what
 * the player wears now. The numbers are the ones the damage is dealt with ({@link UltimateRules}), never typed here.
 */
public final class UltimateWords {

    private static final int NAME = 0xFFE9B0;
    private static final int WORTH = 0xFFFFFF;

    private UltimateWords() {
    }

    public static List<List<Component>> of(RunePath path, Player player) {
        UltimateMove move = UltimateMove.of(path);
        String key = "ultimate.ascension_combat." + move.getSerializedName();
        Component sum = switch (move) {
            case LAST_WORD -> Component.translatable(key + ".sum", times(LAST_WORD_OF_ATTACK, CombatStats.ATTACK_DAMAGE));
            case NOBODY_SAW -> Component.translatable(key + ".sum", times(NOBODY_SAW_OF_ATTACK, CombatStats.ATTACK_DAMAGE), times(NOBODY_SAW_OF_LETHALITY, CombatStats.LETHALITY));
            case FALLING_SKY -> Component.translatable(key + ".sum", number(FALLING_SKY_ITSELF, WORTH), times(FALLING_SKY_OF_MAGIC, CombatStats.MAGIC_POWER));
            case HOLD_HERE -> Component.translatable(key + ".sum", times(HOLD_HERE_OF_HEALTH, CombatStats.HEALTH), times(HOLD_HERE_OF_ARMOR, CombatStats.ARMOR));
        };
        int worth = Math.round(UltimateRules.damage(move, UltimateRules.Stats.of(player)));
        return List.of(
                List.of(Component.translatable("gui.ascension_combat.card.ultimate", Component.translatable(key)).withStyle(coloured(NAME)), Component.translatable(key + ".desc")),
                List.of(sum, Component.translatable("gui.ascension_combat.card.ultimate_now", number(worth, WORTH))),
                List.of(Component.translatable("gui.ascension_combat.card.ultimate_true")));
    }

    private static Component times(double factor, CombatStat stat) {
        return number(factor, stat.color());
    }

    private static Component number(double value, int rgb) {
        return Component.literal(value == Math.rint(value) ? Long.toString(Math.round(value)) : Double.toString(value)).withStyle(coloured(rgb));
    }

    private static Style coloured(int rgb) {
        return Style.EMPTY.withColor(TextColor.fromRgb(rgb));
    }
}
