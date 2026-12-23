package com.ascension.combat.client.spectacle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

/**
 * Draws a thing once more as light: whatever is drawn into {@link #light} comes out in its own picture and shape, but gold and added to the screen.
 * The first drawing is left as it is, so this is laid over it.
 */
final class Gilding {

    private static final Pattern PICTURE = Pattern.compile("Optional\\[([a-z0-9_.-]+:[a-z0-9_./-]+)]");
    /** Which picture a render type draws with. The game keeps that to itself, except in how the type describes itself. */
    private static final Map<RenderType, Optional<ResourceLocation>> PICTURES = new HashMap<>();
    private static final int MOST_PICTURES = 512;

    private Gilding() {
    }

    static void clear() {
        PICTURES.clear();
    }

    /** The picture a solid thing is drawn with, or nothing for what is not one: an enchantment's shimmer, a name, a shadow, an outline or light. */
    static Optional<ResourceLocation> picture(RenderType type) {
        Optional<ResourceLocation> known = PICTURES.get(type);
        if (known == null) {
            known = read(type);
            if (PICTURES.size() >= MOST_PICTURES) {
                PICTURES.clear();
            }
            PICTURES.put(type, known);
        }
        return known;
    }

    private static Optional<ResourceLocation> read(RenderType type) {
        String all = type.toString();                                          // RenderType[name:CompositeState[[texture[Optional[a:b/c.png](...
        String name = all.contains(":") ? all.substring(0, all.indexOf(':')) : all;
        if (type.mode() != VertexFormat.Mode.QUADS || name.contains("glint") || name.contains("text") || name.contains("eyes") || name.contains("emissive")
                || name.contains("shadow") || name.contains("outline")) {
            return Optional.empty();
        }
        Matcher found = PICTURE.matcher(all);
        return found.find() ? Optional.ofNullable(ResourceLocation.tryParse(found.group(1))) : Optional.empty();
    }

    static MultiBufferSource light(MultiBufferSource buffers, float strength) {
        int colour = FastColor.ARGB32.color(255, channel(strength * Radiance.RED), channel(strength * Radiance.GREEN), channel(strength * Radiance.BLUE));
        return type -> picture(type).<VertexConsumer>map(picture -> new OneColour(buffers.getBuffer(Radiance.added(picture)), colour)).orElse(Nowhere.INSTANCE);
    }

    /** In its own colours, and as bright as if it lit itself. */
    static VertexConsumer plain(VertexConsumer to) {
        return new OneColour(to, -1);
    }

    private static int channel(float value) {
        return Math.round(SpectacleMath.clamp(value) * 255.0f);
    }

    /** Passes everything on but the colour and the light, which are its own. */
    private record OneColour(VertexConsumer to, int colour) implements VertexConsumer {
        /** All at once, which is how models are drawn: several times faster than one piece after another. */
        @Override
        public void addVertex(float x, float y, float z, int any, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            this.to.addVertex(x, y, z, this.colour, u, v, OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT, nx, ny, nz);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            this.to.addVertex(x, y, z).setColor(this.colour).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            this.to.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            this.to.setNormal(x, y, z);
            return this;
        }
    }

    /** Takes what has no picture, and does nothing with it. */
    static final class Nowhere implements VertexConsumer {
        static final Nowhere INSTANCE = new Nowhere();

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    }
}
