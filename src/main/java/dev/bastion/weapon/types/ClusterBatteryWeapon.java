package dev.bastion.weapon.types;

import dev.bastion.damage.BastionExplosion;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.ClusterSplit;
import dev.bastion.network.TurretImpactEvent;
import dev.bastion.projectile.TurretRocketEntity;
import dev.bastion.registry.BastionEntities;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.turret.targeting.LineOfSight;
import dev.bastion.turret.targeting.TargetSelector;
import dev.bastion.weapon.Ballistics;
import dev.bastion.weapon.Bullets;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.FireProfile;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.ShotReport;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.weapon.WeaponState;
import dev.bastion.weapon.WeaponType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Devastator Cluster Battery (0.6.2, Mk3 of the Salvo Pod, Large Turret Base; spec 2026-12-22): four parent rockets leave
 * together, arc over whatever stands between, and split split_height (12) blocks above the densest crowd into six
 * bomblets each. The 24 land spread evenly over spread_radius (10), within about 8 ticks of each other. Under a roof they
 * split a block below it and the area shrinks with the height (user 2026-12-22 13:53); where that is under min_split_height
 * (4), or with no clear way in, that crowd is left alone. It aims only at ground targets, but a bomblet bursts on any valid
 * target or block it meets. Overlapping blasts count in full, with no cap per mob (user 14:00).
 */
public class ClusterBatteryWeapon extends WeaponType {
    /** Tube mouths in model pixels around the pitch pivot (geo bones muzzle_0..3; approved blockout cluster_battery_blockout.py). */
    private static final Vec3[] TUBE_MOUTHS = {new Vec3(-7.6, 5.3, -17.6), new Vec3(7.6, 5.3, -17.6), new Vec3(7.6, -5.3, -17.6), new Vec3(-7.6, -5.3, -17.6)};
    /** Ticks between re-checks of the way to the current target (a plan is up to a few hundred ray casts in the worst case). */
    private static final int RECHECK = 10;
    /** Crowds tried per search, at least APART blocks from one another: the rest of a crowd shares its roof and its way in. MAX_SPOTS in all. */
    private static final int MAX_TRIES = 12, MAX_SPOTS = 96;
    private static final double APART = 3;
    /** Crowd counting: cubes of this many blocks, so a search costs the same whether a crowd is spread out or packed. */
    private static final int CELL = 4;
    /** Ticks before the next volley at which it picks its crowd anew (the one it just shelled may be gone): time to turn right round. */
    private static final int REPICK = 60;
    /** WeaponState.arcTarget while the volley kept there is for an Overwatch controller's crosshair. */
    private static final int CROSSHAIR = -2;
    /** Flight times tried, as shares of the usual one: a high arc, a steeper one over a wall close by, flatter ones for caves and halls. */
    private static final double[] FLIGHTS = {1, 1.5, 0.75, 0.55, 0.4, 0.28};
    /** Fastest a parent rocket covers ground, blocks per tick (clients are told at most 3.9). */
    private static final double MAX_SPEED = 3.5;
    private static final double GOLDEN_ANGLE = Math.PI * (3 - Math.sqrt(5));

    /**
     * A volley that can be fired: the middle of the area, how far above it the rockets split, the radius the bomblets cover,
     * where the barrel points (unit vector), each rocket's tube mouth, split point and launch velocity, and the ticks they all fly.
     */
    public record Volley(Vec3 centre, double height, double spread, Vec3 aim, List<Vec3> mouths, List<Vec3> splits, List<Vec3> velocities, int ticks) {
    }

    /** One bomblet's burst, on whatever ends its fall. */
    public record Bomblet(ServerLevel level, float damage, float radius, float knockback, Predicate<Entity> canHit) implements Bullets.Hit {
        @Override
        public void hit(Bullets.Bullet bullet, EntityHitResult hit) {
            burst(hit.getLocation());
        }

