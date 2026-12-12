package dev.bastion.weapon.types;

import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.network.TurretFireEvent;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.targeting.LineOfSight;
import dev.bastion.turret.targeting.TargetSelector;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.ShotReport;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.weapon.WeaponState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Laser Scythe (0.6.0, Mk3 of the Laser Rifle, Large Turret Base; spec 2026-11-22 7.4, user 00:35 "A"): charges like the
 * Laser Rifle, then its beam burns for sweep_ticks while the barrel sweeps sweep_arc degrees: from the target out to one
 * side, then across to the other at an even pace (the next sweep the other way round), at the target's elevation. Every
 * tick the beam burns what lies in the slice it swept that tick (beam()), up to the first block: damage to each target
 * a tick it touches, at most sweep_max_hits a sweep (user 2026-11-22, option B: a wide or near mob, under the beam for
 * more ticks, takes more), a multipart mob at its nearest part (TurretHitEvent names it). One Laser Cell a sweep. While it sweeps the weapon turns the barrel itself (busy); a target dying does not
 * stop the sweep, switching the turret off does. Budget: sweep_ticks beam casts a sweep (PLAN 9).
 */
public class LaserScytheWeapon extends LaserRifleWeapon {

    /**
     * The barrel's bearing off the sweep's centre at {@code tick} of {@code ticks}, in degrees: 0 on the target, out to
     * -arc/2 (times {@code sign}) by the tick a third of the way through, then across to +arc/2 by the last tick (both
     * turns land on a tick, so the sweep reaches its full width).
     */
    public static float offset(int tick, int ticks, float arc, int sign) {
        float half = arc / 2;
        int last = Math.max(1, ticks - 1), turn = Math.max(1, Math.min(last - 1, Math.round(last / 3f)));
        float off = tick <= turn ? -half * tick / turn : -half + arc * (tick - turn) / Math.max(1, last - turn);
        return sign * off;
    }

    /**
     * Whether {@code bearing} lies in the slice the beam swept from {@code from} through the signed {@code step} degrees
     * this tick (a still beam: step 0), widened by {@code halfWidth} each side. Signed, so a turn of half a circle covers
     * that half only (the shortest arc between two bearings half a circle apart is the whole circle).
     */
    public static boolean inSlice(float bearing, float from, float step, double halfWidth) {
        float rel = Mth.wrapDegrees(bearing - from);
        return step >= 0 ? rel >= -halfWidth && rel <= step + halfWidth : rel <= halfWidth && rel >= step - halfWidth;
    }

    @Override
    public void onFire(FireContext context) {
        WeaponState state = context.state();
        TurretBaseBlockEntity turret = context.turret();
        state.sweepSign = -state.sweepSign;
        state.sweepTick = 0;
        state.sweepCentre = turret.yaw();
        state.sweepPitch = turret.pitch();
        state.sweepHits.clear();
        beam(context.level(), turret, context.stats(), state, state.sweepCentre, 0);
    }

    @Override
    public void tick(TurretBaseBlockEntity turret, WeaponState state, StatSheet stats, boolean engaged) {
        super.tick(turret, state, stats, engaged);
        if (state.sweepTick < 0 || !(turret.getLevel() instanceof ServerLevel level)) return;
        WeaponData data = stats.data();
        int ticks = Math.max(1, Math.round(data.param("sweep_ticks")));
        if (++state.sweepTick >= ticks) {
            state.sweepTick = -1;
            return;
        }
        float arc = data.param("sweep_arc"), was = offset(state.sweepTick - 1, ticks, arc, state.sweepSign);
        float now = offset(state.sweepTick, ticks, arc, state.sweepSign);
        turret.holdAim(state.sweepCentre + now, state.sweepPitch);
        beam(level, turret, stats, state, state.sweepCentre + was, now - was);
    }

    /**
     * The most hits one sweep gives one target: sweep_max_hits, or (a datapack JSON without it) one a tick of the sweep, so
     * no cap but the sweep's own length.
     */
    public static int maxHits(WeaponData data) {
        return Math.max(1, Math.round(data.params().getOrDefault("sweep_max_hits", data.param("sweep_ticks"))));
    }

    /** The hit cap and the most one sweep does to one target ("up to 6 times, 120 a sweep"). */
    @Override
    public Object[] abilityArgs(WeaponData data) {
        int hits = maxHits(data);
        return new Object[]{Integer.toString(hits), WeaponModuleItem.fmt(data.damage() * hits)};
    }

    @Override
    public boolean busy(WeaponState state) {
        return state.sweepTick >= 0;
    }

    @Override
    public void switchedOff(TurretBaseBlockEntity turret, WeaponState state, StatSheet stats) {
        super.switchedOff(turret, state, stats);
        state.sweepTick = -1;
    }

