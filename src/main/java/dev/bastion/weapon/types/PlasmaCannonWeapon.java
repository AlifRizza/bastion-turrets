package dev.bastion.weapon.types;

import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.turret.Searing;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.weapon.Bullets;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.FireProfile;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.Implosion;
import dev.bastion.weapon.LeadSolver;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.weapon.WeaponType;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Plasma Cannon Mk1 and Mk2 (Large Turret Base; PLAN "Ion Rifle, Plasma Repeater & Plasma Cannon", spec 2026-12-24):
 * charges, then a big slow plasma ball (orb_speed, led) that stops at the first valid target or block, hurts the target it
 * struck and collapses there: an Implosion pulls every valid target within pull_radius together, then the blast takes them
 * all (blast_damage at the centre, half at the edge) and leaves them seared. The Mk2 also hurts those that run into one
 * another (slam_damage). No line of sight, no knockback, no block damage. Never fires inside min_range.
 */
public class PlasmaCannonWeapon extends WeaponType {
    @Override
    public FireProfile fireProfile() {
        return FireProfile.CHARGED;
    }

    @Override
    public int chargeTicks(StatSheet stats) {
        return Math.round(stats.data().param("charge_ticks"));
    }

    @Override
    public boolean canTarget(Entity entity, TurretBaseBlockEntity turret) {
        return outsideMinRange(entity, turret);
    }

    @Override
    public Vec3 aimPoint(TurretBaseBlockEntity turret, LivingEntity target, Vec3 point, StatSheet stats) {
        return LeadSolver.lead(turret, target, point, stats, stats.data().param("orb_speed"));
    }

    @Override
    public void onFire(FireContext context) {
        launch(context, context.stats().range(), null);
    }

    /**
     * Its ball flies {@code range} blocks at most. It collapses on the first valid target it touches; with {@code setsOff},
     * on the first of those: it hurts anyone else it meets and flies on, and collapses at the end of its range too.
     */
    protected final void launch(FireContext context, double range, @Nullable Predicate<Entity> setsOff) {
        StatSheet stats = context.stats();
        // Both hold after the turret is gone or its module is out: a base often dies just as a crowd is on it.
        Predicate<Entity> canHit = ClusterBatteryWeapon.rule(context.turret());
        Vec3 pivot = context.turret().pivot(stats.data());
        double min = stats.data().param("min_range");
        DamageSource source = BastionDamageTypes.of(context.level(), BastionDamageTypes.TURRET_PLASMA);
        Bullets.fire(context, this, 0, List.of(context.direction()), stats.data().param("orb_speed"), range, setsOff == null ? 0 : Integer.MAX_VALUE / 2, canHit.and(e -> e.distanceToSqr(pivot) >= min * min),
                orb(context.level(), stats.damage(), rule(stats.data(), stats.damageScale(), holds()), canHit, source, after(context, canHit, source), setsOff));
    }

    /** Whether its implosion lifts and holds them. */
    protected boolean holds() {
        return false;
    }

    /** What follows the blast, at its centre. */
    @Nullable
    protected Consumer<Vec3> after(FireContext context, Predicate<Entity> canHit, DamageSource source) {
        return null;
    }

    /** Damage modules scale blast, collisions and searing like the hit. A data pack's cannon from before 0.6.3 has none of the pull: it just bursts. */
    public static Implosion.Rule rule(WeaponData data, float scale, boolean hold) {
        Map<String, Float> params = data.params();
        int color = data.energyColor() & 0xFFFFFF;
        return new Implosion.Rule(params.getOrDefault("pull_radius", 0f), Math.round(params.getOrDefault("pull_ticks", 0f)), hold,
                params.getOrDefault("slam_damage", 0f) * scale, data.param("blast_radius"), data.param("blast_damage") * scale,
                new Searing.Rule(params.getOrDefault("sear_damage", 0f) * scale, Math.round(params.getOrDefault("sear_ticks", 0f)),
                        params.getOrDefault("sear_strips_armor", 0f) > 0, color), color);
    }

    /** What the orb does where it stops: {@code damage} to the target struck, then the implosion (public for the GameTests). */
    public static Bullets.Hit orb(ServerLevel level, float damage, Implosion.Rule rule, Predicate<Entity> canHit, DamageSource source, @Nullable Consumer<Vec3> after) {
        return orb(level, damage, rule, canHit, source, after, null);
    }

    /** {@code setsOff}: see {@link #launch}. */
    private static Bullets.Hit orb(ServerLevel level, float damage, Implosion.Rule rule, Predicate<Entity> canHit, DamageSource source, @Nullable Consumer<Vec3> after, @Nullable Predicate<Entity> setsOff) {
        return new Bullets.Hit() {
            @Override
            public void hit(Bullets.Bullet bullet, EntityHitResult hit) {
                Hitscan.damage(bullet, hit, source, damage);
                if (setsOff != null && !setsOff.test(hit.getEntity())) return;
                bullet.stop();
                Implosion.open(level, hit.getLocation(), Vec3.ZERO, rule, canHit, source, after);
            }

            @Override
            public void expired(Bullets.Bullet bullet, Vec3 at) {
                if (setsOff != null) Implosion.open(level, at, Vec3.ZERO, rule, canHit, source, after);
            }

            @Override
            public void blocked(Bullets.Bullet bullet, Vec3 at) {
                BlockHitResult block = level.clip(new ClipContext(at.subtract(bullet.direction.scale(0.5)), at.add(bullet.direction.scale(0.5)),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
                Direction face = block.getType() == HitResult.Type.MISS ? Direction.UP : block.getDirection();
                Implosion.open(level, at, Vec3.atLowerCornerOf(face.getNormal()), rule, canHit, source, after);
            }
        };
    }

    @Override
    public Object[] abilityArgs(WeaponData data) {
        return new Object[]{WeaponModuleItem.fmt(data.param("blast_damage")), WeaponModuleItem.fmt(data.param("blast_radius")), number(data, "pull_radius", 1),
                number(data, "pull_ticks", 20), number(data, "sear_damage", 1), number(data, "sear_ticks", 20), WeaponModuleItem.fmt(data.param("min_range")),
                number(data, "slam_damage", 1), WeaponModuleItem.fmt(data.ammoPerShot())};
    }

    protected static String number(WeaponData data, String param, float per) {
        return WeaponModuleItem.fmt(data.params().getOrDefault(param, 0f) / per);
    }
}
