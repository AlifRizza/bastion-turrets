package dev.bastion.weapon.types;

import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.turret.HuntersMark;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.weapon.Bullets;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.FireProfile;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.LeadSolver;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.weapon.WeaponType;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Sniper Turret: holds aim for charge_ticks (laser sight on the client), then one heavy, fast bullet (bullet_speed,
 * led onto moving targets) that passes through base_pierce extra targets (Penetrator modules add more). No spread,
 * long range, slow cycle. The Mk2 (0.6.5) is the same weapon with armor_pierce and mark_* set: its rounds ignore part of
 * the armor and leave a Hunter's Mark on whoever survives.
 */
public class SniperWeapon extends WeaponType {
    @Override
    public FireProfile fireProfile() {
        return FireProfile.CHARGED;
    }

    @Override
    public int chargeTicks(StatSheet stats) {
        return Math.round(stats.data().param("charge_ticks"));
    }

    @Override
    public Vec3 aimPoint(TurretBaseBlockEntity turret, LivingEntity target, Vec3 point, StatSheet stats) {
        return LeadSolver.lead(turret, target, point, stats, stats.data().param("bullet_speed"));
    }

    @Override
    public void onFire(FireContext context) {
        StatSheet stats = context.stats();
        int pierce = stats.pierce() + Math.round(stats.data().param("base_pierce"));
        float damage = stats.damage();
        Round round = Round.of(context);
        Bullets.fire(context, this, 0, List.of(context.direction()), stats.data().param("bullet_speed"), pierce, Bullets.validTargets(context, this),
                (bullet, hit) -> round.strike(hit.getEntity(), () -> Hitscan.damage(bullet, hit, BastionDamageTypes.turretShot(context.level()), damage)));
    }

    /** Targets per round, share of the armor ignored, the mark's bonus (both in percent) and its seconds. */
    @Override
    public Object[] abilityArgs(WeaponData data) {
        return new Object[]{1 + Math.round(data.params().getOrDefault("base_pierce", 0f)), percent(data, "armor_pierce"), percent(data, "mark_bonus"),
                WeaponModuleItem.fmt(data.params().getOrDefault("mark_ticks", 0f) / 20)};
    }

    protected static String percent(WeaponData data, String param) {
        return WeaponModuleItem.fmt(data.params().getOrDefault(param, 0f) * 100);
    }

    /** What a round does besides its damage, fixed when it is fired. */
    protected record Round(GlobalPos marker, float armorPierce, float markBonus, int markTicks) {
        private static final UUID PIERCED = UUID.fromString("5d3c1a7e-0f42-4b8c-9a6d-31e7c2b90f54");

        static Round of(FireContext context) {
            Map<String, Float> params = context.stats().data().params();
            return new Round(GlobalPos.of(context.level().dimension(), context.turret().getBlockPos()), params.getOrDefault("armor_pierce", 0f),
                    params.getOrDefault("mark_bonus", 0f), Math.round(params.getOrDefault("mark_ticks", 0f)));
        }

        /** Deals {@code damage} to {@code target} through part of its armor, then marks it if it was hurt and lives. */
        boolean strike(Entity target, BooleanSupplier damage) {
            boolean hurt = HuntersMark.from(marker, () -> pierced(target, damage));
            if (hurt && target instanceof LivingEntity living && living.isAlive()) HuntersMark.mark(living, marker, markBonus, markTicks);
            return hurt;
        }

        /** The armor it has left after everything else (Superheated) counts armorPierce less, for this one hit. */
        private boolean pierced(Entity target, BooleanSupplier damage) {
            AttributeInstance armor = armorPierce > 0 && target instanceof LivingEntity living ? living.getAttribute(Attributes.ARMOR) : null;
            if (armor == null) return damage.getAsBoolean();
            armor.removeModifier(PIERCED);
            armor.addTransientModifier(new AttributeModifier(PIERCED, "Bastion armor pierce", -Math.min(1, armorPierce), AttributeModifier.Operation.MULTIPLY_TOTAL));
            try {
                return damage.getAsBoolean();
            } finally {
                armor.removeModifier(PIERCED);
            }
        }
    }
}
