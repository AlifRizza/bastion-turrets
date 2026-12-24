package dev.bastion.projectile;

import net.minecraftforge.entity.PartEntity;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.damage.BastionExplosion;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.TurretImpactEvent;
import dev.bastion.registry.BastionEntities;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretHitboxEntity;
import dev.bastion.weapon.FirePatches;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.LeadSolver;
import dev.bastion.weapon.StaticFields;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Rocket from a Rocket Launcher Turret, homing missile from a Missile Launcher Turret, shell from a Mortar, parent rocket
 * from a Cluster Battery, the big shell of a Cataclysm Firestorm, or a Harbinger's micro missile (same class, six entity types). A rocket flies straight; a missile launches slanting up, then steers toward its target with a
 * limited turn rate, picking a new valid target if its own dies; a shell falls on a ballistic arc and leaves a fire patch
 * (FirePatches); a parent rocket flies an arc too and splits into bomblets at its end (ClusterBatteryWeapon). All others explode on the first block or valid target they meet, or in the air when the fuel runs out.
 * Valid = what the firing turret's filter would shoot; they fly past everything else, and the blast spares it too. A shot
 * fired under Overwatch control hits by the controller's rule instead, except a missile chasing for the filter: one fired
 * with no lock, or whose lock is gone (user 2026-10-22).
 * Short-lived, so never saved.
 */
public class TurretRocketEntity extends Projectile implements GeoEntity {
    /** How far a missile looks for a new target when its own dies. */
    public static final double RETARGET_RANGE = 10;
    private double retargetRange = RETARGET_RANGE;
    /** Ticks in a row a swarm missile flies on without a target, and the most it spends climbing. */
    private static final int LOST_FUEL = 20, MAX_CLIMB_TICKS = 40;
    private int lost;
    private double climbTo = Double.NEGATIVE_INFINITY;
    private float weave, weavePhase;
    /** Where a weaving missile is headed; its velocity winds round this. */
    @Nullable
    private Vec3 heading;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    @Nullable
    private BlockPos turret;
    private float damage, splashDamage, splashRadius, knockback;
    private int fuel = 100;
    // Homing (missiles only): turn rate in radians per tick, 0 = dumb-fire rocket.
    private float turnRate, cruiseSpeed, acceleration;
    private int homingDelay, age;
    @Nullable
    private LivingEntity homingTarget;
    /** The homing target's velocity, smoothed over a few ticks. */
    private Vec3 targetVelocity = Vec3.ZERO;
    private int blastKind = TurretImpactEvent.ROCKET_BLAST;
    /** Mortar shells: blocks per tick per tick pulled down (server side; clients get the velocity every tick). */
    private float gravity;
    /** Fired under Overwatch control: once its target is gone the filter decides, and the new target is a random one. */
    private boolean randomRetarget;
    /** The Overwatch controller this was fired under (null: the turret's filter decides), kept for the flight (see randomRetarget). */
    @Nullable
    private UUID controller;
    @Nullable
    private FirePatches.Patch firePatch;
    @Nullable
    private StaticFields.Field shrapnel;
    /** Cluster Battery parent rockets: what happens where it splits (instead of an explosion), and the middle of its volley's area. */
    @Nullable
    private Consumer<Vec3> split;
    @Nullable
    private Vec3 dropPoint;

    public TurretRocketEntity(EntityType<? extends TurretRocketEntity> type, Level level) {
        super(type, level);
    }

    public TurretRocketEntity(Level level, BlockPos turret, float damage, float splashDamage, float splashRadius, float knockback, int fuel) {
        this(BastionEntities.TURRET_ROCKET.get(), level, turret, damage, splashDamage, splashRadius, knockback, fuel);
    }

    public TurretRocketEntity(EntityType<? extends TurretRocketEntity> type, Level level, BlockPos turret, float damage, float splashDamage,
                              float splashRadius, float knockback, int fuel) {
        this(type, level);
        this.turret = turret.immutable();
        if (level.getBlockEntity(turret) instanceof TurretBaseBlockEntity base) this.controller = base.shooter();
        this.damage = damage;
        this.splashDamage = splashDamage;
        this.splashRadius = splashRadius;
        this.knockback = knockback;
        this.fuel = fuel;
    }

