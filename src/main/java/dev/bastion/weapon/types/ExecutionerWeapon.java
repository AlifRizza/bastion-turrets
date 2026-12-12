package dev.bastion.weapon.types;

import dev.bastion.network.BastionNetwork;
import dev.bastion.network.TurretImpactEvent;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponModuleItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Executioner (0.6.0, Mk3 of the Gun Turret, Large Turret Base; spec 2026-11-22 "jalur Gun Turret", user 19:17-19:20): the
 * Gun's accurate led bullet, head first, with its Precision Lock and headshot, and Execute: a hit on a target under
 * execute_threshold of its max health (at the moment the bullet meets it) deals x execute_multiplier, stacked with the lock
 * and the headshot, bosses too. Each target a piercing bullet meets is judged on its own health; a multipart mob's part
 * stands for its parent (Hitscan lists the parent). Numbers in executioner.json.
 */
public class ExecutionerWeapon extends GunWeapon {
    /** True when a hit on {@code target} now executes: a living target under the threshold share of its max health. */
    public static boolean executes(Entity target, WeaponData data) {
        // the ratio, not health < threshold * max: 0.3f * 100 is 30.000002, which executed a target at exactly 30%
        return target instanceof LivingEntity living && living.getHealth() / living.getMaxHealth() < data.param("execute_threshold");
    }

    @Override
    public float amount(WeaponData data, float damage, boolean lockedHit, EntityHitResult hit) {
        float amount = super.amount(data, damage, lockedHit, hit);
        return executes(hit.getEntity(), data) ? amount * data.param("execute_multiplier") : amount;
    }

    /** True when a hit of {@code amount} on {@code target} shows the x3: it executes and the multiplier raised a real hit. */
    public static boolean signals(Entity target, WeaponData data, float amount) {
        return amount > 0 && data.param("execute_multiplier") > 1 && executes(target, data);
    }

    /**
     * Clients near the hit see and hear that x3 landed (ClientPacketHandler#turretImpact, EXECUTE); not for a hit the
     * multiplier did not raise (a config multiplier of 1 or less, a damage of 0).
     */
    @Override
    protected void onHit(FireContext context, EntityHitResult hit, float amount) {
        if (!signals(hit.getEntity(), context.stats().data(), amount)) return;
        BastionNetwork.sendNear(context.level(), hit.getLocation(),
                new TurretImpactEvent(hit.getLocation(), TurretImpactEvent.EXECUTE, 1f, Vec3.ZERO, hit.getEntity().getId()));
    }

    /**
     * Amber bullets turn red when fired at a target under the threshold (user 2026-11-29). shortcut: the aimed target's
     * health at firing; a hit on another mob or a heal in flight can differ (the burst on the hit tells the truth),
     * colour each bullet from its BulletImpact if players notice.
     */
    @Override
    public boolean executeShot(FireContext context) {
        return context.target() != null && signals(context.target(), context.stats().data(), context.stats().damage());
    }

    /** The threshold in percent and the multiplier ("under 30% health ... x3"). */
    @Override
    public Object[] abilityArgs(WeaponData data) {
        return new Object[]{Integer.toString(Math.round(data.param("execute_threshold") * 100)), WeaponModuleItem.fmt(data.param("execute_multiplier"))};
    }
}
