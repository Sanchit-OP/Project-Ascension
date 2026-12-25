package com.ascension.hud.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

/**
 * Draws the HUD's pieces and words from one {@link HudSheet}, as few draws as there can be. Things are collected on two
 * layers and drawn together: the lower one, then other modules' own signs and the items, then the upper one with every word.
 *
 * <p>All places are in GUI units, counted from where the {@link GuiGraphics} stands ({@link #from}), and are moved to whole
 * pixels of the screen. Colours on the sheet are multiplied by their coverage, so {@code cover} 0 adds a piece as light.
 *
 * <p>Runs every frame (ADR-0007): the memory for the corners is kept, and nothing is allocated but Minecraft's own two or
 * three small objects for each draw.
 */
@OnlyIn(Dist.CLIENT)
final class HudPen {

    static final int WHITE = 0xFFFFFF;
    private static final int SIGNS = 64;

    private static ShaderInstance shader;

    private final ByteBufferBuilder lowerBytes = new ByteBufferBuilder(48 * 1024);
    private final ByteBufferBuilder upperBytes = new ByteBufferBuilder(48 * 1024);
    private final ByteBufferBuilder signBytes = new ByteBufferBuilder(4 * 1024);
    private BufferBuilder lower;
    private BufferBuilder upper;
    private BufferBuilder to;

    private final ResourceLocation[] signPictures = new ResourceLocation[SIGNS];
    /** Eight numbers a sign: four corners on the screen, four on its picture. */
    private final float[] signCorners = new float[SIGNS * 8];
    private final int[] signColours = new int[SIGNS];
    private int signs;

    private HudSheet sheet;
    /** Pixels of the screen to the GUI unit. */
    private float gui;
    private float across;
    private float down;
    private float stretch;
    private float z;
    private float opacity = 1;

    static void shader(ShaderInstance loaded) {
        shader = loaded;
    }

    static boolean usable() {
        return shader != null;
    }