        @Override
        public void blocked(Bullets.Bullet bullet, Vec3 at) {
            if (bullet.hits == 0) burst(at.subtract(bullet.direction.scale(0.1))); // off the face: straight down from a wall's face finds the wall, not the ground
        }

        @Override
        public void expired(Bullets.Bullet bullet, Vec3 at) {
            burst(at);
        }

        private void burst(Vec3 at) {
            BastionExplosion.detonate(level, at, radius, damage, knockback, canHit, null);
            BastionNetwork.sendNear(level, at, new TurretImpactEvent(at, TurretImpactEvent.BOMBLET_BLAST, radius / 3.5f));
        }
    }

    @Override
    public FireProfile fireProfile() {
        return FireProfile.PROJECTILE;
    }

    @Override
    public boolean canTarget(Entity entity, TurretBaseBlockEntity turret) {
        return MortarWeapon.grounded(entity) && outsideMinRange(entity, turret);
    }

    @Override
    public boolean picksFeet() {
        return true;
    }

    /** Bomblets per volley, damage of each, the height they split at, rockets per volley, min_range, the room it needs over a target. */
    @Override
    public Object[] abilityArgs(WeaponData data) {
        return new Object[]{WeaponModuleItem.fmt(data.param("rockets") * data.param("bomblets")), WeaponModuleItem.fmt(data.damage()),
                WeaponModuleItem.fmt(data.param("split_height")), WeaponModuleItem.fmt(data.param("rockets")), WeaponModuleItem.fmt(data.param("min_range")),
                WeaponModuleItem.fmt(Math.min(data.param("split_height"), data.param("min_split_height")) + 1)};
    }

    /** A volley takes a whole load: with fewer rockets than tubes it holds fire and spends nothing. */
    @Override
    public boolean outOfAmmo(TurretBaseBlockEntity turret, WeaponState state) {
        WeaponData data = turret.inventory().weaponData();
        if (data == null) return true;
        TurretInventory inventory = turret.inventory();
        int held = 0;
        for (int i = 0; i < inventory.ammoSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(TurretInventory.AMMO_START + i);
            if (stack.is(BastionItems.CREATIVE_AMMO.get())) return false;
            if (inventory.isAmmo(stack)) held += stack.getCount();
        }
        return held < Math.round(data.param("rockets")) - 1 + Math.ceil(data.ammoPerShot()); // the turret pays ammo_per_shot for the first
    }

    @Override
    public void tick(TurretBaseBlockEntity turret, WeaponState state, StatSheet stats, boolean engaged) {
        if (state.reloadTimer > 0 && --state.reloadTimer == 0 && !turret.steering()) turret.retarget();
    }

    // --- picking a crowd ------------------------------------------------------------------------

    /**
     * The densest crowd first; crowds another volley is already coming down on last (as the Javelin does). Thinned to spots
     * APART blocks from one another with room over them (one ray each), and of those MAX_TRIES a search: each may cost a full
     * plan (sight), and hundreds of mobs in a cave out of reach must not. A search that found no way to any of its spots
     * leaves the next one to go on after them, so an unreachable crowd never hides a reachable one.
     */
    @Override
    public List<LivingEntity> rank(TurretBaseBlockEntity turret, List<LivingEntity> candidates, StatSheet stats) {
        WeaponData data = stats.data();
        double spread = data.param("spread_radius"), reach = stats.range() * 2 + 4;
        List<Vec3> incoming = turret.getLevel().getEntitiesOfClass(TurretRocketEntity.class, new AABB(turret.getBlockPos()).inflate(reach, 128, reach),
                rocket -> rocket.dropPoint() != null).stream().map(TurretRocketEntity::dropPoint).distinct().toList();
        List<LivingEntity> fresh = new ArrayList<>(), covered = new ArrayList<>();
        for (LivingEntity e : densest(candidates, spread)) {
            (incoming.stream().anyMatch(p -> p.distanceToSqr(e.position()) <= spread * spread) ? covered : fresh).add(e);
        }
        fresh.addAll(covered);
        List<LivingEntity> spots = new ArrayList<>();
        Vec3 pivot = turret.pivot(data);
        for (LivingEntity e : fresh) {
            if (spots.size() >= MAX_SPOTS) break;
            if (spots.stream().allMatch(t -> t.distanceToSqr(e) >= APART * APART) && height(turret.getLevel(), data, e.position(), pivot) >= 0) spots.add(e);
        }
        WeaponState state = turret.weaponState();
        if (spots.isEmpty()) {
            state.missedSearches = 0;
            return spots;
        }
        int from = state.missedSearches * MAX_TRIES;
        if (from >= spots.size()) from = state.missedSearches = 0; // all of them tried: from the top again
        state.missedSearches++; // until sight finds a way
        return spots.subList(from, Math.min(from + MAX_TRIES, spots.size()));
    }

