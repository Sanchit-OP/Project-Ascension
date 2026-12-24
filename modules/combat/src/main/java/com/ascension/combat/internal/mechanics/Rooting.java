package com.ascension.combat.internal.mechanics;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Neither walks nor jumps for as long as something holds them. Never saved: whoever logs out in the middle of it comes back free. */
public final class Rooting {

    private Rooting() {
    }

    /** @param by who holds them; two may at once, and each lets go of its own */
    public static void set(LivingEntity entity, ResourceLocation by, boolean on) {
        set(entity, Attributes.MOVEMENT_SPEED, by, on);
        set(entity, Attributes.JUMP_STRENGTH, by, on);
    }

    private static void set(LivingEntity entity, Holder<Attribute> what, ResourceLocation by, boolean on) {
        AttributeInstance value = entity.getAttribute(what);
        if (value != null) {
            value.removeModifier(by);
            if (on) {
                value.addTransientModifier(new AttributeModifier(by, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }
}
