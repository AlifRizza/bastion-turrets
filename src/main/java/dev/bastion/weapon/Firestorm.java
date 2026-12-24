package dev.bastion.weapon;

import dev.bastion.Bastion;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.StormSync;
import dev.bastion.turret.targeting.LineOfSight;
import dev.bastion.weapon.types.MortarWeapon;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/**
 * Fire tornadoes (Cataclysm Firestorm, spec 2026-12-24): one walks over the ground from crowd to crowd, hurts every valid
 * target within its radius on each pulse, and throws them by size and weight (Repulsion.lift): light ones are swept up, whirled
 * round and flung out, heavy ones stagger, the heaviest stand in it. It leaves a trail of fire that burns valid targets only
 * (FirePatches). It steps up one block and down three, goes round walls, and crosses water. Plain data, no entity: clients get
 * its place every few ticks (StormSync) and draw it. It keeps the turret's rule when the turret is gone. Not saved.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID)
public final class Firestorm {
    /** How high up it reaches, and the lift from which a mob is swept up, or at least staggers. */
    public static final double HEIGHT = 8, SWEPT = 0.5, STAGGERS = 0.15;
    /** Ticks a mob is whirled round up there before it is flung out (user: some turns first), and then left alone by every storm. */
    private static final int WHIRL_TICKS = 50, SPARED_TICKS = 40;
    /** Of those, the ticks it takes to get up there. */
    private static final double RISE_TICKS = 14;
    /**
     * Share of throw_height it climbs while whirled; the fling carries it the rest. Its circle round the axis, how fast it goes
     * (some two and a half turns), and how much each mob's own height and circle differ, so a crowd spreads out.
     */
    private static final double CLIMB = 0.75, CIRCLE = 2.35, SWING = 0.78, FLING = 0.5, SPREAD = 0.24;
    /** Ticks between places sent to clients; blocks (and, standing still, ticks) between fires of its trail. */
    private static final int SYNC = 3, TRAIL_TICKS = 50;
    private static final double TRAIL_GAP = 1.4;
    /** It turns this much a tick at most, so its path curves; what it tries round a wall, in degrees. */
    private static final double TURN = Math.toRadians(14);
    private static final int[] AROUND = {0, 30, 60, 90, 120};
    /** Nearest targets it weighs against each other; each neighbour of one counts as this many blocks closer. */
    private static final int CHOICES = 24, CROWD = 8;
    private static final double PULL = 0.8;

    private static final Map<ResourceKey<Level>, List<Storm>> STORMS = new HashMap<>();
    /** Whom a storm swept up or threw lately (the body: a mount with its riders is one). */
    private static final Map<Entity, Grip> GRIPS = new WeakHashMap<>();
    private static int lastId;

    /**
     * @param speed       blocks a tick
     * @param seek        how far it looks for its next target
     * @param pulseTicks  ticks between hits of {@code damage}
     * @param throwHeight how high the lightest mobs fly, in blocks
     * @param trail       the fires it leaves
     */
    public record Rule(int ticks, double speed, double radius, double seek, int pulseTicks, float damage, double throwHeight, FirePatches.Patch trail) {
    }

    /** {@code storm} whirls it until {@code heldUntil}; until {@code sparedUntil} no storm takes it. */
    private record Grip(Storm storm, double lift, double from, long heldUntil, long sparedUntil) {
    }

    private static final class Storm {
        final int id = ++lastId & 0x7FFFFFFF;
        final Rule rule;
        final Predicate<Entity> canHit;
        Vec3 at, heading = Vec3.ZERO;
        @Nullable
        Vec3 burned;
        @Nullable
        LivingEntity prey;
        int age, burnedAt, side = 1;

        Storm(Vec3 at, Rule rule, Predicate<Entity> canHit) {
            this.at = at;
            this.rule = rule;
            this.canHit = canHit;
        }
    }

    private Firestorm() {
    }

    public static void start(ServerLevel level, Vec3 at, Rule rule, Predicate<Entity> canHit) {
        Vec3 ground = ground(level, at.add(0, 0.3, 0), 8);
        Storm storm = new Storm(ground == null ? at : ground, rule, canHit);
        STORMS.computeIfAbsent(level.dimension(), k -> new ArrayList<>()).add(storm);
        sync(level, storm);
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        List<Storm> storms = STORMS.get(level.dimension());
        if (!GRIPS.isEmpty()) whirl(level); // also when their storm is over: it still flings them out
        if (storms == null) return;
        storms.removeIf(storm -> {
            if (!level.hasChunkAt(BlockPos.containing(storm.at))) return true;
            walk(level, storm);
            sweep(level, storm);
            burn(level, storm);
            if (++storm.age % SYNC == 0) sync(level, storm);
            return storm.age >= storm.rule.ticks;
        });
        if (storms.isEmpty()) STORMS.remove(level.dimension());
    }

    // --- walking --------------------------------------------------------------------------------

    private static void walk(ServerLevel level, Storm storm) {
        if (storm.age % 10 == 0 || storm.prey != null && (!storm.canHit.test(storm.prey) || storm.prey.level() != level)) storm.prey = prey(level, storm);
        if (storm.prey == null) return;
        Vec3 way = storm.prey.position().subtract(storm.at).multiply(1, 0, 1);
        double left = way.length();
        if (left < storm.rule.speed) return; // over it
        Vec3 want = way.scale(1 / left);
        double step = Math.min(storm.rule.speed, left);
        storm.heading = storm.heading.lengthSqr() < 1e-6 || left < 2 ? want : turn(storm.heading, want);
        for (int degrees : AROUND) {
            for (int side : new int[]{storm.side, -storm.side}) {
                Vec3 dir = storm.heading.yRot((float) Math.toRadians(degrees * side));
                Vec3 next = step(level, storm.at, dir, step);
                if (next == null) continue;
                if (degrees > 0) { // along a wall: keeps to the side it took
                    storm.side = side;
                    storm.heading = dir;
                }
                storm.at = next;
                return;
            }
        }
        storm.heading = Vec3.ZERO; // shut in
    }

    /**
     * The nearest of its targets, crowds before stragglers. Those it sees first (a mob in a cave below is no reason to stand
     * still over it), and those just thrown only when there is no other.
     */
    @Nullable
    private static LivingEntity prey(ServerLevel level, Storm storm) {
        double seek = storm.rule.seek;
        long now = level.getGameTime();
        List<LivingEntity> all = level.getEntitiesOfClass(LivingEntity.class, new AABB(storm.at, storm.at).inflate(seek, 5, seek),
                e -> storm.canHit.test(e) && MortarWeapon.grounded(e) && e.position().subtract(storm.at).horizontalDistance() <= seek);
        List<LivingEntity> nearest = all.stream().sorted(Comparator.comparingDouble(e -> e.distanceToSqr(storm.at))).limit(CHOICES).toList();
        Vec3 chest = storm.at.add(0, 1.2, 0);
        List<LivingEntity> seen = nearest.stream().filter(e -> LineOfSight.clear(level, chest, e.getBoundingBox().getCenter())).toList(), of = seen.isEmpty() ? nearest : seen;
        List<LivingEntity> free = of.stream().filter(e -> !spared(e.getRootVehicle(), now)).toList();
        return (free.isEmpty() ? of : free).stream().min(Comparator.comparingDouble(e -> {
            long near = all.stream().filter(o -> o != e && o.distanceToSqr(e) <= storm.rule.radius * storm.rule.radius).limit(CROWD).count();
            return Math.sqrt(e.distanceToSqr(storm.at)) - near * PULL;
        })).orElse(null);
    }

    private static Vec3 turn(Vec3 from, Vec3 to) {
        double angle = Math.atan2(from.x * to.z - from.z * to.x, from.dot(to)), turned = Mth.clamp(angle, -TURN, TURN);
        double cos = Math.cos(turned), sin = Math.sin(turned);
        return new Vec3(from.x * cos - from.z * sin, 0, from.x * sin + from.z * cos).normalize();
    }

    /** One step along {@code dir}, or null when a wall, a drop of more than three blocks or an unloaded chunk is in the way. */
    @Nullable
    private static Vec3 step(ServerLevel level, Vec3 at, Vec3 dir, double step) {
        Vec3 next = at.add(dir.scale(step));
        if (!level.hasChunkAt(BlockPos.containing(next))) return null;
        Vec3 chest = at.add(0, 1.2, 0);
        // Its foot keeps clear of walls on every side: sliding along one it would creep up to it, and its trail burn what stands behind.
        // One born closer to a wall than that (its shell hit the wall) may walk off it.
        if (!LineOfSight.clear(level, chest, chest.add(dir.scale(step))) || !level.noCollision(foot(next)) && level.noCollision(foot(at))) return null;
        return ground(level, next.add(0, 1.2, 0), 4.3);
    }

    private static AABB foot(Vec3 at) {
        return new AABB(at, at).inflate(0.4, 0, 0.4).move(0, 1.1, 0).expandTowards(0, 0.8, 0);
    }

    /** The ground (or water) under {@code from}, within {@code deep} blocks. */
    @Nullable
    private static Vec3 ground(ServerLevel level, Vec3 from, double deep) {
        BlockHitResult hit = level.clip(new ClipContext(from, from.add(0, -deep, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, null));
        return hit.getType() == HitResult.Type.MISS || hit.isInside() ? null : hit.getLocation();
    }

    // --- whom it meets --------------------------------------------------------------------------

    private static void sweep(ServerLevel level, Storm storm) {
        Rule rule = storm.rule;
        boolean pulse = storm.age % Math.max(1, rule.pulseTicks) == 0;
        long now = level.getGameTime();
        DamageSource source = BastionDamageTypes.of(level, BastionDamageTypes.TURRET_SHOT); // wind and debris: fire-proof mobs are hurt too
        Vec3 chest = storm.at.add(0, 1.2, 0);
        Set<Entity> met = new HashSet<>();
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(storm.at, storm.at).inflate(rule.radius, 0, rule.radius).expandTowards(0, HEIGHT, 0).expandTowards(0, -1, 0),
                storm.canHit)) {
            AABB box = entity.getBoundingBox();
            if (Splash.distance(new Vec3(storm.at.x, box.minY, storm.at.z), box) > rule.radius) continue;
            Entity body = entity.getRootVehicle();
            Grip grip = GRIPS.get(body);
            boolean held = grip != null && grip.storm == storm && now < grip.heldUntil, taken = grip == null || now >= grip.sparedUntil;
            if (!pulse && !taken || !held && !LineOfSight.clear(level, chest, box.getCenter())) continue;
            if (pulse) Hitscan.damage(entity, source, rule.damage);
            if (taken && entity.isAlive() && met.add(body)) take(storm, body, entity, now);
        }
    }

    private static void take(Storm storm, Entity body, LivingEntity entity, long now) {
        double lift = Implosion.held(entity) || Repulsion.carriesOthers(body, entity, storm.canHit) ? 0 : Repulsion.lift(body);
        if (lift < STAGGERS) return;
        if (lift >= SWEPT) {
            GRIPS.put(body, new Grip(storm, lift, body.getY(), now + WHIRL_TICKS, now + WHIRL_TICKS + SPARED_TICKS));
            return;
        }
        Vec3 out = out(storm, body);
        push(body, new Vec3(out.x * 0.3, 0.3, out.z * 0.3));
        GRIPS.put(body, new Grip(storm, lift, body.getY(), now, now + SPARED_TICKS));
    }

    /** One tick for everyone in the air: round the axis and up, then out. */
    private static void whirl(ServerLevel level) {
        long now = level.getGameTime();
        GRIPS.entrySet().removeIf(entry -> entry.getKey().isRemoved() || entry.getKey().level() == level && now >= entry.getValue().sparedUntil);
        for (Map.Entry<Entity, Grip> entry : GRIPS.entrySet()) {
            Entity body = entry.getKey();
            Grip grip = entry.getValue();
            if (body.level() != level || now > grip.heldUntil) continue;
            Storm storm = grip.storm;
            Vec3 from = body.position().subtract(storm.at).multiply(1, 0, 1);
            double off = from.length();
            if (body.isPassenger() || off > storm.rule.radius + 3) { // it got away: teleported, or climbed onto something
                entry.setValue(new Grip(storm, grip.lift, grip.from, Math.min(grip.heldUntil, now - 1), grip.sparedUntil));
                continue;
            }
            Vec3 out = out(storm, body);
            double top = storm.rule.throwHeight * grip.lift;
            if (now >= grip.heldUntil || storm.age >= storm.rule.ticks) { // flung out: sideways and up the rest of the way
                push(body, new Vec3(out.x * FLING, Math.sqrt(0.17 * top * (1 - CLIMB)), out.z * FLING));
                entry.setValue(new Grip(storm, grip.lift, grip.from, now - 1, now + SPARED_TICKS));
                continue;
            }
            double risen = Math.min(1, (WHIRL_TICKS - (grip.heldUntil - now) + 2) / RISE_TICKS), own = body.getId() * 0.618 % 1 - 0.5; // its own place among them
            double up = Mth.clamp((grip.from + top * (CLIMB + SPREAD * own) * risen - body.getY()) * 0.5, -0.25, 0.7);
            Vec3 ring = out.scale(Mth.clamp((CIRCLE * (0.6 + 0.4 * risen) - 2 * SPREAD * own - off) * 0.4, -0.5, 0.5)).add(-out.z * SWING, 0, out.x * SWING).add(storm.heading.scale(storm.rule.speed));
            push(body, new Vec3(ring.x, up, ring.z));
            body.fallDistance = 0;
        }
    }

    private static Vec3 out(Storm storm, Entity body) {
        Vec3 out = body.position().subtract(storm.at).multiply(1, 0, 1);
        if (out.lengthSqr() > 1e-3) return out.normalize();
        double angle = body.getId() * 2.4; // right on the axis: any way out, another for each
        return new Vec3(Math.cos(angle), 0, Math.sin(angle));
    }

    private static void push(Entity body, Vec3 speed) {
        body.setDeltaMovement(speed);
        body.hasImpulse = true;
        // A player moves itself and what it rides: its client needs the speed.
        if (body instanceof ServerPlayer || body.getControllingPassenger() instanceof ServerPlayer) body.hurtMarked = true;
    }

    private static boolean spared(Entity body, long now) {
        Grip grip = GRIPS.get(body);
        return grip != null && now < grip.sparedUntil;
    }

    /** Whirled round by a storm right now. */
    public static boolean held(Entity entity) {
        Grip grip = GRIPS.get(entity.getRootVehicle());
        return grip != null && entity.level().getGameTime() < grip.heldUntil;
    }

    /** Packed together up there: that is the storm's doing, not a cramped farm, whose damage they would take. */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (event.getSource().is(DamageTypes.CRAMMING) && !event.getEntity().level().isClientSide && held(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onTeleport(EntityTeleportEvent.EnderEntity event) {
        if (!event.getEntityLiving().level().isClientSide && held(event.getEntityLiving())) event.setCanceled(true);
    }

    // --- its trail ------------------------------------------------------------------------------

    private static void burn(ServerLevel level, Storm storm) {
        if (storm.burned != null && storm.burned.distanceToSqr(storm.at) < TRAIL_GAP * TRAIL_GAP && storm.age - storm.burnedAt < TRAIL_TICKS) return;
        storm.burned = storm.at;
        storm.burnedAt = storm.age;
        if (level.getFluidState(BlockPos.containing(storm.at.add(0, -0.1, 0))).isEmpty()) FirePatches.start(level, storm.at, storm.rule.trail, storm.canHit);
    }

    private static void sync(ServerLevel level, Storm storm) {
        BastionNetwork.sendNear(level, storm.at, new StormSync(storm.id, storm.at, (float) storm.rule.radius, storm.rule.ticks - storm.age));
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        STORMS.clear();
        GRIPS.clear();
    }

    /** Where the storms within {@code within} blocks (horizontally) of {@code at} are: the weapon spreads its shots, and tests. */
    public static List<Vec3> near(Level level, Vec3 at, double within) {
        return STORMS.getOrDefault(level.dimension(), List.of()).stream().map(s -> s.at).filter(s -> s.subtract(at).horizontalDistance() <= within).toList();
    }
}
