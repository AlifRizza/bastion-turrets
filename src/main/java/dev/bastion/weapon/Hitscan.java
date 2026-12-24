package dev.bastion.weapon;

import dev.bastion.api.TurretHitEvent;
import dev.bastion.compat.TargetDummyCompat;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.damage.TurretHurtSounds;
import dev.bastion.mixin.LivingEntityAccessor;
import dev.bastion.turret.TurretHitboxEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/** Instant-hit shots shared by every MVP weapon (PLAN 7): one ray per bullet or pellet. */
public final class Hitscan {
    private Hitscan() {
    }

    /**
     * Entities on the ray (nearest first, at most {@code 1 + pierce}, PLAN 4.6 Penetrator) and where the ray
     * stopped: the last entity when the pierce budget ran out, else the block or the end of range. Each one is a
     * {@link Hit}: a multipart mob is listed once, as its parent, at the first of its boxes the ray met.
     */
    public record Trace(List<EntityHitResult> entities, HitResult end) {
    }

    /** A shot's hit on {@code getEntity()} (a multipart mob's parent), at the point on the box it met; {@code part} = that box's part, null for the mob's own box. */
    public static final class Hit extends EntityHitResult {
        @Nullable
        public final Entity part;

        public Hit(Entity entity, Vec3 location, @Nullable Entity part) {
            super(entity, location);
            this.part = part;
        }
    }

    /** The part a hit met (see {@link Hit}); null for the mob's own box or a plain EntityHitResult. */
    @Nullable
    public static Entity part(EntityHitResult hit) {
        return hit instanceof Hit h ? h.part : null;
    }

    /** What a shot that met {@code entity} hurts: a multipart mob's part (Forge PartEntity) stands for its parent. */
    public static Entity owner(Entity entity) {
        return entity instanceof PartEntity<?> part ? part.getParent() : entity;
    }

    /**
     * {@code canHit} for whatever a ray or projectile meets: a part counts when it is pickable itself (a severed body part
     * is not), its parent is pickable too (the ender dragon is not: turrets keep off it, user 2026-11-10; projectile
     * filters do not ask) and the parent passes {@code canHit}, so every filter (targets, sides, invulnerable) is the parent's.
     */
    public static Predicate<Entity> throughParts(Predicate<Entity> canHit) {
        return e -> e instanceof PartEntity<?> part
                ? part.isPickable() && part.getParent().isPickable() && canHit.test(part.getParent())
                : canHit.test(e);
    }

    public static Trace trace(Level level, Vec3 from, Vec3 direction, double range, Predicate<Entity> canHit, int pierce) {
        Vec3 to = from.add(direction.scale(range));
        BlockHitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
        List<Hit> hits = along(level, from, block.getLocation(), canHit);
        List<EntityHitResult> taken = List.copyOf(hits.size() > pierce + 1 ? hits.subList(0, pierce + 1) : hits);
        // Out of pierce budget: the ray stops in the last target; otherwise it flies on to the block or max range.
        HitResult end = taken.size() == pierce + 1 ? taken.get(pierce) : block;
        return new Trace(taken, end);
    }

    /** Everything {@code canHit} the straight line meets, nearest first, whatever blocks are in the way (the caller looked for those). */
    static List<Hit> along(Level level, Vec3 from, Vec3 blockEnd, Predicate<Entity> canHit) {
        List<Hit> hits = new ArrayList<>();
        for (Entity entity : level.getEntities((Entity) null, new AABB(from, blockEnd).inflate(1), throughParts(canHit))) {
            AABB box = entity.getBoundingBox().inflate(0.1);
            // A ray that starts inside a box hits it there (AABB.clip only counts entering it), as vanilla projectiles do:
            // a mob hugging the muzzle, a Plasma Cannon fragment starting against the next mob in a crowd.
            Optional<Vec3> hit = box.contains(from) ? Optional.of(from) : box.clip(from, blockEnd);
            hit.ifPresent(point -> hits.add(new Hit(owner(entity), point, entity instanceof PartEntity<?> ? entity : null)));
        }
        hits.sort(Comparator.comparingDouble(h -> from.distanceToSqr(h.getLocation())));
        // One hit per mob: its nearest box (part or own) stands, its other boxes neither hit again nor spend the pierce.
        if (hits.size() > 1) { // most steps meet nothing or one box: no set for them
            Set<Entity> seen = new HashSet<>();
            hits.removeIf(h -> !seen.add(h.getEntity()));
        }
        return hits;
    }

