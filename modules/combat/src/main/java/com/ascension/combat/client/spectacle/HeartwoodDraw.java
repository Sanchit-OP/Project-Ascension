package com.ascension.combat.client.spectacle;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.client.ClientAbilityCooldowns;
import com.ascension.combat.internal.CombatClientConfig;
import com.ascension.combat.internal.CombatContent;
import com.ascension.combat.internal.net.AbilityKey;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import com.ascension.combat.internal.weapons.HeartwoodOfPallasEffects;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import com.ascension.combat.client.weapon.WeaponClient;
import com.ascension.combat.client.weapon.WeaponRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.commands.Commands;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Drawing the bow. The game shows a bow bending, and narrows the view, for its own bow and no other, so our three are told apart here. Heartwood
 * then adds the draw towards a Hunt: light pulled into the grip, wood creaking tighter, the view closing a little further, and a core that lights
 * when the server says the Hunt is ready. The last part never guesses: it shows what the server decided.
 */
public final class HeartwoodDraw {

    /** The ticks of a draw at which the wood creaks, each a little higher than the last. */
    private static final int[] CREAKS = {3, 15, 26};

    /** Who holds a ready Hunt, by network id. */
    private static final Set<Integer> READY = new HashSet<>();

    private static float kickedAt = -100.0f;

    private HeartwoodDraw() {
    }

    static void clear() {
        READY.clear();
        kickedAt = -100.0f;
    }

