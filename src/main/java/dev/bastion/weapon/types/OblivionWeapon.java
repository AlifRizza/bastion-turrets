package dev.bastion.weapon.types;

import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.damage.BastionExplosion;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.RailBeamEvent;
import dev.bastion.turret.Fracture;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretStun;
import dev.bastion.turret.targeting.TargetSelector;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.ShotReport;
import dev.bastion.weapon.Splash;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.ThroughWalls;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponModuleItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Oblivion Rail-Cannon (0.6.7, Mk3 of the Railgun, Fortress Turret Base): a long charge, then an instant line through
 * everyone on it and through max_solid blocks of wall, which it leaves whole. Giants take a multiplier that grows with their
 * max health, and it finds them behind walls too. Each target: buffs and absorption off, damage (doubled under
 * execute_health), then Fractured, and a giant staggers. The wave round each of them hurts who stands near for shock_damage of the base damage.
 */
public class OblivionWeapon extends RailgunWeapon {
    /** max_solid blocks, and half a one more: a wall of just that many is thicker for a shot a little aslant. 0 = no wall at all. */
    private static double solid(WeaponData data) {
        float most = data.param("max_solid");
        return most > 0 ? most + 0.5 : 0;
    }

    /** Instant: no lead. */
    @Override
    public Vec3 aimPoint(TurretBaseBlockEntity turret, LivingEntity target, Vec3 point, StatSheet stats) {
        return point;
    }

    /** In plain sight, or for a giant through as much wall as the shot goes through. */
    @Override
    @Nullable
    public Vec3 sight(TurretBaseBlockEntity turret, LivingEntity target, StatSheet stats) {
        Vec3 seen = super.sight(turret, target, stats);
        WeaponData data = stats.data();
        if (seen != null || !giant(target, data)) return seen;
        Vec3 pivot = turret.pivot(data);
        for (Vec3 point : List.of(target.getBoundingBox().getCenter(), target.getEyePosition())) {
            Vec3 way = point.subtract(pivot);
            float elevation = TargetSelector.elevation(turret.toLocal(way));
            if (elevation < data.aim().minPitch() || elevation > data.aim().maxPitch()) continue;
            Vec3 muzzle = pivot.add(way.normalize().scale(Math.min(data.aim().muzzleLength(), way.length())));
            if (ThroughWalls.reaches(turret.getLevel(), muzzle, point, solid(data))) return point;
        }
        return null;
    }

    @Override
    public void onFire(FireContext context) {
        if (!context.turret().useEnergy(cost(context.turret()))) return;
        ServerLevel level = context.level();
        StatSheet stats = context.stats();
        WeaponData data = stats.data();
        Predicate<Entity> valid = ClusterBatteryWeapon.rule(context.turret()); // everyone on the line, inside min_range too: that is for aiming
        ThroughWalls.Result shot = ThroughWalls.trace(level, context.muzzle(), context.direction(), stats.range(), solid(data), valid);
        DamageSource rail = BastionDamageTypes.of(level, BastionDamageTypes.TURRET_RAIL);
        // An Overwatch controller sees whom they shoot, but not past the first wall: there the turret's own filter decides.
        double seen = shot.holes().isEmpty() ? Double.MAX_VALUE : context.muzzle().distanceToSqr(shot.holes().get(0));
        Predicate<Entity> unseen = e -> valid.test(e) && context.turret().hits((LivingEntity) e, null);
        List<Vec3> struck = new ArrayList<>();
        for (Hitscan.Hit hit : shot.hits()) {
            Predicate<Entity> rule = context.muzzle().distanceToSqr(hit.getLocation()) < seen ? valid : unseen;
            if (!(hit.getEntity() instanceof LivingEntity target) || !rule.test(target)) continue;
            strike(context, target, hit, rail, unseen); // the wave goes through walls too: it pushes the turret's foes only
            struck.add(hit.getLocation());
        }
        // The wave bursts from everyone it went through: whoever stands near, off the line, takes a share of the base damage, once.
        Set<Entity> hurt = new HashSet<>();
        for (Hitscan.Hit hit : shot.hits()) hurt.add(hit.getEntity());
        float wave = stats.damage() * data.params().getOrDefault("shock_damage", 0f);
        for (Vec3 at : struck) for (LivingEntity near : Splash.around(level, at, data.param("shock_radius"), unseen, null)) {
            if (hurt.add(near)) Hitscan.damage(near, rail, wave);
        }
        ShotReport.send(context, this, 0, List.of());
        BastionNetwork.sendAlong(level, context.muzzle(), shot.end(), new RailBeamEvent(context.muzzle(), shot.end(), shot.holes(), struck));
    }

    private void strike(FireContext context, LivingEntity target, Hitscan.Hit hit, DamageSource rail, Predicate<Entity> pushed) {
        WeaponData data = context.stats().data();
        boolean execute = target.getHealth() < data.param("execute_health") * target.getMaxHealth();
        for (MobEffectInstance effect : List.copyOf(target.getActiveEffects())) if (effect.getEffect().isBeneficial()) target.removeEffect(effect.getEffect());
        target.setAbsorptionAmount(0);
        float damage = context.stats().damage() * multiplier(target, data) * (execute ? data.param("execute_multiplier") : 1);
        boolean hurt = Hitscan.damage(target, rail, damage, hit.getLocation(), context.direction(), data.type(), hit.part);
        if (hurt && target.isAlive()) {
            Fracture.apply(target, data.param("fracture_bonus"), Math.round(data.param("fracture_ticks")));
            if (giant(target, data)) TurretStun.stagger(target, Math.round(data.param("stagger_ticks")), Math.round(data.param("stagger_immune_ticks")), data.energyColor());
        }
        BastionExplosion.detonate(context.level(), hit.getLocation(), data.param("shock_radius"), 0, data.param("shock_knockback"),
                e -> e != target && !e.getType().is(Tags.EntityTypes.BOSSES) && pushed.test(e), null);
    }

    /** Charge in seconds, FE and slugs a shot, a giant's multiplier and what it grows by for how much max health, blocks of wall, execute in percent, stagger seconds, Fractured in percent and seconds, a giant's max health, the wave's damage in percent and its reach. */
    @Override
    public Object[] abilityArgs(WeaponData data) {
        return new Object[]{WeaponModuleItem.fmt(data.param("charge_ticks") / 20), String.format(java.util.Locale.ROOT, "%,d", Math.round(data.param("energy_per_shot"))),
                WeaponModuleItem.fmt(data.ammoPerShot()), WeaponModuleItem.fmt(data.param("boss_multiplier")), WeaponModuleItem.fmt(data.param("multiplier_step")),
                WeaponModuleItem.fmt(data.param("multiplier_per_health")), WeaponModuleItem.fmt(data.param("max_solid")), WeaponModuleItem.fmt(100 * data.param("execute_health")),
                WeaponModuleItem.fmt(data.param("stagger_ticks") / 20), WeaponModuleItem.fmt(100 * data.param("fracture_bonus")), WeaponModuleItem.fmt(data.param("fracture_ticks") / 20),
                WeaponModuleItem.fmt(data.param("giant_health")), WeaponModuleItem.fmt(100 * data.params().getOrDefault("shock_damage", 0f)), WeaponModuleItem.fmt(data.param("shock_radius"))};
    }
}
