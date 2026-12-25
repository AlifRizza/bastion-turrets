package dev.bastion.damage;

import dev.bastion.Bastion;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.Level;

/** Damage types defined in data/bastion/damage_type. */
public final class BastionDamageTypes {
    public static final ResourceKey<DamageType> TURRET_SHOT = ResourceKey.create(Registries.DAMAGE_TYPE, Bastion.id("turret_shot"));
    public static final ResourceKey<DamageType> TURRET_LASER = ResourceKey.create(Registries.DAMAGE_TYPE, Bastion.id("turret_laser"));
    /** Railgun slugs; in minecraft:bypasses_armor (the anti-boss gun ignores armor). */
    public static final ResourceKey<DamageType> TURRET_RAIL = ResourceKey.create(Registries.DAMAGE_TYPE, Bastion.id("turret_rail"));
    public static final ResourceKey<DamageType> TURRET_SHOCK = ResourceKey.create(Registries.DAMAGE_TYPE, Bastion.id("turret_shock"));
    /** Flamethrower hits and the burning they leave; both in minecraft:is_fire, so fire-immune mobs and Fire Resistance ignore them. */
    public static final ResourceKey<DamageType> TURRET_FLAME = ResourceKey.create(Registries.DAMAGE_TYPE, Bastion.id("turret_flame"));
    public static final ResourceKey<DamageType> TURRET_BURN = ResourceKey.create(Registries.DAMAGE_TYPE, Bastion.id("turret_burn"));
    /** Plasma Repeater and Plasma Cannon; not in is_fire, so fire-immune mobs still take it. */
    public static final ResourceKey<DamageType> TURRET_PLASMA = ResourceKey.create(Registries.DAMAGE_TYPE, Bastion.id("turret_plasma"));

    /** Ionized Searing (turret.Searing); in minecraft:bypasses_armor, not a fire. */
    public static final ResourceKey<DamageType> TURRET_SEAR = ResourceKey.create(Registries.DAMAGE_TYPE, Bastion.id("turret_sear"));
    /** What a foe tied into an ion web takes of another one's wounds (weapon.IonWebs); in minecraft:bypasses_armor: the armor of the one struck has had its say. */
    public static final ResourceKey<DamageType> TURRET_RESONANCE = ResourceKey.create(Registries.DAMAGE_TYPE, Bastion.id("turret_resonance"));

    private BastionDamageTypes() {
    }

    public static DamageSource turretShot(Level level) {
        return of(level, TURRET_SHOT);
    }

    public static DamageSource of(Level level, ResourceKey<DamageType> type) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type));
    }
}