    /**
     * One tick of the sweep. The beam moves several degrees a tick, more than a mob's width far out, so it burns what lies
     * in the whole slice it swept this tick ({@code from} through {@code step}, inSlice), not only what its new line
     * crosses: every box of a valid target with hits left this sweep (its own, or a Forge part's: Hitscan.throughParts) whose
     * bearing is in the slice, at whose distance the beam's height runs through it, and that the muzzle sees (walls stop
     * the beam); or a box the muzzle sits in (a mob pressed against it, as the Laser Rifle's Hitscan.trace). Each mob once
     * a tick, at its nearest box, hit where the line from the muzzle enters that box. One block cast for where the beam ends (the
     * client draws it), one sight check per box in the slice. Upright only: the Large Turret Base stands on floors, so
     * bearings are world yaws.
     */
    private void beam(ServerLevel level, TurretBaseBlockEntity turret, StatSheet stats, WeaponState state, float from, float step) {
        Vec3 muzzle = turret.muzzle(stats.data()), direction = turret.aimDirection();
        double flat = Math.max(1e-6, Math.sqrt(direction.x * direction.x + direction.z * direction.z)), slope = direction.y / flat;
        double range = stats.range();
        DamageSource laser = BastionDamageTypes.of(level, BastionDamageTypes.TURRET_LASER);
        int maxHits = maxHits(stats.data());
        List<TurretFireEvent.Shot> shots = new ArrayList<>();
        shots.add(ShotReport.of(level, level.clip(new ClipContext(muzzle, muzzle.add(direction.scale(range)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, null)), direction));
        Map<Entity, Vec3> hits = new HashMap<>();
        Map<Entity, Entity> parts = new HashMap<>();
        for (Entity box : level.getEntities((Entity) null, new AABB(muzzle, muzzle).inflate(range + 2), Hitscan.throughParts(e ->
                e instanceof LivingEntity living && Hitscan.canHit(e) && state.sweepHits.getOrDefault(Hitscan.owner(e).getId(), 0) < maxHits
                        && TargetSelector.isCandidate(turret, living, stats, this)))) {
            Vec3 at = hitPoint(level, turret.pivot(stats.data()), muzzle, box.getBoundingBox(), box.getBbWidth(), slope, range, from, step);
            if (at == null) continue;
            Entity owner = Hitscan.owner(box);
            Vec3 known = hits.get(owner);
            if (known != null && known.distanceToSqr(muzzle) <= at.distanceToSqr(muzzle)) continue;
            hits.put(owner, at);
            if (box != owner) parts.put(owner, box);
            else parts.remove(owner);
        }
        for (Map.Entry<Entity, Vec3> hit : hits.entrySet()) {
            Entity target = hit.getKey();
            int count = state.sweepHits.merge(target.getId(), 1, Integer::sum);
            Hitscan.damage(target, laser, stats.damage(), hit.getValue(), direction, stats.data().type(), parts.get(target));
            shots.add(new TurretFireEvent.Shot(hit.getValue(), direction.reverse(), TurretFireEvent.ENTITY, count)); // the client: full impact on 1 only
        }
        ShotReport.send(new FireContext(level, turret, muzzle, direction, null, stats, state, level.random.nextLong(), false, null), this, 0, shots);
    }

    /**
     * Where this tick's beam meets {@code box} (see beam()), or null if it does not. The beam is a line from the pivot
     * along the barrel, so the slice it swept this tick is a wedge round the pivot: bearing, width and the beam's height
     * are measured from there (round the muzzle, at the tick's end, the wedges would shift by the barrel's own swing and
     * leave gaps a thin mob slips through; review 2026-11-22). It starts at the muzzle: a box wholly nearer is not on it,
     * and the range counts from the muzzle as the Laser Rifle's; the sight check runs from the muzzle.
     */
    @Nullable
    public static Vec3 hitPoint(ServerLevel level, Vec3 pivot, Vec3 muzzle, AABB box, float width, double slope, double range, float from, float step) {
        AABB padded = box.inflate(0.1);
        if (padded.contains(muzzle)) return muzzle;
        Vec3 centre = box.getCenter(), off = centre.subtract(pivot);
        double distance = Math.sqrt(off.x * off.x + off.z * off.z);
        double start = Math.sqrt((muzzle.x - pivot.x) * (muzzle.x - pivot.x) + (muzzle.z - pivot.z) * (muzzle.z - pivot.z));
        if (distance > start + range || distance + width / 2 < start || distance < 1e-3) return null;
        double beamY = pivot.y + distance * slope;
        if (beamY < box.minY - 0.1 || beamY > box.maxY + 0.1) return null;
        if (!inSlice(TargetSelector.yaw(off), from, step, Math.toDegrees(Math.atan2(width / 2, distance)))) return null;
        Vec3 column = new Vec3(centre.x, Mth.clamp(beamY, box.minY, box.maxY), centre.z);
        Vec3 at = padded.clip(muzzle, column).orElse(column);
        return LineOfSight.clear(level, muzzle, at) ? at : null;
    }
}
