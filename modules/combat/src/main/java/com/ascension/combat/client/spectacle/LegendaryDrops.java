package com.ascension.combat.client.spectacle;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

/**
 * A legendary lying in the world glows, and lights the place it lies in (docs/progression/combat-spectacle.md). Until 2026-12-23 it stood under a
 * column of yellow light instead, which is still here as look 0 so the two can be put side by side.
 *
 * <p>There are three looks to choose from, and only a dev client can change which one is shown ({@code /dropglow 0} to {@code 3}): a soft halo, slowly
 * turning rays, and a ring of light on the ground. All three light the item, the blocks round it and the air over it. The game stops drawing a dropped
 * item at sixteen blocks; a legendary is drawn on to forty-eight, and from twelve on a star that never gets smaller on the screen marks the place.
 *
 * <p>Event-driven, with no world scan: item entities' ids are kept as they join and leave (plain ints, never the entities, per ADR-0007), and each
 * frame only those are resolved.
 */
public final class LegendaryDrops {

    public static final int BEAM = 0;
    public static final int HALO = 1;
    public static final int RAYS = 2;
    public static final int GROUND = 3;

    private static final TagKey<Item> LEGENDARY = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "legendary"));
    private static final double SEEN_TO = 96.0;
    private static final double ITEM_TO = 48.0;
    private static final double LIT_TO = 40.0;
    /** The most drops that light the blocks round them at once: the nearest ones. */
    private static final int MOST_LIT = 6;
    private static final float GROW_TICKS = 12.0f;

    /** One dropped legendary, from when this client first saw what it is. */
    private static final class Drop {
        private final float seenAt;
        private final GroundLight light = new GroundLight();

        private Drop(float seenAt) {
            this.seenAt = seenAt;
        }
    }

    private record Near(ItemEntity item, Drop drop, Vec3 at, double distance) {
    }

    /** Ids of the item entities in the client level; the value is null until the item turns out to be a legendary. */
    private static final Map<Integer, Drop> ITEMS = new HashMap<>();
    private static int look = HALO;

    private LegendaryDrops() {
    }

    static void register(IEventBus bus) {
        bus.addListener((EntityJoinLevelEvent event) -> {
            if (event.getLevel().isClientSide() && event.getEntity() instanceof ItemEntity) {
                ITEMS.put(event.getEntity().getId(), null);
            }
        });
        bus.addListener((EntityLeaveLevelEvent event) -> {
            if (event.getLevel().isClientSide() && event.getEntity() instanceof ItemEntity) {
                ITEMS.remove(event.getEntity().getId());
            }
        });
        if (!FMLEnvironment.production) {
            bus.addListener((RegisterClientCommandsEvent event) -> event.getDispatcher().register(Commands.literal("dropglow")
                    .then(Commands.argument("look", IntegerArgumentType.integer(BEAM, GROUND)).executes(context -> {
                        show(IntegerArgumentType.getInteger(context, "look"));
                        return 1;
                    }))));
        }
    }

    /** Which of the looks to show. Only a dev client can change it. */
    public static void show(int wanted) {
        if (!FMLEnvironment.production) {
            look = wanted;
        }
    }

    static void clear() {
        ITEMS.clear();
    }

    static boolean isEmpty() {
        return ITEMS.isEmpty();
    }

    /** Gold dust, going up from it slowly. */
    static void tick(ClientLevel level, Vec3 viewer) {
        if (look == BEAM) {
            return;
        }
        RandomSource random = level.random;
        int often = look == GROUND ? 5 : 8;
        for (Map.Entry<Integer, Drop> entry : ITEMS.entrySet()) {
            if (entry.getValue() == null || random.nextInt(often) != 0 || !(level.getEntity(entry.getKey()) instanceof ItemEntity item)
                    || item.distanceToSqr(viewer) > 24.0 * 24.0) {
                continue;
            }
            double angle = random.nextDouble() * Math.PI * 2.0;
            double out = look == GROUND ? 0.5 + 0.5 * random.nextDouble() : 0.15 + 0.4 * random.nextDouble();
            level.addParticle(SpectacleContent.GILT_MOTE.get(), item.getX() + Math.cos(angle) * out, item.getY() + 0.05 + 0.3 * random.nextDouble(),
                    item.getZ() + Math.sin(angle) * out, 0.0, 0.012 + 0.012 * random.nextDouble(), 0.0);
        }
    }

    static void render(ClientLevel level, PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, float partial, float now) {
        Vec3 eye = camera.getPosition();
        List<Near> near = new ArrayList<>();
        for (Iterator<Map.Entry<Integer, Drop>> it = ITEMS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Drop> entry = it.next();
            if (!(level.getEntity(entry.getKey()) instanceof ItemEntity item) || item.isRemoved()) {
                it.remove();
                continue;
            }
            if (!item.getItem().is(LEGENDARY)) {
                continue;
            }
            if (entry.getValue() == null) {
                entry.setValue(new Drop(now));
            }
            Vec3 at = item.getPosition(partial);
            double distance = at.distanceTo(eye);
            if (distance <= SEEN_TO) {
                near.add(new Near(item, entry.getValue(), at, distance));
            }
        }
        if (near.isEmpty()) {
            return;
        }
        near.sort(Comparator.comparingDouble(Near::distance));
        for (int i = 0; i < near.size(); i++) {
            Near one = near.get(i);
            pose.pushPose();
            if (look == BEAM) {
                pose.translate(one.at.x - eye.x, one.at.y - eye.y, one.at.z - eye.z);
                BeaconRenderer.renderBeaconBeam(pose, buffers, BeaconRenderer.BEAM_LOCATION, partial, 1.0f, level.getGameTime(), 0, 10, 0xFFFFC840, 0.15f, 0.2f);
            } else {
                draw(level, pose, buffers, camera, one, i < MOST_LIT, partial, now);
            }
            pose.popPose();
        }
        buffers.endBatch();
    }

    private static void draw(ClientLevel level, PoseStack pose, MultiBufferSource buffers, Camera camera, Near one, boolean mayLight, float partial, float now) {
        ItemEntity item = one.item;
        Vec3 eye = camera.getPosition();
        Vec3 at = one.at.subtract(eye);
        float grown = SpectacleMath.easeOut(SpectacleMath.clamp((now - one.drop.seenAt) / GROW_TICKS));
        // Each its own beat, so two of them do not breathe together.
        float beat = now * 0.09f + item.bobOffs;
        float breath = 0.9f + 0.1f * Mth.sin(beat);
        float bob = Mth.sin((item.getAge() + partial) / 10.0f + item.bobOffs) * 0.1f + 0.1f;
        Vec3 middle = at.add(0.0, 0.3 + bob, 0.0);

        if (one.distance < ITEM_TO) {
            itself(level, pose, buffers, item, one, at, partial, 0.28f + 0.1f * Mth.sin(beat));
        }
        PoseStack.Pose flat = pose.last();
        if (mayLight && one.distance < LIT_TO) {
            float fall = look == GROUND ? 0.8f : look == RAYS ? 0.65f : 0.95f;
            float faded = SpectacleMath.clamp((float) (LIT_TO - one.distance) / 8.0f);
            one.drop.light.render(level, buffers, flat, eye, one.at.add(0.0, 0.45, 0.0), look == GROUND ? 5.0f : 4.5f, fall * breath * grown * faded, now);
        }
        switch (look) {
            case HALO -> {
                Radiance.facing(buffers, flat, camera, Radiance.HALO, middle, 0.8f * grown, 0.0f, 0.62f * breath, 0.35f);
                Radiance.facing(buffers, flat, camera, Radiance.HALO, middle, 1.9f * grown, 0.0f, 0.3f * breath, 0.7f);
            }
            case RAYS -> {
                Radiance.facing(buffers, flat, camera, Radiance.HALO, middle, 0.7f * grown, 0.0f, 0.5f * breath, 0.35f);
                Radiance.facing(buffers, flat, camera, Radiance.RAYS, middle, 1.45f * grown, now * 0.011f + item.bobOffs, 0.8f, 0.45f);
                Radiance.facing(buffers, flat, camera, Radiance.RAYS_FINE, middle, 1.15f * grown, -now * 0.017f + item.bobOffs, 0.6f * breath, 0.45f);
            }
            default -> {
                Vec3 floor = at.add(0.0, 0.03, 0.0);
                Radiance.floor(buffers, flat, Radiance.RING, floor, 1.05f * grown, now * 0.012f, 0.85f * breath);
                Radiance.curtain(buffers, flat, floor, 0.9f * grown, 0.75f * grown, 0.12f, -now * 0.006f, 0.5f * breath);
                Radiance.facing(buffers, flat, camera, Radiance.HALO, middle, 0.6f * grown, 0.0f, 0.4f * breath, 0.35f);
            }
        }
        far(buffers, flat, camera, middle, one.distance, breath * grown);
    }

    /** The item: brighter than the light it lies in, and still there after the game has given up drawing it. */
    private static void itself(ClientLevel level, PoseStack pose, MultiBufferSource buffers, ItemEntity item, Near one, Vec3 at, float partial, float strength) {
        EntityRenderer<? super ItemEntity> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(item);
        Vec3 eye = one.at.subtract(at);
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        if (!item.shouldRender(eye.x, eye.y, eye.z)) {
            renderer.render(item, 0.0f, partial, pose, buffers, LevelRenderer.getLightColor(level, item.blockPosition().above()));
        }
        renderer.render(item, 0.0f, partial, pose, Gilding.light(buffers, strength), LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** From twelve blocks on: a star that keeps its size on the screen, so a drop is found across a field without a column in the sky. */
    private static void far(MultiBufferSource buffers, PoseStack.Pose pose, Camera camera, Vec3 middle, double distance, float strength) {
        float share = SpectacleMath.clamp((float) (distance - 10.0) / 14.0f) * SpectacleMath.clamp((float) (SEEN_TO - distance) / 12.0f);
        if (share > 0.0f) {
            Radiance.facing(buffers, pose, camera, Radiance.GLINT, middle, (float) distance * 0.026f, 0.0f, 0.95f * share * strength, -0.4f);
            Radiance.facing(buffers, pose, camera, Radiance.HALO, middle, (float) distance * 0.045f, 0.0f, 0.4f * share * strength, 0.4f);
        }
    }
}
