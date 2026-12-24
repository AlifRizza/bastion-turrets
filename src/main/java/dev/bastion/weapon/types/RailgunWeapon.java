package dev.bastion.weapon.types;

import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.damage.BastionExplosion;
import dev.bastion.turret.Fracture;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.weapon.Bullets;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.FireProfile;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.LeadSolver;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.weapon.WeaponState;
import dev.bastion.weapon.WeaponType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;

import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * Railgun (Large Turret Base, user decision 2026-10-07): the anti-boss gun. Each shot takes one Rail Slug and
 * energy_per_shot FE, charges for charge_ticks, then fires a slug at slug_speed blocks per tick (Bullets, led onto
 * moving targets). It ignores armor (turret_rail is in minecraft:bypasses_armor), deals boss_multiplier against
 * forge:bosses, and wherever it lands, a mob or a block, a shockwave throws every valid target within shock_radius
 * outward. It always picks the biggest valid target in range (highest max health) and never aims inside min_range.
 */
public class RailgunWeapon extends WeaponType {
    @Override
    public FireProfile fireProfile() {
        return FireProfile.CHARGED;
    }

    @Override
    public int chargeTicks(StatSheet stats) {
        return Math.round(stats.data().param("charge_ticks"));
    }

    /** Slugs are dear: nothing below the max health set in the turret's GUI is worth one (the slug flies past them, the Rail-Cannon's line hits them all the same). */
    @Override
    public boolean canTarget(Entity entity, TurretBaseBlockEntity turret) {
        return outsideMinRange(entity, turret) && (!(entity instanceof LivingEntity living) || living.getMaxHealth() >= turret.filter().minHealth);
    }

    /** Boss first: the highest max health in range; the GUI priority only breaks ties. */
    @Override
    public Comparator<LivingEntity> targetOrder(Comparator<LivingEntity> byFilter) {
        return Comparator.<LivingEntity>comparingDouble(e -> -e.getMaxHealth()).thenComparing(byFilter);
    }

    @Override
    public Vec3 aimPoint(TurretBaseBlockEntity turret, LivingEntity target, Vec3 point, StatSheet stats) {
        return LeadSolver.lead(turret, target, point, stats, stats.data().param("slug_speed"));
    }

    /** Needs the FE for a shot as well as a slug (the base checks the slug). */
    @Override
    public boolean outOfAmmo(TurretBaseBlockEntity turret, WeaponState state) {
        return !turret.hasEnergy(cost(turret));
    }

    @Override
    public void onFire(FireContext context) {
        if (!context.turret().useEnergy(cost(context.turret()))) return;
        StatSheet stats = context.stats();
        WeaponData data = stats.data();
        Predicate<Entity> around = ClusterBatteryWeapon.rule(context.turret());
        // By itself its slug flies past those under the least max health, on to the one it is for; a controller hits whatever they shoot at.
        Predicate<Entity> valid = context.manualPoint() == null ? Bullets.validTargets(context, this) : around;
        DamageSource rail = BastionDamageTypes.of(context.level(), BastionDamageTypes.TURRET_RAIL);
        float radius = data.param("shock_radius"), knockback = data.param("shock_knockback"), fracture = data.params().getOrDefault("fracture_bonus", 0f);
        int fractureTicks = Math.round(data.params().getOrDefault("fracture_ticks", 0f));
        Bullets.fire(context, this, 0, List.of(context.direction()), data.param("slug_speed"), stats.pierce(), valid, new Bullets.Hit() {
            @Override
            public void hit(Bullets.Bullet bullet, EntityHitResult hit) {
                Entity target = hit.getEntity();
                boolean hurt = Hitscan.damage(bullet, hit, rail, stats.damage() * multiplier(target, data));
                if (hurt && fracture > 0 && target instanceof LivingEntity living) Fracture.apply(living, fracture, fractureTicks);
                BastionExplosion.detonate(context.level(), hit.getLocation(), radius, 0, knockback, around, null);
            }

            @Override
            public void blocked(Bullets.Bullet bullet, Vec3 at) {
                BastionExplosion.detonate(context.level(), at, radius, 0, knockback, around, null);
            }
        });
    }

    /** Bosses, and with giant_health (Mk2, Mk3) everything with more max health than that. */
    public static boolean giant(Entity target, WeaponData data) {
        if (target.getType().is(Tags.EntityTypes.BOSSES)) return true;
        float health = data.params().getOrDefault("giant_health", 0f);
        return health > 0 && target instanceof LivingEntity living && living.getMaxHealth() > health;
    }

    static float multiplier(Entity target, WeaponData data) {
        return giant(target, data) ? multiplier(target instanceof LivingEntity living ? living.getMaxHealth() : 0, data) : 1;
    }

    /** A giant's multiplier: boss_multiplier, for the Rail-Cannon growing by multiplier_step for every multiplier_per_health of max health over giant_health. */
    public static float multiplier(float maxHealth, WeaponData data) {
        float base = data.param("boss_multiplier"), step = data.params().getOrDefault("multiplier_step", 0f), per = data.params().getOrDefault("multiplier_per_health", 0f);
        if (step <= 0 || per <= 0) return base;
        float grown = base + step * Math.max(0, maxHealth - data.params().getOrDefault("giant_health", 0f)) / per;
        return Math.max(base, Math.min(grown, data.params().getOrDefault("max_multiplier", Float.MAX_VALUE)));
    }

    /** Charge in seconds, FE a shot, the giants' multiplier, Fractured in percent and seconds, the max health of a giant. */
    @Override
    public Object[] abilityArgs(WeaponData data) {
        return new Object[]{WeaponModuleItem.fmt(data.param("charge_ticks") / 20), String.format(java.util.Locale.ROOT, "%,d", Math.round(data.param("energy_per_shot"))),
                WeaponModuleItem.fmt(data.param("boss_multiplier")), WeaponModuleItem.fmt(100 * data.params().getOrDefault("fracture_bonus", 0f)),
                WeaponModuleItem.fmt(data.params().getOrDefault("fracture_ticks", 0f) / 20), WeaponModuleItem.fmt(data.params().getOrDefault("giant_health", 0f))};
    }

    static int cost(TurretBaseBlockEntity turret) {
        WeaponData data = turret.inventory().weaponData();
        return data == null ? Integer.MAX_VALUE : Math.round(data.param("energy_per_shot"));
    }
}
