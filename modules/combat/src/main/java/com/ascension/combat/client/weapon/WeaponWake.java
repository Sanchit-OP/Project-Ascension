package com.ascension.combat.client.weapon;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.client.spectacle.SpectacleClient;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * How awake a weapon is: one that has a second light ({@code awake_glow_texture} in its model) shows it right after a blow has landed and lets it die down
 * over two seconds. A blow that follows soon takes the light up again from where it stands, so it never jumps.
 *
 * <p>Nothing is sent for it. The game tells every client near a fight who was hurt, by whom and how, and that is all this needs; so everybody sees it, on
 * anybody's weapon, whichever way an animation mod swings it.
 *
 * <p>Holds a number and an item for each fighter, by network id and never the fighter, for the two seconds it lasts (ADR-0007).
 */
@EventBusSubscriber(modid = AscensionCombat.MOD_ID, value = Dist.CLIENT)
public final class WeaponWake {

    /** In ticks. */
    static final float RISE = 2.0f;
    static final float FALL = 40.0f;

    private static final class Wake {
        private Item weapon;
        private float since;
        private float from;
    }

    private static final Int2ObjectOpenHashMap<Wake> AWAKE = new Int2ObjectOpenHashMap<>();

    private WeaponWake() {
    }

    /** How strong the light is so many ticks after a blow, if it stood at {@code from} when the blow landed. */
    static float light(float ticks, float from) {
        if (ticks < RISE) {
            return Mth.lerp(ease(Math.max(0.0f, ticks) / RISE), from, 1.0f);
        }
        return 1.0f - ease(Math.min(1.0f, (ticks - RISE) / FALL));
    }

    private static float ease(float k) {
        return k * k * (3.0f - 2.0f * k);
    }

    /** For {@link WeaponRenderer#wake}, as this weapon is about to be drawn: 0 to 1. */
    public static float of(LivingEntity holder, ItemStack stack) {
        if (holder == null || AWAKE.isEmpty()) {
            return 0.0f;
        }
        Wake wake = AWAKE.get(holder.getId());
        if (wake == null || !stack.is(wake.weapon)) {
            return 0.0f;
        }
        return light(SpectacleClient.now(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)) - wake.since, wake.from);
    }

    /** Whoever was hurt since the last tick is in the first tick of being red. */
    @SubscribeEvent
    static void onTicked(EntityTickEvent.Post event) {
        if (!event.getEntity().level().isClientSide || !(event.getEntity() instanceof LivingEntity struck) || struck.hurtTime == 0 || struck.hurtTime != struck.hurtDuration - 1) {
            return;
        }
        DamageSource blow = struck.getLastDamageSource();
        if (blow != null && blow.isDirect() && blow.getEntity() instanceof LivingEntity holder && (blow.is(DamageTypes.PLAYER_ATTACK) || blow.is(DamageTypes.MOB_ATTACK))) {
            landed(holder.getId(), holder.getMainHandItem().getItem());
        }
    }

    private static void landed(int holder, Item weapon) {
        WeaponModel model = WeaponModels.INSTANCE.get(weapon);
        if (model == null || model.awakeGlowTexture() == null) {
            return;
        }
        float now = SpectacleClient.now(1.0f);                         // the frames that follow this tick
        Wake wake = AWAKE.computeIfAbsent(holder, id -> new Wake());
        wake.from = wake.weapon == weapon ? light(now - wake.since, wake.from) : 0.0f;
        wake.weapon = weapon;
        wake.since = now;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        if (!AWAKE.isEmpty()) {
            float now = SpectacleClient.now(0.0f);
            AWAKE.values().removeIf(wake -> now - wake.since > RISE + FALL);
        }
    }

    @SubscribeEvent
    static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            AWAKE.clear();
        }
    }

    @SubscribeEvent
    static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        AWAKE.clear();
    }
}