    /**
     * The candidates with the most others within {@code radius} first, near ones counting more than far ones, then by their health
     * summed the same way. Counted by cubes of CELL blocks, not pair by pair: to a couple of blocks exact, and linear in the number of mobs.
     */
    public static List<LivingEntity> densest(List<LivingEntity> candidates, double radius) {
        Map<Long, double[]> cells = new HashMap<>(); // cube -> mobs in it, their health
        for (LivingEntity e : candidates) {
            double[] cell = cells.computeIfAbsent(cell(e, 0, 0, 0), k -> new double[2]);
            cell[0]++;
            cell[1] += e.getHealth();
        }
        Map<Long, double[]> scores = new HashMap<>();
        for (LivingEntity e : candidates) {
            scores.computeIfAbsent(cell(e, 0, 0, 0), k -> {
                double[] sum = new double[2];
                int far = (int) Math.ceil(radius / CELL);
                for (int x = -far; x <= far; x++) {
                    for (int z = -far; z <= far; z++) {
                        if ((x * x + z * z) * CELL * CELL > radius * radius) continue;
                        // Farther cubes count less, or a straggler at a crowd's edge scores like its middle and, being nearer, wins.
                        double weight = 1 - (x * x + z * z) * CELL * CELL / (radius * radius + CELL * CELL);
                        for (int y = -1; y <= 1; y++) {
                            double[] cell = cells.get(cell(e, x, y, z));
                            if (cell == null) continue;
                            sum[0] += cell[0] * weight;
                            sum[1] += cell[1] * weight;
                        }
                    }
                }
                return sum;
            });
        }
        List<LivingEntity> ranked = new ArrayList<>(candidates);
        ranked.sort(Comparator.<LivingEntity>comparingDouble(e -> -scores.get(cell(e, 0, 0, 0))[0]).thenComparingDouble(e -> -scores.get(cell(e, 0, 0, 0))[1]));
        return ranked;
    }

    private static long cell(Entity e, int dx, int dy, int dz) {
        return BlockPos.asLong(Math.floorDiv(e.getBlockX(), CELL) + dx, Math.floorDiv(e.getBlockY(), CELL) + dy, Math.floorDiv(e.getBlockZ(), CELL) + dz);
    }

    // --- the way there --------------------------------------------------------------------------

    /** The target's feet, when a volley can come down on them; the plan is kept for aimPoint and onFire. */
    @Override
    @Nullable
    public Vec3 sight(TurretBaseBlockEntity turret, LivingEntity target, StatSheet stats) {
        WeaponState state = turret.weaponState();
        long now = turret.getLevel().getGameTime();
        if (state.arcTarget != target.getId() || now - state.arcCheckedAt >= RECHECK) {
            state.arcTarget = target.getId();
            state.arcCheckedAt = now;
            state.volley = plan(turret, stats.data(), target.position());
        }
        if (state.volley != null) state.missedSearches = 0;
        return state.volley == null ? null : target.position();
    }

