package com.ascension.combat.client.weapon;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * One held weapon's geometry, read from {@code assets/<ns>/weapon_models/<item>.json}, which
 * {@code tools/generate-combat-models.py} writes. Parts nest, each turned about its own pivot by
 * any angle (Z . Y . X, X applied first, as vanilla's {@code ModelPart}); a part holds axis-aligned
 * cubes whose six faces each name a texel rectangle of the texture, corner for corner as vanilla
 * block-model faces. Coordinates are model pixels in the item's own frame (0..16 is one block),
 * the same frame a JSON item model's {@code display} transforms place.
 *
 * <p>The tree is flattened once, here, at load: rendering walks a plain float array. No part moves
 * in these, so there is nothing to keep but the quads. How it is held and swung is not here: held, it
 * sits in the fist like any sword (the item model's display transforms), and an animation mod
 * such as Better Combat animates the holder (ascension-compat-bettercombat).
 *
 * <p>A model may instead (or also) give a {@code mesh}: free quads for curved shapes, written by
 * {@code tools/generate-smooth-weapons.py}. Each may have a second set of corners, for the bow fully drawn, and the renderer
 * moves between the two; some are there only while it is drawn (the arrow); and only the marked ones are drawn again for the light.
 */
public final class WeaponModel {
    /** Per quad: four vertices of (x, y, z, u, v), then the face normal (x, y, z). */
    static final int QUAD_FLOATS = 4 * 5 + 3;

    private static final Map<String, int[][]> FACE_CORNERS = Map.of(
            "down", new int[][]{{0, 0, 1}, {0, 0, 0}, {1, 0, 0}, {1, 0, 1}},
            "up", new int[][]{{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}},
            "north", new int[][]{{1, 1, 0}, {1, 0, 0}, {0, 0, 0}, {0, 1, 0}},
            "south", new int[][]{{0, 1, 1}, {0, 0, 1}, {1, 0, 1}, {1, 1, 1}},
            "west", new int[][]{{0, 1, 0}, {0, 0, 0}, {0, 0, 1}, {0, 1, 1}},
            "east", new int[][]{{1, 1, 1}, {1, 0, 1}, {1, 0, 0}, {1, 1, 0}});

    private final ResourceLocation texture;
    private final ResourceLocation glowTexture;
    private final ResourceLocation readyGlowTexture;
    private ResourceLocation awakeGlowTexture;
    private final float[] quads;
    /** The same quads with the bow fully drawn; the same array when nothing moves. */
    private final float[] drawnQuads;
    private final boolean[] unlit;
    private final boolean[] onlyDrawn;
    /** The same bow with far fewer faces, for one seen from a distance, or null. */
    private WeaponModel far;
    private boolean mesh;
    private Vector3f grip;
    private Vector3f stringRest;
    private Vector3f stringDrawn;

    private WeaponModel(ResourceLocation texture, ResourceLocation glowTexture, ResourceLocation readyGlowTexture,
                        float[] quads, float[] drawnQuads, boolean[] unlit, boolean[] onlyDrawn) {
        this.texture = texture;
        this.glowTexture = glowTexture;
        this.readyGlowTexture = readyGlowTexture;
        this.quads = quads;
        this.drawnQuads = drawnQuads;
        this.unlit = unlit;
        this.onlyDrawn = onlyDrawn;
    }

    /** The emissive layer while a charged shot is ready; the usual one if the model has no other. */
    public ResourceLocation readyGlowTexture() {
        return readyGlowTexture;
    }

    /** The emissive layer right after a blow, which dies down to the usual one, or null if the weapon has none ({@link WeaponWake}). */
    ResourceLocation awakeGlowTexture() {
        return awakeGlowTexture;
    }

    /** Whether this is a smooth weapon, made of free quads, rather than of boxes. */
    boolean isMesh() {
        return mesh;
    }

    WeaponModel far() {
        return far;
    }

    /** Where the holding hand goes, in model pixels, or null if the model does not say. */
    Vector3f grip() {
        return grip;
    }

    Vector3f stringRest() {
        return stringRest;
    }

    Vector3f stringDrawn() {
        return stringDrawn;
    }

    float[] drawnQuads() {
        return drawnQuads;
    }

    /** Whether this quad has nothing on it that glows, so that the second pass can leave it out. */
    boolean isUnlit(int quad) {
        return unlit[quad];
    }

    /** Whether this quad is there only while the bow is being drawn. */
    boolean isOnlyDrawn(int quad) {
        return onlyDrawn[quad];
    }

    public ResourceLocation texture() {
        return texture;
    }

    /** The emissive layer drawn over the model, or null if nothing on it glows. */
    public ResourceLocation glowTexture() {
        return glowTexture;
    }

    float[] quads() {
        return quads;
    }

    static WeaponModel parse(JsonObject json) {
        ResourceLocation texture = ResourceLocation.parse(GsonHelper.getAsString(json, "texture"));
        ResourceLocation glow = json.has("glow_texture")
                ? ResourceLocation.parse(GsonHelper.getAsString(json, "glow_texture")) : null;
        JsonArray size = GsonHelper.getAsJsonArray(json, "texture_size");
        float texW = size.get(0).getAsFloat();
        float texH = size.get(1).getAsFloat();
        List<float[]> out = new ArrayList<>();
        for (JsonElement part : GsonHelper.getAsJsonArray(json, "parts", new JsonArray())) {
            addPart(part.getAsJsonObject(), new Matrix4f(), texW, texH, out);
        }
        ResourceLocation readyGlow = json.has("ready_glow_texture")
                ? ResourceLocation.parse(GsonHelper.getAsString(json, "ready_glow_texture")) : glow;
        JsonArray mesh = GsonHelper.getAsJsonArray(json, "mesh", new JsonArray());
        int boxes = out.size();
        boolean[] unlit = new boolean[boxes + mesh.size()];
        boolean[] onlyDrawn = new boolean[boxes + mesh.size()];
        List<float[]> drawn = new ArrayList<>(out);
        for (int i = 0; i < mesh.size(); i++) {
            JsonObject quad = mesh.get(i).getAsJsonObject();
            float[] uv = floats(quad, "uv", 8);
            float[] rest = meshQuad(floats(quad, "rest", 12), uv, texW, texH);
            out.add(rest);
            drawn.add(quad.has("drawn") ? meshQuad(floats(quad, "drawn", 12), uv, texW, texH) : rest);
            unlit[boxes + i] = !GsonHelper.getAsBoolean(quad, "glow", false);
            onlyDrawn[boxes + i] = GsonHelper.getAsBoolean(quad, "arrow", false);
        }
        float[] flat = flatten(out);
        WeaponModel model = new WeaponModel(texture, glow, readyGlow, flat, mesh.isEmpty() ? flat : flatten(drawn), unlit, onlyDrawn);
        model.mesh = !mesh.isEmpty();
        if (json.has("awake_glow_texture")) {
            model.awakeGlowTexture = ResourceLocation.parse(GsonHelper.getAsString(json, "awake_glow_texture"));
        }
        if (json.has("far_mesh")) {
            JsonObject simple = json.deepCopy();
            simple.remove("parts");
            simple.add("mesh", simple.remove("far_mesh"));
            model.far = parse(simple);
        }
        if (json.has("grip")) {
            model.grip = vec(json, "grip");
            model.stringRest = vec(json, "string_rest");
            model.stringDrawn = vec(json, "string_drawn");
        }
        return model;
    }

    private static float[] flatten(List<float[]> quads) {
        float[] flat = new float[quads.size() * QUAD_FLOATS];
        for (int i = 0; i < quads.size(); i++) {
            System.arraycopy(quads.get(i), 0, flat, i * QUAD_FLOATS, QUAD_FLOATS);
        }
        return flat;
    }

    private static float[] floats(JsonObject json, String key, int count) {
        JsonArray array = GsonHelper.getAsJsonArray(json, key);
        if (array.size() != count) {
            throw new IllegalArgumentException(key + " needs " + count + " numbers, has " + array.size());
        }
        float[] out = new float[count];
        for (int i = 0; i < count; i++) {
            out[i] = array.get(i).getAsFloat();
        }
        return out;
    }

    private static float[] meshQuad(float[] corners, float[] uv, float texW, float texH) {
        float[] q = new float[QUAD_FLOATS];
        Vector3f[] p = new Vector3f[4];
        for (int i = 0; i < 4; i++) {
            p[i] = new Vector3f(corners[i * 3], corners[i * 3 + 1], corners[i * 3 + 2]);
            q[i * 5] = p[i].x;
            q[i * 5 + 1] = p[i].y;
            q[i * 5 + 2] = p[i].z;
            q[i * 5 + 3] = uv[i * 2] / texW;
            q[i * 5 + 4] = uv[i * 2 + 1] / texH;
        }
        // across the diagonals: right for a flat quad, and still right when two corners meet in a point
        Vector3f n = new Vector3f(p[2]).sub(p[0]).cross(new Vector3f(p[3]).sub(p[1]));
        if (n.lengthSquared() > 1e-12f) {
            n.normalize();
        }
        q[20] = n.x;
        q[21] = n.y;
        q[22] = n.z;
        return q;
    }

    private static void addPart(JsonObject part, Matrix4f parent, float texW, float texH, List<float[]> out) {
        Vector3f pivot = vec(part, "pivot");
        Vector3f rot = vec(part, "rotation");
        Matrix4f m = new Matrix4f(parent)
                .translate(pivot)
                .rotateZ((float) Math.toRadians(rot.z))
                .rotateY((float) Math.toRadians(rot.y))
                .rotateX((float) Math.toRadians(rot.x))
                .translate(-pivot.x, -pivot.y, -pivot.z);
        if (part.has("cubes")) {
            for (JsonElement cube : part.getAsJsonArray("cubes")) {
                addCube(cube.getAsJsonObject(), m, texW, texH, out);
            }
        }
        if (part.has("children")) {
            for (JsonElement child : part.getAsJsonArray("children")) {
                addPart(child.getAsJsonObject(), m, texW, texH, out);
            }
        }
    }

    private static void addCube(JsonObject cube, Matrix4f m, float texW, float texH, List<float[]> out) {
        Vector3f from = vec(cube, "from");
        Vector3f to = vec(cube, "to");
        JsonObject faces = GsonHelper.getAsJsonObject(cube, "faces");
        for (Map.Entry<String, JsonElement> face : faces.entrySet()) {
            int[][] corners = FACE_CORNERS.get(face.getKey());
            if (corners == null) {
                throw new IllegalArgumentException("unknown face " + face.getKey());
            }
            JsonArray uv = face.getValue().getAsJsonArray();
            float u0 = uv.get(0).getAsFloat() / texW;
            float v0 = uv.get(1).getAsFloat() / texH;
            float u1 = uv.get(2).getAsFloat() / texW;
            float v1 = uv.get(3).getAsFloat() / texH;
            float[] q = new float[QUAD_FLOATS];
            Vector3f[] p = new Vector3f[4];
            for (int i = 0; i < 4; i++) {
                p[i] = m.transformPosition(new Vector3f(
                        corners[i][0] == 1 ? to.x : from.x,
                        corners[i][1] == 1 ? to.y : from.y,
                        corners[i][2] == 1 ? to.z : from.z));
                q[i * 5] = p[i].x;
                q[i * 5 + 1] = p[i].y;
                q[i * 5 + 2] = p[i].z;
                q[i * 5 + 3] = (i == 0 || i == 1) ? u0 : u1;
                q[i * 5 + 4] = (i == 0 || i == 3) ? v0 : v1;
            }
            Vector3f n = new Vector3f(p[1]).sub(p[0]).cross(new Vector3f(p[2]).sub(p[0]));
            if (n.lengthSquared() < 1e-12f) {
                n = new Vector3f(p[2]).sub(p[0]).cross(new Vector3f(p[3]).sub(p[0]));
            }
            if (n.lengthSquared() < 1e-12f) {
                continue; // a face of zero area draws nothing
            }
            n.normalize();
            q[20] = n.x;
            q[21] = n.y;
            q[22] = n.z;
            out.add(q);
        }
    }

    private static Vector3f vec(JsonObject json, String key) {
        if (!json.has(key)) {
            return new Vector3f();
        }
        JsonArray a = json.getAsJsonArray(key);
        return new Vector3f(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat());
    }
}
