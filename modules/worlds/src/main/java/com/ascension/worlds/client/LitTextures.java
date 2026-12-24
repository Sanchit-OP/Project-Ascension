package com.ascension.worlds.client;

import com.ascension.worlds.AscensionWorlds;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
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
 * <p>Holds pictures only, never a world or an entity (ADR-0007): one for each body seen, no larger than it looks. All are released by
 * {@link #clear} on a resource reload, after which they are made again from the new resources as they are asked for.
 */
final class LitTextures {

    private static final Logger LOGGER = LoggerFactory.getLogger(AscensionWorlds.MOD_ID + "/sky");

    /** A face is worked out at one of these sizes, the smallest that is as large as the body looks: a far world costs next to nothing. */
    private static final int SMALLEST_FACE = 128;
    private static final int LARGEST_FACE = 1024;
    /** A larger picture is kept until the body looks this much smaller than it, so that hovering at a limit does not swap to and fro. */
    private static final float KEEP_LARGER = 0.4F;
    private static final int HALO_WIDTH = 64;
    private static final int HALO_HEIGHT = 32;

    private static final Map<Look, Face> FACES = new HashMap<>();
    private static final Map<ResourceLocation, ResourceLocation> GLOWS = new HashMap<>();
    @Nullable
    private static ResourceLocation halo;
    private static int made;

    /**
     * What a body looks like before the sun shines on it.
     *
     * @param glow      its own light, if any: a picture whose alpha is its strength
     * @param glowByDay how much of that light still shows at noon, 0 to 1
     * @param air       its air's colour, if it has air: the rim it glows in
     */
    record Look(ResourceLocation texture, Optional<ResourceLocation> glow, float glowByDay, Optional<Integer> air) {
    }

    /** One body's face: the picture shown now, and the one being worked out beside the game, if any. */
    private static final class Face {
        @Nullable
        private Picture shown;
        @Nullable
        private CompletableFuture<Picture> coming;
    }

    /** A face at one size. The game's own thread only ever uploads it; its texels are worked out in the background. */
    private static final class Picture {
        private final int size;
        private final int[] base;
        private final int baseSize;
        @Nullable
        private final int[] glow;
        private final int glowSize;
        private final NativeImage picture;
        private FaceLight.DiscLight light;
        @Nullable
        private DynamicTexture texture;
        @Nullable
        private ResourceLocation id;

        private Picture(int size, int[] base, int baseSize, @Nullable int[] glow, int glowSize) {
            this.size = size;
            this.base = base;
            this.baseSize = baseSize;
            this.glow = glow;
            this.glowSize = glowSize;
            this.picture = new NativeImage(size, size, false);
        }

        private Picture light(Look look, FaceLight.DiscLight light) {
            this.light = light;
            int[] row = new int[size];
            for (int y = 0; y < size; y++) {
                FaceLight.lightRow(base, baseSize, glow, glowSize, look.glowByDay(), look.air().orElse(FaceLight.NO_AIR), light, y, row);
                for (int x = 0; x < size; x++) {
                    picture.setPixelRGBA(x, y, row[x]);
                }
            }
            return this;
        }
    }

    private LitTextures() {
    }

    /**
     * A body's face with this light on it, for a disc {@code pixels} wide on the screen, or null for the moment it takes to read it.
     * It is worked out again when the light has moved enough to see (every couple of seconds for a planet across space) or the body has
     * come nearer, always in the background: a large face is a million texels, some forty milliseconds.
     */
    @Nullable
    static ResourceLocation face(Look look, FaceLight.DiscLight light, float pixels) {
        Face face = FACES.computeIfAbsent(look, key -> new Face());
        if (face.coming != null && face.coming.isDone()) {
            show(face, face.coming.join());
            face.coming = null;
        }
        if (face.coming == null) {
            int size = size(pixels, face.shown == null ? 0 : face.shown.size);
            if (face.shown == null || face.shown.size != size) {
                face.coming = CompletableFuture.supplyAsync(() -> open(look, size).light(look, light), Util.backgroundExecutor());
            } else if (!face.shown.light.near(light)) {
                Picture shown = face.shown;
                face.coming = CompletableFuture.supplyAsync(() -> shown.light(look, light), Util.backgroundExecutor());
            }
        }
        return face.shown == null ? null : face.shown.id;
    }

    /** Whether this body has a face to show already. */
    static boolean known(Look look) {
        Face face = FACES.get(look);
        return face != null && face.shown != null;
    }

    /** The size to work a face out at: the smallest as large as it looks. */
    static int size(float pixels, int now) {
        if (now >= pixels && pixels > now * KEEP_LARGER) {
            return now;
        }
        int size = SMALLEST_FACE;
        while (size < pixels && size < LARGEST_FACE) {
            size *= 2;
        }
        return size;
    }

    private static void show(Face face, Picture level) {
        if (level == face.shown) {
            level.texture.upload();
            return;
        }
        level.texture = new DynamicTexture(level.picture);
        level.texture.setFilter(true, false);
        level.id = register(level.texture);
        if (face.shown != null) {
            release(face.shown.id);
        }
        face.shown = level;
    }

    private static Picture open(Look look, int size) {
        try (NativeImage base = read(look.texture()); NativeImage glow = look.glow().map(LitTextures::read).orElse(null)) {
            int baseSize = Math.min(size, base.getWidth());
            int glowSize = glow == null ? 0 : Math.min(size, glow.getWidth());
            int[] own = null;
            if (glow != null) {
                own = glow.getPixelsRGBA();
                for (int i = 0; i < own.length; i++) {
                    own[i] = FaceLight.glowTexel(own[i]);
                }
                own = FaceLight.smaller(own, glow.getWidth(), glowSize);
            }
            return new Picture(size, FaceLight.smaller(base.getPixelsRGBA(), base.getWidth(), baseSize), baseSize, own, glowSize);
        }
    }

    /**
     * {@code texture} for adding onto what is behind it, with its strength in its colour and not its alpha
     * ({@link FaceLight#glowTexel}). Added to the picture it gives what the original was meant to.
     */
    static ResourceLocation glow(ResourceLocation texture) {
        return GLOWS.computeIfAbsent(texture, source -> {
            try (NativeImage image = read(source)) {
                NativeImage light = new NativeImage(image.getWidth(), image.getHeight(), false);
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        light.setPixelRGBA(x, y, FaceLight.glowTexel(image.getPixelRGBA(x, y)));
                    }
                }
                return register(new DynamicTexture(light));
            }
        });
    }

    /**
     * An atmosphere's edge: brighter to the right (more daylight), fading out upward (away from the planet), quickly at first like thinning
     * air. White, for the planet's own colour to tint.
     */
    static ResourceLocation halo() {
        if (halo == null) {
            NativeImage image = new NativeImage(HALO_WIDTH, HALO_HEIGHT, false);
            for (int y = 0; y < HALO_HEIGHT; y++) {
                for (int x = 0; x < HALO_WIDTH; x++) {
                    float daylight = (float) x / (HALO_WIDTH - 1);
                    float out = (float) y / (HALO_HEIGHT - 1);
                    int strength = Math.round(255.0F * daylight * (float) Math.exp(-3.5 * out) * (1.0F - out));
                    image.setPixelRGBA(x, y, FaceLight.glowTexel(strength << 24 | 0xFFFFFF));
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
        FACES.values().forEach(face -> {
            if (face.coming != null) {
                Picture late = face.coming.join();
                if (late != face.shown) {
                    late.picture.close();
                }
            }
            if (face.shown != null) {
                release(face.shown.id);
            }
        });
        FACES.clear();
        GLOWS.values().forEach(LitTextures::release);
        GLOWS.clear();
        if (halo != null) {
            release(halo);
            halo = null;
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

    private static ResourceLocation register(DynamicTexture texture) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(AscensionWorlds.MOD_ID, "lit/" + made++);
        Minecraft.getInstance().getTextureManager().register(id, texture);
        return id;
    }

    private static void release(ResourceLocation id) {
        Minecraft.getInstance().getTextureManager().release(id);
    }
}