    @Override
    public Vec3 aimPoint(TurretBaseBlockEntity turret, LivingEntity target, Vec3 point, StatSheet stats) {
        Volley volley = turret.weaponState().volley;
        return volley == null ? point : barrel(turret, stats.data(), volley);
    }

    /** Overwatch: the spot under the crosshair, by the same rules of room and way in; none inside min_range or past the range. */
    @Override
    @Nullable
    public Vec3 manualAim(TurretBaseBlockEntity turret, Vec3 point, StatSheet stats) {
        WeaponData data = stats.data();
        double distance = point.subtract(turret.pivot(data)).horizontalDistance();
        if (distance > stats.range() || distance < data.params().getOrDefault("min_range", 0f)) return null;
        WeaponState state = turret.weaponState(); // planned once a tick: the client asks every frame
        long now = turret.getLevel().getGameTime();
        if (state.arcTarget != CROSSHAIR || state.arcCheckedAt != now) {
            state.arcTarget = CROSSHAIR;
            state.arcCheckedAt = now;
            state.volley = plan(turret, data, point);
        }
        if (state.volley == null) return null;
        // The barrel follows the crosshair between plans: the client draws it every frame.
        Vec3 pivot = turret.pivot(data);
        return pivot.add(aim(data, pivot, point.add(0, state.volley.height(), 0), state.volley.ticks()).normalize().scale(8));
    }

    /** The volley manualAim last planned for the crosshair (the Overwatch view draws it); null when there is none. */
    @Nullable
    public static Volley crosshairVolley(TurretBaseBlockEntity turret) {
        WeaponState state = turret.weaponState();
        return state.arcTarget == CROSSHAIR ? state.volley : null;
    }

    /** Launch velocity of a rocket from the muzzle that reaches {@code over} in {@code ticks}: where the barrel points. */
    private static Vec3 aim(WeaponData data, Vec3 pivot, Vec3 over, int ticks) {
        double gravity = data.param("gravity");
        Vec3 aim = velocity(pivot, over, ticks, gravity);
        for (int i = 0; i < 2; i++) aim = velocity(pivot.add(aim.normalize().scale(data.aim().muzzleLength())), over, ticks, gravity); // the muzzle moves with the elevation
        return aim;
    }

    /** A point along the barrel. */
    private static Vec3 barrel(TurretBaseBlockEntity turret, WeaponData data, Volley volley) {
        return turret.pivot(data).add(volley.aim().scale(8));
    }