    /** First block or entity on the ray; a MISS result still carries the end point for the tracer. */
    public static HitResult trace(Level level, Vec3 from, Vec3 direction, double range, Predicate<Entity> canHit) {
        Trace trace = trace(level, from, direction, range, canHit, 0);
        return trace.entities().isEmpty() ? trace.end() : trace.entities().get(0);
    }

    /** Uniform random direction inside a cone of half-angle {@code degrees}. Same seed, same pattern on every side. */
    public static Vec3 spread(Vec3 direction, float degrees, RandomSource random) {
        if (degrees <= 0) return direction;
        double theta = Math.toRadians(degrees) * Math.sqrt(random.nextDouble());
        double phi = random.nextDouble() * Math.PI * 2;
        Vec3 axis = Math.abs(direction.y) < 0.99 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 u = direction.cross(axis).normalize();
        Vec3 v = direction.cross(u);
        Vec3 offset = u.scale(Mth.cos((float) phi)).add(v.scale(Mth.sin((float) phi)));
        return direction.scale(Math.cos(theta)).add(offset.scale(Math.sin(theta))).normalize();
    }

    /**
     * Applies turret damage (every turret weapon, rocket, blast and burn comes through here; the Arrow Launcher's arrows and
     * a Brood spider's bite hurt through vanilla and call the Target Dummy hooks themselves). Invulnerability frames are
     * cleared first: hitscan weapons fire faster than the vanilla 10-tick window and would otherwise lose most hits; so
     * every hit is a fresh one, and TurretHurtSounds keeps the hurt sounds that come with it in check. A hit of 0 or NaN
     * (a 0/0 from numbers set in bastion-turrets.toml) does nothing: NaN health would be saved with the world.
     */
    public static boolean damage(Entity target, Level level, float amount) {
        return damage(target, BastionDamageTypes.turretShot(level), amount);
    }

    public static boolean damage(Entity target, DamageSource source, float amount) {
        if (!(amount > 0)) return false;
        TargetDummyCompat.beforeTurretHurt(target); // players nearby see a Target Dummy's numbers (MmmMmmMmmMmm)
        target.invulnerableTime = 0;
        boolean hurt = TurretHurtSounds.hurt(target, source, amount);
        TargetDummyCompat.afterTurretHurt(target); // and its DPS
        return hurt;
    }

    /**
     * Runs {@code hits} on {@code target} and puts vanilla's hurt cooldown back as it was. A rapid weapon otherwise keeps
     * its target in a cooldown of its own for good, and a player's blow counts only for what it exceeds that hit by.
     * Returns what {@code hits} does: whether they landed.
     */
    public static boolean aside(Entity target, BooleanSupplier hits) {
        int cooldown = target.invulnerableTime;
        float last = target instanceof LivingEntityAccessor living ? living.bastion$lastHurt() : 0;
        boolean landed = hits.getAsBoolean();
        target.invulnerableTime = cooldown;
        if (target instanceof LivingEntityAccessor living) living.bastion$lastHurt(last);
        return landed;
    }

    /** A hit with a real impact point: {@link TurretHitEvent} first (body-part mods), then the damage. */
    public static boolean damage(Entity target, DamageSource source, float amount, Vec3 hitPos, Vec3 direction, @Nullable ResourceLocation weapon) {
        return damage(target, source, amount, hitPos, direction, weapon, null);
    }

    /** As above, {@code part} = the part of the multipart {@code target} the shot met (null: its own box). */
    public static boolean damage(Entity target, DamageSource source, float amount, Vec3 hitPos, Vec3 direction, @Nullable ResourceLocation weapon,
                                 @Nullable Entity part) {
        if (!(amount > 0)) return false;
        MinecraftForge.EVENT_BUS.post(new TurretHitEvent(target, hitPos, direction, weapon, source, part));
        return damage(target, source, amount);
    }

    /** A bullet's hit: where it met the target, the way it flew, the weapon that fired it, the part it met. */
    public static boolean damage(Bullets.Bullet bullet, EntityHitResult hit, DamageSource source, float amount) {
        return damage(hit.getEntity(), source, amount, hit.getLocation(), bullet.direction, bullet.weapon, part(hit));
    }

    /**
     * Turret hitboxes are skipped: turrets never shoot each other, a turret in the line of fire is not a shield. Rays and
     * projectiles test a multipart mob's parts through {@link #throughParts}: this is then asked of the parent (an ender
     * dragon is not pickable, so turrets never hit it).
     */
    public static boolean canHit(Entity entity) {
        return entity.isPickable() && entity.isAlive() && !entity.isSpectator() && !(entity instanceof TurretHitboxEntity);
    }
}
