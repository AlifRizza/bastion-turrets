package dev.bastion.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The damage of the hit that started an entity's hurt cooldown (Hitscan.aside puts it back). */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    @Accessor("lastHurt")
    float bastion$lastHurt();

    @Accessor("lastHurt")
    void bastion$lastHurt(float amount);
}
