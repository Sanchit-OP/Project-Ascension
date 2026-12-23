package com.ascension.worlds.client;

import com.ascension.worlds.AscensionWorlds;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Textures this module works out for itself, so that what it draws in the sky needs nothing from a shader but "show this
 * texture".
 *
 * <p><strong>Why.</strong> A shader pack replaces the shader our draws go through, and packs do two things vanilla does not:
 * they give a whole triangle one corner's colour (so shading by vertex colour turns a sphere into a pinwheel and a soft
 * halo into teeth), and they throw away any texel whose alpha is under a tenth (so a faint glow ends in a hard edge). The
 * same draw is right in both once the light is in the texel's colour and its alpha is one: docs/technical/shaders.md.
 *
 * <p>Holds pictures only, never a level or an entity (ADR-0007). A handful of small textures, all released by
 * {@link #clear} on a resource reload, after which they are made again from the new resources as they are asked for.
 */
final class LitTextures {

    private static final Logger LOGGER = LoggerFactory.getLogger(AscensionWorlds.MOD_ID + "/sky");

    /** Twice the art's 64 texels: the terminator's slope is finer than the art it falls on. */
    private static final int FACE_SIZE = 128;
    private static final int HALO_WIDTH = 64;
    private static final int HALO_HEIGHT = 32;

    private static final Map<FaceKey, Face> FACES = new HashMap<>();
    private static final Map<ResourceLocation, ResourceLocation> GLOWS = new HashMap<>();
    @Nullable
    private static ResourceLocation halo;
    private static int made;

    private record FaceKey(ResourceLocation texture, Optional<ResourceLocation> glow) {
    }

    private static final class Face {
        private final int[] base;
        private final int baseSize;
        private final int[] glow;
        private final int glowSize;
        private final DynamicTexture texture;
        private final ResourceLocation id;
        private final int[] lit = new int[FACE_SIZE * FACE_SIZE];
        private FaceLight.DiscLight light;

        private Face(int[] base, int baseSize, int[] glow, int glowSize, DynamicTexture texture, ResourceLocation id) {
            this.base = base;
            this.baseSize = baseSize;
            this.glow = glow;
            this.glowSize = glowSize;
            this.texture = texture;
            this.id = id;
        }
    }

    private LitTextures() {
    }

    /**
     * {@code texture} with this light on it and its own {@code glow} on its night side. Worked out again only when the light
     * has moved enough to see, every couple of seconds for a planet across space: 16,384 texels, a tenth of a millisecond.
     */
    static ResourceLocation face(ResourceLocation texture, Optional<ResourceLocation> glow, FaceLight.DiscLight light) {
        Face face = FACES.computeIfAbsent(new FaceKey(texture, glow), LitTextures::newFace);
        if (face.light == null || !face.light.near(light)) {
            face.light = light;
            FaceLight.light(face.base, face.baseSize, face.glow, face.glowSize, light, face.lit, FACE_SIZE);
            upload(face.texture, face.lit, FACE_SIZE);
        }
        return face.id;
    }

    /**
     * {@code texture} for adding onto what is behind it: each colour already multiplied by its alpha, and alpha one. Added
     * to the picture it gives exactly what the original does.
     */
    static ResourceLocation glow(ResourceLocation texture) {
        return GLOWS.computeIfAbsent(texture, source -> {
            try (NativeImage image = read(source)) {
                NativeImage light = new NativeImage(image.getWidth(), image.getHeight(), false);
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        int c = image.getPixelRGBA(x, y);
                        int a = c >>> 24;
                        light.setPixelRGBA(x, y, 0xFF000000 | (c >> 16 & 0xFF) * a / 255 << 16
                                | (c >> 8 & 0xFF) * a / 255 << 8 | (c & 0xFF) * a / 255);
                    }
                }
                return register(new DynamicTexture(light));
            }
        });
    }

    /**
     * An atmosphere's edge: brighter to the right (more daylight), fading out upward (away from the planet). White, for the
     * planet's own colour to tint.
     */
    static ResourceLocation halo() {
        if (halo == null) {
            NativeImage image = new NativeImage(HALO_WIDTH, HALO_HEIGHT, false);
            for (int y = 0; y < HALO_HEIGHT; y++) {
                for (int x = 0; x < HALO_WIDTH; x++) {
                    float daylight = (float) x / (HALO_WIDTH - 1);
                    float out = 1.0F - (float) y / (HALO_HEIGHT - 1);
                    int c = Math.round(255.0F * daylight * out);
                    image.setPixelRGBA(x, y, 0xFF000000 | c << 16 | c << 8 | c);
                }
            }
            DynamicTexture texture = new DynamicTexture(image);
            texture.setFilter(true, false);
            halo = register(texture);
        }
        return halo;
    }

    /** Where a value of 0 to 1 falls on the halo picture's width or height: the middles of its first and last texels. */
    static float haloU(float daylight) {
        return (0.5F + daylight * (HALO_WIDTH - 1)) / HALO_WIDTH;
    }

    static float haloV(float out) {
        return (0.5F + out * (HALO_HEIGHT - 1)) / HALO_HEIGHT;
    }

    /** A resource reload: every picture is out of date. */
    static void clear() {
        FACES.values().forEach(face -> release(face.id));
        FACES.clear();
        GLOWS.values().forEach(LitTextures::release);
        GLOWS.clear();
        if (halo != null) {
            release(halo);
            halo = null;
        }
    }

    private static Face newFace(FaceKey key) {
        try (NativeImage base = read(key.texture()); NativeImage glow = key.glow().map(LitTextures::read).orElse(null)) {
            DynamicTexture texture = new DynamicTexture(FACE_SIZE, FACE_SIZE, false);
            return new Face(base.getPixelsRGBA(), base.getWidth(), glow == null ? null : glow.getPixelsRGBA(),
                    glow == null ? 0 : glow.getWidth(), texture, register(texture));
        }
    }

    /** A texture's pixels, or one magenta texel (and one line in the log) if it cannot be read, as the game does. */
    private static NativeImage read(ResourceLocation texture) {
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(texture)) {
            return NativeImage.read(in);
        } catch (IOException e) {
            LOGGER.error("Cannot read {}: {}", texture, e.toString());
            NativeImage missing = new NativeImage(1, 1, false);
            missing.setPixelRGBA(0, 0, 0xFFFF00FF);
            return missing;
        }
    }

    private static void upload(DynamicTexture texture, int[] pixels, int size) {
        NativeImage image = texture.getPixels();
        if (image == null) {
            return;
        }
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                image.setPixelRGBA(x, y, pixels[y * size + x]);
            }
        }
        texture.upload();
    }

    private static ResourceLocation register(DynamicTexture texture) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(AscensionWorlds.MOD_ID, "lit/" + made++);
        Minecraft.getInstance().getTextureManager().register(id, texture);
        return id;
    }

    private static void release(ResourceLocation id) {
        Minecraft.getInstance().getTextureManager().release(id);
    }
}
