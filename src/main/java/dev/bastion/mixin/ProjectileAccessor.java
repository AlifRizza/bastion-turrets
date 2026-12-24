package dev.bastion.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.UUID;

/** A projectile's shooter: setOwner(null) does nothing in vanilla, and a deflected one belongs to nobody (Deflector). */
@Mixin(Projectile.class)
public interface ProjectileAccessor {
    @Accessor("ownerUUID")
    void bastion$ownerUUID(@Nullable UUID owner);

    @Accessor("cachedOwner")
    void bastion$cachedOwner(@Nullable Entity owner);
}