    /**
     * Turns this into a homing missile: after {@code delay} ticks of straight flight it steers toward {@code target}
     * at up to {@code turnDegrees} per tick, speeding up by {@code acceleration} per tick to {@code cruiseSpeed}.
     */
    public TurretRocketEntity homing(@Nullable LivingEntity target, float turnDegrees, float cruiseSpeed, float acceleration, int delay) {
        this.homingTarget = target;
        this.turnRate = turnDegrees * Mth.DEG_TO_RAD;
        this.cruiseSpeed = cruiseSpeed;
        this.acceleration = acceleration;
        this.homingDelay = delay;
        this.blastKind = TurretImpactEvent.MISSILE_BLAST;
        return this;
    }

    /** Hits by the turret's filter even when fired under control: a controlled missile chasing a filter target (user 2026-10-22). */
    public TurretRocketEntity underFilter() {
        this.controller = null;
        return this;
    }

    /** A controlled missile: when its target is gone it turns to the filter's rule and a random filter target near it. */
    public TurretRocketEntity randomRetarget() {
        this.randomRetarget = true;
        return this;
    }

    /**
     * One of a Harbinger's swarm: it climbs to {@code height} (world y) before it turns to its target, and winds round its
     * course by {@code weave} of its speed, straightening out as it closes in. Left without anyone to hunt it soon bursts.
     */
    public TurretRocketEntity swarm(double height, float weave, float phase) {
        this.climbTo = height;
        this.blastKind = TurretImpactEvent.MICRO_BLAST;
        this.weave = weave;
        this.weavePhase = phase;
        return this;
    }

    /** How far it looks for another target once its own is gone (blocks). */
    public TurretRocketEntity retargetRange(double blocks) {
        this.retargetRange = blocks;
        return this;
    }

    /** Turns this into a mortar shell: it falls with {@code gravity} and leaves {@code patch} where it lands. */
    public TurretRocketEntity ballistic(float gravity, FirePatches.Patch patch) {
        this.gravity = gravity;
        this.firePatch = patch;
        this.blastKind = TurretImpactEvent.MORTAR_BLAST;
        return this;
    }

    /**
     * Turns this into a Cluster Battery parent rocket: it flies its arc through everything alive and hands {@code split} the
     * spot where its fuel ends or a block stops it. {@code fuel} ticks of flight end exactly on the arc's point for them.
     */
    public TurretRocketEntity cluster(float gravity, Vec3 dropPoint, Consumer<Vec3> split) {
        this.gravity = gravity;
        this.dropPoint = dropPoint;
        this.split = split;
        return this;
    }

    /** The middle of the area a parent rocket's volley, or a Firestorm's shell, comes down on; null for every other rocket. */
    @Nullable
    public Vec3 dropPoint() {
        return dropPoint;
    }

    /** Leaves this area of shrapnel on the ground under its blast (Salvo Pod Mk2). */
    public TurretRocketEntity shrapnel(StaticFields.Field area) {
        this.shrapnel = area;
        return this;
    }

    public void launch(Vec3 velocity) {
        setDeltaMovement(velocity);
        double horizontal = velocity.horizontalDistance();
        setYRot((float) (Math.atan2(velocity.x, velocity.z) * 180 / Math.PI));
        setXRot((float) (Math.atan2(velocity.y, horizontal) * 180 / Math.PI));
        yRotO = getYRot();
        xRotO = getXRot();
    }

