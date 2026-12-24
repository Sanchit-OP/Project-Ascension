package com.ascension.combat.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.function.BiFunction;
import net.minecraft.Util;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/**
 * How everything of ours that glows is drawn: the game's own type for a spider's eyes, which shader packs know, but for one thing. The game sorts the faces
 * of that type by distance, every frame. Light that is added to the screen comes out the same in any order, and for a golden statue the sorting was a good
 * part of what it cost.
 */
public final class AddedLight {

    /**
     * Not a spider's eyes: Iris adds whatever is drawn as those to the screen, no matter what it is asked for, and under every shader pack the dark was not
     * there. A beacon's beam is see-through in the game too, and is let through however faint it is.
     */
    private static final java.util.function.Function<ResourceLocation, RenderType> SHADE = Util.memoize(
            picture -> RenderType.create("combat_shade", DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, 1536, false, false,
                    RenderType.CompositeState.builder()
                            .setShaderState(RenderStateShard.RENDERTYPE_BEACON_BEAM_SHADER)
                            .setTextureState(new RenderStateShard.TextureStateShard(picture, false, false))
                            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                            .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                            .createCompositeState(false)));

    private static final BiFunction<ResourceLocation, RenderStateShard.TransparencyStateShard, RenderType> TYPE = Util.memoize(
            (picture, blending) -> RenderType.create("combat_eyes", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, false,
                    RenderType.CompositeState.builder()
                            .setShaderState(RenderStateShard.RENDERTYPE_EYES_SHADER)
                            .setTextureState(new RenderStateShard.TextureStateShard(picture, false, false))
                            .setTransparencyState(blending)
                            .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                            .createCompositeState(false)));

    private static final java.util.function.Function<ResourceLocation, RenderType> LIT = Util.memoize(
            picture -> RenderType.create("combat_lit", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, true,
                    RenderType.CompositeState.builder()
                            .setShaderState(RenderStateShard.RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                            .setTextureState(new RenderStateShard.TextureStateShard(picture, false, false))
                            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                            .setCullState(RenderStateShard.NO_CULL)
                            .setLightmapState(RenderStateShard.LIGHTMAP)
                            .setOverlayState(RenderStateShard.OVERLAY)
                            .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                            .createCompositeState(false)));

    private AddedLight() {
    }

    /** Not light at all but dust and the like: seen through, lit by the world, and hiding nothing that is drawn after it. */
    public static RenderType lit(ResourceLocation picture) {
        return LIT.apply(picture);
    }

    /** A picture that is dark where it gives no light. */
    public static RenderType of(ResourceLocation picture) {
        return TYPE.apply(picture, RenderStateShard.ADDITIVE_TRANSPARENCY);
    }

    /** The one thing here that takes light away: a shape laid under a light, so that its colour is still seen against a bright sky. */
    public static RenderType shade(ResourceLocation picture) {
        return SHADE.apply(picture);
    }

    /** A picture with holes in it, such as an item's: nothing where it is empty. */
    public static RenderType withHoles(ResourceLocation picture) {
        return TYPE.apply(picture, RenderStateShard.LIGHTNING_TRANSPARENCY);
    }
}
