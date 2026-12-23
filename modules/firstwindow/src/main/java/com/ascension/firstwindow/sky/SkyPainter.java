package com.ascension.firstwindow.sky;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/**
 * Draws First Light with plain OpenGL 3.2: the sky in one shader, then the lettering and the small worlds as pictures.
 *
 * <p>Used by the first window, before Minecraft exists, and (copied into ascension-startscreens by its build) by the
 * loading overlay and the title, so all of them are one picture. It names no Minecraft class, keeps nothing outside
 * itself, and leaves saving and restoring OpenGL state to its caller ({@link GlState}).
 */
public final class SkyPainter implements AutoCloseable {
    // The baked name (tools/start_screens/bake.py prints these): the picture's size and where its capitals are.
    private static final double NAME_WIDE = 1881;
    private static final double NAME_HIGH = 408;
    private static final double NAME_LEFT = 30;
    private static final double NAME_TOP = 170;
    private static final double NAME_CAPITALS = 208;

    private final Map<String, Integer> pictures = new LinkedHashMap<>();
    private int points;
    private Program sky;
    private Program sprite;

    /** Compiles the shaders and reads the two pictures the first frame needs. Throws if anything is missing or refused. */
    public void open() {
        points = GL32C.glGenVertexArrays();
        sky = new Program("sky.vsh", "sky.fsh");
        sprite = new Program("sky.vsh", "sprite.fsh");
        picture("earth");
        picture("name");
    }

    /** @param alpha less than 1 lets what is already on the screen shine through */
    public void draw(int width, int height, Frame frame, double alpha) {
        GL32C.glDisable(GL32C.GL_DEPTH_TEST);
        GL32C.glDisable(GL32C.GL_CULL_FACE);
        GL32C.glDisable(GL32C.GL_SCISSOR_TEST);
        GL32C.glColorMask(true, true, true, true);
        GL32C.glEnable(GL32C.GL_BLEND);
        GL32C.glBlendFuncSeparate(GL32C.GL_ONE, GL32C.GL_ONE_MINUS_SRC_ALPHA, GL32C.GL_ONE, GL32C.GL_ONE_MINUS_SRC_ALPHA);
        GL32C.glViewport(0, 0, width, height);
        GL32C.glBindVertexArray(points);
        GL32C.glActiveTexture(GL32C.GL_TEXTURE0);

        sky.use(width, height, alpha);
        sky.set("progress", frame.progress());
        sky.set("rise", frame.rise());
        sky.set("up", frame.up());
        sky.set("seconds", frame.seconds() % 3600);
        sky.rectangle("earth", 0, 0, width, height);

        double scale = Math.min(width / 1920.0, height / 1080.0);
        double worlds = smooth(0.25, 0.95, frame.rise()) * (1 - smooth(0, 0.5, frame.up()));
        double sunk = 500 * frame.up();
        if (worlds > 0) {
            sprite.use(width, height, alpha * worlds);
            world("moon", 481, 481, 1330, 372 + sunk, width, height, scale);
            world("nether", 251, 251, 1588, 214 + sunk, width, height, scale);
            world("end", 320, 140, 1782, 104 + sunk, width, height, scale);
        }
        if (frame.shown() > 0) {
            Place name = frame.name() == null ? Place.centred(width, height) : frame.name();
            double size = name.height() / NAME_CAPITALS;
            sprite.use(width, height, alpha * frame.shown());
            sprite.rectangle("name", name.x() - NAME_LEFT * size, name.y() - NAME_TOP * size, NAME_WIDE * size, NAME_HIGH * size);
        }
        double phrase = frame.shown() * (1 - smooth(0, 0.12, frame.rise()));
        if (phrase > 0) {
            sprite.use(width, height, alpha * phrase);
            world("phrase", 560, 80, 960, 560, width, height, scale);
        }
    }

    /** A picture drawn at twice its size on the 1920 x 1080 sheet, by its middle. */
    private void world(String name, int wide, int high, double x, double y, int width, int height, double scale) {
        double w = wide * scale / 2;
        double h = high * scale / 2;
        sprite.rectangle(name, width / 2.0 + (x - 960) * scale - w / 2, height - (1080 - y) * scale - h / 2, w, h);
    }

    private static double smooth(double from, double to, double value) {
        double t = Math.max(0, Math.min(1, (value - from) / (to - from)));
        return t * t * (3 - 2 * t);
    }

    @Override
    public void close() {
        pictures.values().forEach(GL32C::glDeleteTextures);
        pictures.clear();
        if (sky != null) {
            GL32C.glDeleteProgram(sky.id);
        }
        if (sprite != null) {
            GL32C.glDeleteProgram(sprite.id);
        }
        GL32C.glDeleteVertexArrays(points);
    }

    // --- pictures ----------------------------------------------------------------------------------------------------

    private int picture(String name) {
        return pictures.computeIfAbsent(name, SkyPainter::upload);
    }