    static void registerItemPictures() {
        ResourceLocation pull = ResourceLocation.withDefaultNamespace("pull");
        ResourceLocation pulling = ResourceLocation.withDefaultNamespace("pulling");
        for (Item bow : bows()) {
            ItemProperties.register(bow, pull,
                    (stack, level, holder, seed) -> isDrawing(holder, stack) ? holder.getTicksUsingItem() / 20.0f : 0.0f);
            ItemProperties.register(bow, pulling, (stack, level, holder, seed) -> isDrawing(holder, stack) ? 1.0f : 0.0f);
        }
        ItemProperties.register(CombatContent.HEARTWOOD_OF_PALLAS.get(),
                ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "hunt_ready"),
                (stack, level, holder, seed) -> isReady(holder, stack) ? 1.0f : 0.0f);
        registerIconSwitch();
        // Every smooth weapon's model asks this one, just before it is drawn.
        for (Item weapon : WeaponClient.smooth()) {
            ItemProperties.register(weapon, ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "classic"), (stack, level, holder, seed) -> {
                WeaponRenderer.holdBow(isDrawing(holder, stack) ? smoothPull(holder) : 0.0f, isReady(holder, stack));
                return classic ? 1.0f : 0.0f;
            });
        }
    }

    private static void registerIconSwitch() {
        for (Item worn : WeaponClient.sharpIcons()) {
            ItemProperties.register(worn, ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "classic"),
                    (stack, level, holder, seed) -> classic ? 1.0f : 0.0f);
        }
    }

    private static boolean isReady(LivingEntity holder, ItemStack stack) {
        return isDrawing(holder, stack) && stack.is(CombatContent.HEARTWOOD_OF_PALLAS.get()) && READY.contains(holder.getId());
    }

    /** Shows the smooth weapons as the 16x16 items or box models they were before 2026-12-22, to compare the two. Only a dev client can turn it on. */
    private static boolean classic;

    public static void showClassic(boolean on) {
        classic = on && !FMLEnvironment.production;
        WeaponRenderer.showClassic(classic);
    }

    /** Whether the looks of before are shown: weapons, icons and stasis. */
    public static boolean classic() {
        return classic;
    }

    /** {@code /classic} in a dev client: the old weapons and the new ones, turn about, in the same scene. */
    static void addClassicCommand(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("classic").executes(context -> {
            showClassic(!classic);
            return 1;
        }));
    }

    /** The draw as the game's own bow counts its power, between ticks too, so the string moves smoothly. */
    private static float smoothPull(LivingEntity holder) {
        float seconds = (holder.getTicksUsingItem() + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)) / 20.0f;
        return Mth.clamp((seconds * seconds + seconds * 2.0f) / 3.0f, 0.0f, 1.0f);
    }

    private static List<Item> bows() {
        return List.of(CombatContent.HEARTWOOD_OF_PALLAS.get(), CombatContent.GALEFORCE.get(), CombatContent.MORTAL_REMINDER.get());
    }

    private static boolean isDrawing(LivingEntity holder, ItemStack stack) {
        return holder != null && holder.isUsingItem() && holder.getUseItem() == stack;
    }

    static void ready(ClientLevel level, Entity holder) {
        READY.add(holder.getId());
        SpectacleClient.play(level, holder.getEyePosition(), SpectacleContent.HEARTWOOD_READY.get(),
                holder == Minecraft.getInstance().player ? 1.0f : 0.5f, 1.0f);
    }

    static void kick(float now) {
        kickedAt = now;
    }

    static void tick(ClientLevel level, LocalPlayer self) {
        READY.removeIf(id -> !(level.getEntity(id) instanceof LivingEntity holder) || !holder.isUsingItem());

        // Only your own draw, and only when it can become a Hunt: with the ability resting, the bow is just a bow.
        int ticks = huntTicks(self);
        if (ticks < 0) {
            return;
        }
        for (int i = 0; i < CREAKS.length; i++) {
            if (ticks == CREAKS[i]) {
                SpectacleClient.play(level, self.getEyePosition(), SpectacleContent.HEARTWOOD_CREAK.get(), 0.45f + 0.1f * i, 0.85f + 0.14f * i);
            }
        }
        if (ticks >= 5 && ticks < HeartwoodOfPallasEffects.CHARGE_THRESHOLD_TICKS) {
            pullLight(level, self, ticks > 20 ? 3 : 1 + ticks % 2);
        }
    }

    /** How long this player has been drawing towards a Hunt, or -1 if they are not. */
    private static int huntTicks(Player player) {
        if (!player.isUsingItem() || !player.getUseItem().is(CombatContent.HEARTWOOD_OF_PALLAS.get())
                || ClientAbilityCooldowns.fractionRemaining(AbilityKey.HEARTWOOD, player.level().getGameTime()) > 0.0f) {
            return -1;
        }
        return player.getTicksUsingItem();
    }

    private static void pullLight(ClientLevel level, LocalPlayer self, int count) {
        RandomSource random = level.random;
        Vec3 look = self.getLookAngle();
        Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
        boolean firstPerson = Minecraft.getInstance().options.getCameraType().isFirstPerson();
        // In first person the bow is drawn low on the right of the view, not where the hand is.
        Vec3 grip = firstPerson
                ? self.getEyePosition().add(look.scale(0.9)).add(right.scale(0.36)).add(0.0, -0.04, 0.0)
                : self.getEyePosition().add(look.scale(0.75)).add(0.0, -0.3, 0.0);
        double spread = firstPerson ? 0.30 : 0.8;
        for (int i = 0; i < count; i++) {
            Vec3 away = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(spread);
            Vec3 pull = away.scale(-1.0 / 8.0).add(self.getDeltaMovement().multiply(1.0, 0.0, 1.0));
            level.addParticle(SpectacleContent.THORN_LIGHT.get(), grip.x + away.x, grip.y + away.y, grip.z + away.z, pull.x, pull.y, pull.z);
        }
    }

    static void narrowView(ComputeFovModifierEvent event) {
        Player player = event.getPlayer();
        if (!player.isUsingItem() || !bows().contains(player.getUseItem().getItem())) {
            return;
        }
        float ticks = player.getTicksUsingItem();
        float narrowing = SpectacleMath.vanillaNarrowing(ticks);
        if (huntTicks(player) >= 0) {
            narrowing += SpectacleMath.huntNarrowing(ticks, HeartwoodOfPallasEffects.CHARGE_THRESHOLD_TICKS)
                    * CombatClientConfig.INSTANCE.cameraMotion.get().floatValue();
        }
        float gameSetting = Minecraft.getInstance().options.fovEffectScale().get().floatValue();
        event.setNewFovModifier(event.getNewFovModifier() * Mth.lerp(gameSetting, 1.0f, 1.0f - narrowing));
    }

    static void kickCamera(ViewportEvent.ComputeCameraAngles event) {
        float kick = SpectacleMath.kick(SpectacleClient.now((float) event.getPartialTick()) - kickedAt);
        if (kick > 0.0f) {
            event.setPitch(event.getPitch() - kick * CombatClientConfig.INSTANCE.cameraMotion.get().floatValue());
        }
    }
}