    @Override
    public void tick() {
        super.tick();
        if (split != null && fuel <= 0) { // flew its whole arc: before looking a step further, where a roof may be
            explode(position(), null, null, Vec3.ZERO);
            return;
        }
        if (!level().isClientSide && turnRate > 0) steer();
        // Gravity half before and half after the move: the shell then follows the exact parabola the Mortar aimed with.
        boolean falling = !level().isClientSide && gravity > 0;
        if (falling) setDeltaMovement(getDeltaMovement().add(0, -gravity / 2, 0));
        Vec3 motion = getDeltaMovement();
        if (!level().isClientSide) {
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS) {
                Vec3 normal = hit instanceof BlockHitResult block ? Vec3.atLowerCornerOf(block.getDirection().getNormal()) : Vec3.ZERO;
                if (hit instanceof EntityHitResult entityHit) { // a multipart mob's part: the hit is on its parent, at the part
                    Entity met = entityHit.getEntity();
                    explode(impactPoint(met, position(), motion), Hitscan.owner(met), met instanceof PartEntity<?> ? met : null, normal);
                } else {
                    explode(hit.getLocation(), null, null, normal);
                }
                return;
            }
            if (--fuel <= 0 && split == null) {
                explode(position(), null, null, Vec3.ZERO);
                return;
            }
        }
        setPos(getX() + motion.x, getY() + motion.y, getZ() + motion.z);
        if (falling) {
            setDeltaMovement(motion.add(0, -gravity / 2, 0));
            hasImpulse = true; // velocity to clients every tick, so they follow the arc
        }
    }

    /**
     * Where a flight from {@code from} along {@code motion} meets {@code target}: an EntityHitResult only carries the
     * target's feet, which made the blast (and the smoke trail running into it) dip to the ground. Falls back to the
     * point of the flight path nearest the target's middle when it only grazed the box. Brood Capsules use it too.
     */
    static Vec3 impactPoint(Entity target, Vec3 from, Vec3 motion) {
        Vec3 to = from.add(motion);
        return target.getBoundingBox().inflate(0.3).clip(from, to).orElseGet(() -> {
            double length = motion.length();
            if (length < 1e-6) return from;
            Vec3 dir = motion.scale(1 / length);
            double t = Mth.clamp(target.getBoundingBox().getCenter().subtract(from).dot(dir), 0, length);
            return from.add(dir.scale(t));
        });
    }

    /** Proportional homing: lead the target, turn the velocity toward it by at most turnRate, accelerate to cruise. */
    private void steer() {
        age++;
        Vec3 velocity = getDeltaMovement();
        double speed = Math.min(cruiseSpeed, velocity.length() + acceleration);
        Vec3 dir = heading != null ? heading : velocity.lengthSqr() < 1e-8 ? new Vec3(0, 1, 0) : velocity.normalize();
        double wind = Math.min(1, age / 12.0); // how wide it weaves: growing at first, none at the target
        // A swarm missile slows as it nears the height it turns at: it hangs there a moment and never runs into the roof above.
        if (climbTo > getY()) speed = Math.min(speed, 0.45 + 0.2 * (climbTo - getY()));
        if (getY() >= climbTo - 0.5 || age > MAX_CLIMB_TICKS) climbTo = Double.NEGATIVE_INFINITY; // up there once: it does not climb again on its way down
        if (age > homingDelay && climbTo == Double.NEGATIVE_INFINITY) {
            if (homingTarget == null || !homingTarget.isAlive()) {
                if (randomRetarget) controller = null;
                homingTarget = retarget();
                targetVelocity = Vec3.ZERO;
                if (homingTarget != null) lost = 0;
                else if (weave > 0 && ++lost >= LOST_FUEL) fuel = 0; // bursts this tick
            }
            if (homingTarget != null) {
                Vec3 aim = homingTarget.getBoundingBox().getCenter();
                double flight = aim.distanceTo(position()) / Math.max(speed, 0.1);
                // Lead on a smoothed velocity: a target thrown about by blasts would make the missile weave.
                targetVelocity = targetVelocity.scale(0.8).add(LeadSolver.velocity(homingTarget).scale(0.2));
                aim = aim.add(targetVelocity.scale(flight));
                double off = aim.distanceTo(position());
                // One of a swarm turns ever tighter, and slower while its target is not ahead, so it never circles a small one.
                double turn = weave > 0 ? turnRate * (1 + 6 / Math.max(off, 1)) : turnRate;
                Vec3 to = aim.subtract(position()).normalize();
                if (weave > 0 && dir.dot(to) < 0.8) speed = Math.max(0.6, speed * 0.8);
                dir = turnToward(dir, to, turn);
                wind = Math.min(wind, Mth.clamp((off - 4) / 12, 0, 1));
            }
        }
        if (weave > 0) {
            heading = dir;
            Vec3 side = dir.cross(Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), over = dir.cross(side);
            double angle = weavePhase + age * 0.5;
            dir = dir.add(side.scale(Math.cos(angle) * weave * wind)).add(over.scale(Math.sin(angle) * weave * wind)).normalize();
        }
        setDeltaMovement(dir.scale(speed));
        hasImpulse = true; // velocity to clients every tick, so the model banks along the curve
    }

    /** The nearest other valid target close to the missile, once its own is gone (a controlled one: a random one). */
    @Nullable
    private LivingEntity retarget() {
        if (randomRetarget) {
            List<LivingEntity> near = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(retargetRange), this::affects);
            return near.isEmpty() ? null : near.get(random.nextInt(near.size()));
        }
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (LivingEntity entity : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(retargetRange), this::affects)) {
            double distance = entity.distanceToSqr(this);
            if (distance < bestDistance) {
                best = entity;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** Rotates unit vector {@code from} toward unit vector {@code to} by at most {@code maxAngle} radians (slerp). */
    static Vec3 turnToward(Vec3 from, Vec3 to, double maxAngle) {
        double angle = Math.acos(Mth.clamp(from.dot(to), -1, 1));
        if (angle <= maxAngle) return to;
        double sin = Math.sin(angle);
        if (sin < 1e-4) return from; // exactly behind: keep flying, the turn starts next tick
        double t = maxAngle / angle;
        return from.scale(Math.sin((1 - t) * angle) / sin).add(to.scale(Math.sin(t * angle) / sin)).normalize();
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return split == null && super.canHitEntity(entity) && Hitscan.throughParts(this::affects).test(entity);
    }

    /** What the firing turret would shoot; with the turret gone, plain hostiles. Never turrets or their parts, nor what no shot hits (the ender dragon). */
    private boolean affects(Entity entity) {
        if (!(entity instanceof LivingEntity living) || entity instanceof TurretHitboxEntity || !living.isAlive() || !living.isPickable()) return false;
        TurretBaseBlockEntity base = turret != null && level().getBlockEntity(turret) instanceof TurretBaseBlockEntity b ? b : null;
        return base == null ? entity instanceof Enemy : base.hits(living, controller);
    }

    /** {@code part}: the part of the multipart {@code direct} it met, for TurretHitEvent (null: its own box). */
    private void explode(Vec3 at, @Nullable Entity direct, @Nullable Entity part, Vec3 normal) {
        if (!(level() instanceof ServerLevel server)) return;
        if (split != null) {
            split.accept(at.add(normal.scale(0.2))); // off the block that stopped it, so the bomblets can leave
            discard();
            return;
        }
        if (direct != null && damage > 0) {
            Hitscan.damage(direct, BastionDamageTypes.turretShot(server), damage, at, getDeltaMovement(), EntityType.getKey(getType()), part);
        }
        BastionExplosion.detonate(server, at, splashRadius, splashDamage, knockback, this::affects, this);
        BastionNetwork.sendNear(server, BlockPos.containing(at), new TurretImpactEvent(at, blastKind, splashRadius / 3.5f, normal, getId()));
        if (firePatch != null) FirePatches.start(server, at, firePatch, null);
        // A little off the face it hit: looking down from inside a wall's face would find that face, not the ground.
        if (shrapnel != null) StaticFields.start(server, at.add(normal.scale(0.1)), shrapnel, this::affects);
        discard();
    }

    /** Drawn as far as it is tracked: vanilla stops at some 26 blocks for a box this small, and the Cluster Battery reaches 56. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128 * 128;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
