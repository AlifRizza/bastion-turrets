package dev.bastion.weapon.types;

import dev.bastion.projectile.TurretRocketEntity;
import dev.bastion.registry.BastionEntities;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.targeting.TargetSelector;
import dev.bastion.turret.targeting.LineOfSight;
import dev.bastion.weapon.Ballistics;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.FirePatches;
import dev.bastion.weapon.FireProfile;
import dev.bastion.weapon.ShotReport;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.weapon.WeaponState;
import dev.bastion.weapon.WeaponType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/**
 * Mortar (Large Turret Base, user decision 2026-10-07): lobs a shell on a high arc (45-86 degrees up) at shell_speed,
 * pulled down by gravity, onto targets on the ground; flyers are never targeted. It fires over walls: only the arc
 * itself must be clear. No lead and no homing (user: it shells the spot where the target stood when it fired; a mob that
 * walks on is missed, it is meant for crowds). The shell bursts (damage within blast_radius, valid targets only) and
 * leaves a round fire (FirePatches) that burns everyone standing in it. The Mk2 (0.6.6) fires a volley, shell_interval
 * apart, each shell at another mob of the same crowd (user: more area and more damage).
 */
public class MortarWeapon extends WeaponType {
    /** Ticks between re-checks of the arc to the current target (a check is ~30 ray casts). */
    private static final int ARC_RECHECK = 10;
    /** A volley's shells go to mobs this close to its target, and no two spots are closer than APART; else beside it. */
    private static final double CROWD = 6, APART = 2.5;
    /** Most mobs whose arc it checks for one more shell (~30 ray casts each). */
    private static final int TRIES = 8;

    @Override
    public FireProfile fireProfile() {
        return FireProfile.PROJECTILE;
    }

    @Override
    public boolean canTarget(Entity entity, TurretBaseBlockEntity turret) {
        return grounded(entity) && outsideMinRange(entity, turret);
    }

    /** Walking, swimming or between two steps; never a flyer, which a shell falling from above cannot catch. */
    public static boolean grounded(Entity entity) {
        if (TargetSelector.flyingKind(entity)) return false;
        return entity.onGround() || entity.isInWater() || entity.fallDistance < 2;
    }

    /** The target's feet, when a shell can reach them over a clear arc. */
    @Override
    @Nullable
    public Vec3 sight(TurretBaseBlockEntity turret, LivingEntity target, StatSheet stats) {
        Vec3 feet = target.position();
        Ballistics.Launch launch = Ballistics.solve(turret, stats.data(), feet);
        if (launch == null) return null;
        WeaponState state = turret.weaponState();
        long now = turret.getLevel().getGameTime();
        if (state.arcTarget != target.getId() || now - state.arcCheckedAt >= ARC_RECHECK) {
            state.arcTarget = target.getId();
            state.arcCheckedAt = now;
            state.arcClear = arcClear(turret.getLevel(), launch, stats.data().param("gravity"));
        }
        return state.arcClear ? feet : null;
    }

    /** Points the barrel along the launch that comes down where the target stands now. */
    @Override
    public Vec3 aimPoint(TurretBaseBlockEntity turret, LivingEntity target, Vec3 point, StatSheet stats) {
        Ballistics.Launch launch = Ballistics.solve(turret, stats.data(), point);
        return launch == null ? point : turret.pivot(stats.data()).add(launch.velocity().normalize().scale(8));
    }

    /** Overwatch: yaw toward the spot, elevation from the high arc; no aim inside min_range or past the range. */
    @Override
    @Nullable
    public Vec3 manualAim(TurretBaseBlockEntity turret, Vec3 point, StatSheet stats) {
        WeaponData data = stats.data();
        double distance = point.subtract(turret.pivot(data)).horizontalDistance();
        if (distance > stats.range() || distance < data.params().getOrDefault("min_range", 0f)) return null;
        Ballistics.Launch launch = Ballistics.solve(turret, data, point);
        return launch == null ? null : turret.pivot(data).add(launch.velocity().normalize().scale(8));
    }

