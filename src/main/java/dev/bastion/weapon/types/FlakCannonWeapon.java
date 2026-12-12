package dev.bastion.weapon.types;

import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.weapon.Bullets;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.FireProfile;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.LeadSolver;
import dev.bastion.weapon.Splash;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Flak Cannon (0.6.0, Mk3 of the Shotgun, Large Turret Base; spec 2026-11-21 7.3, user 21:39): explosive buckshot. Each shot
 * throws pellets pellets (bullets, led) spread spread degrees; a pellet that meets a mob does damage to it and blows up
 * there, one that meets a block blows up there, one that runs out of range goes out. A blow-up hurts every valid target
 * within blast_radius for blast_damage at the centre, half at the edge (as the Plasma Cannon's): no knockback, no block
 * damage. Damage modules scale the hit and the blast.
 */
public class FlakCannonWeapon extends WeaponType {
    /** One pellet's blow-up: how far it reaches and its damage at the centre (half that at the edge). */
    public record Blast(double radius, float damage) {
    }

    @Override
    public FireProfile fireProfile() {
        return FireProfile.PROJECTILE;
    }

    @Override
    public Vec3 aimPoint(TurretBaseBlockEntity turret, LivingEntity target, Vec3 point, StatSheet stats) {
        return LeadSolver.lead(turret, target, point, stats, stats.data().param("bullet_speed"));
    }

    @Override
    public void onFire(FireContext context) {
        StatSheet stats = context.stats();
        WeaponData data = stats.data();
        RandomSource random = RandomSource.create(context.seed());
        int pellets = Math.round(data.param("pellets"));
        List<Vec3> directions = new ArrayList<>(pellets);
        for (int i = 0; i < pellets; i++) directions.add(Hitscan.spread(context.direction(), stats.spread(), random));
        Blast blast = new Blast(data.param("blast_radius"), data.param("blast_damage") * stats.damageScale());
        Bullets.fire(context, this, 0, directions, data.param("bullet_speed"), stats.pierce(), Bullets.validTargets(context, this),
                pellet(context.level(), stats.damage(), blast, Bullets.filtered(context, this), BastionDamageTypes.turretShot(context.level())));
    }

    /** What one shot's pellets do (public for the GameTests): hit and blow up on a mob, blow up on a block, go out at range. */
    public static Bullets.Hit pellet(ServerLevel level, float damage, Blast blast, Predicate<Entity> canHit, DamageSource source) {
        return new Bullets.Hit() {
            @Override
            public void hit(Bullets.Bullet bullet, EntityHitResult hit) {
                Hitscan.damage(bullet, hit, source, damage);
                explode(level, hit.getLocation(), blast, canHit, source);
            }

            @Override
            public void blocked(Bullets.Bullet bullet, Vec3 at) {
                explode(level, at, blast, canHit, source);
            }
        };
    }

    private static void explode(ServerLevel level, Vec3 at, Blast blast, Predicate<Entity> canHit, DamageSource source) {
        for (LivingEntity target : Splash.around(level, at, blast.radius(), canHit, null)) {
            double falloff = 1 - 0.5 * Splash.distance(at, target.getBoundingBox()) / blast.radius();
            Hitscan.damage(target, source, (float) (blast.damage() * falloff));
        }
    }
}
