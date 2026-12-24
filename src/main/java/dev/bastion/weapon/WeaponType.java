package dev.bastion.weapon;

import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.targeting.TargetSelector;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/** Per-weapon fire logic, entries of registry bastion:weapon_type (PLAN 4.3). Server side only. */
public abstract class WeaponType {
    /**
     * World position of a point on the weapon model, in model pixels around the pitch pivot (y up, -z forward), as the
     * turret aims now: launcher tube mouths. Model +X renders on the weapon's left (GeckoLib mirrors X), so the
     * right-hand offset is -x.
     */
    public static Vec3 modelPoint(TurretBaseBlockEntity turret, WeaponData data, Vec3 px) {
        return modelPoint(turret, data, px, turret.yaw(), turret.pitch());
    }

    /** As above with the weapon aimed at {@code yaw} and {@code pitch} (turret frame) instead of where it points now. */
    public static Vec3 modelPoint(TurretBaseBlockEntity turret, WeaponData data, Vec3 px, float yaw, float pitch) {
        Vec3 forward = Vec3.directionFromRotation(pitch, yaw);
        Vec3 up = Vec3.directionFromRotation(pitch - 90, yaw);
        Vec3 right = forward.cross(up);
        Vec3 local = right.scale(-px.x / 16).add(up.scale(px.y / 16)).add(forward.scale(-px.z / 16));
        return turret.pivot(data).add(turret.toWorld(local));
    }

    public abstract FireProfile fireProfile();

    /** Performs one shot: raycast(s), damage, and the TurretFireEvent for clients. */
    public abstract void onFire(FireContext context);

    /** Ticks spent in CHARGING before a shot; 0 skips the state. */
    public int chargeTicks(StatSheet stats) {
        return 0;
    }

    /**
     * True when {@code entity} is at least the mounted weapon's min_range from its pivot (the Rocket, Missile, Railgun, Mortar
     * and Plasma Cannon filters). Read live, so a shot still flying after its module was swapped out sees the new weapon:
     * one without min_range counts as 0, never an exception inside the level tick (review 2026-10-10).
     */
    protected static boolean outsideMinRange(Entity entity, TurretBaseBlockEntity turret) {
        WeaponData data = turret.inventory().weaponData();
        if (data == null) return false;
        double min = data.params().getOrDefault("min_range", 0f);
        return entity.distanceToSqr(turret.pivot(data)) >= min * min;
    }

    /** Extra per-weapon target filter on top of the GUI filter. */
    public boolean canTarget(Entity entity, TurretBaseBlockEntity turret) {
        return true;
    }

    /** Called every server tick while the turret is switched off (its switch or redstone) with this weapon mounted. */
    public void switchedOff(TurretBaseBlockEntity turret, WeaponState state, StatSheet stats) {
    }

    /** Called every server tick while the weapon is mounted; {@code engaged} = has a target and ammo. */
    public void tick(TurretBaseBlockEntity turret, WeaponState state, StatSheet stats, boolean engaged) {
    }

    /** True when this shot is fired at a target its hits execute: clients draw the shot red (Executioner). */
    public boolean executeShot(FireContext context) {
        return false;
    }

    /** The numbers its ability line (lang tooltip.bastion.weapon.<item>.ability) fills in, from its data (config changes them). */
    public Object[] abilityArgs(WeaponData data) {
        return new Object[0];
    }

    /**
     * True while the weapon holds its own aim mid-action (Laser Scythe: a sweep): the turret neither aims nor fires, its
     * state shows FIRING, and the weapon turns the barrel itself (TurretBaseBlockEntity#holdAim) from tick().
     */
    public boolean busy(WeaponState state) {
        return false;
    }

    /**
     * True when the time between shots is the reload itself (Rocket Launcher: the next rocket is loaded after the last
     * left), so reload_speed modules shorten the fire interval too.
     */
    public boolean firesAsItReloads() {
        return false;
    }

    /** Order of valid targets, best first; {@code byFilter} is the GUI priority (Railgun: the biggest target first). */
    public Comparator<LivingEntity> targetOrder(Comparator<LivingEntity> byFilter) {
        return byFilter;
    }

    /**
     * The valid candidates in the order to try them, best first, with the turret at hand ({@code candidates} arrive
     * sorted by targetOrder): the Javelin puts the densest cluster first.
     */
    public List<LivingEntity> rank(TurretBaseBlockEntity turret, List<LivingEntity> candidates, StatSheet stats) {
        return candidates;
    }

    /** Ticks until the next shot; Machine Gun shortens it with spin. */
    public float fireInterval(StatSheet stats, WeaponState state) {
        return stats.fireInterval();
    }

    /**
     * Where the turret points for this target: {@code point} is the visible head/body point. Projectile weapons
     * lead it so the shot meets a moving target.
     */
    public Vec3 aimPoint(TurretBaseBlockEntity turret, LivingEntity target, Vec3 point, StatSheet stats) {
        return point;
    }

    /**
     * Overwatch (PLAN "Overwatch Link"): where the barrel points to send a shot at {@code point}, the spot under the
     * controller's crosshair; null when this weapon cannot reach it. Straight-firing weapons point right at it.
     */
    @Nullable
    public Vec3 manualAim(TurretBaseBlockEntity turret, Vec3 point, StatSheet stats) {
        return point;
    }

    /**
     * Overwatch: whether a controller aims it. A weapon that never turns is watch-only (the Tesla Coil fires on its own while
     * watched), unless it comes down on a spot from above (the Thunderhead).
     */
    public boolean steerable(WeaponData data) {
        return data.aim().turnSpeed() > 0;
    }

    /** Weapons that lob shells on an arc (Mortar): the Overwatch view draws their trajectory (Ballistics). */
    public boolean ballistic() {
        return false;
    }

    /** Overwatch: a crosshair on a creature picks its feet, not where the ray meets it (weapons that come down on a spot). */
    public boolean picksFeet() {
        return ballistic();
    }

    /**
     * The point to engage on a target, or null when this weapon cannot engage it from here. Default: head or body
     * within the pitch limits and in line of sight from the muzzle.
     */
    @Nullable
    public Vec3 sight(TurretBaseBlockEntity turret, LivingEntity target, StatSheet stats) {
        return TargetSelector.aimPoint(turret, target, stats);
    }

    /** True when the weapon cannot fire again until refilled; drives the NO_AMMO state for weapons that load ahead (Missile Launcher). */
    public boolean outOfAmmo(TurretBaseBlockEntity turret, WeaponState state) {
        return false;
    }

    /** Whether the weapon may fire this tick (Machine Gun: barrels spun up enough). */
    public boolean ready(StatSheet stats, WeaponState state) {
        return true;
    }

    /**
     * Overwatch: one shot per press while loaded, fire_interval ignored, holding the key fires once (Rocket and Missile
     * Launchers, PLAN "Overwatch: mode, tembak per klik & lock").
     */
    public boolean firesPerClick() {
        return false;
    }

    /** Overwatch, per-press weapons: locks a press-to-lock salvo needs before it launches; 0 when a press fires instead. */
    public int manualLocks(StatSheet stats, WeaponState state) {
        return 0;
    }

    /** Overwatch: whether a fully locked salvo may launch now. */
    public boolean manualSalvoReady(StatSheet stats, WeaponState state) {
        return ready(stats, state);
    }
}
