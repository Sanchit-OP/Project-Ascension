package com.ascension.hud.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Everything the HUD is drawn from, as one picture made for one GUI scale, so that a pixel of the picture is a pixel of the
 * screen: {@code textures/gui/hud/<look>_<scale>.png}, and beside it a {@code .json} that says where each piece lies, how the
 * letters stand and where on the health row things belong ({@code tools/hud_looks}). One picture means one draw call.
 *
 * <p>Immutable once read. Reading happens away from the render thread ({@link HudSheets}).
 */
@OnlyIn(Dist.CLIENT)
final class HudSheet {

    /** A picture: where it lies on the sheet, and the rectangle it covers in GUI units, counted from what it belongs to. */
    static final class Piece {
        final float u0;
        final float v0;
        final float u1;
        final float v1;
        final float x;
        final float y;
        final float w;
        final float h;

        Piece(float u0, float v0, float u1, float v1, float x, float y, float w, float h) {
            this.u0 = u0;
            this.v0 = v0;
            this.u1 = u1;
            this.v1 = v1;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }
    }

    /** A sign: the white letter and the dark edge under it, both of one size, in pixels of the screen. */
    static final class Sign {
        float u0;
        float v0;
        float u1;
        float v1;
        float darkU;
        float darkV;
        int width;
        int height;
        int dx;
        int dy;
        int step;
    }

    /** One face at one height. */
    static final class Letters {
        final float high;
        final int capital;
        private final Sign[] low = new Sign[256];
        private Sign dash;
        private Sign tick;

        Letters(float high, int capital) {
            this.high = high;
            this.capital = capital;
        }

        /** Null for a sign this face lacks. */
        Sign sign(char c) {
            return c < 256 ? low[c] : c == '\u2013' ? dash : c == '\u2019' ? tick : null;
        }

        private void put(char c, Sign sign) {
            if (c < 256) {
                low[c] = sign;
            } else if (c == '\u2013') {
                dash = sign;
            } else {
                tick = sign;
            }
        }

        boolean has(String words) {
            for (int i = 0; i < words.length(); i++) {
                if (sign(words.charAt(i)) == null) {
                    return false;
                }
            }
            return true;
        }

        /** In pixels of the screen. */
        int width(String words) {
            int width = 0;
            for (int i = 0; i < words.length(); i++) {
                Sign sign = sign(words.charAt(i));
                width += sign == null ? 0 : sign.step;
            }
            return width;
        }
    }

    /** The sizes a round setting is drawn for. */
    static final int[] ROUND = {16, 18, 20, 24, 36};

    final String name;
    final int scale;
    final Letters big;
    final Letters huge;
    final Letters mid;
    final Letters small;
    final Letters light;
    /** Half a pixel of the sheet, to stay clear of a piece's neighbours where it is stretched. */
    final float halfU;
    final float halfV;
    final Piece[] badges = new Piece[ROUND.length];
    final Piece[] rings = new Piece[ROUND.length];
    /** For each round size the inner and outer radius of its light. */
    final float[][] grooves = new float[ROUND.length][];
    private final Map<String, Piece> pieces = new HashMap<>();
    private final Map<String, float[]> spots = new HashMap<>();
    private final Int2ObjectOpenHashMap<Piece> panels = new Int2ObjectOpenHashMap<>();
    private final NativeImage image;

    private HudSheet(String name, int scale, JsonObject json, NativeImage image) {
        this.name = name;
        this.scale = scale;
        this.image = image;
        float wide = image.getWidth();
        float high = image.getHeight();
        halfU = 0.5f / wide;
        halfV = 0.5f / high;
        json.getAsJsonObject("pieces").entrySet().forEach(entry -> {
            float[] at = numbers(entry.getValue().getAsJsonArray());
            Piece piece = new Piece(at[0] / wide, at[1] / high, (at[0] + at[2]) / wide, (at[1] + at[3]) / high, at[4], at[5], at[6], at[7]);
            pieces.put(entry.getKey(), piece);
            if (entry.getKey().startsWith("panel/")) {
                String[] size = entry.getKey().substring(6).split("x");
                panels.put(Integer.parseInt(size[0]) << 16 | Integer.parseInt(size[1]), piece);
            }
        });
        json.getAsJsonObject("spots").entrySet().forEach(entry -> spots.put(entry.getKey(), numbers(entry.getValue().getAsJsonArray())));
        JsonObject faces = json.getAsJsonObject("letters");
        big = letters(faces.getAsJsonObject("big"), wide, high);
        huge = letters(faces.getAsJsonObject("huge"), wide, high);
        mid = letters(faces.getAsJsonObject("mid"), wide, high);
        small = letters(faces.getAsJsonObject("small"), wide, high);
        light = letters(faces.getAsJsonObject("light"), wide, high);
        for (int i = 0; i < ROUND.length; i++) {
            badges[i] = piece("badge/" + ROUND[i]);
            rings[i] = piece("ring/" + ROUND[i]);
            grooves[i] = spot("ring." + ROUND[i]);
        }
    }

