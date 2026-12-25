package dev.bastion.projectile;

import net.minecraftforge.entity.PartEntity;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.TurretImpactEvent;
import dev.bastion.registry.BastionEntities;
import dev.bastion.turret.TurretHitboxEntity;
import dev.bastion.turret.targeting.TargetFilter;
import dev.bastion.unit.BroodSpiderEntity;
import dev.bastion.unit.SpiderStats;
import dev.bastion.unit.TurretUnit;
import dev.bastion.unit.TurretUnits;
import dev.bastion.weapon.Hitscan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

/**
 * A Brood Cannon capsule (PLAN "Turret 3x3"): flies the Mortar's arc (half the gravity before the move and half after,
 * the parabola the cannon aimed with), passes through creatures (the first valid target it comes down on takes its
 * hitDamage, that one alone: no area; user 2026-10-24). From the first block or water it touches it is a loose body (user
 * 2026-12-25): it bounces, rolls, tips off edges, floats. At rest, and openTicks after it landed at the earliest, it hatches:
 * it rocks for HATCH_TICKS, then breaks and its spiders hop out, as many as its turret's cap and the dimension's total still
 * allow, carrying the filter and numbers it left with; the shell's pieces are the clients' (ShellShards). Both sides run the
 * same motion, the server's word counts. Until it opens it holds its spiders' places in the cap. Never saved (TurretUnits: gone with its chunk).
 */