    private static int upload(String name) {
        ByteBuffer file = bytes(name + ".png");
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var wide = stack.mallocInt(1);
            var high = stack.mallocInt(1);
            ByteBuffer pixels = STBImage.stbi_load_from_memory(file, wide, high, stack.mallocInt(1), 4);
            if (pixels == null) {
                throw new IllegalStateException(name + ".png: " + STBImage.stbi_failure_reason());
            }
            int[] settings = {GL32C.GL_UNPACK_ALIGNMENT, GL32C.GL_UNPACK_ROW_LENGTH, GL32C.GL_UNPACK_SKIP_ROWS,
                GL32C.GL_UNPACK_SKIP_PIXELS};
            int[] before = new int[settings.length];
            for (int i = 0; i < settings.length; i++) {        // Minecraft leaves these as its last upload needed them
                before[i] = GL32C.glGetInteger(settings[i]);
                GL32C.glPixelStorei(settings[i], i == 0 ? 4 : 0);
            }
            int buffer = GL32C.glGetInteger(GL32C.GL_PIXEL_UNPACK_BUFFER_BINDING);
            GL32C.glBindBuffer(GL32C.GL_PIXEL_UNPACK_BUFFER, 0);
            int texture = GL32C.glGenTextures();
            GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, texture);
            GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_WRAP_S, GL32C.GL_CLAMP_TO_EDGE);
            GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_WRAP_T, GL32C.GL_CLAMP_TO_EDGE);
            GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_MIN_FILTER, GL32C.GL_LINEAR_MIPMAP_LINEAR);
            GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_MAG_FILTER, GL32C.GL_LINEAR);
            GL32C.glTexImage2D(GL32C.GL_TEXTURE_2D, 0, GL32C.GL_RGBA8, wide.get(0), high.get(0), 0, GL32C.GL_RGBA,
                    GL32C.GL_UNSIGNED_BYTE, pixels);
            GL32C.glGenerateMipmap(GL32C.GL_TEXTURE_2D);
            GL32C.glBindBuffer(GL32C.GL_PIXEL_UNPACK_BUFFER, buffer);
            for (int i = 0; i < settings.length; i++) {
                GL32C.glPixelStorei(settings[i], before[i]);
            }
            STBImage.stbi_image_free(pixels);
            return texture;
        } finally {
            MemoryUtil.memFree(file);
        }
    }

    /** A file from beside this class. The caller frees it. */
    private static ByteBuffer bytes(String name) {
        try (InputStream in = SkyPainter.class.getResourceAsStream(name)) {
            if (in == null) {
                throw new IllegalStateException(name + " is missing from the jar");
            }
            byte[] all = in.readAllBytes();
            return MemoryUtil.memAlloc(all.length).put(all).flip();
        } catch (IOException error) {
            throw new IllegalStateException(name + " cannot be read", error);
        }
    }

    // --- shaders -----------------------------------------------------------------------------------------------------

    private final class Program {
        private final int id = GL32C.glCreateProgram();
        private final Map<String, Integer> places = new LinkedHashMap<>();

        Program(String vertex, String fragment) {
            int first = compile(GL32C.GL_VERTEX_SHADER, vertex);
            int second = compile(GL32C.GL_FRAGMENT_SHADER, fragment);
            GL32C.glAttachShader(id, first);
            GL32C.glAttachShader(id, second);
            GL32C.glBindFragDataLocation(id, 0, "result");
            GL32C.glLinkProgram(id);
            GL32C.glDeleteShader(first);
            GL32C.glDeleteShader(second);
            if (GL32C.glGetProgrami(id, GL32C.GL_LINK_STATUS) == 0) {
                throw new IllegalStateException(fragment + " did not link: " + GL32C.glGetProgramInfoLog(id));
            }
        }

        private static int compile(int kind, String name) {
            ByteBuffer file = bytes(name);
            String source = StandardCharsets.UTF_8.decode(file).toString();
            MemoryUtil.memFree(file);
            int shader = GL32C.glCreateShader(kind);
            GL32C.glShaderSource(shader, source);
            GL32C.glCompileShader(shader);
            if (GL32C.glGetShaderi(shader, GL32C.GL_COMPILE_STATUS) == 0) {
                throw new IllegalStateException(name + " did not compile: " + GL32C.glGetShaderInfoLog(shader));
            }
            return shader;
        }

        private int place(String uniform) {
            return places.computeIfAbsent(uniform, name -> GL32C.glGetUniformLocation(id, name));
        }

        void use(int width, int height, double alpha) {
            GL32C.glUseProgram(id);
            GL32C.glUniform2f(place("window"), width, height);
            GL32C.glUniform1i(place("ground"), 0);
            set("opacity", alpha);
        }

        void set(String uniform, double value) {
            GL32C.glUniform1f(place(uniform), (float) value);
        }

        void rectangle(String picture, double left, double top, double wide, double high) {
            GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, picture(picture));
            GL32C.glUniform4f(place("place"), (float) left, (float) top, (float) wide, (float) high);
            GL32C.glDrawArrays(GL32C.GL_TRIANGLE_STRIP, 0, 4);
        }
    }
}
