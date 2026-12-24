package dev.bastion.weapon.types;

import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.turret.Superheat;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.weapon.Bullets;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.FireProfile;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.LeadSolver;
import dev.bastion.weapon.Splash;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.weapon.WeaponType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Plasma Repeater (PLAN "Ion Rifle, Plasma Repeater & Plasma Cannon"): rapid plasma balls, slow enough to see
 * (bolt_speed), led onto moving targets. Each stops at the first valid target or block and splashes splash_damage on
 * every other valid target within splash_radius. Everyone it hurts gets a stack of Superheated, up to superheat_cap (spec
 * 2026-12-23; the Mk2 stacks higher and slows, superheat_slows). Its hits leave vanilla's hurt cooldown alone
 * (Hitscan.aside). Heats up like the Machine Gun (top-level heat fields). Plasma Cells, ammo_per_shot 0.1.
 */
public class PlasmaRepeaterWeapon extends WeaponType {
    @Override
    public FireProfile fireProfile() {
        return FireProfile.PROJECTILE;
    }

    @Override
    public Vec3 aimPoint(TurretBaseBlockEntity turret, LivingEntity target, Vec3 point, StatSheet stats) {
        return LeadSolver.lead(turret, target, point, stats, stats.data().param("bolt_speed"));
    }

    @Override
    public void onFire(FireContext context) {
        StatSheet stats = context.stats();
        WeaponData data = stats.data();
        Vec3 direction = Hitscan.spread(context.direction(), stats.spread(), RandomSource.create(context.seed()));
        Predicate<Entity> canHit = Bullets.filtered(context, this);
        DamageSource source = BastionDamageTypes.of(context.level(), BastionDamageTypes.TURRET_PLASMA);
        Bullets.fire(context, this, 0, List.of(direction), data.param("bolt_speed"), 0, Bullets.validTargets(context, this),
                bolt(context.level(), stats.damage(), data.param("splash_damage") * stats.damageScale(), data.param("splash_radius"),
                        canHit, source, target -> heat(stats, target, canHit, source)));
    }

    /** What a ball does to everyone it hurt, right after the damage (they may have died of it). */
    protected void heat(StatSheet stats, LivingEntity target, Predicate<Entity> canHit, DamageSource source) {
        Map<String, Float> params = stats.data().params();
        Superheat.add(target, 1, Math.round(params.getOrDefault("superheat_cap", 0f)), params.getOrDefault("superheat_slows", 0f) > 0);
    }

    @Override
    public Object[] abilityArgs(WeaponData data) {
        Superheat.Numbers shared = Superheat.shown();
        return new Object[]{WeaponModuleItem.fmt(data.param("splash_damage")), WeaponModuleItem.fmt(data.param("splash_radius")),
                WeaponModuleItem.fmt(data.params().getOrDefault("superheat_cap", 0f)), percent(shared.armor()), percent(shared.damage()),
                WeaponModuleItem.fmt(shared.ticks() / 20f), shared.slowStacks(), shared.heavySlowStacks(), percent(shared.maxArmorLoss())};
    }

    private static String percent(double share) {
        return WeaponModuleItem.fmt((float) (share * 100));
    }

    /** What a ball does where it lands: {@code damage} to the target struck, {@code splash} to the others in {@code radius}, {@code heat} to all of them. */
    private static Bullets.Hit bolt(ServerLevel level, float damage, float splash, double radius, Predicate<Entity> canHit, DamageSource source,
                                    Consumer<LivingEntity> heat) {
        return new Bullets.Hit() {
            @Override
            public void hit(Bullets.Bullet bullet, EntityHitResult hit) {
                Entity struck = hit.getEntity();
                List<LivingEntity> others = Splash.around(level, hit.getLocation(), radius, canHit, struck); // before the damage: it may set off a chain
                // No heat from a hit something refused (a claim mod, a Wither still spawning); a turret set to 0 damage heats all the same.
                boolean landed = Hitscan.aside(struck, () -> Hitscan.damage(bullet, hit, source, damage)) || damage <= 0;
                if (landed && struck instanceof LivingEntity living) heat.accept(living);
                splash(others);
            }

            @Override
            public void blocked(Bullets.Bullet bullet, Vec3 at) {
                splash(Splash.around(level, at, radius, canHit, null));
            }

            private void splash(List<LivingEntity> targets) {
                for (LivingEntity e : targets) {
                    if (Hitscan.aside(e, () -> Hitscan.damage(e, source, splash)) || splash <= 0) heat.accept(e);
                }
            }
        };
    }
}
