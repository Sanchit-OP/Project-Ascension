package com.ascension.combat.client;

import com.ascension.combat.internal.enchanting.HiddenSeams;
import com.ascension.combat.internal.net.OpenSeamsPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.Slot;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The two ways to open Hidden Seams: a key (without one in code, as the ability keys are), and a right click with an empty cursor on the leggings worn in
 * the inventory screen, which needs no key at all.
 */
public final class SeamsInput {

    private static final KeyMapping OPEN = new KeyMapping("key.ascension_combat.open_seams", InputConstants.UNKNOWN.getValue(),
            "key.categories.ascension_combat");

    private SeamsInput() {
    }

    public static void register(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener((RegisterKeyMappingsEvent event) -> event.register(OPEN));
        gameBus.addListener(SeamsInput::onClientTick);
        gameBus.addListener(SeamsInput::onClick);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        while (OPEN.consumeClick()) {
            ask();
        }
    }

    private static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (event.getButton() != GLFW.GLFW_MOUSE_BUTTON_RIGHT || player == null || !(event.getScreen() instanceof InventoryScreen screen)
                || !screen.getMenu().getCarried().isEmpty()) {
            return;
        }
        Slot slot = screen.getSlotUnderMouse();
        if (slot != null && slot.container == player.getInventory() && !slot.getItem().isEmpty()
                && slot.getItem() == player.getItemBySlot(EquipmentSlot.LEGS) && ask()) {
            event.setCanceled(true);
        }
    }

    private static boolean ask() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || HiddenSeams.rows(player) <= 0) {
            return false;
        }
        PacketDistributor.sendToServer(OpenSeamsPayload.INSTANCE);
        return true;
    }
}