    @Override
    public boolean ballistic() {
        return true;
    }

    /** Shells per volley. */
    private static int shells(WeaponData data) {
        return Math.max(1, Math.round(data.params().getOrDefault("shells", 1f)));
    }

    /** Between the shells of a volley shell_interval; the rest of fire_interval after the last. */
    @Override
    public float fireInterval(StatSheet stats, WeaponState state) {
        int shells = shells(stats.data());
        if (shells == 1) return stats.fireInterval();
        float gap = stats.data().param("shell_interval");
        return state.volleySpots.isEmpty() ? Math.max(gap, stats.fireInterval() - gap * (shells - 1)) : gap;
    }

    /** A volley cut short still waits its whole fire_interval, counted from its first shell. */
    @Override
    public boolean ready(StatSheet stats, WeaponState state) {
        return shells(stats.data()) == 1 || !state.volleySpots.isEmpty() || state.reloadTimer <= 0;
    }

    /** A volley cut short (no target, the trigger let go) starts anew with the next. */
    @Override
    public void tick(TurretBaseBlockEntity turret, WeaponState state, StatSheet stats, boolean engaged) {
        if (shells(stats.data()) == 1) return;
        if (state.reloadTimer > 0) state.reloadTimer--;
        if (!engaged && !state.volleySpots.isEmpty()) state.volleySpots.clear();
    }

    /** Radius of its fire, seconds it burns, damage a second, min_range, shells per volley. */
    @Override
    public Object[] abilityArgs(WeaponData data) {
        if (!data.params().containsKey("fire_ticks")) return super.abilityArgs(data); // the others on this arc leave no fire
        return new Object[]{WeaponModuleItem.fmt(radius(data)), WeaponModuleItem.fmt(data.param("fire_ticks") / 20f), WeaponModuleItem.fmt(data.param("burn_damage")),
                WeaponModuleItem.fmt(data.param("min_range")), WeaponModuleItem.fmt(shells(data))};
    }

    /** Radius of its fire. A datapack from before 0.6.6 gives the side of a square instead (patch_size). */
    private static float radius(WeaponData data) {
        return data.params().getOrDefault("patch_radius", data.params().getOrDefault("patch_size", 4f) / 2);
    }

    /** The fire its shells and its storm leave. */
    protected static FirePatches.Patch patch(WeaponData data, boolean ignites) {
        return new FirePatches.Patch(radius(data), Math.round(data.param("fire_ticks")), Math.round(data.param("burn_ticks")), data.param("burn_damage"), ignites);
    }

    /**
     * The launch velocity for this shot: from the real muzzle at the moment of firing (so the barrel's aim tolerance costs
     * no accuracy), at the creature it was fired at, else (Overwatch) the spot under the controller's crosshair.
     */
    protected static Vec3 launchVelocity(FireContext context) {
        return launchVelocity(context, mark(context));
    }

    @Nullable
    private static Vec3 mark(FireContext context) {
        return context.target() != null ? context.target().position() : context.manualPoint();
    }

    private static Vec3 launchVelocity(FireContext context, @Nullable Vec3 to) {
        WeaponData data = context.stats().data();
        double speed = data.param("shell_speed"), gravity = data.param("gravity");
        Vec3 velocity = to != null ? Ballistics.highArc(context.muzzle(), to, speed, gravity) : null;
        return velocity != null ? velocity : context.direction().scale(speed);
    }

