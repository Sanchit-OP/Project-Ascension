package com.ascension.combat.client.dev;

import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.CombatContent;
import com.ascension.combat.internal.net.AbilitySlot;
import com.ascension.combat.internal.net.ActivateAbilityPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The dash of Galeforce and of Rocketbelt through the eyes of somebody who is running when they press the key: on free ground, out of a jump, into a wall,
 * into a mob and over a ledge. A part of {@link RadianceShots}: the word {@code dashfilm} in {@code worn-shots.txt}. The {@code TRACK} lines say which
 * sound began when and how loud it was at the player's ear in every tick after, so that the film can be given the sound the game made; the {@code WAY}
 * lines say where the player was.
 */
final class DashFilm {

    private static final int FLOOR = 180;
    private static final double START = -9.0;
    /** Where the dash begins, on the way along +z; what is in the way stands about three and a half blocks further on. */
    private static final double DASH = -5.5;
    private static final double BLOCK = -2.0;
    private static final int PER_TICK = 6;

    private record Heard(SoundInstance sound, double began, List<Float> loud) {
    }

    private static final List<Heard> HEARD = new ArrayList<>();
    private static final List<Vec3> WAY = new ArrayList<>();
    private static DevScript script;
    private static boolean rolling;
    private static int clock;
    private static int dashed;
    private static float health;

    private DashFilm() {
    }

    /** {@code shorter}: only the dash on free ground, which is enough to know what is heard. */
    static void steps(DevScript into, IEventBus bus, boolean shorter) {
        script = into;
        bus.addListener(EventPriority.LOWEST, (PlaySoundEvent event) -> {
            SoundInstance sound = event.getSound();
            if (rolling && sound != null && sound.getSource() != SoundSource.MUSIC && sound.getSource() != SoundSource.AMBIENT) {
                HEARD.add(new Heard(sound, clock + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), new ArrayList<>()));
            }
        });
        bus.addListener((ClientTickEvent.Post event) -> tick());

