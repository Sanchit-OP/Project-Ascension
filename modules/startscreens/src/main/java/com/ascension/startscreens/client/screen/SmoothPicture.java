package com.ascension.startscreens.client.screen;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.lwjgl.opengl.GL32C;

/** A picture that stays smooth when it is drawn much smaller than it is. Render thread only. */
final class SmoothPicture extends SimpleTexture {
    private static final Set<ResourceLocation> LOADED = new HashSet<>();

    private SmoothPicture(ResourceLocation location) {
        super(location);
    }

    static void prepare(ResourceLocation picture) {
        if (LOADED.add(picture)) {
            Minecraft.getInstance().getTextureManager().register(picture, new SmoothPicture(picture));
        }
    }

    /** Gives the memory back; the next {@link #prepare} loads again. */
    static void releaseAll() {
        LOADED.forEach(Minecraft.getInstance().getTextureManager()::release);
        LOADED.clear();
    }

    @Override
    public void load(ResourceManager resources) throws IOException {
        super.load(resources);
        bind();
        GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_MAX_LEVEL, 1000);
        GL32C.glGenerateMipmap(GL32C.GL_TEXTURE_2D);
        setFilter(true, true);
    }
}
