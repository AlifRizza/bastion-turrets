package dev.bastion.weapon.types;

import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.targeting.TargetFilter;
import dev.bastion.turret.targeting.TargetSelector;
import dev.bastion.weapon.Bullets;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.FireProfile;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.LeadSolver;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Anti-Air Turret (0.6.0, Large Turret Base; spec 2026-11-21 7.8, user 21:31): shoots flying mobs only, heavy bullets (led,
 * bullet_speed) from four barrels in turn. Flying = in the air (not on the ground, not in water) and a flying kind
 * (TargetSelector.flyingKind: the Mortar's list, the Wither included), or a player gliding on an elytra or flying in
 * creative. A blaze on a floor, a bee on a flower, a zombie in
 * mid-jump: not targets. The turret's own filter still applies on top.
 */
public class AntiAirWeapon extends WeaponType {
    /** The four barrel tips (muzzle_0..3), fired in turn. */
    private static final int MUZZLES = 4;

    /** In the air and of a flying kind (see the class comment). */
    public static boolean flying(Entity entity) {
        if (entity.onGround() || entity.isInWater()) return false;
        if (entity instanceof Player player) return player.isFallFlying() || player.getAbilities().flying;
        return TargetSelector.flyingKind(entity);
    }

    @Override
    public FireProfile fireProfile() {
        return FireProfile.PROJECTILE;
    }

    /**
     * A target dummy (TargetFilter.ALWAYS_TARGETED) counts only once it hangs high up: its feet at least dummy_min_height
     * above the turret's pivot (user 2026-12-12: DPS of an Anti-Air on the dummy, but never at a dummy on the ground).
     */
    public static boolean highEnough(double feetY, double pivotY, WeaponData data) {
        // A weapon without the param (another module swapped in while a bullet still flies) never counts it: no exception in the level tick.
        return feetY - pivotY >= data.params().getOrDefault("dummy_min_height", Float.POSITIVE_INFINITY);
    }

    public static boolean dummyHighUp(Entity entity, TurretBaseBlockEntity turret, @Nullable WeaponData data) {
        return data != null && entity.getType().is(TargetFilter.ALWAYS_TARGETED) && highEnough(entity.getY(), turret.pivot(data).y, data);
    }

    @Override
    public boolean canTarget(Entity entity, TurretBaseBlockEntity turret) {
        return flying(entity) || dummyHighUp(entity, turret, turret.inventory().weaponData());
    }

    @Override
    public Vec3 aimPoint(TurretBaseBlockEntity turret, LivingEntity target, Vec3 point, StatSheet stats) {
        return LeadSolver.lead(turret, target, point, stats, stats.data().param("bullet_speed"));
    }

    @Override
    public void onFire(FireContext context) {
        context.state().muzzle = (context.state().muzzle + 1) % MUZZLES;
        shoot(context, context.state().muzzle);
    }

    /** One heavy bullet from barrel tip {@code muzzle} along the context's direction, spread applied. */
    protected void shoot(FireContext context, int muzzle) {
        WeaponData data = context.stats().data();
        Vec3 direction = Hitscan.spread(context.direction(), context.stats().spread(), RandomSource.create(context.seed()));
        float damage = context.stats().damage();
        Bullets.fire(context, this, muzzle, List.of(direction), data.param("bullet_speed"), context.stats().pierce(),
                Bullets.validTargets(context, this),
                (bullet, hit) -> Hitscan.damage(bullet, hit, BastionDamageTypes.turretShot(context.level()), damage));
    }
}