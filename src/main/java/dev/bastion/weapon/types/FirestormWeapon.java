package dev.bastion.weapon.types;

import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.damage.BastionExplosion;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.TurretImpactEvent;
import dev.bastion.projectile.TurretRocketEntity;
import dev.bastion.registry.BastionEntities;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.weapon.Firestorm;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.ShotReport;
import dev.bastion.weapon.Splash;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.weapon.WeaponState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * Cataclysm Firestorm (0.6.6, Mk3 of the Hellfire Mortar, Fortress Turret Base; spec 2026-12-24): one huge shell on the
 * Mortar's high arc into the thickest crowd. Its blast hurts valid targets, and a fire tornado rises out of it (Firestorm)
 * that walks from crowd to crowd. The shell flies over the heads it meets and bursts at the end of its arc or on a block.
 */
public class FirestormWeapon extends MortarWeapon {
    /** Ticks before the next shot at which it picks its crowd anew: the one it just hit may be gone. */
    private static final int REPICK = 60;

    @Override
    public int chargeTicks(StatSheet stats) {
        return Math.round(stats.data().param("charge_ticks"));
    }

    /** The densest crowd first; crowds another storm walks through, or a shell is on its way to, last. */
    @Override
    public List<LivingEntity> rank(TurretBaseBlockEntity turret, List<LivingEntity> candidates, StatSheet stats) {
        double reach = stats.data().param("blast_radius"), seek = stats.data().param("storm_seek"), far = stats.range() * 2 + 4;
        List<Vec3> incoming = turret.getLevel().getEntitiesOfClass(TurretRocketEntity.class, new AABB(turret.getBlockPos()).inflate(far, 128, far),
                shell -> shell.getType() == BastionEntities.TURRET_FIRESTORM_SHELL.get() && shell.dropPoint() != null).stream().map(TurretRocketEntity::dropPoint).toList();
        return ClusterBatteryWeapon.densest(candidates, reach).stream().sorted(Comparator.comparing(e -> // stable: densest first otherwise
                !Firestorm.near(e.level(), e.position(), seek).isEmpty() || incoming.stream().anyMatch(p -> p.distanceToSqr(e.position()) <= seek * seek))).toList();
    }

    @Override
    public void tick(TurretBaseBlockEntity turret, WeaponState state, StatSheet stats, boolean engaged) {
        if (state.reloadTimer > 0 && --state.reloadTimer == 0 && !turret.steering()) turret.retarget();
    }

    @Override
    public void onFire(FireContext context) {
        StatSheet stats = context.stats();
        WeaponData data = stats.data();
        ServerLevel level = context.level();
        double gravity = data.param("gravity");
        Vec3 velocity = launchVelocity(context), mark = context.target() != null ? context.target().position() : context.manualPoint();
        // The end of its arc: on the mark, or a second past the height it left at when there is none.
        int flight = mark == null ? (int) (2 * Math.max(velocity.y, 0.1) / gravity) + 20
                : Math.max(1, (int) Math.ceil(mark.subtract(context.muzzle()).horizontalDistance() / Math.max(velocity.horizontalDistance(), 1e-3)));
        TurretBaseBlockEntity turret = context.turret();
        Predicate<Entity> canHit = ClusterBatteryWeapon.rule(turret);
        // Under Overwatch too the storm hunts by the filter: the controller chose where it lands, not whom it finds.
        Predicate<Entity> prey = e -> Hitscan.canHit(e) && e instanceof LivingEntity living && !living.isInvulnerable() && turret.hits(living, null);
        float scale = stats.damageScale();
        TurretRocketEntity shell = new TurretRocketEntity(BastionEntities.TURRET_FIRESTORM_SHELL.get(), level, context.turret().getBlockPos(), 0, 0, 0, 0, flight);
        shell.cluster((float) gravity, mark, at -> land(level, at, data, scale, canHit, prey, shell.getId()));
        shell.setPos(context.muzzle());
        shell.launch(velocity);
        level.addFreshEntity(shell);
        context.state().reloadTimer = Math.max(1, Math.round(stats.fireInterval()) - REPICK);
        ShotReport.send(context, this, 0, List.of());
    }

    /** Every shot loads anew; the volleys of the Mortar Mk2 do not concern it. */
    @Override
    public boolean ready(StatSheet stats, WeaponState state) {
        return true;
    }

    /** The blast, on {@code canHit}, and the tornado that rises from it, on {@code prey} (public for the GameTests). {@code shell}: its entity id, whose smoke ends here. */
    public static void land(ServerLevel level, Vec3 at, WeaponData data, float scale, Predicate<Entity> canHit, Predicate<Entity> prey, int shell) {
        double radius = data.param("blast_radius");
        DamageSource blast = BastionDamageTypes.of(level, BastionExplosion.TURRET_BLAST);
        for (LivingEntity target : Splash.around(level, at, radius, canHit, null)) {
            Hitscan.damage(target, blast, (float) (data.damage() * scale * (1 - 0.5 * Splash.distance(at, target.getBoundingBox()) / radius)));
        }
        BastionNetwork.sendNear(level, at, new TurretImpactEvent(at, TurretImpactEvent.FIRESTORM_BLAST, (float) radius / 3.5f, Vec3.ZERO, shell));
        Firestorm.start(level, at, rule(data, scale), prey);
    }

    public static Firestorm.Rule rule(WeaponData data, float scale) {
        return new Firestorm.Rule(Math.round(data.param("storm_ticks")), data.param("storm_speed"), data.param("storm_radius"), data.param("storm_seek"),
                Math.round(data.param("storm_pulse_ticks")), data.param("storm_damage") * scale, data.param("throw_height"), patch(data, false));
    }

    /** Damage and radius of the blast, seconds the storm lives, its radius, damage a second, min_range, shells per shot, seconds and damage of its trail. */
    @Override
    public Object[] abilityArgs(WeaponData data) {
        return new Object[]{WeaponModuleItem.fmt(data.damage()), WeaponModuleItem.fmt(data.param("blast_radius")), WeaponModuleItem.fmt(data.param("storm_ticks") / 20f),
                WeaponModuleItem.fmt(data.param("storm_radius")), WeaponModuleItem.fmt(data.param("storm_damage") * 20 / data.param("storm_pulse_ticks")), WeaponModuleItem.fmt(data.param("min_range")),
                WeaponModuleItem.fmt(data.ammoPerShot()), WeaponModuleItem.fmt(data.param("fire_ticks") / 20f), WeaponModuleItem.fmt(data.param("burn_damage"))};
    }
}
