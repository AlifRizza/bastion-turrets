package dev.bastion.weapon;

import dev.bastion.Bastion;
import dev.bastion.config.BastionConfig;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.TurretImpactEvent;
import dev.bastion.turret.Searing;
import dev.bastion.turret.targeting.TargetSelector;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Where a Plasma Cannon's ball ends (spec 2026-12-24, 3.1): its field collapses and pulls every valid target around into
 * one tight crowd, then the blast goes off in the middle of it and leaves the survivors seared (turret.Searing). The pull
 * sets their speed each tick so all arrive as it ends. They end up in a disc, nearest first, not in one point: vanilla
 * hurts a mob crammed in with more than maxEntityCramming others, and hundreds shoving each other in one spot stall the
 * server. Bosses are not pulled, heavy mobs and those that resist knockback less (as with the Repulsor). A holding one
 * (Supernova Cannon) also lifts them and swings them round its core, and no Enderman teleports out. Everything is fixed as
 * the ball leaves, so it runs its course after its turret is gone.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID)
public final class Implosion {
    /** Fastest it drags anything (blocks per tick), how fast a holding one swings them round, how high its core floats. */
    private static final double MAX_SPEED = 1.6, SWING = 0.17, CORE_HEIGHT = 3;
    /** Their feet hang this far under a holding one's core: off the ground, and it stays in sight over their heads. */
    private static final double UNDER = 2.4;
    /** Ground one mob gets in the crowd: this much of its width squared, and at least MIN_ROOM (a zombie: a quarter block). */
    private static final double ROOM = 0.7, MIN_ROOM = 0.25;
    /** Boxes this much apart still count as run into each other. */
    private static final double TOUCH = 0.35;
    /** Ticks after the pull in which a crowd it made is not hurt for cramming (time to spread out), nor for the fall from a holding one. */
    private static final int CROWD_GRACE = 60;
    private static final Map<ResourceKey<Level>, List<Well>> WELLS = new HashMap<>();
    /** Whoever was pulled lately. */
    private static final Map<LivingEntity, Grip> GRIPS = new WeakHashMap<>();

    /**
     * @param hold  lifts and holds them (Supernova Cannon)
     * @param slam  damage to each of them that ran into another one, 0 = none
     * @param blast damage at the centre, half that at blastRadius
     * @param sear  what the blast leaves on whom it hurts
     */
    public record Rule(double pullRadius, int pullTicks, boolean hold, float slam, double blastRadius, float blast, Searing.Rule sear, int color) {
    }

    private record Grip(long crowdUntil, long heldUntil) {
    }

    private static final class Well {
        final Vec3 at, face;
        final Rule rule;
        final Predicate<Entity> canHit;
        final DamageSource source;
        @Nullable
        final Consumer<Vec3> after;
        int left;
        /** Whom it moved this tick. */
        List<LivingEntity> caught = List.of();

        Well(Vec3 at, Vec3 face, Rule rule, Predicate<Entity> canHit, DamageSource source, @Nullable Consumer<Vec3> after) {
            this.at = at;
            this.face = face;
            this.rule = rule;
            this.canHit = canHit;
            this.source = source;
            this.after = after;
            this.left = rule.pullTicks;
        }
    }

    private Implosion() {
    }

    /**
     * @param face  the face of the block it ended on, zero in the air or on a target
     * @param after runs at its centre right after the blast (the Supernova's fragments)
     */
    public static void open(ServerLevel level, Vec3 at, Vec3 face, Rule rule, Predicate<Entity> canHit, DamageSource source, @Nullable Consumer<Vec3> after) {
        Well well = new Well(centre(level, at, face, rule.hold), face, rule, canHit, source, after);
        if (rule.pullTicks <= 0) {
            burst(level, well);
            return;
        }
        WELLS.computeIfAbsent(level.dimension(), k -> new ArrayList<>()).add(well);
        BastionNetwork.sendNear(level, well.at, new TurretImpactEvent(well.at, TurretImpactEvent.IMPLOSION, rule.pullTicks,
                new Vec3(rule.pullRadius, rule.hold ? 1 : 0, 0), rule.color));
    }

