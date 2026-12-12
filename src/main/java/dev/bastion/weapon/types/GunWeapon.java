package dev.bastion.weapon.types;

import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.turret.TurretBaseBlockEntity;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Gun Turret, PLAN 7.1: one accurate bullet per shot (bullet_speed blocks per tick, led onto moving targets).
 * Precision Lock: the first shot after holding the same target for precision_lock_ticks deals x
 * precision_lock_multiplier to the first target it hits, and a headshot on it x headshot_multiplier more.
 */
public class GunWeapon extends WeaponType {
    @Override
    public FireProfile fireProfile() {
        return FireProfile.PROJECTILE;
    }

    /** The head first, unlike the other turrets: Precision Lock pays for headshots. */
    @Nullable
    @Override
    public Vec3 sight(TurretBaseBlockEntity turret, LivingEntity target, StatSheet stats) {
        return TargetSelector.firstVisible(turret, stats, target.getEyePosition(), target.getBoundingBox().getCenter());
    }

    @Override
    public Vec3 aimPoint(TurretBaseBlockEntity turret, LivingEntity target, Vec3 point, StatSheet stats) {
        return LeadSolver.lead(turret, target, point, stats, stats.data().param("bullet_speed"));
    }

    @Override
    public void onFire(FireContext context) {
        WeaponData data = context.stats().data();
        Vec3 direction = Hitscan.spread(context.direction(), context.stats().spread(), RandomSource.create(context.seed()));
        float damage = context.stats().damage();
        boolean lock = context.precisionLock();
        Bullets.fire(context, this, 0, List.of(direction), data.param("bullet_speed"), context.stats().pierce(),
                Bullets.validTargets(context, this), (bullet, hit) -> {
                    // the lock bonus belongs to the target that was locked: the bullet's first
                    float amount = amount(data, damage, lock && bullet.hits == 0, hit);
                    onHit(context, hit, amount);
                    Hitscan.damage(bullet, hit, BastionDamageTypes.turretShot(context.level()), amount);
                });
    }

    /** One bullet's damage on {@code hit}: {@code damage}, x the lock bonus on a locked hit and x more on its headshot. */
    public float amount(WeaponData data, float damage, boolean lockedHit, EntityHitResult hit) {
        if (!lockedHit) return damage;
        return damage * data.param("precision_lock_multiplier") * (isHeadshot(hit) ? data.param("headshot_multiplier") : 1);
    }

    /** Right before a hit of {@code amount} lands (Executioner: its execute flash). */
    protected void onHit(FireContext context, EntityHitResult hit, float amount) {
    }

    /** Top quarter of the target's box counts as the head. */
    static boolean isHeadshot(EntityHitResult hit) {
        AABB box = hit.getEntity().getBoundingBox();
        return hit.getLocation().y >= box.maxY - box.getYsize() * 0.25;
    }
}
