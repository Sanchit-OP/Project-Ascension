package com.ascension.combat.client.spectacle;

import com.ascension.combat.client.ultimate.UltimateView;
import com.ascension.combat.client.weapon.WornRenderer;
import com.ascension.combat.internal.CombatClientConfig;
import com.ascension.combat.internal.net.SpectaclePayload;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.loading.FMLEnvironment;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Turns a moment the server names into something to see and hear (docs/progression/combat-spectacle.md). Each {@link SpectaclePayload} arrives once
 * and starts an effect that then runs on this client's own clock.
 *
 * <p>Nothing here holds an entity or a level: effects remember network ids and positions, every list has a ceiling, and all of it is dropped when
 * the level goes (ADR-0007). Only the game's own render types are used, so a shader pack draws these as it draws a mob.
 */
public final class SpectacleClient {

    static final double MAX_DISTANCE_SQR = 48.0 * 48.0;

    /** This client's own count of ticks. The level's game time can jump when the server corrects it; an effect half grown must not. */
    private static int clock;

    private SpectacleClient() {
    }

    public static void register(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(HeartwoodDraw::registerItemPictures));
        modBus.addListener(ThornParticle::registerProviders);
        modBus.addListener(GiltMote::registerProvider);
        modBus.addListener(StasisView::registerLayer);
        modBus.addListener((EntityRenderersEvent.AddLayers event) -> CorruptionVeins.addToEveryMob(event));
        gameBus.addListener((ClientTickEvent.Post event) -> tick());
        gameBus.addListener(SpectacleClient::onRender);
        gameBus.addListener(HeartwoodDraw::narrowView);
        gameBus.addListener(HeartwoodDraw::kickCamera);
        gameBus.addListener(HeartwoodSounds::inPlaceOfTheGames);
        gameBus.addListener(EventPriority.HIGH, false, RenderLivingEvent.Pre.class, Statues::beforeDrawn);
        gameBus.addListener(EventPriority.NORMAL, false, RenderLivingEvent.Post.class, Statues::afterDrawn);
        gameBus.addListener(StasisView::cameraDistance);
        gameBus.addListener(StasisView::holdKeys);
        gameBus.addListener(StasisView::letGo);
        LegendaryDrops.register(gameBus);
        UltimateView.register(gameBus);
        gameBus.addListener(WornRenderer::onRenderHand);
        if (!FMLEnvironment.production) {
            gameBus.addListener(HeartwoodDraw::addClassicCommand);
        }
        gameBus.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> clear());
        gameBus.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel().isClientSide()) {
                clear();
            }
        });
    }

    public static float now(float partial) {
        return clock + partial;
    }

    private static void clear() {
        CorruptionMarks.clear();
        ThornBursts.clear();
        HuntBolts.clear();
        HeartwoodDraw.clear();
        Statues.clear();
        StasisView.clear();
        LifelineFlare.clear();
        LegendaryDrops.clear();
        Gilding.clear();
        DashRush.clear();
        UltimateView.clear();
    }

    public static void receive(SpectaclePayload cue) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            return;
        }
        float now = clock;
        boolean mine = cue.otherId() == mc.player.getId();
        float amount = mine ? 1.0f : CombatClientConfig.INSTANCE.otherPlayersEffects.get().floatValue();
        Entity subject = level.getEntity(cue.subjectId());
        switch (cue.cue()) {
            case HUNT_READY -> {
                if (subject != null) {
                    HeartwoodDraw.ready(subject);
                }
            }
            case HUNT_LOOSE -> {
                HuntBolts.loose(cue.subjectId(), cue.position(), cue.direction(), now);
                play(level, cue.position(), SpectacleContent.HEARTWOOD_LOOSE.get(), 1.0f, 1.0f);
                HeartwoodSounds.fly(cue.subjectId(), cue.position(), mine);
                if (mine) {
                    HeartwoodDraw.kick(now);
                }
            }
            case HUNT_MISS -> {
                HuntBolts.land(cue.subjectId(), cue.position(), now);
                ThornBursts.miss(level, cue.position(), cue.direction(), amount, now);
                play(level, cue.position(), SpectacleContent.HEARTWOOD_MISS.get(), 1.0f, 1.0f);
            }
            case CORRUPTION -> {
                CorruptionMarks.set(cue, now);
                if (cue.otherId() >= 0) {
                    // Each thorn a little higher than the last, so the ear can count too.
                    play(level, cue.position(), SpectacleContent.HEARTWOOD_THORN.get(), 0.6f, 0.8f + 0.04f * Math.min(cue.count(), 13));
                }
            }
            case HUNT_HIT -> {
                CorruptionMarks.close(cue.subjectId(), now);
                HuntBolts.struck(cue.position());
                if (subject != null) {
                    ThornBursts.hit(level, subject, cue.direction(), cue.strength(), amount, now);
                }
                play(level, cue.position(), SpectacleContent.HEARTWOOD_BURST.get(), 0.8f + 0.6f * cue.strength(), 1.1f - 0.3f * cue.strength());
            }
            case STASIS_BEGIN, SECOND_LIFE_BEGIN -> {
                boolean own = cue.subjectId() == mc.player.getId();
                Statues.begin(level, cue, own, now);
                if (own) {
                    StasisView.lasts(now + cue.count());
                }
            }
            case LIFELINE -> LifelineFlare.begin(cue.subjectId(), cue.count(), now);
            case STASIS_END -> Statues.end(level, cue.subjectId(), cue.position(), now);
            case ULTIMATE -> UltimateView.begin(level, cue);
            case ULTIMATE_CUT -> UltimateView.cut(level, cue);
            case ULTIMATE_END -> UltimateView.end(cue.subjectId());
            case FINISHABLE -> UltimateView.finishable(level, cue);
            case FINISHER -> UltimateView.finish(level, cue);
            case FINISHER_END -> UltimateView.end(cue.otherId());
        }
    }

    public static void play(ClientLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch, false);
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        clock++;
        HeartwoodDraw.tick(mc.level, mc.player);
        HeartwoodSounds.tick(mc.level, mc.player);
        CorruptionMarks.tick(mc.level, clock);
        HuntBolts.tick(mc.level, clock);
        ThornBursts.tick(mc.level, clock);
        Statues.tick(mc.level, clock);
        StasisView.tick(clock);
        LifelineFlare.tick(mc.level, clock);
        DashRush.tick(clock);
        UltimateView.tick(mc.level);
        LegendaryDrops.tick(mc.level, mc.gameRenderer.getMainCamera().getPosition());
    }

    private static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES
                || CorruptionMarks.isEmpty() && ThornBursts.isEmpty() && HuntBolts.isEmpty() && Statues.isEmpty() && LegendaryDrops.isEmpty()
                && DashRush.isEmpty() && UltimateView.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float now = now(Mth.clamp(partial, 0.0f, 1.0f));
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        // All the wood, then all the light in it: a buffer can only be filled one kind at a time.
        for (boolean glow : new boolean[] {false, true}) {
            CorruptionMarks.render(level, pose, buffers, camera, partial, now, glow);
            ThornBursts.render(level, pose, buffers, camera, partial, now, glow);
            HuntBolts.render(level, pose, buffers, camera, partial, glow);
            buffers.endBatch();
        }
        HuntBolts.renderLight(level, pose, buffers, camera, partial, now);
        DashRush.render(pose.last(), buffers, camera, now);
        Statues.renderLight(level, pose, buffers, event.getCamera(), now);
        com.ascension.combat.client.dev.Meter.piece(null, buffers);
        UltimateView.render(level, pose, buffers, event.getCamera(), Mth.clamp(partial, 0.0f, 1.0f));
        LegendaryDrops.render(level, pose, buffers, event.getCamera(), partial, now);
        buffers.endBatch();
    }
}
