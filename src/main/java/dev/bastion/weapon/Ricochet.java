package dev.bastion.weapon;

import dev.bastion.Bastion;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.RicochetLeg;
import dev.bastion.turret.targeting.LineOfSight;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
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
import java.util.function.Predicate;

/**
 * The Reaper Marksman's bullet after its first hit (spec 2026-12-24): from the body it struck it turns to the healthiest
 * valid target within reach that it has not hit and that no block hides, follows it, strikes it, and turns again. Plain
 * data the server moves every tick, like Bullets; clients get each leg once (RicochetLeg) and draw the curve themselves.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID)
public final class Ricochet {
    /** A leg takes at least this long, or nobody would see the bullet turn. */
    private static final int MIN_TICKS = 3;
    /** How far it goes on, for the eye only, when nobody is left. */
    private static final double FLY_OFF = 6;
    private static final Map<ResourceKey<Level>, List<Flight>> ACTIVE = new HashMap<>();

    /** Hurts the target of turn {@code step} (1 = the first after the straight shot). */
    @FunctionalInterface
    public interface Strike {
        void hit(LivingEntity target, Vec3 at, Vec3 direction, int step);
    }

    /** What one bullet does after its first hit: how often it turns, how far it looks, blocks per tick, whom it may hit. */
    public record Rule(int turns, double radius, double speed, Predicate<Entity> canHit, Strike strike) {
    }

    private static final class Flight {
        final ServerLevel level;
        final int id;
        final Rule rule;
        final Set<Integer> hit = new HashSet<>();
        Vec3 pos, direction;
        LivingEntity target;
        int ticks, step;
        /** It already looked for another target on this leg. */
        boolean picked;

        Flight(ServerLevel level, int id, Rule rule, Vec3 pos, Vec3 direction) {
            this.level = level;
            this.id = id;
            this.rule = rule;
            this.pos = pos;
            this.direction = direction;
        }
    }

    private Ricochet() {
    }

    /** Bullet {@code id}, flying along {@code direction}, just struck {@code first}. */
    public static void launch(ServerLevel level, int id, Entity first, Vec3 direction, Rule rule) {
        Flight flight = new Flight(level, id, rule, first.getBoundingBox().getCenter(), direction);
        flight.hit.add(first.getId());
        if (turn(flight)) ACTIVE.computeIfAbsent(level.dimension(), k -> new ArrayList<>()).add(flight);
    }

    /** The healthiest target within {@code radius} of {@code from} that is not in {@code hit} and has a clear line; the nearer of two alike. */
    @Nullable
    public static LivingEntity next(ServerLevel level, Vec3 from, Set<Integer> hit, Predicate<Entity> canHit, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(from, from).inflate(radius),
                        e -> !hit.contains(e.getId()) && e.getBoundingBox().getCenter().distanceToSqr(from) <= radius * radius && canHit.test(e)).stream()
                .sorted(Comparator.<LivingEntity>comparingDouble(e -> -e.getHealth()).thenComparingDouble(e -> e.distanceToSqr(from)))
                .filter(e -> aim(level, from, e) != null).findFirst().orElse(null);
    }

    /** Its middle, or its eyes over a low wall; null when blocks hide both. */
    @Nullable
    private static Vec3 aim(Level level, Vec3 from, LivingEntity target) {
        Vec3 middle = target.getBoundingBox().getCenter();
        if (LineOfSight.clear(level, from, middle)) return middle;
        Vec3 eyes = target.getEyePosition();
        return LineOfSight.clear(level, from, eyes) ? eyes : null;
    }

    /** On to the next target; false: that was the last one. */
    private static boolean turn(Flight flight) {
        LivingEntity next = flight.step < flight.rule.turns ? next(flight.level, flight.pos, flight.hit, flight.rule.canHit, flight.rule.radius) : null;
        flight.step++;
        flight.picked = false;
        return hunt(flight, next);
    }

    private static boolean hunt(Flight flight, @Nullable LivingEntity target) {
        Vec3 to = target == null ? null : aim(flight.level, flight.pos, target);
        flight.target = target;
        if (to == null) {
            Vec3 end = flight.pos.add(flight.direction.scale(FLY_OFF)); // only for the eye: never worth loading a chunk
            to = !flight.level.isLoaded(BlockPos.containing(end)) ? flight.pos
                    : flight.level.clip(new ClipContext(flight.pos, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null)).getLocation();
        }
        flight.ticks = Math.max(MIN_TICKS, Mth.ceil(flight.pos.distanceTo(to) / flight.rule.speed));
        BastionNetwork.sendNear(flight.level, flight.pos, new RicochetLeg(flight.id, flight.pos, target == null ? -1 : target.getId(), to, flight.ticks, flight.step));
        return target != null;
    }

    /** One tick of flight; false once it has ended. */
    private static boolean step(Flight flight) {
        LivingEntity target = flight.target;
        // Dead, gone, no longer a target, out of reach (it teleported) or behind a block: lost.
        Vec3 to = target.level() == flight.level && target.isAlive() && flight.rule.canHit.test(target)
                && target.getBoundingBox().getCenter().distanceTo(flight.pos) <= flight.rule.radius * 1.5 ? aim(flight.level, flight.pos, target) : null;
        if (to == null) {
            if (flight.picked) {
                hunt(flight, null);
                return false;
            }
            flight.picked = true;
            return hunt(flight, next(flight.level, flight.pos, flight.hit, flight.rule.canHit, flight.rule.radius));
        }
        if (to.distanceToSqr(flight.pos) > 1e-6) flight.direction = to.subtract(flight.pos).normalize();
        if (--flight.ticks > 0) {
            flight.pos = flight.pos.lerp(to, 1.0 / (flight.ticks + 1));
            return true;
        }
        flight.hit.add(target.getId());
        Vec3 at = target.getBoundingBox().inflate(0.1).clip(flight.pos, to).orElse(to);
        flight.pos = to;
        flight.rule.strike.hit(target, at, flight.direction, flight.step);
        return turn(flight);
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        List<Flight> active = ACTIVE.get(level.dimension());
        if (active != null) active.removeIf(flight -> !step(flight));
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        ACTIVE.clear();
    }

    /** Bullets on their way to another target in a level, for tests and the stress scene. */
    public static int active(ServerLevel level) {
        List<Flight> active = ACTIVE.get(level.dimension());
        return active == null ? 0 : active.size();
    }
}