    /** Just off the face it met; a holding one floats over the ground, as far as there is room. */
    private static Vec3 centre(ServerLevel level, Vec3 at, Vec3 face, boolean hold) {
        Vec3 off = at.add(face.scale(0.1));
        if (!hold) return off;
        off = reach(level, off, off.add(face.scale(1.2)));
        Vec3 ground = reach(level, off, off.add(0, -CORE_HEIGHT, 0));
        return reach(level, ground, ground.add(0, CORE_HEIGHT, 0));
    }

    /** {@code to}, or a little short of the first block on the way there. */
    private static Vec3 reach(ServerLevel level, Vec3 from, Vec3 to) {
        HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
        return hit.getType() == HitResult.Type.MISS ? to : hit.getLocation().add(from.subtract(to).normalize().scale(0.05));
    }

    /** Whether one is pulling within {@code within} blocks of {@code at}. */
    public static boolean near(Level level, Vec3 at, double within) {
        return WELLS.getOrDefault(level.dimension(), List.of()).stream().anyMatch(w -> w.at.distanceToSqr(at) <= within * within);
    }

    /** Pulled by a holding one right now. */
    public static boolean held(LivingEntity entity) {
        Grip grip = GRIPS.get(entity);
        return grip != null && grip.heldUntil >= entity.level().getGameTime();
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        List<Well> wells = WELLS.get(level.dimension());
        if (wells == null) return;
        // Two on one mob would tear it to and fro: a holding one keeps it, else the older.
        List<Well> now = new ArrayList<>(wells);
        now.sort(Comparator.comparing(w -> !w.rule.hold));
        Set<Entity> moved = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Well well : now) if (well.left > 0) pull(level, well, moved);
        for (Well well : now) {
            if (well.left-- > 0) continue;
            wells.remove(well);
            burst(level, well);
        }
        if (wells.isEmpty()) WELLS.remove(level.dimension());
    }

    private static void pull(ServerLevel level, Well well, Set<Entity> moved) {
        Rule rule = well.rule;
        List<LivingEntity> near = new ArrayList<>(Splash.around(level, well.at, rule.pullRadius, well.canHit, null));
        near.sort(Comparator.comparingDouble(e -> well.at.subtract(e.position()).horizontalDistanceSqr()));
        well.caught = new ArrayList<>(near.size());
        // A holding one has them there by half its time and keeps them.
        int ticks = Math.max(rule.hold ? 4 : 1, well.left - (rule.hold ? rule.pullTicks / 2 : 0));
        long time = level.getGameTime();
        double room = 0;
        for (LivingEntity entity : near) {
            Entity body = entity.getRootVehicle();
            double keep = keep(body instanceof LivingEntity mount ? mount : entity);
            if (keep <= 0 || carriesOthers(body, entity, well)) continue;
            room += Math.max(MIN_ROOM, body.getBbWidth() * body.getBbWidth() * ROOM);
            well.caught.add(entity);
            Grip old = GRIPS.get(entity); // another one may hold it
            GRIPS.put(entity, new Grip(time + CROWD_GRACE, Math.max(old == null ? 0 : old.heldUntil, rule.hold ? time + 1 : 0)));
            if (moved.add(body)) move(body, well, Math.sqrt(room / Math.PI), ticks, keep);
        }
    }

    /** A boat or a mount someone else sits in too, who is no target or cannot be pulled: it stays where it is. */
    private static boolean carriesOthers(Entity body, LivingEntity entity, Well well) {
        for (Entity rider : body.getIndirectPassengers()) {
            if (rider instanceof LivingEntity living && (living.getType().is(Tags.EntityTypes.BOSSES) || living != entity && !well.canHit.test(living))) return true;
        }
        return false;
    }

    private static double keep(LivingEntity body) {
        if (body.getType().is(Tags.EntityTypes.BOSSES)) return 0;
        return Repulsion.heavy(body) ? BastionConfig.REPULSOR_HEAVY_PUSH.get()
                : 1 - Mth.clamp(body.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1);
    }

    /** One tick towards its place, {@code stop} blocks from the middle. */
    private static void move(Entity body, Well well, double stop, int ticks, double keep) {
        Vec3 to = well.at.subtract(body.position()), old = body.getDeltaMovement();
        double flat = to.horizontalDistance();
        Vec3 in = flat < 1e-3 ? Vec3.ZERO : new Vec3(to.x / flat, 0, to.z / flat);
        // What resists is slower: at half it comes no further than half the reach.
        double fastest = Math.min(MAX_SPEED, 1.05 * keep * well.rule.pullRadius / well.rule.pullTicks * (well.rule.hold ? 2 : 1));
        Vec3 pull = in.scale(Mth.clamp((flat - stop) / ticks, 0, fastest));
        double up = to.y - (well.rule.hold ? UNDER : body.getBbHeight() / 2), y = old.y;
        if (keep < 0.5) {
            pull = pull.add(old.x * (1 - keep), 0, old.z * (1 - keep)); // it can still walk, and stays on the ground
        } else if (well.rule.hold) {
            pull = pull.add(-in.z * SWING, 0, in.x * SWING);
            y = Mth.clamp(up * 0.2, -0.3, 0.35);
        } else if (TargetSelector.flyingKind(body)) {
            y = Mth.clamp(up / ticks, -MAX_SPEED, MAX_SPEED);
        } else if (body.horizontalCollision && body.onGround()) {
            y = 0.42; // over a step in its way
        }
        body.setDeltaMovement(pull.x, y, pull.z);
        body.hasImpulse = true; // clients hear of its place every tick
        if (well.rule.hold) body.fallDistance = 0;
        // A player moves itself and what it rides: its client needs the speed.
        if (body instanceof ServerPlayer || body.getControllingPassenger() instanceof ServerPlayer) body.hurtMarked = true;
    }

    private static void burst(ServerLevel level, Well well) {
        Rule rule = well.rule;
        BastionNetwork.sendNear(level, well.at, new TurretImpactEvent(well.at, rule.hold ? TurretImpactEvent.SUPERNOVA : TurretImpactEvent.PLASMA_BLAST,
                (float) rule.blastRadius, well.face, rule.color));
        if (rule.slam > 0) {
            List<LivingEntity> hit = new ArrayList<>();
            for (LivingEntity one : well.caught) {
                AABB box = one.getBoundingBox().inflate(TOUCH);
                for (LivingEntity other : well.caught) {
                    if (other == one || one.isPassengerOfSameVehicle(other) || !box.intersects(other.getBoundingBox())) continue;
                    hit.add(one);
                    break;
                }
            }
            DamageSource blow = BastionDamageTypes.of(level, BastionDamageTypes.TURRET_SHOT);
            for (LivingEntity one : hit) if (well.canHit.test(one) && one.level() == level) Hitscan.damage(one, blow, rule.slam);
        }
        for (LivingEntity target : Splash.around(level, well.at, rule.blastRadius, well.canHit, null)) {
            double falloff = 1 - 0.5 * Splash.distance(well.at, target.getBoundingBox()) / rule.blastRadius;
            // Seared first: the Supernova's own blast already finds no armor. Not when the blast is refused (a claim mod).
            boolean before = Searing.seared(target);
            Searing.sear(target, rule.sear);
            if (!Hitscan.damage(target, well.source, (float) (rule.blast * falloff)) && rule.blast > 0 && !before) Searing.end(target);
        }
        if (well.after != null) well.after.accept(well.at);
    }

    /** The crowd is this weapon's doing, not a cramped farm: its damage is the blast's, not vanilla's 6 for cramming. */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide || !event.getSource().is(DamageTypes.CRAMMING)) return;
        Grip grip = GRIPS.get(event.getEntity());
        if (grip != null && grip.crowdUntil >= event.getEntity().level().getGameTime()) event.setCanceled(true);
    }

    /** Set down again: a Supernova in the air drops them from where it held them. */
    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (event.getEntity().level().isClientSide) return;
        Grip grip = GRIPS.get(event.getEntity());
        if (grip != null && grip.heldUntil > 0 && grip.crowdUntil >= event.getEntity().level().getGameTime()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onTeleport(EntityTeleportEvent.EnderEntity event) {
        if (!event.getEntityLiving().level().isClientSide && held(event.getEntityLiving())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !GRIPS.isEmpty()) {
            GRIPS.entrySet().removeIf(e -> e.getKey().isRemoved() || e.getValue().crowdUntil < e.getKey().level().getGameTime());
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        WELLS.clear();
        GRIPS.clear();
    }
}
