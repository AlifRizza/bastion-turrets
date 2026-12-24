package dev.bastion.mixin;

import dev.bastion.weapon.Deflector;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A deflected projectile does not even look at whom it must not hurt, so it still meets the wall or the enemy right behind them.
 * (Skipping the hit in ProjectileImpactEvent lets it fly its whole step on, through both.)
 */
@Mixin(Projectile.class)
public abstract class ProjectileMixin {
    @Inject(method = "canHitEntity", at = @At("HEAD"), cancellable = true)
    private void bastion$spare(Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (Deflector.spares((Projectile) (Object) this, target)) cir.setReturnValue(false);
    }
}
