package com.ascension.combat.client.spectacle;

import com.ascension.combat.internal.spectacle.SpectacleContent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/**
 * A speck of gold. Over a dropped legendary it drifts up and goes out. Thrown off by stasis it stops in the air a moment later and hangs there, as
 * everything does while time stands still, and falls when the stasis ends.
 */
final class GiltMote extends TextureSheetParticle {

    private static final int FALL_TICKS = 22;

    /** The entity whose stasis holds this one in the air, or -1. */
    private int heldBy = -1;
    private int fallenFor;

    private GiltMote(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z);
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.gravity = 0.0f;
        this.friction = 0.98f;
        this.hasPhysics = false;
        this.lifetime = 34 + this.random.nextInt(22);
        this.quadSize = 0.035f * (0.7f + 0.7f * this.random.nextFloat());
        pickSprite(sprites);
    }

    static void registerProvider(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(SpectacleContent.GILT_MOTE.get(),
                sprites -> (type, level, x, y, z, dx, dy, dz) -> new GiltMote(level, x, y, z, dx, dy, dz, sprites));
    }

    /** Throws one out of {@code from}, to be stopped in the air by the stasis of this entity. */
    static void held(int entityId, Vec3 from, Vec3 way) {
        if (Minecraft.getInstance().particleEngine.createParticle(SpectacleContent.GILT_MOTE.get(), from.x, from.y, from.z, way.x, way.y, way.z)
                instanceof GiltMote mote) {
            mote.heldBy = entityId;
            mote.friction = 0.72f;
            mote.lifetime = 400;
            mote.quadSize *= 1.25f;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.heldBy >= 0 && !Statues.holds(this.heldBy)) {
            this.gravity = 0.5f;
            this.friction = 0.96f;
            this.hasPhysics = true;
            if (++this.fallenFor > FALL_TICKS) {
                remove();
            }
        }
    }

    @Override
    public float getQuadSize(float partial) {
        // Grows in and shrinks away, so nothing pops into or out of sight.
        float left = this.heldBy >= 0 ? (float) (FALL_TICKS - this.fallenFor) / FALL_TICKS : 1.0f - (this.age + partial) / this.lifetime;
        return this.quadSize * Math.min(1.0f, left * 2.5f) * Math.min(1.0f, (this.age + partial) / 3.0f);
    }

    @Override
    protected int getLightColor(float partial) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }
}
