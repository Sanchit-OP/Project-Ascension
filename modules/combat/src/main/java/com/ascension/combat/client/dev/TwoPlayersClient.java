package com.ascension.combat.client.dev;

import com.ascension.combat.client.CombatKeybinds;
import com.ascension.combat.client.body.Bodies;
import com.ascension.combat.client.ultimate.ClientFinisher;
import com.ascension.combat.client.ultimate.UltimateView;
import com.ascension.combat.internal.dev.TwoPlayers;
import com.ascension.combat.internal.net.FinishPayload;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * One of the two clients of {@link TwoPlayers}. Armed by {@code two-players.txt} in the game folder, which names the server; joins it, does what the server's
 * script tells it over the chat with the player's own keys and packets, and answers what it saw.
 */
public final class TwoPlayersClient {

    private static final DevScript SCRIPT = new DevScript("two-client");

    private static int keyFor;
    private static int target;
    private static int moved;
    private static int unseen;
    private static int dead;
    private static double away;
    private static double turned;
    private static final Set<String> HEARD = new LinkedHashSet<>();

    private TwoPlayersClient() {
    }

    public static void register(IEventBus bus) {
        String address;
        Path file = FMLPaths.GAMEDIR.get().resolve("two-players.txt");
        try {
            address = Files.exists(file) ? Files.readString(file).strip() : "";
        } catch (IOException e) {
            return;
        }
        if (address.isEmpty() || !DevScript.armed("two-players.txt")) {
            return;
        }
        SCRIPT.connectTo(address);
        SCRIPT.add(1, () -> {
            KeyMapping key = key();
            key.setKey(InputConstants.getKey("key.keyboard.g"));
            KeyMapping.resetMapping();
            SCRIPT.log("joined as " + Minecraft.getInstance().player.getScoreboardName());
        });
        bus.addListener((ClientChatReceivedEvent.System event) -> {
            String line = event.getMessage().getString();
            if (line.startsWith(TwoPlayers.TELLS)) {
                event.setCanceled(true);
                told(line.substring(TwoPlayers.TELLS.length()).split(" "));
            }
        });
        bus.addListener((ClientTickEvent.Post event) -> tick());
        bus.addListener((RenderFrameEvent.Post event) -> Film.frame());
        bus.addListener((PlaySoundEvent event) -> {
            String heard = Film.heard(event);
            if (heard != null) {
                SCRIPT.log(heard);
            }
            if (event.getSound() != null && event.getSound().getLocation().getNamespace().startsWith("ascension")) {
                HEARD.add(event.getSound().getLocation().getPath());
            }
        });
        bus.addListener(EventPriority.LOWEST, (ViewportEvent.ComputeCameraAngles event) -> {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null) {
                float partial = (float) event.getPartialTick();
                away = Math.max(away, event.getCamera().getPosition().distanceTo(player.getEyePosition(partial)));
                turned = Math.max(turned, Math.max(Math.abs(event.getRoll()), Math.max(Math.abs(event.getPitch() - player.getViewXRot(partial)),
                        Math.abs(Mth.wrapDegrees(event.getYaw() - player.getViewYRot(partial))))));
            }
        });
    }

    private static KeyMapping key() {
        KeyMapping[] keys = CombatKeybinds.abilityKeys();
        return keys[keys.length - 1];
    }

    private static AbstractClientPlayer caster() {
        return Minecraft.getInstance().level.players().stream().filter(player -> player.getScoreboardName().equals("Caster")).findFirst().orElse(null);
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        Film.tick();
        if (mc.player != null && mc.level != null) {
            if (mc.screen != null) {
                mc.setScreen(null);
            }
            mc.mouseHandler.releaseMouse();
            if (keyFor > 0 && --keyFor == 0) {
                key().setDown(false);
            }
            AbstractClientPlayer caster = caster();
            if (caster != null) {
                moved += Bodies.of(caster, 0.0f) != null ? 1 : 0;
                unseen += caster.isInvisible() ? 1 : 0;
            }
            if (mc.level.getEntity(target) instanceof LivingEntity mob) {
                dead = Math.max(dead, mob.deathTime);
            }
        }
        SCRIPT.tick(mc);
    }

    private static void told(String[] word) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        switch (word[0]) {
            case "mark" -> {
                target = Integer.parseInt(word[1]);
                moved = unseen = dead = 0;
                away = turned = 0.0;
                HEARD.clear();
            }
            case "roll" -> {
                mc.options.hideGui = player.getScoreboardName().equals("Watcher");
                mc.gui.getChat().clearMessages(false);
                mc.getToasts().clear();
                Film.roll(word[1] + (player.getScoreboardName().equals("Watcher") ? "" : "-own"), Integer.parseInt(word[2]));
            }
            case "cut" -> Film.cut();
            case "late" -> {
                if (mc.getConnection().getConnection().channel().pipeline().get(DashChecks.LATE) == null) {
                    DashChecks.slowDown(Integer.parseInt(word[1]));
                }
            }
            case "ultimate" -> {
                KeyMapping.click(key().getKey());
                key().setDown(true);
                keyFor = 2;
            }
            case "finish" -> {
                int aimed = ClientFinisher.aimedAt(player, mc.level);
                SCRIPT.log("aimed at " + aimed);
                PacketDistributor.sendToServer(new FinishPayload(aimed));
            }
            case "attack" -> {
                Entity mob = mc.level.getEntity(Integer.parseInt(word[1]));
                if (mob != null) {
                    mc.gameMode.attack(player, mob);
                    player.swing(InteractionHand.MAIN_HAND);
                }
            }
            case "film" -> RadianceShots.pack(word[1].equals("on") ? "Ascension" : "off");
            case "say" -> say(mc, player);
            case "leave" -> {
                SCRIPT.reopenWorld();
                mc.level.disconnect();
                mc.disconnect(new TitleScreen());
            }
            case "bye" -> mc.stop();
            default -> SCRIPT.log("does not know: " + String.join(" ", word));
        }
    }

    private static void say(Minecraft mc, LocalPlayer player) {
        String sees = mc.level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(48.0), mob -> !mob.isInvisible()).stream().map(mob -> "" + mob.getId())
                .collect(Collectors.joining(","));
        AbstractClientPlayer caster = caster();
        player.connection.sendCommand(String.format(Locale.ROOT, "%s showing=%b view=%s moved=%d unseen=%d hidden=%b dead=%d away=%.3f turned=%.2f sees=%s heard=%s", TwoPlayers.SAW,
                UltimateView.isPlaying(), mc.options.getCameraType(), moved, unseen, caster != null && caster.isInvisible(), dead, away, turned, sees, String.join(",", HEARD)));
    }
}
