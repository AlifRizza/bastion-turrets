package dev.bastion.turret.targeting;

import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretHitboxEntity;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Target search and validation, PLAN 4.5. The turret searches every 10 ticks and re-validates its
 * current target every tick: filter, weapon filter, range, pitch limits, then line of sight.
 */
public final class TargetSelector {
    private TargetSelector() {
    }

    /** Best valid target by the filter's priority (nearest breaks ties), or null. */
    @Nullable
    public static LivingEntity find(TurretBaseBlockEntity turret, StatSheet stats, WeaponType type) {
        List<LivingEntity> all = findAll(turret, stats, type, 1);
        return all.isEmpty() ? null : all.get(0);
    }

    /** Up to {@code limit} valid targets, best first by the filter's priority (Missile Launcher salvos spread over them). */
    public static List<LivingEntity> findAll(TurretBaseBlockEntity turret, StatSheet stats, WeaponType type, int limit) {
        Vec3 pivot = turret.pivot(stats.data());
        AABB area = new AABB(pivot, pivot).inflate(stats.range());
        Comparator<LivingEntity> nearest = Comparator.comparingDouble(e -> e.distanceToSqr(pivot));
        Comparator<LivingEntity> order = type.targetOrder(switch (turret.filter().priority) {
            case NEAREST -> nearest;
            case LOWEST_HEALTH -> Comparator.<LivingEntity>comparingDouble(LivingEntity::getHealth).thenComparing(nearest);
            case HIGHEST_THREAT -> Comparator.<LivingEntity>comparingDouble(e -> -threat(e, turret)).thenComparing(nearest);
        });
        List<LivingEntity> sorted = turret.getLevel().getEntitiesOfClass(LivingEntity.class, area, e -> isCandidate(turret, e, stats, type)).stream()
                .sorted(order).toList();
        return type.rank(turret, sorted, stats).stream()
                .filter(e -> type.sight(turret, e, stats) != null)
                .limit(limit)
                .toList();
    }

    /**
     * A random valid target for shots under {@code controller}'s rule (null: the filter's, also while someone steers the
     * turret), or null: candidates drawn at random until one is in sight, so it takes only as many sight checks as needed.
     */
    @Nullable
    public static LivingEntity random(TurretBaseBlockEntity turret, StatSheet stats, WeaponType type, @Nullable UUID controller, RandomSource random) {
        Vec3 pivot = turret.pivot(stats.data());
        List<LivingEntity> candidates = new ArrayList<>(turret.getLevel().getEntitiesOfClass(LivingEntity.class,
                new AABB(pivot, pivot).inflate(stats.range()), e -> isCandidate(turret, e, stats, type, controller)));
        while (!candidates.isEmpty()) {
            LivingEntity pick = candidates.remove(random.nextInt(candidates.size()));
            if (type.sight(turret, pick, stats) != null) return pick;
        }
        return null;
    }

    public static boolean isCandidate(TurretBaseBlockEntity turret, LivingEntity entity, StatSheet stats, WeaponType type) {
        return isCandidate(turret, entity, stats, type, turret.shooter());
    }

    /** As above for a shot fired under {@code controller}'s control (null: the filter's), whoever steers the turret now. */
    public static boolean isCandidate(TurretBaseBlockEntity turret, LivingEntity entity, StatSheet stats, WeaponType type, @Nullable UUID controller) {
        // Not pickable = no shot ever hits it (Hitscan.canHit): the ender dragon.
        return entity.isAlive() && entity.isPickable() && !entity.isSpectator() && !entity.isInvulnerable() && !(entity instanceof TurretHitboxEntity)
                && turret.hits(entity, controller) && type.canTarget(entity, turret)
                && entity.distanceToSqr(turret.pivot(stats.data())) <= stats.range() * stats.range();
    }

    /**
     * PLAN 4.5 "highest threat": a mob attacking the owner or this turret first, then one hunting any player,
     * then by attack damage.
     */
    private static double threat(LivingEntity entity, TurretBaseBlockEntity turret) {
        AttributeInstance attack = entity.getAttribute(Attributes.ATTACK_DAMAGE);
        double damage = attack == null ? 0 : attack.getValue();
        if (!(entity instanceof Mob mob)) return damage;
        if (mob.getTarget() instanceof TurretHitboxEntity hitbox && turret.getBlockPos().equals(hitbox.base())) return damage + 1000;
        if (!(mob.getTarget() instanceof Player hunted)) return damage;
        return damage + (hunted.getUUID().equals(turret.owner()) ? 1000 : 100);
    }

    /**
     * Where to shoot: the body centre when visible, else the head; null if neither is visible within pitch limits. The
     * centre, not the head (user 2026-10-31): body-part mods then see a shot from the side take a limb, from the front the head.
     */
    @Nullable
    public static Vec3 aimPoint(TurretBaseBlockEntity turret, LivingEntity entity, StatSheet stats) {
        return firstVisible(turret, stats, entity.getBoundingBox().getCenter(), entity.getEyePosition());
    }

    /** The first of {@code points} within the pitch limits and in line of sight from the muzzle, or null. */
    @Nullable
    public static Vec3 firstVisible(TurretBaseBlockEntity turret, StatSheet stats, Vec3... points) {
        Vec3 pivot = turret.pivot(stats.data());
        for (Vec3 point : points) {
            Vec3 toPoint = point.subtract(pivot);
            float elevation = elevation(turret.toLocal(toPoint));
            if (elevation < stats.data().aim().minPitch() || elevation > stats.data().aim().maxPitch()) continue;
            Vec3 muzzle = pivot.add(toPoint.normalize().scale(stats.data().aim().muzzleLength()));
            if (LineOfSight.clear(turret.getLevel(), muzzle, point)) return point;
        }
        return null;
    }

    /**
     * A flying kind (whether or not it is in the air right now): phantoms and ghasts, bees and parrots, bats, blazes, vexes,
     * allays, the Wither, the dragon, and anything without gravity (other mods' flyers). One list for every weapon that
     * cares (the Mortar never shells one, the Anti-Air shoots only those in the air). A flyer whose mod sets its gravity
     * flag only while it moves (FlyingMoveControl with hoversInPlace false, like the Wither's) counts through its class,
     * not the flag; an unlisted one of those flickers in and out while it hovers. Types in {@link #GROUNDED} switch gravity
     * off to stand still and are no flyers.
     */
    public static boolean flyingKind(Entity entity) {
        return entity instanceof FlyingMob || entity instanceof FlyingAnimal || entity instanceof AmbientCreature || entity instanceof Blaze
                || entity instanceof Vex || entity instanceof Allay || entity instanceof WitherBoss || entity instanceof EnderDragon
                || entity.isNoGravity() && !entity.getType().is(GROUNDED);
    }

    /**
     * Entity types that stand on the ground though their gravity is off (data/bastion/tags/entity_types): MmmMmmMmmMmm's
     * Target Dummy, so the ground-only weapons shoot it too (user 2026-11-22: DPS of every turret on it).
     */
    public static final TagKey<EntityType<?>> GROUNDED = TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation("bastion", "grounded"));

    /** Degrees above the horizon (Minecraft pitch is the negative of this). */
    public static float elevation(Vec3 direction) {
        return (float) (Mth.atan2(direction.y, direction.horizontalDistance()) * Mth.RAD_TO_DEG);
    }

    /** Minecraft yaw for a direction: 0 faces +Z (south), 90 faces -X (west). */
    public static float yaw(Vec3 direction) {
        return (float) (Mth.atan2(direction.z, direction.x) * Mth.RAD_TO_DEG) - 90f;
    }
}
