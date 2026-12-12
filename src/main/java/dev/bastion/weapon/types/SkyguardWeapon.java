package dev.bastion.weapon.types;

import dev.bastion.network.BastionNetwork;
import dev.bastion.network.PodSync;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretState;
import dev.bastion.turret.targeting.LineOfSight;
import dev.bastion.turret.targeting.TargetSelector;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.LeadSolver;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.weapon.WeaponState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Skyguard (0.6.0, Mk3 of the Anti-Air, Fortress Turret Base; spec 2026-12-12, user "A", remodelled "3 ubah model"): three
 * cannon pods on posts at the deck's corners, out of each other's barrel reach and above the radar, so each turns all the
 * way round (user "3 pod semua"; facing the radar it keeps its barrels at or over the horizon, lowest()), aim and fire on their own at up to three flyers
 * (the Anti-Air's targets: flying, or a target dummy high up). Each pod takes the target it turns to least; a pod left
 * over joins the one it reaches with the least turn (user "ikut menembak target yang sama"). Targets are split again every
 * RETARGET ticks and the moment a pod's target is gone or out of reach. A pod sees from its own barrel
 * (a wall in front of it hides a flyer the radar still sees). Each pod fires one heavy bullet every fire_interval from its
 * two barrels in turn (muzzle 2i, 2i + 1), once on its aim for aim_lock_ticks, paying ammo and heat per shot (payShot). The
 * pods work from tick(), so the turret neither aims nor fires itself while they do (busy); the radar turns to the turret's
 * own target (what Jade and the Control Hub name) when a pod holds it, else to the first pod's. Under Overwatch every pod
 * that can reach the crosshair aims there and fires while the trigger is held.
 */
public class SkyguardWeapon extends AntiAirWeapon {
    public static final int PODS = 3;
    /** Each pod's elevation pivot (bone pod_pitch_i of skyguard_turret.geo.json), model pixels x, y, z. */
    private static final double[][] POD_PX = {{-14.72, 22.0, -8.5}, {14.72, 22.0, -8.5}, {0, 22.0, 17.0}};
    /** Blocks from a pod's pivot out to its barrels' mouths (the muzzle brakes' fronts in the geo). */
    public static final double POD_MUZZLE = 18.5 / 16;
    /** Degrees off rest (outward) past which a pod faces the radar in the middle: its barrels clear the radar only at or over the horizon (geo sweep). */
    private static final float RADAR_FACING = 150;
    private static final int RETARGET = 10, SYNC_TICKS = 2, RESYNC_TICKS = 40;
    private static final float SYNC_STEP = 0.5f;

    /** World position of pod {@code pod}'s pivot (model X is mirrored, as in WeaponType#modelPoint; the pods do not turn with the radar). */
    public static Vec3 podPivot(TurretBaseBlockEntity turret, int pod) {
        double[] px = POD_PX[pod];
        return turret.modelToWorld(-px[0] / 16, TurretBaseBlockEntity.BASE_HEIGHT + px[1] / 16, px[2] / 16);
    }

    /** Pod {@code pod}'s yaw at rest: facing outward, away from the middle (the Fortress stands on floors only). */
    public static float restYaw(int pod) {
        return TargetSelector.yaw(new Vec3(-POD_PX[pod][0], 0, POD_PX[pod][2]));
    }

    /** The lowest elevation pod {@code pod} may take facing {@code yaw}: the horizon while it faces the radar, else min_pitch. */
    public static float lowest(int pod, float yaw, WeaponData data) {
        float min = data.aim().minPitch();
        return Math.abs(Mth.wrapDegrees(yaw - restYaw(pod))) > RADAR_FACING ? Math.max(0, min) : min;
    }

    /** Whether pod {@code pod} can aim at {@code point}: inside its pitch limits (lowest() on that bearing). */
    public static boolean reaches(TurretBaseBlockEntity turret, int pod, Vec3 point, WeaponData data) {
        Vec3 to = point.subtract(podPivot(turret, pod));
        float up = TargetSelector.elevation(to);
        return up >= lowest(pod, TargetSelector.yaw(to), data) && up <= data.aim().maxPitch();
    }

    @Override
    public boolean ready(StatSheet stats, WeaponState state) {
        return false; // the pods fire from tick(); the turret never fires the weapon itself
    }

    @Override
    public void onFire(FireContext context) {
    }

    @Override
    public boolean busy(WeaponState state) {
        return state.podsEngaged;
    }

    /** Pods, and the most one flyer takes a second with every pod on it. */
    @Override
    public Object[] abilityArgs(WeaponData data) {
        return new Object[]{Integer.toString(PODS), WeaponModuleItem.fmt(data.damage() * PODS * 20 / data.fireInterval())};
    }

    @Override
    public void switchedOff(TurretBaseBlockEntity turret, WeaponState state, StatSheet stats) {
        if (!(turret.getLevel() instanceof ServerLevel level)) return;
        place(state, stats.data());
        rest(state, stats);
        sync(level, turret, state, stats.data());
    }

    @Override
    public void tick(TurretBaseBlockEntity turret, WeaponState state, StatSheet stats, boolean engaged) {
        if (!(turret.getLevel() instanceof ServerLevel level)) return;
        WeaponData data = stats.data();
        place(state, data);
        for (int i = 0; i < PODS; i++) state.podCooldown[i] = Math.max(state.podCooldown[i] - 1, -1);
        if (turret.steering()) steer(level, turret, state, stats, engaged);
        else if (engaged) fight(level, turret, state, stats);
        else rest(state, stats);
        sync(level, turret, state, data);
    }

    /**
     * A fresh Skyguard's pods start at rest (WeaponState starts every pod at yaw 0), and clients hear so at once (NaN: the
     * next sync() sends), since one Skyguard swapped for another keeps the client's last aim otherwise.
     */
    private static void place(WeaponState state, WeaponData data) {
        if (state.podsPlaced) return;
        state.podsPlaced = true;
        for (int i = 0; i < PODS; i++) {
            state.podYaw[i] = restYaw(i);
            state.podPitch[i] = -data.aim().rest();
        }
        state.podSentYaw[0] = Float.NaN;
    }

    private static void rest(WeaponState state, StatSheet stats) {
        state.podsEngaged = false;
        state.podsRetarget = 0; // the next fight splits its targets at once
        for (int i = 0; i < PODS; i++) {
            state.podTarget[i] = -1;
            state.podLock[i] = 0;
            turn(state, i, restYaw(i), -stats.data().aim().rest(), stats);
        }
    }

    private void fight(ServerLevel level, TurretBaseBlockEntity turret, WeaponState state, StatSheet stats) {
        LivingEntity[] targets = new LivingEntity[PODS];
        Vec3[] sights = new Vec3[PODS];
        boolean lost = false;
        for (int i = 0; i < PODS; i++) {
            if (state.podTarget[i] == -1) continue;
            Entity entity = level.getEntity(state.podTarget[i]);
            sights[i] = entity instanceof LivingEntity living && living.isAlive() && TargetSelector.isCandidate(turret, living, stats, this)
                    ? sightFor(level, turret, stats, i, living) : null;
            targets[i] = sights[i] == null ? null : (LivingEntity) entity;
            lost |= targets[i] == null;
        }
        if (lost || --state.podsRetarget <= 0) {
            state.podsRetarget = RETARGET;
            split(level, turret, state, stats, targets, sights);
        }
        WeaponData data = stats.data();
        double accuracy = Math.min(1, data.param("lead_accuracy") + turret.inventory().modifierEffect().leadAccuracy());
        Vec3 radar = null;
        state.podsEngaged = false;
        for (int i = 0; i < PODS; i++) {
            LivingEntity target = targets[i];
            state.podTarget[i] = target == null ? -1 : target.getId();
            if (target == null) {
                state.podLock[i] = 0;
                turn(state, i, restYaw(i), -data.aim().rest(), stats);
                continue;
            }
            state.podsEngaged = true;
            if (radar == null || target == turret.target()) radar = sights[i];
            Vec3 aim = LeadSolver.intercept(podPivot(turret, i), sights[i], LeadSolver.velocity(target), data.param("bullet_speed"), accuracy);
            aimAndFire(level, turret, state, stats, i, aim, target, null, true);
        }
        if (radar != null) radar(turret, stats, radar);
    }

    /**
     * Where pod {@code pod} shoots {@code target} (the turret's aim point on it), or null when it cannot: out of its pitch
     * limits, or hidden from its own barrel (a wall in front of the pod the radar sees over).
     */
    @Nullable
    private Vec3 sightFor(ServerLevel level, TurretBaseBlockEntity turret, StatSheet stats, int pod, LivingEntity target) {
        Vec3 point = sight(turret, target, stats);
        if (point == null || !reaches(turret, pod, point, stats.data())) return null;
        Vec3 pivot = podPivot(turret, pod);
        return LineOfSight.clear(level, pivot.add(point.subtract(pivot).normalize().scale(POD_MUZZLE)), point) ? point : null;
    }

    /**
     * Up to twice as many targets as pods (the filter's order): each to the free pod that turns to it least, so a pod that
     * cannot reach the first three may take a fourth before doubling up; at most PODS different targets. Then each pod still
     * free to whichever of them it turns to least, if any (user "ikut").
     */
    private void split(ServerLevel level, TurretBaseBlockEntity turret, WeaponState state, StatSheet stats, LivingEntity[] targets, Vec3[] sights) {
        List<LivingEntity> found = TargetSelector.findAll(turret, stats, this, PODS * 2);
        Vec3[][] seen = new Vec3[PODS][found.size()];
        for (int i = 0; i < PODS; i++) for (int t = 0; t < found.size(); t++) seen[i][t] = sightFor(level, turret, stats, i, found.get(t));
        java.util.Arrays.fill(targets, null);
        for (int t = 0; t < found.size(); t++) {
            int best = -1;
            float bestTurn = Float.MAX_VALUE;
            for (int i = 0; i < PODS; i++) {
                if (targets[i] != null || seen[i][t] == null) continue;
                float turn = Math.abs(Mth.wrapDegrees(TargetSelector.yaw(seen[i][t].subtract(podPivot(turret, i))) - state.podYaw[i]));
                if (turn < bestTurn) {
                    best = i;
                    bestTurn = turn;
                }
            }
            if (best >= 0) {
                targets[best] = found.get(t);
                sights[best] = seen[best][t];
            }
        }
        for (int i = 0; i < PODS; i++) {
            if (targets[i] != null) continue;
            float bestTurn = Float.MAX_VALUE;
            for (int t = 0; t < found.size(); t++) {
                if (seen[i][t] == null || !java.util.Arrays.asList(targets).contains(found.get(t))) continue; // join one already taken
                float turn = Math.abs(Mth.wrapDegrees(TargetSelector.yaw(seen[i][t].subtract(podPivot(turret, i))) - state.podYaw[i]));
                if (turn < bestTurn) {
                    targets[i] = found.get(t);
                    sights[i] = seen[i][t];
                    bestTurn = turn;
                }
            }
        }
    }

    /** Overwatch: the pods that can reach the crosshair aim there (the rest hold still) and fire while the trigger is held. */
    private void steer(ServerLevel level, TurretBaseBlockEntity turret, WeaponState state, StatSheet stats, boolean trigger) {
        Vec3 point = turret.manual().point();
        boolean any = false;
        for (int i = 0; i < PODS; i++) {
            state.podTarget[i] = -1;
            if (point == null || !reaches(turret, i, point, stats.data())) {
                state.podLock[i] = 0;
                continue;
            }
            any = true;
            aimAndFire(level, turret, state, stats, i, point, null, point, trigger);
        }
        // Busy (the radar turned here, the state FIRING) only while some pod can fire at the crosshair; else the turret
        // runs its usual cycle, which never fires a Skyguard itself (ready() is false).
        state.podsEngaged = trigger && any;
        if (state.podsEngaged) radar(turret, stats, point);
    }

    /** Turns pod {@code pod} toward {@code aim}; fires once it is on it, loaded and paid for. */
    private void aimAndFire(ServerLevel level, TurretBaseBlockEntity turret, WeaponState state, StatSheet stats, int pod, Vec3 aim,
                            @Nullable LivingEntity target, @Nullable Vec3 manualPoint, boolean fire) {
        WeaponData data = stats.data();
        Vec3 pivot = podPivot(turret, pod), to = aim.subtract(pivot);
        float yaw = TargetSelector.yaw(to), pitch = -TargetSelector.elevation(to);
        turn(state, pod, yaw, -Mth.clamp(-pitch, data.aim().minPitch(), data.aim().maxPitch()), stats);
        float error = Math.max(Math.abs(Mth.wrapDegrees(yaw - state.podYaw[pod])), Math.abs(pitch - state.podPitch[pod]));
        state.podLock[pod] = error <= data.aim().tolerance() ? state.podLock[pod] + 1 : 0;
        if (!fire || state.podLock[pod] < data.aim().lockTicks() || state.podCooldown[pod] > 0 || turret.state() == TurretState.OVERHEAT
                || !turret.payShot(stats)) return;
        Vec3 direction = Vec3.directionFromRotation(state.podPitch[pod], state.podYaw[pod]);
        int muzzle = 2 * pod + state.podBarrel[pod];
        state.podBarrel[pod] ^= 1;
        state.podCooldown[pod] += fireInterval(stats, state);
        state.podFiredAt[pod] = level.getGameTime();
        shoot(new FireContext(level, turret, pivot.add(direction.scale(POD_MUZZLE)), direction, target, stats, state,
                level.random.nextLong(), false, manualPoint), muzzle);
    }

    /**
     * At most turn_speed degrees a tick on each axis, the shorter way round ({@code pitch} is minus the elevation, as
     * podPitch). A pod about to face the radar lifts its barrels over the horizon first, then swings in (lowest()).
     */
    private static void turn(WeaponState state, int pod, float yaw, float pitch, StatSheet stats) {
        WeaponData data = stats.data();
        float speed = stats.turnSpeed();
        float next = Mth.wrapDegrees(state.podYaw[pod] + Mth.clamp(Mth.wrapDegrees(yaw - state.podYaw[pod]), -speed, speed));
        float floor = Math.max(lowest(pod, next, data), lowest(pod, yaw, data));
        if (-state.podPitch[pod] >= lowest(pod, next, data) - 1e-3) state.podYaw[pod] = next;
        state.podPitch[pod] += Mth.clamp(Math.min(pitch, -floor) - state.podPitch[pod], -speed, speed);
    }

    /** The radar turns toward {@code point} at turn_speed. */
    private static void radar(TurretBaseBlockEntity turret, StatSheet stats, Vec3 point) {
        WeaponData data = stats.data();
        Vec3 to = turret.toLocal(point.subtract(turret.pivot(data)));
        float yaw = TargetSelector.yaw(to), pitch = -Mth.clamp(TargetSelector.elevation(to), data.aim().minPitch(), data.aim().maxPitch());
        float speed = stats.turnSpeed();
        turret.holdAim(turret.yaw() + Mth.clamp(Mth.wrapDegrees(yaw - turret.yaw()), -speed, speed),
                turret.pitch() + Mth.clamp(pitch - turret.pitch(), -speed, speed));
    }

    /** PodSync once a pod has turned SYNC_STEP since the last one (at most every SYNC_TICKS), and every RESYNC_TICKS off rest. */
    private static void sync(ServerLevel level, TurretBaseBlockEntity turret, WeaponState state, WeaponData data) {
        state.podsSyncTimer++;
        boolean moved = Float.isNaN(state.podSentYaw[0]), atRest = true; // NaN: placed afresh (place())
        for (int i = 0; i < PODS; i++) {
            moved |= Math.abs(Mth.wrapDegrees(state.podYaw[i] - state.podSentYaw[i])) > SYNC_STEP || Math.abs(state.podPitch[i] - state.podSentPitch[i]) > SYNC_STEP;
            atRest &= Math.abs(Mth.wrapDegrees(state.podYaw[i] - restYaw(i))) < 1e-3 && Math.abs(state.podPitch[i] + data.aim().rest()) < 1e-3;
        }
        if (moved ? state.podsSyncTimer < SYNC_TICKS && !Float.isNaN(state.podSentYaw[0]) : atRest || state.podsSyncTimer < RESYNC_TICKS) return;
        state.podsSyncTimer = 0;
        System.arraycopy(state.podYaw, 0, state.podSentYaw, 0, PODS);
        System.arraycopy(state.podPitch, 0, state.podSentPitch, 0, PODS);
        BastionNetwork.sendNear(level, turret.getBlockPos(), new PodSync(turret.getBlockPos(), state.podYaw.clone(), state.podPitch.clone()));
    }
}