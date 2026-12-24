package com.ascension.combat.client.ultimate;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.client.AddedLight;
import com.ascension.combat.client.weapon.WeaponShape;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Splinters of dark stone: what falls from the sky, and what is left of a mob that was unmade. */
final class Stones {

    private static final ResourceLocation STONE = ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "textures/effect/ultimate/star_stone.png");

    private Stones() {
    }

    /** A splinter of dark stone with light in its cracks: eight faces, longer than wide. */
    static void draw(Show.Frame f, Vec3 at, float size, float turn, int glow, float hot) {
        Vec3 c = at.subtract(f.eye());
        int light = Show.light(f.level(), at, 0.3f);
        for (int pass = 0; pass < 2; pass++) {
            VertexConsumer out = f.buffers().getBuffer(pass == 0 ? RenderType.entityCutoutNoCull(STONE) : AddedLight.of(Lights.CRACKS));
            for (int side = 0; side < 4; side++) {
                Vec3 a = c.add(Math.cos(turn + side * Math.PI / 2) * size * 0.55, 0.0, Math.sin(turn + side * Math.PI / 2) * size * 0.55);
                Vec3 b = c.add(Math.cos(turn + (side + 1) * Math.PI / 2) * size * 0.55, 0.0, Math.sin(turn + (side + 1) * Math.PI / 2) * size * 0.55);
                for (int end = -1; end <= 1; end += 2) {
                    Vec3 point = c.add(0.0, end * size * 1.25, 0.0);
                    Vector3f n = f.pose().normal().transform(b.subtract(a).cross(point.subtract(a)).scale(-end).normalize().toVector3f());
                    int colour = pass == 0 ? -1 : WeaponShape.hot(glow, hot);
                    corner(out, f, a, 0.1f, 0.6f, colour, light, n);
                    corner(out, f, b, 0.9f, 0.6f, colour, light, n);
                    corner(out, f, point, 0.55f, 0.05f, colour, light, n);
                    corner(out, f, point, 0.45f, 0.05f, colour, light, n);
                }
            }
        }
    }

    private static void corner(VertexConsumer out, Show.Frame f, Vec3 at, float u, float v, int colour, int light, Vector3f n) {
        Vector3f p = f.pose().pose().transformPosition(at.toVector3f());
        out.addVertex(p.x(), p.y(), p.z(), colour, u, v, OverlayTexture.NO_OVERLAY, light, n.x(), n.y(), n.z());
    }
}
