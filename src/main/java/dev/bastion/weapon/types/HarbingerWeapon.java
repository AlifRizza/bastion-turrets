package dev.bastion.weapon.types;

import dev.bastion.projectile.TurretRocketEntity;
import dev.bastion.registry.BastionEntities;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.targeting.LineOfSight;
import dev.bastion.turret.targeting.TargetSelector;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.FireProfile;
import dev.bastion.weapon.ShotReport;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.weapon.WeaponState;
import dev.bastion.weapon.WeaponType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Harbinger Swarm Array (0.6.7, Mk3 of the Hydra, Fortress Turret Base): every lid opens and forty-eight small missiles
 * climb, weave and hunt down up to twenty-four targets, or one giant. A missile whose target dies turns to the nearest
 * living one (TurretRocketEntity#swarm). The volley is paid for at once and leaves over launch_ticks.
 */
public class HarbingerWeapon extends WeaponType {
    /** Locks an Overwatch controller sets before a volley: as many as a Hydra Mk2, each worth three missiles. */
    public static final int LOCKS = 16;
    public static final int CELLS = 48;
    // Cell layout in model pixels above the weapon mount (approved blockout harbinger_blockout.py): cell pitch, tower and pod tops, pod rows, lean.
    private static final double PITCH = 4.7, TOWER_TOP = 35, POD_TOP = 20, LEAN = Math.toRadians(11);
    private static final double[] POD_ROWS = {-13.5, -18.2};
    /** How far below the ceiling the missiles level off, and the climb for a target only the turret itself sees (blocks). */
    private static final double UNDER_ROOF = 2, LOW_CLIMB = 3;

    @Override
    public FireProfile fireProfile() {
        return FireProfile.PROJECTILE;
    }

    /** The lids opening. */
    @Override
    public int chargeTicks(StatSheet stats) {
        return Math.round(stats.data().param("charge_ticks"));
    }

    @Override
    public boolean canTarget(Entity entity, TurretBaseBlockEntity turret) {
        return outsideMinRange(entity, turret);
    }

    /** Missiles, targets, missiles for each of them, blocks they look for another target, room needed above, ammo a volley, min_range. */
    @Override
    public Object[] abilityArgs(WeaponData data) {
        return new Object[]{WeaponModuleItem.fmt(data.param("missiles")), WeaponModuleItem.fmt(data.param("max_targets")), WeaponModuleItem.fmt(data.param("missiles") / data.param("max_targets")),
                WeaponModuleItem.fmt(data.param("retarget_range")), WeaponModuleItem.fmt(data.param("min_room")), WeaponModuleItem.fmt(data.ammoPerShot()), WeaponModuleItem.fmt(data.param("min_range"))};
    }

    // --- room and sight -------------------------------------------------------------------------

    /** The top of the tower, where a missile leaves. */
    private static Vec3 top(TurretBaseBlockEntity turret) {
        return turret.alongMount(TurretBaseBlockEntity.BASE_HEIGHT + TOWER_TOP / 16 + 0.1);
    }

    /** Blocks the missiles climb before they turn to their targets, under a roof less; -1 without min_room above the tower. */
    static double climb(TurretBaseBlockEntity turret, WeaponData data) {
        double climb = data.param("climb"), look = Math.max(climb, data.param("min_room")) + UNDER_ROOF;
        Vec3 top = top(turret);
        HitResult roof = turret.getLevel().clip(new ClipContext(top, top.add(0, look, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
        double room = roof.getType() == HitResult.Type.MISS ? look : roof.getLocation().y - top.y;
        return room < data.param("min_room") ? -1 : Math.max(0, Math.min(climb, room - UNDER_ROOF));
    }

    /** Seen from where the missiles level off (so over walls too) or, under trees and eaves, from the tower itself. */
    @Override
    @Nullable
    public Vec3 sight(TurretBaseBlockEntity turret, LivingEntity target, StatSheet stats) {
        double climb = climb(turret, stats.data());
        if (climb < 0) return null;
        Vec3 seen = seenFrom(turret, target, climb);
        return seen != null ? seen : seenFrom(turret, target, Math.min(LOW_CLIMB, climb));
    }

    @Nullable
    private static Vec3 seenFrom(TurretBaseBlockEntity turret, LivingEntity target, double climb) {
        Vec3 from = top(turret).add(0, climb, 0);
        for (Vec3 point : new Vec3[]{target.getEyePosition(), target.getBoundingBox().getCenter()}) {
            if (LineOfSight.clear(turret.getLevel(), from, point)) return point;
        }
        return null;
    }

    /** The biggest giant first, so a volley's max_targets always hold it. */
    @Override
    public List<LivingEntity> rank(TurretBaseBlockEntity turret, List<LivingEntity> candidates, StatSheet stats) {
        LivingEntity giant = giant(candidates, stats.data());
        if (giant == null || candidates.get(0) == giant) return candidates;
        List<LivingEntity> ranked = new ArrayList<>(candidates);
        ranked.remove(giant);
        ranked.add(0, giant);
        return ranked;
    }

    @Nullable
    private static LivingEntity giant(List<LivingEntity> targets, WeaponData data) {
        return targets.stream().filter(e -> RailgunWeapon.giant(e, data)).max(Comparator.comparingDouble(LivingEntity::getMaxHealth)).orElse(null);
    }

    // --- Overwatch ------------------------------------------------------------------------------

    @Override
    public boolean firesPerClick() {
        return true;
    }

    @Override
    public int manualLocks(StatSheet stats, WeaponState state) {
        return LOCKS;
    }

    @Override
    public boolean ready(StatSheet stats, WeaponState state) {
        return state.swarm == null;
    }

    @Override
    public boolean manualSalvoReady(StatSheet stats, WeaponState state) {
        return state.swarm == null && state.reloadTimer <= 0;
    }

    // --- firing ---------------------------------------------------------------------------------

    /**
     * Whom each missile hunts, in launch order: spread evenly, or with a giant among several two for everyone else and the
     * rest, at least half of them, for it.
     */
    public static int[] assign(List<LivingEntity> targets, int missiles, @Nullable LivingEntity giant, long seed) {
        List<Integer> ids = new ArrayList<>(missiles);
        if (targets.isEmpty()) return new int[0];
        if (giant != null && targets.size() > 1) {
            for (int round = 0; round < 2; round++) for (LivingEntity target : targets) if (target != giant && ids.size() < missiles / 2) ids.add(target.getId());
            while (ids.size() < missiles) ids.add(giant.getId());
            Collections.shuffle(ids, new Random(seed));
        } else {
            for (int k = 0; k < missiles; k++) ids.add(targets.get(k % targets.size()).getId());
        }
        return ids.stream().mapToInt(Integer::intValue).toArray();
    }

    @Override
    public void onFire(FireContext context) {
        StatSheet stats = context.stats();
        WeaponData data = stats.data();
        WeaponState state = context.state();
        int missiles = Mth.clamp(Math.round(data.param("missiles")), 1, 256);
        if (context.manualPoint() != null) { // where the controller locked; three missiles a lock
            int[] locks = context.turret().manual().lockIds();
            state.swarm = new int[missiles];
            for (int k = 0; k < missiles; k++) state.swarm[k] = locks.length == 0 ? -1 : locks[k % locks.length];
        } else {
            List<LivingEntity> targets = TargetSelector.findAll(context.turret(), stats, this, Math.max(1, Math.round(data.param("max_targets"))));
            if (targets.isEmpty() && context.target() instanceof LivingEntity target) targets = List.of(target);
            state.swarm = assign(targets, missiles, giant(targets, data), context.seed());
        }
        state.swarmFired = 0;
        state.reloadTimer = Math.round(stats.fireInterval());
        ShotReport.send(context, this, 0, List.of());
    }

    @Override
    public void tick(TurretBaseBlockEntity turret, WeaponState state, StatSheet stats, boolean engaged) {
        if (state.reloadTimer > 0) state.reloadTimer--;
        if (state.swarm == null || !(turret.getLevel() instanceof ServerLevel level)) return;
        int left = Math.max(1, Math.round(stats.data().param("launch_ticks")));
        int now = Math.max(1, Mth.ceil(state.swarm.length / (float) left));
        for (int i = 0; i < now && state.swarmFired < state.swarm.length; i++) launch(turret, level, stats, state.swarm[state.swarmFired], state.swarmFired++);
        if (state.swarmFired >= state.swarm.length) state.swarm = null;
    }

    private void launch(TurretBaseBlockEntity turret, ServerLevel level, StatSheet stats, int target, int k) {
        WeaponData data = stats.data();
        LivingEntity prey = level.getEntity(target) instanceof LivingEntity living && living.isAlive() && turret.wouldHit(living) ? living : null;
        double climb = Math.max(0, climb(turret, data));
        if (prey != null && seenFrom(turret, prey, climb) == null) climb = Math.min(LOW_CLIMB, climb);
        TurretRocketEntity missile = new TurretRocketEntity(BastionEntities.TURRET_MICRO_MISSILE.get(), level, turret.getBlockPos(), stats.damage(),
                data.param("splash_damage") * stats.damageScale(), data.param("splash_radius"), data.param("knockback"), Math.round(data.param("fuel_ticks")))
                .homing(prey, data.param("turn_rate"), data.param("cruise_speed"), data.param("acceleration"), 0)
                .retargetRange(data.param("retarget_range"))
                .swarm(top(turret).y + climb, data.param("weave"), k * 2.4f); // the golden angle: neighbours in time never fly side by side
        if (turret.steering()) missile.randomRetarget();
        int cell = k * 7 % CELLS; // tower and pods in turn
        missile.setPos(modelPoint(turret, data, cellPx(cell).subtract(0, data.aim().pivotHeight() * 16, 0)));
        Vec3 up = modelPoint(turret, data, cellAxis(cell)).subtract(turret.pivot(data)).normalize();
        missile.launch(up.scale(data.param("launch_speed")));
        level.addFreshEntity(missile);
    }

    /** Cell i's mouth in model pixels above the mount: 0-15 the tower, then eight for each pod, turned a quarter each. */
    public static Vec3 cellPx(int i) {
        double x = PITCH * (i % 4 - 1.5);
        if (i < 16) return new Vec3(x, TOWER_TOP, PITCH * (i / 4 - 1.5));
        double y = POD_TOP - 5, z = POD_ROWS[(i - 16) % 8 / 4] + 10.4;
        Vec3 leaning = new Vec3(x, 5 + y * Math.cos(LEAN) + z * Math.sin(LEAN), -10.4 + z * Math.cos(LEAN) - y * Math.sin(LEAN));
        return leaning.yRot((float) (-Math.PI / 2 * ((i - 16) / 8)));
    }

    /** The way cell i points, a unit vector in the model's axes. */
    private static Vec3 cellAxis(int i) {
        return i < 16 ? new Vec3(0, 1, 0) : new Vec3(0, Math.cos(LEAN), -Math.sin(LEAN)).yRot((float) (-Math.PI / 2 * ((i - 16) / 8)));
    }
}