    /** How far above {@code centre} rockets may split: split_height, or a block under the roof; negative when that is under min_split_height. */
    private static double height(Level level, WeaponData data, Vec3 centre, Vec3 pivot) {
        double full = data.param("split_height");
        // A little towards the turret: a crosshair on a wall lies in the wall's face, and a ray straight up from there finds the wall.
        Vec3 aside = new Vec3(pivot.x - centre.x, 0, pivot.z - centre.z).normalize().scale(0.1);
        BlockHitResult roof = level.clip(new ClipContext(centre.add(aside.x, 0.1, aside.z), centre.add(aside.x, full + 1, aside.z),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
        double height = roof.getType() == HitResult.Type.MISS ? full : roof.getLocation().y - centre.y - 1;
        return height < Math.min(full, data.param("min_split_height")) - 1e-4 ? -1 : height;
    }

    /**
     * The volley that comes down on {@code centre}, or null when there is no room over it or no clear way in. Every rocket
     * splits at the same height, on a circle at 0.7 of the area's radius, and is checked along its own arc from its own tube;
     * a split point behind something, or one its arc does not reach, gives way to the point over the centre. Never looks into
     * a chunk that is not loaded (an Overwatch crosshair reaches that far).
     */
    @Nullable
    public static Volley plan(TurretBaseBlockEntity turret, WeaponData data, Vec3 centre) {
        Level level = turret.getLevel();
        if (!level.hasChunkAt(Mth.floor(centre.x), Mth.floor(centre.z))) return null;
        Vec3 pivot = turret.pivot(data);
        double height = height(level, data, centre, pivot), gravity = data.param("gravity");
        if (height < 0) return null;
        double spread = data.param("spread_radius") * height / data.param("split_height");
        Vec3 over = centre.add(0, height, 0);
        int rockets = Math.max(1, Math.round(data.param("rockets")));
        double circle = rockets == 1 ? 0 : spread * Mth.SQRT_OF_TWO / 2; // a lone rocket splits over the middle
        double distance = over.subtract(pivot).horizontalDistance();
        double usual = Mth.clamp(20 + 0.6 * distance, 30, 70), shortest = Math.max(8, distance / MAX_SPEED);
        flights:
        for (double share : FLIGHTS) {
            int ticks = (int) Math.ceil(Math.max(shortest, usual * share));
            Vec3 aim = aim(data, pivot, over, ticks);
            Vec3 local = turret.toLocal(aim);
            float elevation = TargetSelector.elevation(local);
            if (elevation < data.aim().minPitch() || elevation > data.aim().maxPitch()) continue;
            List<Vec3> mouths = new ArrayList<>(rockets), splits = new ArrayList<>(rockets), velocities = new ArrayList<>(rockets);
            for (int i = 0; i < rockets; i++) {
                Vec3 mouth = modelPoint(turret, data, TUBE_MOUTHS[i % TUBE_MOUTHS.length], TargetSelector.yaw(local), -elevation);
                double angle = (i + 0.5) * 2 * Math.PI / rockets;
                Vec3 split = over.add(Math.cos(angle) * circle, 0, Math.sin(angle) * circle);
                if (!level.hasChunkAt(Mth.floor(split.x), Mth.floor(split.z)) || !LineOfSight.clear(level, over, split) || !clear(level, mouth, split, ticks, gravity)) {
                    if (!clear(level, mouth, over, ticks, gravity)) continue flights;
                    split = over;
                }
                mouths.add(mouth);
                splits.add(split);
                velocities.add(velocity(mouth, split, ticks, gravity));
            }
            return new Volley(centre, height, spread, aim.normalize(), mouths, splits, velocities, ticks);
        }
        return null;
    }

    /** Nothing solid (and no unloaded chunk) on the arc from {@code from} that reaches {@code to} in {@code ticks}, in steps of two ticks. */
    private static boolean clear(Level level, Vec3 from, Vec3 to, int ticks, double gravity) {
        Ballistics.Launch arc = new Ballistics.Launch(from, velocity(from, to, ticks, gravity), ticks);
        Vec3 last = from;
        for (int t = 2; t < ticks + 2; t += 2) {
            Vec3 next = arc.at(Math.min(t, ticks), gravity);
            if (!level.hasChunkAt(Mth.floor(next.x), Mth.floor(next.z)) || !LineOfSight.clear(level, last, next)) return false;
            last = next;
        }
        return true;
    }

    private static Vec3 velocity(Vec3 from, Vec3 to, int ticks, double gravity) {
        return to.subtract(from).scale(1.0 / ticks).add(0, gravity * ticks / 2, 0);
    }

    // --- firing ---------------------------------------------------------------------------------

    @Override
    public void onFire(FireContext context) {
        TurretBaseBlockEntity turret = context.turret();
        ServerLevel level = context.level();
        WeaponData data = context.stats().data();
        Vec3 centre = context.manualPoint() != null ? context.manualPoint() : context.target() != null ? context.target().position() : null;
        Volley volley = centre == null ? null : plan(turret, data, centre);
        // Shut off since the last check: the rockets go where that one allowed and split on whatever is new in their way.
        if (volley == null && context.manualPoint() == null) volley = context.state().volley;
        if (volley == null) return;
        context.state().reloadTimer = Math.max(1, Math.round(context.stats().fireInterval()) - REPICK);
        int bomblets = Math.max(1, Math.round(data.param("bomblets")));
        float gravity = data.param("gravity");
        RandomSource random = RandomSource.create(context.seed());
        List<Vec3> points = pattern(volley.centre(), volley.spread(), volley.splits().size() * bomblets, random);
        Bomblet bomblet = new Bomblet(level, context.stats().damage(), data.param("blast_radius"), data.param("knockback"), rule(turret));
        for (int i = 0; i < volley.splits().size(); i++) {
            if (i > 0 && !turret.takeOneAmmo(context.stats(), level)) break; // the turret paid for the first
            List<Vec3> own = points.subList(i * bomblets, (i + 1) * bomblets);
            TurretRocketEntity rocket = new TurretRocketEntity(BastionEntities.TURRET_CLUSTER_ROCKET.get(), level, turret.getBlockPos(), 0, 0, 0, 0, volley.ticks());
            rocket.cluster(gravity, volley.centre(), at -> release(rocket.getId(), at, own, bomblet, random));
            Vec3 mouth = modelPoint(turret, data, TUBE_MOUTHS[i % TUBE_MOUTHS.length]);
            rocket.setPos(mouth);
            rocket.launch(velocity(mouth, volley.splits().get(i), volley.ticks(), gravity));
            level.addFreshEntity(rocket);
        }
        ShotReport.send(context, this, 0, List.of());
    }

    /**
     * Whom a bomblet bursts on and hurts: what the turret's shots may hit at the moment of firing, flyers and mobs inside
     * min_range too (canTarget is for aiming). Holds the turret itself, so a volley in the air keeps its rule when the base is gone.
     */
    public static Predicate<Entity> rule(TurretBaseBlockEntity turret) {
        UUID controller = turret.shooter();
        return e -> Hitscan.canHit(e) && e instanceof LivingEntity living && !living.isInvulnerable() && turret.hits(living, controller);
    }

    /**
     * {@code count} landing points spread evenly over a disc (a sunflower, turned and nudged at random), in order round it,
     * so each run of consecutive ones is the sector under one rocket's split point.
     */
    public static List<Vec3> pattern(Vec3 centre, double spread, int count, RandomSource random) {
        double turn = random.nextDouble() * 2 * Math.PI, nudge = 0.2 * spread / Math.sqrt(count);
        List<Vec3> offsets = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            double r = spread * Math.sqrt((i + 0.5) / count), a = turn + i * GOLDEN_ANGLE;
            offsets.add(new Vec3(Math.cos(a) * r + (random.nextDouble() * 2 - 1) * nudge, 0, Math.sin(a) * r + (random.nextDouble() * 2 - 1) * nudge));
        }
        offsets.sort(Comparator.comparingDouble(o -> (Math.atan2(o.z, o.x) + 2 * Math.PI) % (2 * Math.PI)));
        return offsets.stream().map(centre::add).toList();
    }

    /** A parent rocket splits at {@code from}: one bomblet to each point, at different speeds so the blasts ripple. */
    public static void release(int rocket, Vec3 from, List<Vec3> points, Bomblet bomblet, RandomSource random) {
        List<Bullets.Bullet> falling = new ArrayList<>(points.size());
        float[] speeds = new float[points.size()];
        int[] ids = new int[points.size()];
        for (int i = 0; i < points.size(); i++) {
            Vec3 way = points.get(i).subtract(from);
            speeds[i] = 1 + 0.6f * random.nextFloat();
            Bullets.Bullet bullet = Bullets.create(bomblet.level(), List.of(from), List.of(way.normalize()), speeds[i], way.length() + 6, 0,
                    bomblet.canHit(), bomblet).get(0); // 6 more: ground lower than the centre's
            ids[i] = bullet.id;
            falling.add(bullet);
        }
        BastionNetwork.sendNear(bomblet.level(), from, new ClusterSplit(rocket, from, speeds, ids, points.toArray(Vec3[]::new), -1));
        Bullets.launch(falling);
    }
}
