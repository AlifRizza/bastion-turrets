package dev.bastion.weapon.types;

import dev.bastion.turret.Superheat;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.targeting.TargetSelector;
import dev.bastion.weapon.Meltdown;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.weapon.WeaponState;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * Hyperion Plasma Array (0.6.3, Mk3 of the Plasma Repeater, Large Turret Base; spec 2026-12-23): the Repeater's balls at ten
 * a second, and whoever they heat through goes off in a Plasma Meltdown (weapon.Meltdown). It turns from a molten target,
 * which takes no more stacks, to the next one that does, if there is one.
 */
public class HyperionArrayWeapon extends PlasmaRepeaterWeapon {
    /** Ticks between looks for someone better than a molten target. */
    private static final int LOOK_INTERVAL = 5;

    @Override
    protected void heat(StatSheet stats, LivingEntity target, Predicate<Entity> canHit, DamageSource source) {
        super.heat(stats, target, canHit, source);
        Meltdown.check(target, rule(stats), canHit, source);
    }

    private static Meltdown.Rule rule(StatSheet stats) {
        WeaponData data = stats.data();
        return new Meltdown.Rule(data.param("meltdown_damage") * stats.damageScale(), data.param("meltdown_radius"), Math.round(data.param("meltdown_delay")),
                Math.round(data.param("meltdown_spread_stacks")), Math.round(data.param("meltdown_spread_targets")), Math.round(data.param("meltdown_death_stacks")),
                Math.round(data.param("molten_ticks")), Math.round(data.param("superheat_cap")), data.energyColor() & 0xFFFFFF);
    }

    @Override
    public List<LivingEntity> rank(TurretBaseBlockEntity turret, List<LivingEntity> candidates, StatSheet stats) {
        return candidates.stream().sorted(Comparator.comparing(Superheat::molten)).toList(); // stable: otherwise the filter's order
    }

    @Override
    public void tick(TurretBaseBlockEntity turret, WeaponState state, StatSheet stats, boolean engaged) {
        super.tick(turret, state, stats, engaged);
        LivingEntity target = turret.target();
        if (target == null || turret.steering() || !Superheat.molten(target) || turret.getLevel().getGameTime() % LOOK_INTERVAL != 0) return;
        LivingEntity next = TargetSelector.find(turret, stats, this);
        if (next != null && !Superheat.molten(next)) turret.retarget(); // only then: dropping a lone target would cost it its aim
    }

    @Override
    public Object[] abilityArgs(WeaponData data) {
        Object[] heat = super.abilityArgs(data);
        Object[] all = Arrays.copyOf(heat, heat.length + 6);
        String[] own = {fmt(data, "meltdown_damage", 1), fmt(data, "meltdown_radius", 1), fmt(data, "meltdown_spread_stacks", 1),
                fmt(data, "meltdown_spread_targets", 1), fmt(data, "meltdown_death_stacks", 1), fmt(data, "molten_ticks", 20)};
        System.arraycopy(own, 0, all, heat.length, own.length);
        return all;
    }

    private static String fmt(WeaponData data, String param, float per) {
        return WeaponModuleItem.fmt(data.param(param) / per);
    }
}
