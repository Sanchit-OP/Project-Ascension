package com.ascension.combat.client.spectacle;

import com.ascension.combat.internal.spectacle.SpectacleContent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/** The three small things thorns are made of: light drawn into the bow, embers a branch crumbles to, and chips of dark bark. */
final class ThornParticle extends TextureSheetParticle {

    /** How one kind behaves. An ember dies through its pictures; the others keep the one they were given. */
    private record Kind(int life, float gravity, float drag, float size, boolean lit, boolean solid, boolean fades) {
    }

    private static final Kind LIGHT = new Kind(8, 0.0f, 1.0f, 0.045f, true, false, false);
    private static final Kind EMBER = new Kind(22, 0.45f, 0.94f, 0.06f, true, true, true);
    private static final Kind CHIP = new Kind(26, 0.9f, 0.96f, 0.05f, false, true, false);

    private final Kind kind;
    private final SpriteSet sprites;

    private ThornParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, Kind kind, SpriteSet sprites) {
        super(level, x, y, z);
        this.kind = kind;
        this.sprites = sprites;
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.gravity = kind.gravity();
        this.friction = kind.drag();
        this.hasPhysics = kind.solid();
        this.lifetime = kind == LIGHT ? kind.life() : kind.life() - 6 + this.random.nextInt(13);
        this.quadSize = kind.size() * (0.8f + 0.5f * this.random.nextFloat());
        if (kind == LIGHT && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            this.quadSize *= 0.4f; // it is an arm's length from the eye
        }
        if (kind.fades()) {
            setSpriteFromAge(sprites);
        } else {
            pickSprite(sprites);
        }
    }

    static void registerProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(SpectacleContent.THORN_LIGHT.get(),
                sprites -> (type, level, x, y, z, dx, dy, dz) -> new ThornParticle(level, x, y, z, dx, dy, dz, LIGHT, sprites));
        event.registerSpriteSet(SpectacleContent.THORN_EMBER.get(),
                sprites -> (type, level, x, y, z, dx, dy, dz) -> new ThornParticle(level, x, y, z, dx, dy, dz, EMBER, sprites));
        event.registerSpriteSet(SpectacleContent.THORN_CHIP.get(),
                sprites -> (type, level, x, y, z, dx, dy, dz) -> new ThornParticle(level, x, y, z, dx, dy, dz, CHIP, sprites));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.kind.fades() && !this.removed) {
            setSpriteFromAge(this.sprites);
        }
    }

    @Override
    public float getQuadSize(float partial) {
        // Shrinks away at the end of its life, so nothing pops out of sight.
        float left = 1.0f - (this.age + partial) / this.lifetime;
        return this.quadSize * Math.min(1.0f, left * 3.0f);
    }

    @Override
    protected int getLightColor(float partial) {
        return this.kind.lit() ? LightTexture.FULL_BRIGHT : super.getLightColor(partial);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }
}
