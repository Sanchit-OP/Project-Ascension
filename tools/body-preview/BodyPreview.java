package com.ascension.combat.client.body;

import com.google.gson.JsonParser;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.ImageIO;

import org.joml.Matrix3f;
import org.joml.Vector3f;

/**
 * Shows a body motion without starting the game: one row for each side it is looked at from, one column for each moment. {@code tools/body-preview/preview.sh
 * <motion> <blade length in sixteenths> <out.png> <moment> <moment> ...}
 */
public final class BodyPreview {

    private static final int W = 190;
    private static final int H = 230;
    private static final float SCALE = 4.2f;
    private static float[] depth;
    private static BufferedImage image;
    private static int ox;
    private static int oy;
    private static Matrix3f view;

    public static void main(String[] args) throws Exception {
        Motion motion = Motion.read(JsonParser.parseString(Files.readString(Path.of(args[0]))).getAsJsonObject());
        float length = Float.parseFloat(args[1]);
        int columns = args.length - 3;
        float[][] eyes = {{-28, 14}, {-90, 6}, {150, 12}}; // from behind on the right, from the right, from the front
        image = new BufferedImage(W * columns, H * eyes.length, BufferedImage.TYPE_INT_RGB);
        depth = new float[image.getWidth() * image.getHeight()];
        java.util.Arrays.fill(depth, Float.NEGATIVE_INFINITY);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(0x9FB4C8));
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        for (int row = 0; row < eyes.length; row++) {
            for (int column = 0; column < columns; column++) {
                float time = Float.parseFloat(args[column + 3]);
                ox = column * W + W / 2;
                oy = row * H + H - 46;
                view = new Matrix3f().rotateX((float) Math.toRadians(eyes[row][1])).rotateY((float) Math.toRadians(eyes[row][0]));
                body(new Skeleton(motion.at(time), time, length), length);
                g.setColor(Color.BLACK);
                g.drawString("t " + args[column + 3] + "  w " + String.format("%.1f", motion.weight(time)), column * W + 6, row * H + 14);
                g.drawRect(column * W, row * H, W, H);
            }
        }
        ImageIO.write(image, "png", new File(args[2]));
    }

    private static void body(Skeleton s, float length) {
        ground();
        box(s, Skeleton.HEAD, -4, -8, -4, 4, 0, 4, 0xC79A78);
        box(s, Skeleton.HEAD, -4, -8, 1, 4, -1, 4.4f, 0x4A3220); // hair, to tell the back of the head
        box(s, Skeleton.TORSO, -4, 0, -2, 4, 12, 2, 0x2FA3A3);
        box(s, Skeleton.RIGHT_ARM, -3, -2, -2, 1, 10, 2, 0xD8A070);
        box(s, Skeleton.LEFT_ARM, -1, -2, -2, 3, 10, 2, 0xB08058);
        box(s, Skeleton.RIGHT_LEG, -2, 0, -2, 2, 12, 2, 0x4850B8);
        box(s, Skeleton.LEFT_LEG, -2, 0, -2, 2, 12, 2, 0x343A90);
        // The weapon: a long flat box along the blade, wide the way of the edge.
        Matrix3f held = new Matrix3f(s.turn[Skeleton.RIGHT_ARM]).mul(new Matrix3f(-1, 0, 0, 0, 0, -1, 0, -1, 0)).mul(s.item);
        Vector3f hand = s.turn[Skeleton.RIGHT_ARM].transform(new Vector3f(-1, 10, -2)).add(s.place[Skeleton.RIGHT_ARM]);
        float c = (float) Math.cos(Math.toRadians(10));
        float n = (float) Math.sin(Math.toRadians(10));
        Vector3f along = held.transform(new Vector3f(0, c, -n));
        Vector3f edge = held.transform(new Vector3f(0, -n, -c));
        Vector3f flat = new Vector3f(along).cross(edge);
        slab(s, hand, along, edge, flat, -4, 2, 0.7f, 0.7f, 0x5A3A20);
        slab(s, hand, along, edge, flat, 2, 3, 3.0f, 0.9f, 0xD0A030);
        slab(s, hand, along, edge, flat, 3, length, 1.5f, 0.4f, 0xE8EEF4);
        slab(s, new Vector3f(hand).add(new Vector3f(edge).mul(1.5f)), along, edge, flat, 3, length, 0.3f, 0.5f, 0xE04030); // the edge that cuts
    }

    private static void slab(Skeleton s, Vector3f hand, Vector3f along, Vector3f edge, Vector3f flat, float from, float to, float wide, float thick, int colour) {
        Vector3f[] c = new Vector3f[8];
        for (int i = 0; i < 8; i++) {
            c[i] = new Vector3f(hand).add(new Vector3f(along).mul((i & 1) == 0 ? from : to)).add(new Vector3f(edge).mul((i & 2) == 0 ? -wide : wide))
                    .add(new Vector3f(flat).mul((i & 4) == 0 ? -thick : thick));
        }
        solid(s, c, colour);
    }

    private static void box(Skeleton s, int part, float x0, float y0, float z0, float x1, float y1, float z1, int colour) {
        Vector3f[] c = new Vector3f[8];
        for (int i = 0; i < 8; i++) {
            c[i] = s.turn[part].transform(new Vector3f((i & 1) == 0 ? x0 : x1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1)).add(s.place[part]);
        }
        solid(s, c, colour);
    }

    private static void ground() {
        for (int i = -20; i <= 20; i += 8) {
            line(new Vector3f(i, 0, -20), new Vector3f(i, 0, 20));
            line(new Vector3f(-20, 0, i), new Vector3f(20, 0, i));
        }
    }

    private static void line(Vector3f a, Vector3f b) {
        for (int i = 0; i <= 200; i++) {
            Vector3f p = new Vector3f(a).lerp(b, i / 200.0f);
            Vector3f v = view.transform(new Vector3f(p.x, -p.y, p.z));
            dot(Math.round(ox - v.x * SCALE), Math.round(oy + v.y * SCALE), v.z - 100, 0x6E8A6E);
        }
    }

    private static final int[][] FACES = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};

    private static void solid(Skeleton s, Vector3f[] corners, int colour) {
        Vector3f[] seen = new Vector3f[8];
        Matrix3f around = new Matrix3f().rotateY(s.around);
        for (int i = 0; i < 8; i++) {
            Vector3f p = around.transform(new Vector3f(corners[i].x, corners[i].y - 24.0f, corners[i].z)).add(-s.moved.x, -s.moved.y, -s.moved.z);
            seen[i] = view.transform(p);
        }
        for (int[] face : FACES) {
            Vector3f n = new Vector3f(seen[face[1]]).sub(seen[face[0]]).cross(new Vector3f(seen[face[2]]).sub(seen[face[0]])).normalize();
            float light = 0.62f + 0.38f * Math.abs(n.x * 0.35f - n.y * 0.75f + n.z * 0.55f);
            int shaded = (int) ((colour >> 16 & 255) * light) << 16 | (int) ((colour >> 8 & 255) * light) << 8 | (int) ((colour & 255) * light);
            triangle(seen[face[0]], seen[face[1]], seen[face[2]], shaded);
            triangle(seen[face[0]], seen[face[2]], seen[face[3]], shaded);
        }
    }

    private static void triangle(Vector3f a, Vector3f b, Vector3f c, int colour) {
        float ax = ox - a.x * SCALE, ay = oy + a.y * SCALE, bx = ox - b.x * SCALE, by = oy + b.y * SCALE, cx = ox - c.x * SCALE, cy = oy + c.y * SCALE;
        float area = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
        if (Math.abs(area) < 1e-4f) {
            return;
        }
        for (int y = (int) Math.min(ay, Math.min(by, cy)); y <= Math.max(ay, Math.max(by, cy)) + 1; y++) {
            for (int x = (int) Math.min(ax, Math.min(bx, cx)); x <= Math.max(ax, Math.max(bx, cx)) + 1; x++) {
                float u = ((bx - x) * (cy - y) - (by - y) * (cx - x)) / area;
                float v = ((cx - x) * (ay - y) - (cy - y) * (ax - x)) / area;
                float w = 1 - u - v;
                if (u >= -1e-3 && v >= -1e-3 && w >= -1e-3) {
                    dot(x, y, u * a.z + v * b.z + w * c.z, colour);
                }
            }
        }
    }

    /** Behind the player is +z, and they are looked at from there: what has more of it is nearer. */
    private static void dot(int x, int y, float near, int colour) {
        int left = ox - W / 2;
        int top = oy - H + 46;
        if (x > left && y > top && x < left + W && y < top + H && near > depth[y * image.getWidth() + x]) {
            depth[y * image.getWidth() + x] = near;
            image.setRGB(x, y, colour);
        }
    }
}
