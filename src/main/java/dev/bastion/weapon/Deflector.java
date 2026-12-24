package dev.bastion.weapon;

import dev.bastion.Bastion;
import dev.bastion.config.BastionConfig;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.mixin.ArrowInGroundAccessor;
import dev.bastion.mixin.ProjectileAccessor;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.DeflectEvent;
import dev.bastion.turret.TurretBaseBlockEntity;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.DragonFireball;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.entity.projectile.ThrownExperienceBottle;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/**
 * The Repulsor Mk2's and Repulsor Dome's deflector (spec 2026-12-24, 3.2): enemy projectiles that enter the field go back
 * to whoever shot them. It holds deflect_charges, one spent per projectile and one back every deflect_recharge ticks.
 * <p>
 * Each turret puts itself on guard in its tick; the projectiles are looked at when the next level tick starts, before any of
 * them moves, along the way each is about to go: so a bullet of ten blocks a tick cannot jump the field, wherever in the
 * tick it was fired. Only projectiles somebody living shot are tracked, so with none in the air this costs nothing.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID)
public final class Deflector {
    /** A shooter farther off than this is not aimed at: the projectile just turns round. */
    private static final double AIM_RANGE = 64;
    /** Slower ones would hang about in the field. */
    private static final double MIN_SPEED = 0.5;
    private static final float FULL = 1 - 1e-4f;
    /** Every projectile in the air that somebody living shot, and who (kept from its start: a dead shooter can not be looked up). */
    private static final Map<ResourceKey<Level>, Map<Projectile, LivingEntity>> IN_THE_AIR = new HashMap<>();
    private static final Map<ResourceKey<Level>, List<Guard>> GUARDS = new HashMap<>();
    /** Whom a deflected projectile may still hurt; gone with the projectile. */
    private static final Map<Projectile, Predicate<Entity>> DEFLECTED = new WeakHashMap<>();
    /** The deflected potion that is breaking right now: its effects are given without saying where they come from. */
    @Nullable
    private static Projectile splashing;

    private record Guard(TurretBaseBlockEntity turret, WeaponState state, StatSheet stats) {
    }

    private record Incoming(Projectile projectile, LivingEntity shooter, Vec3 entry, double way) {
    }

    private Deflector() {
    }

    /** From the weapon's tick (so never while switched off): recharges it and puts the turret on guard for the next tick. */
    public static void tick(TurretBaseBlockEntity turret, WeaponState state, StatSheet stats) {
        float charges = stats.data().params().getOrDefault("deflect_charges", 0f);
        if (charges <= 0 || !(turret.getLevel() instanceof ServerLevel level)) return;
        state.deflectCharges = state.deflectCharges < 0 ? charges
                : Math.min(charges, state.deflectCharges + 1 / Math.max(0.05f, stats.data().param("deflect_recharge")));
        if (state.deflectCharges >= FULL) GUARDS.computeIfAbsent(level.dimension(), k -> new ArrayList<>()).add(new Guard(turret, state, stats));
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.START || !(event.level instanceof ServerLevel level)) return;
        splashing = null;
        List<Guard> guards = GUARDS.remove(level.dimension());
        Map<Projectile, LivingEntity> flying = IN_THE_AIR.get(level.dimension());
        if (guards == null || flying == null || flying.isEmpty()) return;
        flying.keySet().removeIf(p -> p.isRemoved() || p.level() != level); // one whose leaving nobody told us of
        // The module may have been taken out since the turret's tick.
        for (Guard guard : guards) if (!guard.turret.isRemoved() && guard.turret.inventory().weaponData() == guard.stats.data()) guard(level, guard, flying);
    }

    private static void guard(ServerLevel level, Guard guard, Map<Projectile, LivingEntity> flying) {
        TurretBaseBlockEntity turret = guard.turret;
        WeaponData data = guard.stats.data();
        int cost = Math.round(data.param("energy_per_deflect"));
        if (!turret.hasEnergy(cost)) return;
        // The Range Module widens the field; an Overwatch controller's longer reach does not.
        double radius = data.param("deflect_radius") * (1 + turret.inventory().modifierEffect().range());
        Vec3 middle = turret.pivot(data);
        List<Incoming> incoming = new ArrayList<>();
        for (Map.Entry<Projectile, LivingEntity> entry : flying.entrySet()) {
            Projectile projectile = entry.getKey();
            Vec3 from = projectile.position(), at = entry(from, projectile.getDeltaMovement(), middle, radius);
            if (at == null || !hostile(projectile, entry.getValue(), turret)) continue;
            // One that a wall stops before it gets here must not be lifted through the wall.
            if (at != from && level.clip(new ClipContext(from, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, projectile)).getType() != HitResult.Type.MISS) continue;
            incoming.add(new Incoming(projectile, entry.getValue(), at, from.distanceToSqr(at)));
        }
        incoming.sort(Comparator.comparingDouble(Incoming::way).thenComparingDouble(i -> i.projectile.distanceToSqr(middle)));
        for (Incoming next : incoming) {
            if (guard.state.deflectCharges < FULL || !turret.useEnergy(cost)) return;
            guard.state.deflectCharges = Math.max(0, guard.state.deflectCharges - 1);
            flying.remove(next.projectile);
            Vec3 velocity = deflect(next, turret);
            BastionNetwork.sendNear(level, next.entry, new DeflectEvent(turret.getBlockPos(), next.entry, next.projectile.getId(), velocity, guard.state.deflectCharges < FULL));
        }
    }

    /** Shot by a valid target of this turret, still flying, and nothing the config leaves alone. */
    private static boolean hostile(Projectile projectile, LivingEntity shooter, TurretBaseBlockEntity turret) {
        // An Ender pearl and the rocket that pushes a gliding player hurt nobody.
        if (projectile.isRemoved() || projectile instanceof FishingHook || projectile instanceof ThrownEnderpearl
                || projectile instanceof FireworkRocketEntity rocket && !rocket.isShotAtAngle()) return false;
        // Stuck in a block, or a trident on its way back to its thrower.
        if (projectile instanceof ArrowInGroundAccessor arrow && (arrow.bastion$inGround() || projectile.noPhysics)) return false;
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(projectile.getType());
        return (id == null || !BastionConfig.REPULSOR_IGNORED_PROJECTILES.get().contains(id.toString())) && turret.hits(shooter, null);
    }

    /** Where {@code from} + {@code step} enters the ball round {@code center}: {@code from} itself when inside, null when it does not. */
    @Nullable
    public static Vec3 entry(Vec3 from, Vec3 step, Vec3 center, double radius) {
        Vec3 off = from.subtract(center);
        double c = off.lengthSqr() - radius * radius;
        if (c <= 0) return from;
        double a = step.lengthSqr(), b = off.dot(step), root = b * b - a * c;
        if (b >= 0 || root < 0) return null; // flying away, or past it
        double t = (-b - Math.sqrt(root)) / a;
        return t > 1 ? null : from.add(step.scale(t));
    }

    /** Turns it round towards its shooter, nobody's now and harmless to all but the turret's targets. Its new motion, ZERO when destroyed. */
    private static Vec3 deflect(Incoming hit, TurretBaseBlockEntity turret) {
        Projectile projectile = hit.projectile;
        // A Shulker's bullet steers itself: it would come round again. Dragon's breath and a lingering potion leave a cloud that hurts anyone.
        if (projectile instanceof ShulkerBullet || projectile instanceof DragonFireball
                || projectile instanceof ThrownPotion potion && potion.getItem().is(Items.LINGERING_POTION)) {
            projectile.discard();
            return Vec3.ZERO;
        }
        // The turret's own rule (its filter), whoever may be steering it. Holds the turret, so it still counts when the base is gone.
        DEFLECTED.put(projectile, e -> Hitscan.canHit(e) && e instanceof LivingEntity living && !living.isInvulnerable() && turret.hits(living, null));
        if (!(projectile instanceof ThrownTrident)) { // a trident stays its thrower's: Loyalty brings it back, nobody else may take it
            ((ProjectileAccessor) projectile).bastion$ownerUUID(null);
            ((ProjectileAccessor) projectile).bastion$cachedOwner(null);
        }
        // Without an owner vanilla no longer knows a mob shot it, and would let it light fires where mobGriefing is off.
        if (projectile instanceof AbstractArrow && !griefing(projectile.level())) projectile.clearFire();
        Vec3 old = projectile.getDeltaMovement();
        double speed = Math.max(old.length(), MIN_SPEED);
        Vec3 way = home(hit, speed);
        if (way == null) way = old.lengthSqr() < 1e-8 ? hit.entry.subtract(turret.pivot(turret.inventory().weaponData())).normalize() : old.normalize().reverse();
        Vec3 velocity = way.scale(speed), start = hit.entry;
        AABB body = hit.shooter.getBoundingBox().inflate(0.3);
        if (body.contains(start) && hit.shooter.isAlive()) { // let loose inside the field: from within its shooter's body it would miss it
            Vec3 center = body.getCenter(), out = turret.pivot(turret.inventory().weaponData()).subtract(center).normalize();
            start = body.clip(center.add(out.scale(8)), center).orElse(center).add(out.scale(0.1));
            velocity = out.scale(-speed);
            way = out.reverse();
        }
        projectile.setPos(start);
        projectile.setDeltaMovement(velocity);
        if (projectile instanceof AbstractHurtingProjectile fireball) { // its thrust would turn it back
            double thrust = Math.sqrt(fireball.xPower * fireball.xPower + fireball.yPower * fireball.yPower + fireball.zPower * fireball.zPower);
            fireball.xPower = way.x * thrust;
            fireball.yPower = way.y * thrust;
            fireball.zPower = way.z * thrust;
        }
        projectile.setYRot((float) (Mth.atan2(velocity.x, velocity.z) * Mth.RAD_TO_DEG));
        projectile.setXRot((float) (Mth.atan2(velocity.y, velocity.horizontalDistance()) * Mth.RAD_TO_DEG));
        projectile.hasImpulse = projectile.hurtMarked = true;
        return velocity;
    }

    /** The direction that brings it to its shooter's body, raised for the fall on the way; null without one in reach. */
    @Nullable
    private static Vec3 home(Incoming hit, double speed) {
        LivingEntity shooter = hit.shooter;
        if (!shooter.isAlive() || shooter.level() != hit.projectile.level()) return null;
        Vec3 to = shooter.getBoundingBox().getCenter().subtract(hit.entry);
        double distance = to.length();
        if (distance > AIM_RANGE || distance < 1e-3) return null;
        double gravity = gravity(hit.projectile), slowed = distance * 0.01 / speed; // 1 % of its speed is lost each tick
        double ticks = gravity == 0 || slowed >= 0.9 ? distance / speed : Math.log(1 - slowed) / Math.log(0.99);
        return to.add(0, gravity * ticks * ticks / 2, 0).normalize();
    }

    /** What vanilla's own kinds fall by each tick; other mods' own kinds are taken to fly straight. */
    private static double gravity(Projectile projectile) {
        if (projectile.isNoGravity()) return 0;
        if (projectile instanceof AbstractArrow || projectile instanceof ThrownPotion) return 0.05;
        if (projectile instanceof ThrownExperienceBottle) return 0.07;
        return projectile instanceof ThrowableProjectile ? 0.03 : 0;
    }

    private static boolean griefing(Level level) {
        return level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    /** True when a deflected projectile must not hurt {@code target}: no target of the turret that turned it (ProjectileMixin). */
    public static boolean spares(@Nullable Entity projectile, Entity target) {
        if (!(projectile instanceof Projectile shot) || shot.level().isClientSide) return false;
        Predicate<Entity> canHit = DEFLECTED.get(shot);
        return canHit != null && !canHit.test(Hitscan.owner(target)); // a part of a big mob counts as that mob
    }

    @SubscribeEvent
    public static void onImpact(ProjectileImpactEvent event) {
        Projectile projectile = event.getProjectile();
        if (projectile.level().isClientSide || !DEFLECTED.containsKey(projectile)) return;
        if (event.getRayTraceResult() instanceof EntityHitResult hit) {
            if (spares(projectile, hit.getEntity())) event.setImpactResult(ProjectileImpactEvent.ImpactResult.SKIP_ENTITY); // mods that do not ask canHitEntity
            else if (projectile instanceof LargeFireball && hit.getEntity() instanceof Ghast ghast) // fire cannot hurt it; as when a player hits it back
                ghast.hurt(BastionDamageTypes.of((ServerLevel) projectile.level(), BastionDamageTypes.TURRET_SHOT), 1000);
        } else if (projectile instanceof SmallFireball && !griefing(projectile.level())) {
            event.setImpactResult(ProjectileImpactEvent.ImpactResult.SKIP_ENTITY); // it would set the block on fire
            projectile.discard();
        }
        if (projectile instanceof ThrownPotion && event.getImpactResult() == ProjectileImpactEvent.ImpactResult.DEFAULT) splashing = projectile;
    }

    /** For what canHitEntity does not cover: a fireball's blast, and mods whose bullets find their victims themselves (TaCZ). */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (spares(event.getSource().getDirectEntity(), event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onEffect(MobEffectEvent.Applicable event) {
        if (splashing != null && spares(splashing, event.getEntity())) event.setResult(Event.Result.DENY);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof Projectile projectile)) return;
        if (projectile.getOwner() instanceof LivingEntity shooter)
            IN_THE_AIR.computeIfAbsent(event.getLevel().dimension(), k -> new LinkedHashMap<>()).put(projectile, shooter);
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof Projectile projectile)) return;
        if (projectile == splashing) splashing = null;
        Map<Projectile, LivingEntity> flying = IN_THE_AIR.get(event.getLevel().dimension());
        if (flying != null) flying.remove(projectile);
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        IN_THE_AIR.remove(level.dimension());
        GUARDS.remove(level.dimension());
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        IN_THE_AIR.clear();
        GUARDS.clear();
        DEFLECTED.clear();
    }
}
