package com.ascension.combat.client.smooth;

import com.ascension.combat.AscensionCombat;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.lwjgl.opengl.GL32C;

/**
 * One large picture with every piece of a page on it, and where each piece lies: {@code textures/gui/smooth/<name>.png} and
 * {@code <name>.json}, made by {@code tools/smooth_screens}. One picture means one draw call for a whole page. It is read
 * away from the render thread, so opening a page never holds up a frame, and it is kept in smaller copies too, so a piece
 * stays smooth at every GUI scale. Colours are stored multiplied by their coverage ({@link SmoothBatch} draws them so).
 *
 * <p>Render thread only, apart from the reading. The memory is given back a minute after the last page is closed, and
 * when the player leaves the world ({@link SmoothPages}).
 */
public final class SmoothSheet {

    /** A piece of the picture and the size it is drawn at, in GUI pixels. */
    public record Piece(float u0, float v0, float u1, float v1, float width, float height) {
    }

    private record Loaded(NativeImage image, Map<String, Piece> pieces) {
    }

    /** How long the picture stays in memory after its last page is closed: reading it again takes a few frames. */
    private static final long KEPT_MS = 60_000;

    private final ResourceLocation picture;
    private final ResourceLocation index;
    private CompletableFuture<Loaded> reading;
    private Map<String, Piece> pieces = Map.of();
    private boolean ready;
    private long used;

    public SmoothSheet(String name) {
        picture = ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "textures/gui/smooth/" + name + ".png");
        index = picture.withPath("textures/gui/smooth/" + name + ".json");
    }

    /** Starts reading if nobody has; true once it can be drawn. A file that is missing or broken throws. */
    public boolean ready() {
        used = Util.getMillis();
        if (ready) {
            return true;
        }
        if (reading == null) {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            reading = CompletableFuture.supplyAsync(() -> read(resources), Util.backgroundExecutor());
        }
        if (!reading.isDone()) {
            return false;
        }

        Loaded loaded = reading.join();
        reading = null;
        ready = true;
        Minecraft.getInstance().getTextureManager().register(picture, new Texture(loaded));
        return true;
    }

    /** Gives the memory back when nothing has been drawn from this for a while. */
    void releaseIfIdle() {
        if (ready && Util.getMillis() - used > KEPT_MS) {
            release();
        }
    }

    public void release() {
        if (reading != null) {
            reading.thenAccept(loaded -> loaded.image().close());
            reading = null;
        }
        if (ready) {
            Minecraft.getInstance().getTextureManager().release(picture);
            pieces = Map.of();
            ready = false;
            SmoothText.forget();
        }
    }

    public Piece piece(String name) {
        Piece piece = pieces.get(name);
        if (piece == null) {
            throw new IllegalStateException("No piece '" + name + "' in " + index);
        }
        return piece;
    }

    public boolean has(String name) {
        return pieces.containsKey(name);
    }

    ResourceLocation picture() {
        return picture;
    }

    private Loaded read(ResourceManager resources) {
        try (Reader words = resources.openAsReader(index); InputStream bytes = resources.open(picture)) {
            JsonObject json = JsonParser.parseReader(words).getAsJsonObject();
            NativeImage image = NativeImage.read(NativeImage.Format.RGBA, bytes);
            float wide = image.getWidth();
            float high = image.getHeight();
            Map<String, Piece> found = new HashMap<>();
            json.entrySet().forEach(entry -> {
                JsonArray at = entry.getValue().getAsJsonArray();          // x, y, width, height, then GUI width and height
                float x = at.get(0).getAsFloat();
                float y = at.get(1).getAsFloat();
                found.put(entry.getKey(), new Piece(x / wide, y / high, (x + at.get(2).getAsFloat()) / wide,
                        (y + at.get(3).getAsFloat()) / high, at.get(4).getAsFloat(), at.get(5).getAsFloat()));
            });
            return new Loaded(image, Map.copyOf(found));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + picture, e);
        }
    }

    /** On the graphics card. When the player reloads their resource packs, Minecraft calls {@link #load} again. */
    private final class Texture extends AbstractTexture {

        private Loaded first;

        private Texture(Loaded first) {
            this.first = first;
        }

        @Override
        public void load(ResourceManager resources) {
            Loaded loaded = first != null ? first : read(resources);
            first = null;
            pieces = loaded.pieces();
            try (NativeImage image = loaded.image()) {
                TextureUtil.prepareImage(getId(), 4, image.getWidth(), image.getHeight());
                image.upload(0, 0, 0, 0, 0, image.getWidth(), image.getHeight(), true, true, true, false);
                GL32C.glGenerateMipmap(GL32C.GL_TEXTURE_2D);
                GL32C.glTexParameterf(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_LOD_BIAS, -0.6f);
            }
        }
    }
}
