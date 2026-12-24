package dev.bastion.mixin;

import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Whether an arrow is stuck in a block (it keeps some speed there, so its speed does not tell). */
@Mixin(AbstractArrow.class)
public interface ArrowInGroundAccessor {
    @Accessor("inGround")
    boolean bastion$inGround();
}