        into.add(20, () -> {
            for (String line : new String[] {"gamemode survival", "time set 2500", "clear @s", "kill @e[type=!player,distance=..90]",
                "item replace entity @s armor.legs with ascension_combat:rocketbelt", "item replace entity @s hotbar.0 with ascension_combat:galeforce",
                "item replace entity @s hotbar.8 with minecraft:arrow 32"}) {
                GalleryShots.command(line);
            }
            options().bobView().set(true); // as a new player has it; this folder's own setting is off
            Minecraft.getInstance().player.getInventory().selected = 0;
        });
        for (AbilitySlot slot : new AbilitySlot[] {AbilitySlot.HELD, AbilitySlot.LEGS}) {
            String item = slot == AbilitySlot.HELD ? "galeforce" : "rocketbelt";
            take(slot, item + "-normal", false, 4.0f);
            if (shorter) {
                continue;
            }
            take(slot, item + "-jump", true, 4.0f);
            take(slot, item + "-wall", false, 4.0f, "fill -6 181 -2 6 185 -2 minecraft:stone_bricks", "fill -1 181 -2 1 181 -2 minecraft:mossy_stone_bricks");
            take(slot, item + "-mob", false, 4.0f, "summon minecraft:zombie 0.5 181 " + (BLOCK + 0.5) + " {PersistenceRequired:1b,DeathLootTable:\"minecraft:empty\",Health:300f,Rotation:[180f,0f],"
                    + "ArmorItems:[{},{},{},{id:\"minecraft:leather_helmet\",count:1}],attributes:[{id:\"minecraft:generic.movement_speed\",base:0.0d},"
                    + "{id:\"minecraft:generic.max_health\",base:300.0d}]}");
            take(slot, item + "-ledge", false, 14.0f, "fill -16 180 -2 16 180 30 minecraft:air", "fill -16 181 -2 16 186 30 minecraft:air",
                    "fill -16 174 -4 16 174 30 minecraft:grass_block", "fill -16 175 -3 16 179 -3 minecraft:stone",
                    "fill -4 175 2 -4 177 2 minecraft:stone_brick_wall", "fill 4 175 2 4 177 2 minecraft:stone_brick_wall", "fill -4 175 6 -4 177 6 minecraft:stone_brick_wall",
                    "fill 4 175 6 4 177 6 minecraft:stone_brick_wall", "fill -1 174 -2 1 174 30 minecraft:coarse_dirt", "setblock 2 175 4 minecraft:poppy", "setblock -2 175 3 minecraft:short_grass");
        }
        into.add(10, () -> options().bobView().set(false));
    }

    private static void take(AbilitySlot slot, String name, boolean jumping, float pitch, String... built) {
        script.add(24, () -> {
            keys(false);
            for (String line : new String[] {"tp @e[type=minecraft:zombie,distance=..60] 0 -200 0", "kill @e[type=!player,distance=..60]", "fill -16 174 -14 16 179 30 minecraft:air", "fill -16 180 -14 16 180 30 minecraft:grass_block",
                "fill -16 181 -14 16 192 30 minecraft:air", "fill -1 180 -14 1 180 30 minecraft:coarse_dirt", "effect give @s minecraft:instant_health 1 10 true",
                "tp @s 0.5 181 " + START + " 0 " + pitch}) {
                GalleryShots.command(line);
            }
            for (int z = -10; z <= 28; z += 4) { // something at both sides, to see the speed by
                GalleryShots.command("fill -4 181 " + z + " -4 183 " + z + " minecraft:stone_brick_wall");
                GalleryShots.command("fill 4 181 " + z + " 4 183 " + z + " minecraft:stone_brick_wall");
                GalleryShots.command("setblock " + (z % 8 == 0 ? -2 : 2) + " 181 " + (z + 1) + " minecraft:short_grass");
                GalleryShots.command("setblock " + (z % 8 == 0 ? 3 : -3) + " 181 " + (z + 2) + " minecraft:poppy");
            }
            for (String line : built) {
                GalleryShots.command(line);
            }
            RadianceShots.pitch = pitch;
            SpectacleShots.ownEyes();
            options().setCameraType(CameraType.FIRST_PERSON);
        });
        script.add(6, () -> {
            onServer(player -> {
                player.removeData(CombatAttachments.GALEFORCE_COOLDOWN);
                player.getCooldowns().removeCooldown(CombatContent.ROCKETBELT.get());
            });
            GalleryShots.command("tick rate " + 20.0f / Film.SLOW);
        });
        script.add(3, () -> {
            quiet();
            begin(name);
        });
        // Running, and at the mark the key.
        script.addUntil(() -> keys(true), () -> player().getZ() >= (jumping ? DASH - 1.4 : DASH), 0);
        if (jumping) {
            script.add(1, () -> options().keyJump.setDown(true));
            script.add(3, () -> options().keyJump.setDown(false));
        }
        script.add(24, () -> {
            dashed = clock;
            health = player().getHealth();
            PacketDistributor.sendToServer(new ActivateAbilityPayload(slot));
        });
        script.add(4, () -> {
            end(name);
            keys(false);
            GalleryShots.command("tick rate 20");
        });
    }

    private static void begin(String name) {
        HEARD.clear();
        WAY.clear();
        clock = 0;
        rolling = true;
        Film.roll(name, PER_TICK);
    }

    private static void tick() {
        clock++;
        if (!rolling || player() == null) {
            return;
        }
        WAY.add(player().position());
        Vec3 ear = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        for (Heard heard : HEARD) {
            SoundInstance sound = heard.sound;
            float reach = Math.max(1.0f, sound.getVolume()) * (sound.getSound() == null ? 16 : sound.getSound().getAttenuationDistance());
            double far = sound.isRelative() || sound.getAttenuation() == SoundInstance.Attenuation.NONE ? 0.0 : ear.distanceTo(new Vec3(sound.getX(), sound.getY(), sound.getZ()));
            heard.loud.add(sound.getVolume() * (float) Math.max(0.0, 1.0 - far / reach));
        }
    }

    private static void end(String name) {
        Film.cut();
        rolling = false;
        script.log("--- " + name + ", the key in tick " + dashed + ", hurt by " + String.format(Locale.ROOT, "%.1f", health - player().getHealth()));
        StringBuilder way = new StringBuilder("WAY");
        WAY.forEach(at -> way.append(String.format(Locale.ROOT, " %.2f/%.2f", at.z, at.y - FLOOR - 1)));
        script.log(way.toString());
        for (Heard heard : HEARD) {
            if (heard.sound.getSound() != null && !heard.loud.isEmpty()) {
                script.log(String.format(Locale.ROOT, "TRACK %s from %.2f pitch %.3f loud %s", heard.sound.getSound().getLocation(), heard.began, heard.sound.getPitch(),
                        String.join(",", heard.loud.stream().map(value -> String.format(Locale.ROOT, "%.2f", value)).toList())));
            }
        }
    }

    private static void keys(boolean running) {
        options().keyUp.setDown(running);
        options().keySprint.setDown(running);
        options().keyJump.setDown(false);
    }

    private static void quiet() {
        Minecraft.getInstance().gui.getChat().clearMessages(false);
        Minecraft.getInstance().getToasts().clear();
    }

    private static void onServer(java.util.function.Consumer<ServerPlayer> act) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        if (server != null) {
            server.execute(() -> server.getPlayerList().getPlayers().forEach(act));
        }
    }

    private static Options options() {
        return Minecraft.getInstance().options;
    }

    private static LocalPlayer player() {
        return Minecraft.getInstance().player;
    }
}
