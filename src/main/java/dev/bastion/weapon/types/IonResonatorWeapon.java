package dev.bastion.weapon.types;

import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.targeting.TargetSelector;
import dev.bastion.weapon.Bullets;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.FireProfile;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.IonWebs;
import dev.bastion.weapon.ShotReport;
import dev.bastion.weapon.Splash;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.weapon.WeaponState;
import dev.bastion.weapon.WeaponType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * Phased Ion Resonator (0.6.8, Mk3 of the Ion Projector, Large Turret Base; spec 2026-12-25): its sphere sends an ion beam
 * to the first valid target on the line, which jumps on to the foes around that one, through walls, and ties them all into
 * one web (weapon.IonWebs). The tower never turns: the sphere fires in every direction. Runs on FE.
 */
public class IonResonatorWeapon extends WeaponType {
    /** Ticks between looks for someone better than a tied target. */
    private static final int LOOK_INTERVAL = 5;
    /** Blocks above or below the main target that still count as its level. */
    private static final double LEVEL = 3;

    @Override
    public FireProfile fireProfile() {
        return FireProfile.CHARGED;
    }

    @Override
    public int chargeTicks(StatSheet stats) {
        return Math.round(stats.data().param("charge_ticks"));
    }

    @Override
    public boolean outOfAmmo(TurretBaseBlockEntity turret, WeaponState state) {
        return !turret.hasEnergy(cost(turret));
    }

    /** It never turns, but a controller still picks whom the beam goes to. */
    @Override
    public boolean steerable(WeaponData data) {
        return true;
    }

    /** Those in no web yet first: a second Resonator ties others. */
    @Override
    public List<LivingEntity> rank(TurretBaseBlockEntity turret, List<LivingEntity> candidates, StatSheet stats) {
        return candidates.stream().sorted(Comparator.comparing(IonWebs::tied)).toList(); // stable: otherwise the filter's order
    }

    /** Its target in someone's web already: on to one that is free, if there is one. */
    @Override
    public void tick(TurretBaseBlockEntity turret, WeaponState state, StatSheet stats, boolean engaged) {
        LivingEntity target = turret.target();
        if (target == null || turret.steering() || !IonWebs.tied(target) || turret.getLevel().getGameTime() % LOOK_INTERVAL != 0) return;
        LivingEntity next = TargetSelector.find(turret, stats, this);
        if (next != null && !IonWebs.tied(next)) turret.retarget();
    }

    @Override
    public void onFire(FireContext context) {
        TurretBaseBlockEntity turret = context.turret();
        if (!turret.useEnergy(cost(turret))) return;
        ServerLevel level = context.level();
        StatSheet stats = context.stats();
        WeaponData data = stats.data();
        Predicate<Entity> aimed = Bullets.filtered(context, this);
        Vec3 from = context.muzzle(), aim = context.manualPoint();
        if (aim == null && context.target() instanceof LivingEntity target) aim = sight(turret, target, stats);
        if (aim == null) aim = context.target() != null ? context.target().getBoundingBox().getCenter() : from.add(context.direction());
        Vec3 direction = aim.subtract(from).normalize();
        HitResult hit = Hitscan.trace(level, from, direction, stats.range(), aimed);
        ShotReport.send(context, this, 0, List.of(ShotReport.of(level, hit, direction)));
        if (!(hit instanceof EntityHitResult struck) || !(struck.getEntity() instanceof LivingEntity main)) return;
        // By the filter even under Overwatch: a player aims the beam, not whom it jumps on to.
        Predicate<Entity> foe = e -> aimed.test(e) && (e == main || turret.hits((LivingEntity) e, null));

        List<LivingEntity> linked = spread(main, Splash.around(level, main.getBoundingBox().getCenter(), data.param("link_radius"), foe, main), Math.round(data.param("max_links")));
        DamageSource source = BastionDamageTypes.of(level, BastionDamageTypes.TURRET_SHOCK);
        List<LivingEntity> hurt = new ArrayList<>();
        IonWebs.unshared(() -> {
            if (Hitscan.damage(main, source, stats.damage(), struck.getLocation(), direction, data.type(), Hitscan.part(struck)) || stats.damage() <= 0) hurt.add(main);
            float linkDamage = data.param("link_damage") * stats.damageScale();
            for (LivingEntity link : linked) {
                if (Hitscan.damage(link, source, linkDamage) || linkDamage <= 0) hurt.add(link); // refused (a claim mod...): not tied either
            }
            return null;
        });
        IonWebs.tie(level, hurt, rule(stats), foe);
    }

    /**
     * At most {@code most} of {@code foes}, as far apart as they stand: each time the one farthest from {@code main} and all those
     * picked before it (the back of the crowd, then its sides), so the web closes round the crowd. Those in no web yet first, then
     * those on {@code main}'s level: someone in a cave below is farther off than anyone in the crowd. Seen from above, as the web is.
     */
    private static List<LivingEntity> spread(LivingEntity main, List<LivingEntity> foes, int most) {
        List<LivingEntity> left = new ArrayList<>(foes), web = new ArrayList<>(List.of(main));
        while (web.size() <= most && !left.isEmpty()) {
            LivingEntity next = Collections.max(left, Comparator.comparing((LivingEntity e) -> !IonWebs.tied(e)).thenComparing(e -> Math.abs(e.getY() - main.getY()) <= LEVEL)
                    .thenComparingDouble(e -> web.stream().mapToDouble(o -> e.position().subtract(o.position()).horizontalDistanceSqr()).min().orElse(0)));
            left.remove(next);
            web.add(next);
        }
        return web.subList(1, web.size());
    }

    private static IonWebs.Rule rule(StatSheet stats) {
        WeaponData data = stats.data();
        float scale = stats.damageScale();
        return new IonWebs.Rule(Math.round(data.param("web_ticks")), data.param("web_share"), data.param("web_slow"), data.param("zone_damage") * scale,
                Math.round(data.param("zone_interval")), data.param("zone_reach"), data.param("blast_damage") * scale, data.param("blast_radius"),
                Math.round(data.param("stun_ticks")), Math.round(data.param("chain_interval")), data.energyColor() & 0xFFFFFF);
    }

    /** Foes tied at most, percent shared, seconds a web lasts, blast damage and radius, seconds of stun, FE a shot, percent slower. */
    @Override
    public Object[] abilityArgs(WeaponData data) {
        return new Object[]{WeaponModuleItem.fmt(data.param("max_links") + 1), WeaponModuleItem.fmt(100 * data.param("web_share")), WeaponModuleItem.fmt(data.param("web_ticks") / 20),
                WeaponModuleItem.fmt(data.param("blast_damage")), WeaponModuleItem.fmt(data.param("blast_radius")), WeaponModuleItem.fmt(data.param("stun_ticks") / 20),
                String.format(java.util.Locale.ROOT, "%,d", Math.round(data.param("energy_per_shot"))), WeaponModuleItem.fmt(100 * data.param("web_slow"))};
    }

    private static int cost(TurretBaseBlockEntity turret) {
        WeaponData data = turret.inventory().weaponData();
        return data == null ? Integer.MAX_VALUE : Math.round(data.param("energy_per_shot"));
    }
}