public class BroodCapsuleEntity extends Projectile implements TurretUnit, GeoEntity {
    private static final RawAnimation HATCHING_CLIP = RawAnimation.begin().thenPlayAndHold("animation.turret_brood_capsule.hatch");
    private static final int FLYING = 0, LOOSE = 1, HATCHING = 2, OPEN = 3;
    /** Ticks the opened pod (nothing to see any more) stays, so that every client has it when it breaks. */
    private static final int LINGER = 10;
    /** Ticks it rocks and cracks before it breaks (the hatch clip), within openTicks. */
    public static final int HATCH_TICKS = 12;
    /** Ticks past openTicks after which it hatches even if it is still rolling (a long stair, a stream). */
    private static final int ROLL_MAX = 80;
    /** Half its thickness as it rolls (blocks). */
    private static final float RADIUS = 0.36f;
    /** How deep it sits in water. */
    private static final double DRAUGHT = 0.35;
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(BroodCapsuleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> GRAVITY = SynchedEntityData.defineId(BroodCapsuleEntity.class, EntityDataSerializers.FLOAT);
    private BlockPos home = BlockPos.ZERO;
    private TargetFilter filter = new TargetFilter();
    @Nullable
    private UUID owner;
    private SpiderStats stats = new SpiderStats(16, 0.27f, 8, 20, 16, 15, 4, 200, 5, 8, 60);
    private int units, cap, openTicks;
    /** Ticks since it first touched a floor or water; -1 before. */
    private int landedFor = -1;
    /** Ticks it has been hatching, then ticks since it opened. */
    private int stateTicks;
    /** Client: how it lies, now and a tick ago, and how it turns (axis x radians a tick). */
    public final Quaternionf turn = new Quaternionf(), turnBefore = new Quaternionf();
    private final Vector3f spin = new Vector3f();
    private boolean released;
    /** The creature it was fired at (null: an Overwatch point), and what it deals to one it comes down on. */
    @Nullable
    private UUID aimedAt;
    private float hitDamage;
    /** It has hit a creature on the way down (once only). */
    private boolean struck;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public BroodCapsuleEntity(EntityType<? extends BroodCapsuleEntity> type, Level level) {
        super(type, level);
    }

    public BroodCapsuleEntity(Level level, BlockPos home, TargetFilter filter, @Nullable UUID owner, SpiderStats stats, int units, int cap, int openTicks,
                              float gravity) {
        this(BastionEntities.TURRET_BROOD_CAPSULE.get(), level);
        this.home = home.immutable();
        this.filter = filter.copy();
        this.owner = owner;
        this.stats = stats;
        this.units = units;
        this.cap = cap;
        this.openTicks = openTicks;
        entityData.set(GRAVITY, gravity);
    }

    /** Fired at {@code target} (the cannon spreads its next shots over others); {@code damage} to a creature it lands on. */
    public BroodCapsuleEntity aim(@Nullable LivingEntity target, float damage) {
        this.aimedAt = target == null ? null : target.getUUID();
        this.hitDamage = damage;
        return this;
    }

    /** The creature it was fired at, until it opens. */
    @Nullable
    public UUID aimedAt() {
        return released ? null : aimedAt;
    }

    public void launch(Vec3 velocity) {
        setDeltaMovement(velocity);
        hasImpulse = true;
    }

    /** Broken open: only its spiders and the pieces of its shell are left. */
    public boolean isOpen() {
        return entityData.get(STATE) == OPEN;
    }

    /** Rocking and cracking, about to break: for how many ticks (0: not yet). */
    public int hatchingFor() {
        return entityData.get(STATE) == HATCHING ? stateTicks : 0;
    }

    /** Client: its shell has just flown apart, a tick before the server's state arrives. */
    public void broken() {
        enter(OPEN);
    }

    public boolean flying() {
        return entityData.get(STATE) == FLYING;
    }

    @Override
    public BlockPos home() {
        return home;
    }

    @Override
    public int unitWeight() {
        return released ? 0 : units;
    }

    @Override
    public void tick() {
        super.tick();
        boolean client = level().isClientSide;
        if (!client && !TurretUnits.ticked(this)) {
            discard(); // back from an unloaded chunk: gone
            return;
        }
        int state = entityData.get(STATE);
        if (state >= HATCHING) stateTicks++;
        if (state == OPEN) {
            if (!client && stateTicks >= LINGER) discard();
            return;
        }
        Vec3 before = position();
        if (state == FLYING) fly();
        else roll();
        if (client) {
            turn(position().subtract(before));
            return;
        }
        hasImpulse = true; // velocity to clients every tick, so they follow it
        if (getY() < level().getMinBuildHeight() - 16) discard();
        if (landedFor < 0 || isRemoved()) return;
        landedFor++;
        int hatch = Math.min(HATCH_TICKS, openTicks);
        if (state != HATCHING && landedFor > openTicks - hatch && (openTicks == 0 || resting() || landedFor > openTicks + ROLL_MAX)) enter(HATCHING);
        if (entityData.get(STATE) == HATCHING && stateTicks >= hatch) open((ServerLevel) level()); // open_ticks 0: at once
    }

    private void enter(int state) {
        entityData.set(STATE, state);
        stateTicks = 0;
    }

    /** On the Mortar's arc, up to the first thing it touches. */
    private void fly() {
        float gravity = entityData.get(GRAVITY);
        setDeltaMovement(getDeltaMovement().add(0, -gravity / 2, 0));
        Vec3 motion = getDeltaMovement(), to = position().add(motion);
        BlockHitResult hit = level().clip(new ClipContext(position(), to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        boolean wet = hit.getType() != HitResult.Type.MISS && level().getBlockState(hit.getBlockPos()).getCollisionShape(level(), hit.getBlockPos()).isEmpty();
        if (!level().isClientSide && hitDamage > 0 && !struck && motion.y < 0) { // on a head on the way down, above what it stops on: that creature alone
            Vec3 end = hit.getType() == HitResult.Type.MISS ? to : hit.getLocation();
            EntityHitResult head = ProjectileUtil.getEntityHitResult(level(), this, position(), end, getBoundingBox().expandTowards(end.subtract(position())).inflate(0.3),
                    Hitscan.throughParts(this::hits)); // a part (not a severed one: not pickable) stands for its parent
            if (head != null) {
                struck = true;
                Entity met = head.getEntity();
                Hitscan.damage(Hitscan.owner(met), BastionDamageTypes.turretShot(level()), hitDamage,
                        TurretRocketEntity.impactPoint(met, position(), end.subtract(position())), motion, EntityType.getKey(getType()),
                        met instanceof PartEntity<?> ? met : null);
            }
        }
        if (hit.getType() == HitResult.Type.MISS && motion.y < 0 && motion.horizontalDistanceSqr() > 1e-6) { // its shell, ahead of its middle, meets a wall
            Vec3 ahead = motion.multiply(1, 0, 1).normalize().scale(getBbWidth() / 2);
            BlockHitResult wall = level().clip(new ClipContext(position(), to.add(ahead), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (wall.getType() != HitResult.Type.MISS && wall.getDirection().getAxis().isHorizontal()) hit = wall;
        }
        if (hit.getType() == HitResult.Type.MISS) {
            setPos(to);
            setDeltaMovement(motion.add(0, -gravity / 2, 0));
            return;
        }
        // From here on it has a body: clear of what it met, and of anything else its middle flew past.
        enter(LOOSE);
        Direction face = hit.getDirection();
        double half = getBbWidth() / 2 + 0.01;
        setPos(wet ? hit.getLocation() : hit.getLocation().add(face.getStepX() * half, face == Direction.DOWN ? -getBbHeight() - 0.01 : 0, face.getStepZ() * half));
        if (!level().noCollision(this)) {
            Vec3 middle = getBoundingBox().getCenter();
            level().findFreePosition(this, Shapes.create(AABB.ofSize(middle, 1, 1, 1)), middle, getBbWidth(), getBbHeight(), getBbWidth())
                    .ifPresent(free -> setPos(free.subtract(0, getBbHeight() / 2, 0)));
        }
        if (wet) { // into water, from above or into the side of a fall: most of its speed goes into the splash
            setDeltaMovement(motion.multiply(0.4, 0.25, 0.4));
            landed(-motion.y);
        } else if (face.getAxis().isHorizontal()) {
            setDeltaMovement(face.getStepX() != 0 ? -motion.x * 0.4 : motion.x * 0.7, motion.y, face.getStepZ() != 0 ? -motion.z * 0.4 : motion.z * 0.7);
        } else if (face == Direction.DOWN) {
            setDeltaMovement(motion.x, 0, motion.z);
        } else {
            setDeltaMovement(bounced(motion));
        }
    }

    /** Loose: gravity, floors and walls it bounces off, friction, edges it tips over, water that carries it. */
    private void roll() {
        double depth = isInFluidType() ? getFluidTypeHeight(getMaxHeightFluidType()) : 0;
        Vec3 v = getDeltaMovement().add(0, -entityData.get(GRAVITY), 0);
        if (depth > 0) {
            if (landedFor < 0) landed(-v.y); // off a wall into the water: it may never touch a floor
            v = v.add(0, entityData.get(GRAVITY) * Math.min(2, depth / DRAUGHT), 0).scale(0.82);
        }
        Vec3 before = position();
        move(MoverType.SELF, v);
        Vec3 went = position().subtract(before);
        double x = horizontalCollision && Math.abs(went.x - v.x) > 1e-4 ? -v.x * 0.4 : v.x, z = horizontalCollision && Math.abs(went.z - v.z) > 1e-4 ? -v.z * 0.4 : v.z;
        if (!verticalCollisionBelow) {
            setDeltaMovement(x, verticalCollision ? 0 : v.y, z);
            return;
        }
        if (v.y < -entityData.get(GRAVITY) - 0.1) {
            setDeltaMovement(bounced(new Vec3(x, v.y, z)));
            return;
        }
        Vec3 lean = lean();
        x = x * 0.9 + lean.x * 0.05;
        z = z * 0.9 + lean.z * 0.05;
        boolean still = x * x + z * z < 1e-4 && lean == Vec3.ZERO;
        setDeltaMovement(still ? 0 : x, 0, still ? 0 : z);
        if (landedFor < 0) landedFor = 0;
    }

    /** Off a floor it hit at {@code v}: a heavy pod, so low; an uneven one, so a little to one side (the server says which). */
    private Vec3 bounced(Vec3 v) {
        double impact = -v.y, keep = impact > 0.5 ? 0.45 : 0.7;
        Vec3 away = new Vec3(v.x * keep, Math.min(0.26, impact * 0.32), v.z * keep);
        if (!level().isClientSide) {
            away = away.yRot((float) random.nextGaussian() * 0.25f).add(random.nextGaussian() * impact * 0.03, 0, random.nextGaussian() * impact * 0.03);
        }
        landed(impact);
        return away;
    }

    private void landed(double impact) {
        if (landedFor < 0) landedFor = 0;
        if (level() instanceof ServerLevel level) {
            BastionNetwork.sendNear(level, blockPosition(), new TurretImpactEvent(position(), TurretImpactEvent.BROOD_LAND, (float) Mth.clamp(impact, 0.2, 1), Vec3.ZERO, getId()));
        }
    }

    /** With nothing under its middle, the way it tips: away from what still holds its rim. Zero when it lies well. */
    private Vec3 lean() {
        if (held(0, 0)) return Vec3.ZERO;
        double x = 0, z = 0;
        for (int i = 0; i < 8; i++) {
            double dx = Math.cos(i * Math.PI / 4), dz = Math.sin(i * Math.PI / 4), rim = getBbWidth() / 2 - 0.03;
            if (!held(dx * rim, dz * rim)) continue;
            x -= dx;
            z -= dz;
        }
        double length = Math.hypot(x, z);
        return length < 0.5 ? Vec3.ZERO : new Vec3(x / length, 0, z / length); // held on both sides: over a gap it does not fit through
    }

    private boolean held(double dx, double dz) {
        return level().getBlockCollisions(this, new AABB(getX() + dx - 0.02, getY() - 0.06, getZ() + dz - 0.02, getX() + dx + 0.02, getY() - 0.001, getZ() + dz + 0.02)).iterator().hasNext();
    }

    private boolean resting() {
        Vec3 v = getDeltaMovement();
        return v.horizontalDistanceSqr() < 9e-4 && (verticalCollisionBelow || isInFluidType() && Math.abs(v.y) < 0.03);
    }

    /** Client: it tumbles in the air, rolls with the ground under it, and ends up lying on its side. */
    private void turn(Vec3 went) {
        turnBefore.set(turn);
        if (flying()) {
            if (spin.lengthSquared() == 0 && went.horizontalDistanceSqr() > 1e-6) {
                Vec3 ahead = went.multiply(1, 0, 1).normalize();
                spin.set((float) ahead.z * 0.16f, 0.05f, (float) -ahead.x * 0.16f);
            }
        } else if (verticalCollisionBelow) {
            spin.lerp(new Vector3f((float) went.z / RADIUS, 0, (float) -went.x / RADIUS), 0.7f);
        } else if (isInFluidType()) {
            spin.mul(0.85f);
        }
        float angle = spin.length();
        if (angle > 1e-4f) new Quaternionf().fromAxisAngleRad(new Vector3f(spin).div(angle), angle).mul(turn, turn);
        if (!flying() && (verticalCollisionBelow || isInFluidType()) && went.horizontalDistanceSqr() < 0.01) {
            Vector3f up = turn.transform(new Vector3f(0, 1, 0)), side = new Vector3f(up.x, 0, up.z);
            if (side.length() < 0.1f) side.set(1, 0, 0);
            new Quaternionf().slerp(new Quaternionf().rotationTo(up, side.normalize()), 0.14f).mul(turn, turn);
        }
        turn.normalize();
    }

    /** What it may hurt on the way down: its turret's valid targets, never a unit or a turret. */
    private boolean hits(Entity entity) {
        return entity instanceof LivingEntity living && living.isAlive() && !(entity instanceof TurretUnit) && !(entity instanceof TurretHitboxEntity)
                && filter.test(living, owner);
    }

    /** The shell breaks and the spiders hop out of it, each its own way (straight up, clear of the wall, where one is in the way). */
    private void open(ServerLevel level) {
        enter(OPEN);
        BastionNetwork.sendNear(level, blockPosition(), new TurretImpactEvent(position(), TurretImpactEvent.BROOD_OPEN, 1, getDeltaMovement(), getId()));
        released = true; // its places pass to the spiders: the room below no longer counts them twice
        int n = Math.min(units, TurretUnits.room(level, home, cap));
        double start = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < n; i++) {
            double angle = start + (i + random.nextDouble() * 0.5) * Math.PI * 2 / n;
            Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle)), at = position().add(out.scale(0.3));
            AABB body = BastionEntities.BROOD_SPIDER.get().getAABB(at.x, at.y, at.z);
            double speed = 0.16 + random.nextDouble() * 0.08;
            if (!level.noCollision(body)) {
                double wide = body.getXsize(), high = body.getYsize();
                Vec3 middle = position().add(0, high / 2, 0);
                at = level.findFreePosition(null, Shapes.create(AABB.ofSize(middle, 0.6, 0.2, 0.6)), middle, wide, high, wide).map(free -> free.subtract(0, high / 2, 0)).orElse(position());
                speed = 0;
            }
            BroodSpiderEntity spider = BroodSpiderEntity.create(level, at, home, filter, owner, stats);
            float yaw = (float) Math.toDegrees(Mth.atan2(-out.x, out.z));
            spider.moveTo(at.x, at.y, at.z, yaw, 0);
            spider.setYBodyRot(yaw);
            spider.setYHeadRot(yaw);
            spider.setDeltaMovement(out.scale(speed).add(0, 0.26 + random.nextDouble() * 0.1, 0));
            level.addFreshEntity(spider);
            TurretUnits.ticked(spider); // counted from now
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        TurretUnits.forget(this);
        super.remove(reason);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    /** A portal would recreate it without its home, filter, numbers and gravity (never saved, never cloned). */
    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(STATE, FLYING);
        entityData.define(GRAVITY, 0.05f);
    }

    /** No footsteps from a rolling pod. */
    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    /** It rolls over plates and tripwires without setting them off. */
    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STATE.equals(key) && level().isClientSide) stateTicks = 0;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "hatch", 0, state -> entityData.get(STATE) == HATCHING ? state.setAndContinue(HATCHING_CLIP) : PlayState.STOP));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
