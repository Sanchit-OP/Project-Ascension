package com.ascension.combat.client.hud;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * What the HUD says of an ability that no key sets off. The pack ships a key for each (docs/technical/controls.md); without the pack, or after a
 * player has cleared one, there is none.
 */
@OnlyIn(Dist.CLIENT)
public final class NoKey {

    private static boolean told;

    private NoKey() {
    }

    /** For the ring, where the key's name would stand. */
    static String label() {
        return I18n.get("hud.ascension_combat.no_key");
    }

    /** The key's name for a ring, or {@link #label()}; the first time there is none, a line over the hotbar says where one is set. */
    public static String brief(Component key, LocalPlayer player) {
        if (key != null) {
            return KeyLabel.brief(key.getString());
        }
        if (!told) {
            told = true;
            player.displayClientMessage(Component.translatable("hud.ascension_combat.no_key.where"), true);
        }
        return label();
    }

    /** On leaving a world, so that it is said once in every sitting. */
    public static void reset() {
        told = false;
    }
}