    static HudSheet read(ResourceManager resources, ResourceLocation picture, ResourceLocation index, String name, int scale) throws IOException {
        try (Reader words = resources.openAsReader(index); InputStream bytes = resources.open(picture)) {
            NativeImage image = NativeImage.read(NativeImage.Format.RGBA, bytes);
            try {
                return new HudSheet(name, scale, JsonParser.parseReader(words).getAsJsonObject(), image);
            } catch (RuntimeException e) {
                image.close();
                throw e;
            }
        }
    }

    private static float[] numbers(JsonArray array) {
        float[] out = new float[array.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = array.get(i).getAsFloat();
        }
        return out;
    }

    private static Letters letters(JsonObject json, float wide, float high) {
        Letters letters = new Letters(json.get("high").getAsFloat(), json.get("capital").getAsInt());
        json.getAsJsonObject("signs").entrySet().forEach(entry -> {
            float[] at = numbers(entry.getValue().getAsJsonArray());
            Sign sign = new Sign();
            sign.u0 = at[0] / wide;
            sign.v0 = at[1] / high;
            sign.u1 = (at[0] + at[2]) / wide;
            sign.v1 = (at[1] + at[3]) / high;
            sign.width = (int) at[2];
            sign.height = (int) at[3];
            sign.darkU = at[4] / wide;
            sign.darkV = at[5] / high;
            sign.dx = (int) at[6];
            sign.dy = (int) at[7];
            sign.step = (int) at[8];
            letters.put(entry.getKey().charAt(0), sign);
        });
        return letters;
    }

    Piece piece(String name) {
        Piece piece = pieces.get(name);
        if (piece == null) {
            throw new IllegalStateException("No piece '" + name + "' on the HUD's sheet " + this.name);
        }
        return piece;
    }

    /** Our own sign for a status effect, or null for its mod's picture. */
    Piece effect(ResourceLocation effect) {
        return pieces.get("effect/" + effect.getNamespace() + "/" + effect.getPath());
    }

    float[] spot(String name) {
        float[] spot = spots.get(name);
        if (spot == null) {
            throw new IllegalStateException("No spot '" + name + "' on the HUD's sheet " + this.name);
        }
        return spot;
    }

    /** The panel drawn for exactly this size, or null. */
    Piece panel(int w, int h) {
        return panels.get(w << 16 | h);
    }

    /** The nearest round size. */
    static int round(float size) {
        int best = 0;
        for (int i = 1; i < ROUND.length; i++) {
            if (Math.abs(ROUND[i] - size) < Math.abs(ROUND[best] - size)) {
                best = i;
            }
        }
        return best;
    }

    /** The face whose height is nearest to this one, among the strong ones or the light ones. */
    Letters face(float high, boolean strong) {
        if (!strong) {
            return light;
        }
        Letters best = small;
        for (Letters each = mid; ; each = each == mid ? big : huge) {
            if (Math.abs(each.high - high) < Math.abs(best.high - high)) {
                best = each;
            }
            if (each == huge) {
                return best;
            }
        }
    }

    void discard() {
        image.close();
    }

    /** On the graphics card. Never read again: a reload of the resource packs makes a new sheet. */
    static final class Texture extends AbstractTexture {
        Texture(HudSheet sheet) {
            TextureUtil.prepareImage(getId(), sheet.image.getWidth(), sheet.image.getHeight());
            sheet.image.upload(0, 0, 0, 0, 0, sheet.image.getWidth(), sheet.image.getHeight(), true, true, false, true);
        }

        @Override
        public void load(ResourceManager resources) {
            // HudSheets lets go of this one on a reload.
        }
    }
}
