package com.ascension.combat.client.spectacle;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.client.dev.Meter;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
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
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

/**
 * A legendary lying in the world glows, and lights the place it lies in (docs/progression/combat-spectacle.md): the item itself is brighter than what is
 * round it, a soft halo stands behind it, and gold light falls on the blocks near it. The game stops drawing a dropped item at sixteen blocks; a legendary
 * is drawn on to forty-eight, and from twelve on a star that never gets smaller on the screen marks the place. Until 2026-12-23 it stood under a column of
 * yellow light instead, which a dev client can still show beside it ({@code /classic}).
 *
 * <p>Event-driven, with no world scan: item entities' ids are kept as they join and leave (plain ints, never the entities, per ADR-0007), and each
 * frame only those are resolved. Everything of one kind is drawn together for all of them, because changing from one picture to the next is what costs.
 */
public final class LegendaryDrops {

    private static final TagKey<Item> LEGENDARY = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "legendary"));
    private static final double SEEN_TO = 96.0;
    private static final double ITEM_TO = 48.0;
    private static final double LIT_TO = 28.0;
    /** The most drops that light the blocks round them at once: the nearest ones. */
    private static final int MOST_LIT = 4;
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
    private static final RandomSource RANDOM = RandomSource.create();

    private record Pictures(BakedModel model, List<BakedQuad> quads) {
    }

    /** One for each legendary seen lying about, replaced when the game has loaded its models again. */
    private static final Map<Item, Pictures> PICTURES = new HashMap<>();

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
    }

    static void clear() {
        ITEMS.clear();
        PICTURES.clear();
    }

    static boolean isEmpty() {
        return ITEMS.isEmpty();
    }

    /** Gold dust, going up from it slowly. */
    static void tick(ClientLevel level, Vec3 viewer) {
        if (HeartwoodDraw.classic()) {
            return;
        }
        RandomSource random = level.random;
        for (Map.Entry<Integer, Drop> entry : ITEMS.entrySet()) {
            if (entry.getValue() == null || random.nextInt(8) != 0 || !(level.getEntity(entry.getKey()) instanceof ItemEntity item)
                    || item.distanceToSqr(viewer) > 24.0 * 24.0) {
                continue;
            }
            double angle = random.nextDouble() * Math.PI * 2.0;
            double out = 0.15 + 0.4 * random.nextDouble();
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
        Meter.piece(HeartwoodDraw.classic() ? "the old beam" : "the items brighter", buffers);
        if (HeartwoodDraw.classic()) {
            for (Near one : near) {
                pose.pushPose();
                pose.translate(one.at.x - eye.x, one.at.y - eye.y, one.at.z - eye.z);
                BeaconRenderer.renderBeaconBeam(pose, buffers, BeaconRenderer.BEAM_LOCATION, partial, 1.0f, level.getGameTime(), 0, 10, 0xFFFFC840, 0.15f, 0.2f);
                pose.popPose();
            }
            Meter.piece(null, buffers);
            return;
        }
        for (Near one : near) {
            if (one.distance < ITEM_TO && !one.item.shouldRender(eye.x, eye.y, eye.z)) {
                itself(level, pose, buffers, one, eye, partial, 0.0f);
            }
        }
        for (Near one : near) {
            if (one.distance < ITEM_TO) {
                itself(level, pose, buffers, one, eye, partial, 0.28f + 0.1f * Mth.sin(beat(one, now)));
            }
        }
        Meter.piece("light on the ground", buffers);
        PoseStack.Pose flat = pose.last();
        for (int i = 0; i < Math.min(MOST_LIT, near.size()); i++) {
            Near one = near.get(i);
            if (one.distance < LIT_TO) {
                float faded = SpectacleMath.clamp((float) (LIT_TO - one.distance) / 8.0f);
                one.drop.light.render(level, buffers, flat, eye, one.at.add(0.0, 0.45, 0.0), 4.5f, 0.95f * breath(one, now) * faded, now);
            }
        }
        Meter.piece("halos and stars", buffers);
        for (Near one : near) {
            Vec3 middle = middle(one, eye, partial);
            float grown = grown(one, now);
            float breath = breath(one, now);
            Radiance.facing(buffers, flat, camera, Radiance.HALO, middle, 0.8f * grown, 0.0f, 0.62f * breath, 0.35f);
            Radiance.facing(buffers, flat, camera, Radiance.HALO, middle, 1.9f * grown, 0.0f, 0.3f * breath, 0.7f);
            Radiance.facing(buffers, flat, camera, Radiance.HALO, middle, (float) one.distance * 0.045f, 0.0f, 0.4f * share(one) * breath, 0.4f);
        }
        for (Near one : near) {
            Radiance.facing(buffers, flat, camera, Radiance.GLINT, middle(one, eye, partial), (float) one.distance * 0.026f, 0.0f, 0.95f * share(one) * breath(one, now), -0.4f);
        }
        Meter.piece(null, buffers);
    }

    /** Each its own beat, so two of them do not breathe together. */
    private static float beat(Near one, float now) {
        return now * 0.09f + one.item.bobOffs;
    }

    private static float grown(Near one, float now) {
        return SpectacleMath.easeOut(SpectacleMath.clamp((now - one.drop.seenAt) / GROW_TICKS));
    }

    private static float breath(Near one, float now) {
        return (0.9f + 0.1f * Mth.sin(beat(one, now))) * grown(one, now);
    }

    private static float bob(ItemEntity item, float partial) {
        return Mth.sin((item.getAge() + partial) / 10.0f + item.bobOffs) * 0.1f + 0.1f;
    }

    private static Vec3 middle(Near one, Vec3 eye, float partial) {
        return new Vec3(one.at.x - eye.x, one.at.y - eye.y + 0.3 + bob(one.item, partial), one.at.z - eye.z);
    }

    /**
     * The item once more, where the game itself draws it: as light over it ({@code strength} above nought), or as it is, for when the game has given up
     * drawing it. A flat item is a picture front and back with a rim of hundreds of slivers between; the two pictures are enough here.
     */
    private static void itself(ClientLevel level, PoseStack pose, MultiBufferSource buffers, Near one, Vec3 eye, float partial, float strength) {
        ItemEntity item = one.item;
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getItemRenderer().getModel(item.getItem(), level, null, item.getId());
        int light = strength > 0.0f ? LightTexture.FULL_BRIGHT : LevelRenderer.getLightColor(level, item.blockPosition().above());
        MultiBufferSource into = strength > 0.0f ? Gilding.light(buffers, strength) : buffers;
        pose.pushPose();
        pose.translate(one.at.x - eye.x, one.at.y - eye.y, one.at.z - eye.z);
        pose.pushPose();
        pose.translate(0.0f, bob(item, partial) + 0.25f * model.getTransforms().getTransform(ItemDisplayContext.GROUND).scale.y(), 0.0f);
        pose.mulPose(Axis.YP.rotation(item.getSpin(partial)));
        // Asked only now: a weapon that is a smooth model in the hand is a flat picture on the ground.
        BakedModel lying = ClientHooks.handleCameraTransforms(pose, model, ItemDisplayContext.GROUND, false);
        List<BakedQuad> pictures = lying.isCustomRenderer() ? List.of() : pictures(item.getItem().getItem(), lying);
        boolean flat = !pictures.isEmpty(); // a picture with a layer that glows calls itself three-dimensional, so that is not worth asking
        if (flat) {
            pose.translate(-0.5f, -0.5f, -0.5f);
            VertexConsumer buffer = into.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
            for (BakedQuad quad : pictures) {
                buffer.putBulkData(pose.last(), quad, 1.0f, 1.0f, 1.0f, 1.0f, light, OverlayTexture.NO_OVERLAY);
            }
        }
        pose.popPose();
        if (!flat) {
            mc.getEntityRenderDispatcher().getRenderer(item).render(item, 0.0f, partial, pose, into, light);
        }
        pose.popPose();
    }

    /** The front and the back of a flat item, looked for once among all its slivers. */
    private static List<BakedQuad> pictures(Item item, BakedModel lying) {
        Pictures known = PICTURES.get(item);
        if (known == null || known.model != lying) {
            known = new Pictures(lying, lying.getQuads(null, null, RANDOM, ModelData.EMPTY, null).stream()
                    .filter(quad -> quad.getDirection().getAxis() == Direction.Axis.Z).toList());
            PICTURES.put(item, known);
        }
        return known.quads;
    }

    /** From twelve blocks on there is a star that keeps its size on the screen, so a drop is found across a field without a column in the sky. */
    private static float share(Near one) {
        return SpectacleMath.clamp((float) (one.distance - 10.0) / 14.0f) * SpectacleMath.clamp((float) (SEEN_TO - one.distance) / 12.0f);
    }
}