    @Override
    public void onFire(FireContext context) {
        StatSheet stats = context.stats();
        WeaponData data = stats.data();
        double gravity = data.param("gravity");
        Vec3 velocity = launchVelocity(context, spot(context));
        double flight = 2 * Math.max(velocity.y, 0.1) / gravity;
        TurretRocketEntity shell = new TurretRocketEntity(BastionEntities.TURRET_MORTAR_SHELL.get(), context.level(), context.turret().getBlockPos(),
                0, stats.damage(), data.param("blast_radius"), data.param("knockback"), (int) flight + 60)
                .ballistic((float) gravity, patch(data, true));
        shell.setPos(context.muzzle());
        shell.launch(velocity);
        context.level().addFreshEntity(shell);
        ShotReport.send(context, this, 0, List.of());
    }

    /**
     * Where this shell comes down: the first of a volley on the target, each of the others on another mob of its crowd, apart
     * from the spots before; with no such mob beside the target, on the ground there. A volley that changes targets goes on at
     * the new one. Keeps the volley's spots until its last.
     */
    @Nullable
    private static Vec3 spot(FireContext context) {
        Vec3 mark = mark(context);
        List<Vec3> spots = context.state().volleySpots;
        int shells = shells(context.stats().data());
        if (mark == null || shells == 1) return mark;
        if (spots.isEmpty()) context.state().reloadTimer = Math.max(1, Math.round(context.stats().fireInterval()));
        Vec3 spot = spots.stream().allMatch(s -> s.distanceToSqr(mark) >= APART * APART) ? mark : next(context, mark, spots);
        spots.add(spot);
        if (spots.size() >= shells) spots.clear();
        return spot;
    }

    private static Vec3 next(FireContext context, Vec3 first, List<Vec3> spots) {
        TurretBaseBlockEntity turret = context.turret();
        // By the filter also under Overwatch: the controller aims the first shell, not whom the others find.
        Vec3 best = context.level().getEntitiesOfClass(LivingEntity.class, new AABB(first, first).inflate(CROWD, 3, CROWD),
                        e -> Hitscan.canHit(e) && turret.hits(e, null) && grounded(e) && outsideMinRange(e, turret)).stream().map(Entity::position)
                .filter(at -> spots.stream().allMatch(s -> s.distanceToSqr(at) >= APART * APART))
                .sorted(Comparator.comparingDouble(at -> at.distanceToSqr(first))).limit(TRIES).filter(at -> reaches(context, at)).findFirst().orElse(null);
        if (best != null) return best;
        Vec3 away = first.subtract(context.muzzle()).multiply(1, 0, 1).normalize();
        int k = spots.size(); // one to the left, one to the right of the line of fire, any more fanned out between them
        Vec3 beside = first.add(away.yRot((float) ((k % 2 == 0 ? -1 : 1) * (Math.PI / 2 + (k - 1) / 2 * 0.9))).scale(APART));
        BlockHitResult ground = context.level().clip(new ClipContext(beside.add(0, 1.2, 0), beside.add(0, -3, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
        return ground.getType() == HitResult.Type.BLOCK && !ground.isInside() && reaches(context, ground.getLocation()) ? ground.getLocation() : first;
    }

    private static boolean reaches(FireContext context, Vec3 at) {
        WeaponData data = context.stats().data();
        double gravity = data.param("gravity");
        Vec3 velocity = Ballistics.highArc(context.muzzle(), at, data.param("shell_speed"), gravity);
        if (velocity == null) return false;
        double ticks = at.subtract(context.muzzle()).horizontalDistance() / Math.max(velocity.horizontalDistance(), 1e-3);
        return arcClear(context.level(), new Ballistics.Launch(context.muzzle(), velocity, ticks), gravity);
    }

    /** Nothing solid on the arc, in steps of two ticks, up to just before it comes down on the target. */
    private static boolean arcClear(Level level, Ballistics.Launch launch, double gravity) {
        Vec3 last = launch.muzzle();
        for (double t = 2; t < launch.ticks() - 1.5; t += 2) {
            Vec3 next = launch.at(t, gravity);
            if (!LineOfSight.clear(level, last, next)) return false;
            last = next;
        }
        return true;
    }
}
