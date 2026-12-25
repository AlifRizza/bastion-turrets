package dev.bastion.weapon.types;

import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.weapon.Bullets;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.Ricochet;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponModuleItem;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;

/**
 * Reaper Marksman (0.6.5, Mk3 of the Longshot, Large Turret Base): charges and fires one bullet like the Longshot, but
 * where that hits it turns to the healthiest target within turn_radius, and again, {@code turns} times in all (one more per
 * pierce level of a Penetrator), each hit turn_bonus harder up to turn_bonus_max (Ricochet). Every hit pierces armor and
 * marks. A target on its own is hit once: the Railgun stays the boss killer (user 2026-12-24).
 */
public class ReaperWeapon extends SniperWeapon {
    @Override
    public void onFire(FireContext context) {
        StatSheet stats = context.stats();
        WeaponData data = stats.data();
        Round round = Round.of(context);
        DamageSource source = BastionDamageTypes.turretShot(context.level());
        Ricochet.Rule rule = new Ricochet.Rule(Math.round(data.param("turns")) + stats.pierce(), data.param("turn_radius"), data.param("turn_flight_speed"),
                // By the filter even under Overwatch: a player aims the first hit, not whom the bullet picks after it (as unlocked missiles).
                e -> Hitscan.canHit(e) && e instanceof LivingEntity living && !living.isInvulnerable() && context.turret().hits(living, null), (target, at, direction, step) -> round.strike(target,
                () -> Hitscan.damage(target, source, stats.damage() * factor(data, step), at, direction, data.type())));
        Bullets.fire(context, this, 0, List.of(context.direction()), data.param("bullet_speed"), 0, Bullets.validTargets(context, this), (bullet, hit) -> {
            round.strike(hit.getEntity(), () -> Hitscan.damage(bullet, hit, source, stats.damage()));
            Ricochet.launch(context.level(), bullet.id, hit.getEntity(), bullet.direction, rule);
        });
    }

    /** How much harder than the first hit the one after {@code step} turns is. */
    private static float factor(WeaponData data, int step) {
        return 1 + Math.min(data.param("turn_bonus_max"), data.param("turn_bonus") * step);
    }

    /** Targets per bullet, its reach from one to the next, the damage of each hit, then armor, mark and seconds as the Longshot Mk2's. */
    @Override
    public Object[] abilityArgs(WeaponData data) {
        int turns = Math.round(data.param("turns"));
        StringBuilder hits = new StringBuilder(WeaponModuleItem.fmt(data.damage()));
        for (int step = 1; step <= Math.min(turns, 2); step++) hits.append(" / ").append(WeaponModuleItem.fmt(data.damage() * factor(data, step)));
        if (turns > 2) hits.append(turns > 3 ? " … " : " / ").append(WeaponModuleItem.fmt(data.damage() * factor(data, turns)));
        return new Object[]{turns + 1, WeaponModuleItem.fmt(data.param("turn_radius")), hits.toString(), percent(data, "armor_pierce"), percent(data, "mark_bonus"),
                WeaponModuleItem.fmt(data.param("mark_ticks") / 20)};
    }
}