    /** Starts a frame's drawing. */
    void begin(HudSheet sheet, GuiGraphics graphics, float opacity) {
        this.sheet = sheet;
        this.opacity = opacity;
        gui = (float) Minecraft.getInstance().getWindow().getGuiScale();
        lower = new BufferBuilder(lowerBytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        upper = new BufferBuilder(upperBytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        to = lower;
        signs = 0;
        from(graphics);
    }

    /** Pixels of the screen to the GUI unit, as things are drawn now. */
    float pixels() {
        return gui * stretch;
    }

    HudSheet sheet() {
        return sheet;
    }

    /** From here on places are counted from where the graphics stand. */
    void from(GuiGraphics graphics) {
        Matrix4f pose = graphics.pose().last().pose();
        across = pose.m30();
        down = pose.m31();
        stretch = pose.m00();
        z = pose.m32();
    }

    /** From here on places are counted from this place on the screen, and the HUD is drawn this large. */
    void from(float x, float y, float scale) {
        across = x;
        down = y;
        stretch = scale;
    }

    void lower() {
        to = lower;
    }

    /** Over the items and the other modules' signs, where every word goes. */
    void upper() {
        to = upper;
    }

    // --------------------------------------------------------------------------------- finishing

    /** Draws the lower layer and the signs. Items come after this, then {@link #finish}. */
    void drawLower(GuiGraphics graphics) {
        graphics.flush();
        RenderSystem.enableBlend();
        RenderSystem.disableDepthTest();
        draw(lower.build());
        lower = new BufferBuilder(lowerBytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        drawSigns();
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
    }

    /** Draws whatever has not been drawn. */
    void finish(GuiGraphics graphics) {
        graphics.flush();
        RenderSystem.enableBlend();
        RenderSystem.disableDepthTest();
        draw(lower.build());
        drawSigns();
        draw(upper.build());
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        lower = null;
        upper = null;
        to = null;
    }

    private static void draw(MeshData mesh) {
        if (mesh == null) {
            return;
        }
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        upload(mesh, HudSheets.TEXTURE);
    }

    private static void upload(MeshData mesh, ResourceLocation picture) {
        RenderSystem.setShader(HudPen::currentShader);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShaderTexture(0, picture);
        BufferUploader.drawWithShader(mesh);
    }

    private static ShaderInstance currentShader() {
        return shader;
    }

    /** Signs with the same picture that follow each other go as one draw. */
    private void drawSigns() {
        int i = 0;
        while (i < signs) {
            ResourceLocation picture = signPictures[i];
            BufferBuilder corners = new BufferBuilder(signBytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (; i < signs && signPictures[i].equals(picture); i++) {
                int at = i * 8;
                int argb = signColours[i];
                corner(corners, signCorners[at], signCorners[at + 1], signCorners[at + 4], signCorners[at + 5], argb);
                corner(corners, signCorners[at], signCorners[at + 3], signCorners[at + 4], signCorners[at + 7], argb);
                corner(corners, signCorners[at + 2], signCorners[at + 3], signCorners[at + 6], signCorners[at + 7], argb);
                corner(corners, signCorners[at + 2], signCorners[at + 1], signCorners[at + 6], signCorners[at + 5], argb);
            }
            RenderSystem.defaultBlendFunc();                                           // these are ordinary pictures
            MeshData mesh = corners.build();
            if (mesh != null) {
                upload(mesh, picture);
            }
        }
        signs = 0;
    }

    // --------------------------------------------------------------------------------- pieces

    void put(HudSheet.Piece piece, float x, float y) {
        put(piece, x, y, 1, WHITE, 1, 1);
    }

    /** A piece where it belongs, counted from ({@code x}, {@code y}), so many times its size. */
    void put(HudSheet.Piece piece, float x, float y, float scale, int rgb, float alpha, float cover) {
        float left = snap(across + (x + piece.x * scale) * stretch);
        float top = snap(down + (y + piece.y * scale) * stretch);
        quad(left, top, left + piece.w * scale * stretch, top + piece.h * scale * stretch, piece.u0, piece.v0, piece.u1, piece.v1,
                colour(rgb, alpha, cover));
    }

    /** Only what of the piece lies between two places across. */
    void crop(HudSheet.Piece piece, float x, float y, float from, float until, int rgb, float alpha, float cover) {
        float first = Math.max(piece.x, from);
        float last = Math.min(piece.x + piece.w, until);
        float left = snap(across + (x + first) * stretch);
        float right = snap(across + (x + last) * stretch);
        if (right <= left) {
            return;
        }
        float origin = snap(across + (x + piece.x) * stretch);
        float top = snap(down + (y + piece.y) * stretch);
        float wide = piece.w * stretch;
        float u0 = piece.u0 + (piece.u1 - piece.u0) * (left - origin) / wide;
        float u1 = piece.u0 + (piece.u1 - piece.u0) * (right - origin) / wide;
        quad(left, top, right, top + piece.h * stretch, u0, piece.v0, u1, piece.v1, colour(rgb, alpha, cover));
    }

    /** Only what of the piece lies below this place. */
    void foot(HudSheet.Piece piece, float x, float y, float from, float alpha) {
        float left = snap(across + (x + piece.x) * stretch);
        float origin = snap(down + (y + piece.y) * stretch);
        float top = snap(down + (y + piece.y + from) * stretch);
        float bottom = origin + piece.h * stretch;
        if (bottom > top) {
            float v0 = piece.v0 + (piece.v1 - piece.v0) * (top - origin) / (bottom - origin);
            quad(left, top, left + piece.w * stretch, bottom, piece.u0, v0, piece.u1, piece.v1, colour(WHITE, alpha, 1));
        }
    }

    /** A piece stretched over this rectangle. */
    void fill(HudSheet.Piece piece, float x, float y, float w, float h, int rgb, float alpha, float cover) {
        float left = snap(across + x * stretch);
        float top = snap(down + y * stretch);
        quad(left, top, left + w * stretch, top + h * stretch, piece.u0 + sheet.halfU, piece.v0 + sheet.halfV, piece.u1 - sheet.halfU,
                piece.v1 - sheet.halfV, colour(rgb, alpha, cover));
    }

    /** A piece whose corners, so many units wide, keep their shape while its middle is stretched to go round this rectangle. */
    void plate(HudSheet.Piece piece, float x, float y, float w, float h, float corner, float alpha) {
        float margin = -piece.x;
        float cu = (piece.u1 - piece.u0) * corner / piece.w;
        float cv = (piece.v1 - piece.v0) * corner / piece.h;
        float c = Math.min(corner, Math.min(w, h) / 2 + margin);
        int argb = colour(WHITE, alpha, 1);
        float x0 = snap(across + (x - margin) * stretch);
        float x3 = snap(across + (x + w + margin) * stretch);
        float y0 = snap(down + (y - margin) * stretch);
        float y3 = snap(down + (y + h + margin) * stretch);
        float side = c * stretch;
        for (int i = 0; i < 9; i++) {
            int col = i % 3;
            int row = i / 3;
            float left = col == 0 ? x0 : col == 1 ? x0 + side : x3 - side;
            float right = col == 0 ? x0 + side : col == 1 ? x3 - side : x3;
            float top = row == 0 ? y0 : row == 1 ? y0 + side : y3 - side;
            float bottom = row == 0 ? y0 + side : row == 1 ? y3 - side : y3;
            quad(left, top, right, bottom, col == 0 ? piece.u0 : col == 1 ? piece.u0 + cu : piece.u1 - cu,
                    row == 0 ? piece.v0 : row == 1 ? piece.v0 + cv : piece.v1 - cv, col == 0 ? piece.u0 + cu : col == 1 ? piece.u1 - cu : piece.u1,
                    row == 0 ? piece.v0 + cv : row == 1 ? piece.v1 - cv : piece.v1, argb);
        }
    }

    // --------------------------------------------------------------------------------- round things

    /** A round setting with its middle here and a ring of light this far round. */
    void badge(float x, float y, float size, float share, int rgb, float alpha) {
        int i = HudSheet.round(size);
        put(sheet.badges[i], x, y, size / HudSheet.ROUND[i], WHITE, alpha, 1);
        sweep(x, y, size, share, rgb, alpha);
    }

    /** A ring of light, clockwise from the top, with a bright end while it is not whole. */
    void sweep(float x, float y, float size, float share, int rgb, float alpha) {
        if (share <= 0.004f) {
            return;
        }
        int i = HudSheet.round(size);
        float k = size / HudSheet.ROUND[i];
        HudSheet.Piece ring = sheet.rings[i];
        int argb = colour(rgb, alpha, 1);
        if (share >= 0.996f) {
            put(ring, x, y, k, rgb, alpha, 1);
            return;
        }
        // A fan over the picture, cut into quads that each take a bit of its rim; the middle of the picture is empty.
        float half = ring.w / 2;
        float inner = Math.max(0, sheet.grooves[i][0] - 2.0f);
        float outer = half;
        float cx = snap(across + (x + ring.x * k) * stretch) + half * k * stretch;
        float cy = snap(down + (y + ring.y * k) * stretch) + half * k * stretch;
        float cu = (ring.u0 + ring.u1) / 2;
        float cv = (ring.v0 + ring.v1) / 2;
        float ku = (ring.u1 - ring.u0) / ring.w;
        float kv = (ring.v1 - ring.v0) / ring.h;
        int steps = Math.max(1, Mth.ceil(share * 40));
        float s0 = 0;
        float c0 = 1;
        for (int step = 1; step <= steps; step++) {
            float turn = share * step / steps * Mth.TWO_PI;
            float s1 = Mth.sin(turn);
            float c1 = Mth.cos(turn);
            float in = inner;
            float out = outer;
            corner(to, cx + in * s0 * k * stretch, cy - in * c0 * k * stretch, cu + in * s0 * ku, cv - in * c0 * kv, argb);
            corner(to, cx + in * s1 * k * stretch, cy - in * c1 * k * stretch, cu + in * s1 * ku, cv - in * c1 * kv, argb);
            corner(to, cx + out * s1 * k * stretch, cy - out * c1 * k * stretch, cu + out * s1 * ku, cv - out * c1 * kv, argb);
            corner(to, cx + out * s0 * k * stretch, cy - out * c0 * k * stretch, cu + out * s0 * ku, cv - out * c0 * kv, argb);
            s0 = s1;
            c0 = c1;
        }
        float middle = (sheet.grooves[i][0] + sheet.grooves[i][1]) / 2 * k;
        put(sheet.piece("ring/end"), x + middle * s0, y - middle * c0, 1, pale(rgb), alpha, 1);
    }

    /** A thin circle: the piece {@code line} seen across, bent round. Dotted, every other bit is left out. */
    void circle(float x, float y, float radius, int rgb, float alpha, boolean dotted) {
        HudSheet.Piece line = sheet.piece("line");
        float cx = snap(across + x * stretch);
        float cy = snap(down + y * stretch);
        float in = (radius - line.w / 2) * stretch;
        float out = (radius + line.w / 2) * stretch;
        float v = (line.v0 + line.v1) / 2;
        int argb = colour(rgb, alpha, 1);
        int steps = Mth.clamp(Math.round(radius * 2.2f), 16, 96) / 2 * 2;
        float s0 = 0;
        float c0 = 1;
        for (int step = 1; step <= steps; step++) {
            float turn = Mth.TWO_PI * step / steps;
            float s1 = Mth.sin(turn);
            float c1 = Mth.cos(turn);
            if (!dotted || (step & 1) == 0) {
                corner(to, cx + in * s0, cy - in * c0, line.u0, v, argb);
                corner(to, cx + in * s1, cy - in * c1, line.u0, v, argb);
                corner(to, cx + out * s1, cy - out * c1, line.u1, v, argb);
                corner(to, cx + out * s0, cy - out * c0, line.u1, v, argb);
            }
            s0 = s1;
            c0 = c1;
        }
    }

    // --------------------------------------------------------------------------------- words

    /** How wide these words are, in GUI units as the HUD is drawn now. */
    float width(HudSheet.Letters letters, String words) {
        return letters.width(words) * fit() / (gui * stretch);
    }

    /** How large a pixel of the sheet is drawn: 1 where the sheet was made for this screen. */
    private float fit() {
        return gui * stretch / sheet.scale;
    }

    /**
     * Always on the upper layer.
     *
     * @param y   the middle of the capitals
     * @param end which part of the words is at {@code x}: 0 their start, 1 their end, 0.5 their middle
     */
    void write(HudSheet.Letters letters, String words, float x, float y, int rgb, float alpha, float end) {
        float fit = fit();
        float left = Math.round((across + x * stretch) * gui - end * letters.width(words) * fit) / gui;
        float foot = Math.round((down + y * stretch) * gui + letters.capital * fit / 2) / gui;
        int argb = colour(rgb, alpha, 1);
        float unit = fit / gui;
        BufferBuilder before = to;
        to = upper;
        for (int layer = 0; layer < 2; layer++) {                                      // all the dark edges, then all the letters
            float at = left;
            for (int i = 0; i < words.length(); i++) {
                HudSheet.Sign sign = letters.sign(words.charAt(i));
                if (sign == null) {
                    continue;
                }
                if (sign.width > 0) {
                    float x0 = at + sign.dx * unit;
                    float y0 = foot + sign.dy * unit;
                    float u = layer == 0 ? sign.darkU : sign.u0;
                    float v = layer == 0 ? sign.darkV : sign.v0;
                    quad(x0, y0, x0 + sign.width * unit, y0 + sign.height * unit, u, v, u + sign.u1 - sign.u0, v + sign.v1 - sign.v0, argb);
                }
                at += sign.step * unit;
            }
        }
        to = before;
    }

    // --------------------------------------------------------------------------------- other modules' signs

    /** Part of any picture, drawn between the two layers. */
    void sign(ResourceLocation picture, float u0, float v0, float u1, float v1, float x, float y, float w, float h, int rgb, float alpha) {
        if (signs == SIGNS) {
            return;
        }
        int at = signs * 8;
        float left = snap(across + x * stretch);
        float top = snap(down + y * stretch);
        signCorners[at] = left;
        signCorners[at + 1] = top;
        signCorners[at + 2] = left + w * stretch;
        signCorners[at + 3] = top + h * stretch;
        signCorners[at + 4] = u0;
        signCorners[at + 5] = v0;
        signCorners[at + 6] = u1;
        signCorners[at + 7] = v1;
        signPictures[signs] = picture;
        signColours[signs++] = Math.round(Mth.clamp(alpha * opacity, 0, 1) * 255) << 24 | rgb & 0xFFFFFF;
    }

    // --------------------------------------------------------------------------------- corners

    private float snap(float v) {
        return Math.round(v * gui) / gui;
    }

    private void quad(float left, float top, float right, float bottom, float u0, float v0, float u1, float v1, int argb) {
        corner(to, left, top, u0, v0, argb);
        corner(to, left, bottom, u0, v1, argb);
        corner(to, right, bottom, u1, v1, argb);
        corner(to, right, top, u1, v0, argb);
    }

    private void corner(BufferBuilder corners, float x, float y, float u, float v, int argb) {
        corners.addVertex(x, y, z).setUv(u, v).setColor(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24);
    }

    private int colour(int rgb, float alpha, float cover) {
        float a = Mth.clamp(alpha * opacity, 0, 1);
        return Math.round(a * cover * 255) << 24 | Math.round((rgb >> 16 & 255) * a) << 16 | Math.round((rgb >> 8 & 255) * a) << 8
                | Math.round((rgb & 255) * a);
    }

    /** Half way to white. */
    static int pale(int rgb) {
        return (rgb >> 1 & 0x7F7F7F) + 0x808080 & 0xFFFFFF;
    }
}
