package com.ascension.firstwindow.sky;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.ByteBuffer;
import javax.imageio.ImageIO;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.system.MemoryUtil;

/**
 * Draws single frames of First Light into PNG files, without Minecraft, in a hidden window. A tool, not a test:
 * {@code tools/start_screens/preview.py} runs it.
 *
 * <p>Arguments: the folder to write to, then one {@code name:width:height:progress:rise[:up]} for each picture.
 */
public final class PreviewSky {
    private PreviewSky() {}

    public static void main(String[] arguments) throws Exception {
        if (!GLFW.glfwInit()) {
            throw new IllegalStateException("GLFW does not start");
        }
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 2);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT, GLFW.GLFW_TRUE);
        long window = GLFW.glfwCreateWindow(64, 64, "preview", 0, 0);
        GLFW.glfwMakeContextCurrent(window);
        GL.createCapabilities();
        long begin = System.nanoTime();
        try (SkyPainter painter = new SkyPainter()) {
            painter.open();
            System.out.printf("opened in %d ms%n", (System.nanoTime() - begin) / 1_000_000);
            for (int i = 1; i < arguments.length; i++) {
                String[] part = arguments[i].split(":");
                int width = Integer.parseInt(part[1]);
                int height = Integer.parseInt(part[2]);
                double rise = Double.parseDouble(part[4]);
                double scale = Math.min(width / 1920.0, height / 1080.0);
                Place left = new Place(120 * scale, 190 * scale, 104 * scale);
                Frame frame = new Frame(Double.parseDouble(part[3]), rise, part.length > 5 ? Double.parseDouble(part[5]) : 0, 5, 1, Place.centred(width, height).towards(left, rise));
                picture(painter, frame, width, height, new File(arguments[0], part[0] + ".png"));
            }
        }
        GLFW.glfwDestroyWindow(window);
        GLFW.glfwTerminate();
    }

    private static void picture(SkyPainter painter, Frame frame, int width, int height, File file) throws Exception {
        int texture = GL32C.glGenTextures();
        GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, texture);
        GL32C.glTexImage2D(GL32C.GL_TEXTURE_2D, 0, GL32C.GL_RGBA8, width, height, 0, GL32C.GL_RGBA, GL32C.GL_UNSIGNED_BYTE, 0L);
        GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_MIN_FILTER, GL32C.GL_LINEAR);
        int buffer = GL32C.glGenFramebuffers();
        GL32C.glBindFramebuffer(GL32C.GL_FRAMEBUFFER, buffer);
        GL32C.glFramebufferTexture2D(GL32C.GL_FRAMEBUFFER, GL32C.GL_COLOR_ATTACHMENT0, GL32C.GL_TEXTURE_2D, texture, 0);
        painter.draw(width, height, frame, 1);
        GL32C.glFinish();
        long begin = System.nanoTime();
        for (int i = 0; i < 50; i++) {
            painter.draw(width, height, frame, 1);
        }
        GL32C.glFinish();
        double milliseconds = (System.nanoTime() - begin) / 50e6;
        ByteBuffer pixels = MemoryUtil.memAlloc(width * height * 4);
        GL32C.glPixelStorei(GL32C.GL_PACK_ALIGNMENT, 4);
        GL32C.glReadPixels(0, 0, width, height, GL32C.GL_RGBA, GL32C.GL_UNSIGNED_BYTE, pixels);
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int at = ((height - 1 - y) * width + x) * 4;
                image.setRGB(x, y, (pixels.get(at) & 255) << 16 | (pixels.get(at + 1) & 255) << 8 | pixels.get(at + 2) & 255);
            }
        }
        MemoryUtil.memFree(pixels);
        ImageIO.write(image, "png", file);
        GL32C.glDeleteFramebuffers(buffer);
        GL32C.glDeleteTextures(texture);
        System.out.printf("%s: %.2f ms a frame, GL error %d%n", file.getName(), milliseconds, GL32C.glGetError());
    }
}
