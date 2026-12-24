package dev.bastion.weapon;

import dev.bastion.Bastion;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.MeltdownBurst;
import dev.bastion.turret.Superheat;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Plasma Meltdown (spec 2026-12-23, 6.3): a target the Hyperion heated through, or that died hot enough, bursts a moment
 * later. The burst hurts every valid target around it and heats the nearest ones, which may burst in turn: a chain. It
 * cannot run forever: whoever burst is molten for a while and takes no stacks (turret.Superheat). At most PER_TICK bursts a
 * tick in a dimension; the others wait their turn.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID)
public final class Meltdown {
    private static final int PER_TICK = 8;
    private static final Map<ResourceKey<Level>, List<Burst>> WAITING = new HashMap<>();

    /**
     * @param cap         stacks at which a living target bursts, and the most the burst passes on
     * @param deathStacks stacks at which a dying one does
     */
    public record Rule(float damage, double radius, int delay, int spreadStacks, int spreadTargets, int deathStacks, int moltenTicks, int cap, int color) {
    }

    private static final class Burst {
        final LivingEntity mob;
        final Rule rule;
        final Predicate<Entity> canHit;
        final DamageSource source;
        final long due;
        Vec3 at;

        Burst(LivingEntity mob, Rule rule, Predicate<Entity> canHit, DamageSource source, long due) {
            this.mob = mob;
            this.rule = rule;
            this.canHit = canHit;
            this.source = source;
            this.due = due;
            this.at = mob.getBoundingBox().getCenter();
        }

        /** Still in this dimension: a player who left it lives on elsewhere as the same entity. */
        boolean here(ServerLevel level) {
            return !mob.isRemoved() && mob.level() == level;
        }
    }

    private Meltdown() {
    }

    /** After a hit of the Hyperion or of another Meltdown on {@code mob}: is it due to burst? Once per mob while it waits. */
    public static void check(LivingEntity mob, Rule rule, Predicate<Entity> canHit, DamageSource source) {
        if (!(mob.level() instanceof ServerLevel level) || Superheat.molten(mob)) return;
        if (Superheat.stacks(mob) < Math.max(1, mob.isAlive() ? rule.cap : rule.deathStacks) || pending(level, mob) > 0) return;
        WAITING.computeIfAbsent(level.dimension(), k -> new ArrayList<>()).add(new Burst(mob, rule, canHit, source, level.getGameTime() + rule.delay));
    }

    /** Bursts waiting for {@code mob}: 0 or 1. */
    public static int pending(ServerLevel level, LivingEntity mob) {
        int count = 0;
        for (Burst burst : WAITING.getOrDefault(level.dimension(), List.of())) if (burst.mob == mob) count++;
        return count;
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || WAITING.isEmpty() || !(event.level instanceof ServerLevel level)) return;
        List<Burst> waiting = WAITING.get(level.dimension());
        if (waiting == null) return;
        List<Burst> now = new ArrayList<>();
        for (Iterator<Burst> it = waiting.iterator(); it.hasNext(); ) {
            Burst burst = it.next();
            if (burst.here(level)) burst.at = burst.mob.getBoundingBox().getCenter();
            if (burst.due > level.getGameTime() || now.size() >= PER_TICK) continue;
            it.remove();
            now.add(burst);
        }
        now.forEach(burst -> burst(level, burst)); // may add more to the list
        if (waiting.isEmpty()) WAITING.remove(level.dimension());
    }

    private static void burst(ServerLevel level, Burst burst) {
        Rule rule = burst.rule;
        List<LivingEntity> targets = Splash.around(level, burst.at, rule.radius, burst.canHit, burst.mob);
        List<LivingEntity> infected = targets.stream().filter(t -> !Superheat.molten(t)).limit(rule.spreadTargets).toList();
        BastionNetwork.sendNear(level, burst.at, new MeltdownBurst(burst.at, (float) rule.radius, rule.color, infected.stream().mapToInt(Entity::getId).toArray()));
        if (burst.mob.isAlive() && burst.here(level)) {
            Superheat.melt(burst.mob, rule.moltenTicks);
            if (burst.canHit.test(burst.mob)) hurt(burst.mob, burst);
        }
        for (LivingEntity target : targets) {
            if (!hurt(target, burst)) continue; // refused (a claim mod...): it does not heat up either
            if (infected.contains(target)) Superheat.add(target, rule.spreadStacks, rule.cap, true);
            check(target, rule, burst.canHit, burst.source);
        }
    }

    private static boolean hurt(LivingEntity target, Burst burst) {
        return Hitscan.aside(target, () -> Hitscan.damage(target, burst.source, burst.rule.damage)) || burst.rule.damage <= 0;
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        WAITING.clear();
    }
}
