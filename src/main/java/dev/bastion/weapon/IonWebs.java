package dev.bastion.weapon;

import dev.bastion.Bastion;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.IonWebEvent;
import dev.bastion.network.ResonanceBurst;
import dev.bastion.turret.TurretStun;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Ionic Resonance (spec 2026-12-25, the Phased Ion Resonator): foes tied into one web. What hurts one of them, from any
 * source, hurts the others by a share; they are slowed, and so is every other foe between them, who takes the web's own
 * damage too (the Web Zone). A tied foe that dies blows up; when the web's time is over the rest do, one after another.
 * <p>
 * Shares are worked out at the end of the tick, by attack (one attacker, or one source without any): whoever it hurt itself
 * gets no share of it and the others one share of the hardest blow, so a blast over the whole web does not multiply. What
 * burns on by itself is each one's own, and shares, the zone and the blasts are never shared again. A foe is in one web at a time. Server side; clients draw the threads between the entities named
 * in IonWebEvent.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID)
public final class IonWebs {
    /** How far above and below the tied ones the Web Zone reaches. */
    private static final double ZONE_HEIGHT = 2;
    /** A tied one that moves farther than this in a tick (blocks) has teleported: it got away. */
    private static final double LEAP = 5;
    private static final List<ResourceKey<DamageType>> BURNS = List.of(BastionDamageTypes.TURRET_BURN, BastionDamageTypes.TURRET_SEAR, DamageTypes.ON_FIRE);
    private static final UUID SLOWED = UUID.fromString("7b0f3f5c-2a6d-4c1b-9d57-6e1c8a40f2b3");
    private static final Map<ResourceKey<Level>, List<Web>> WEBS = new HashMap<>();
    private static final Map<LivingEntity, Web> TIED = new IdentityHashMap<>();
    /** Ticks each slowed entity stays so. */
    private static final Map<LivingEntity, Integer> SLOW = new IdentityHashMap<>();
    /** The web itself is hurting someone: nothing to share. */
    private static boolean own;
    private static int nextId;

    /**
     * @param share  what the others take of a blow (0.4 = 40 %)
     * @param slow   what the web takes off the walking speed (0.5 = half)
     * @param reach  how close to a thread counts as in the Web Zone (blocks)
     */
    public record Rule(int ticks, float share, float slow, float zoneDamage, int zoneInterval, double reach, float blastDamage, double blastRadius, int stunTicks,
                       int chainInterval, int color) {
    }

    private record Blow(LivingEntity target, DamageSource source, float amount) {
    }

    private static final class Web {
        final int id = nextId++;
        final List<LivingEntity> members;
        final Map<LivingEntity, Vec3> last = new IdentityHashMap<>();
        final Rule rule;
        final Predicate<Entity> canHit;
        final List<Blow> blows = new ArrayList<>();
        int age;

        Web(List<LivingEntity> members, Rule rule, Predicate<Entity> canHit) {
            this.members = members;
            this.rule = rule;
            this.canHit = canHit;
            for (LivingEntity member : members) last.put(member, member.position());
        }
    }

    private IonWebs() {
    }

    /** Damage of the web's own making (the shot that spins it included): it is not shared. */
    public static <T> T unshared(Supplier<T> damage) {
        boolean before = own;
        own = true;
        try {
            return damage.get();
        } finally {
            own = before;
        }
    }

    public static boolean tied(LivingEntity entity) {
        return TIED.containsKey(entity);
    }

    /**
     * Ties {@code struck} (the main target first) into a web; those in one already are left out. One the shot has just killed
     * is taken in as well: it blows up on the next tick. Returns how many were tied.
     */
    public static int tie(ServerLevel level, List<LivingEntity> struck, Rule rule, Predicate<Entity> canHit) {
        List<LivingEntity> members = new ArrayList<>(struck);
        members.removeIf(e -> tied(e) || e.isRemoved());
        if (members.isEmpty() || rule.ticks <= 0) return 0;
        Web web = new Web(members, rule, canHit);
        for (LivingEntity member : members) {
            TIED.put(member, web);
            slow(member, 2, rule.slow);
        }
        WEBS.computeIfAbsent(level.dimension(), k -> new ArrayList<>()).add(web);
        BastionNetwork.sendNear(level, members.get(0).getBoundingBox().getCenter(),
                new IonWebEvent(web.id, members.stream().mapToInt(Entity::getId).toArray(), rule.ticks, rule.color));
        return members.size();
    }

    /** What it took after its armor, whoever dealt it. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        if (own || TIED.isEmpty() || event.getEntity().level().isClientSide || !(event.getAmount() > 0)) return;
        Web web = TIED.get(event.getEntity());
        if (web == null || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || BURNS.stream().anyMatch(event.getSource()::is)) return; // /kill and the void take one alone
        web.blows.add(new Blow(event.getEntity(), event.getSource(), event.getAmount()));
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || WEBS.isEmpty() || !(event.level instanceof ServerLevel level)) return;
        List<Web> webs = WEBS.get(level.dimension());
        if (webs == null) return;
        for (Web web : List.copyOf(webs)) { // a copy: a blast may kill, and a death may do anything
            tick(level, web);
            if (web.members.isEmpty()) webs.remove(web);
        }
        if (webs.isEmpty()) WEBS.remove(level.dimension());
    }

    private static void tick(ServerLevel level, Web web) {
        for (Iterator<LivingEntity> it = web.members.iterator(); it.hasNext(); ) {
            LivingEntity member = it.next();
            Vec3 before = web.last.put(member, member.position());
            // Gone without dying (despawned, unloaded, in another dimension) or teleported away. It is let go, nothing blows up.
            boolean here = member.level() == level && (!member.isRemoved() || member.isDeadOrDying());
            if (here && member.position().distanceToSqr(before) <= LEAP * LEAP) continue;
            it.remove();
            TIED.remove(member);
            web.last.remove(member);
            if (SLOW.remove(member) != null) release(member);
            BastionNetwork.sendNear(level, before, new ResonanceBurst(web.id, member.getId(), before, 0, web.rule.color));
        }
        share(web);
        for (LivingEntity member : List.copyOf(web.members)) {
            if (member.isDeadOrDying()) burst(level, web, member);
            else slow(member, 2, web.rule.slow);
        }
        web.age++;
        if (web.age % Math.max(1, web.rule.zoneInterval) == 0) zone(level, web);
        int over = web.age - web.rule.ticks;
        if (over >= 0 && over % Math.max(1, web.rule.chainInterval) == 0 && !web.members.isEmpty()) burst(level, web, web.members.get(0));
    }

    private static void share(Web web) {
        if (web.blows.isEmpty()) return;
        Map<Object, Map<LivingEntity, Float>> bySource = new IdentityHashMap<>();
        // A sword's sweep makes a source of its own for every mob it meets: the attacker tells them apart, not the source.
        for (Blow blow : web.blows) bySource.computeIfAbsent(blow.source.getEntity() != null ? blow.source.getEntity() : blow.source, k -> new IdentityHashMap<>()).merge(blow.target, blow.amount, Float::sum);
        web.blows.clear();
        for (LivingEntity member : List.copyOf(web.members)) {
            if (!web.canHit.test(member)) continue; // tamed, trusted, its category switched off meanwhile
            float sum = 0;
            for (Map<LivingEntity, Float> struck : bySource.values()) {
                if (!struck.containsKey(member)) sum += struck.values().stream().max(Float::compare).orElse(0f);
            }
            if (sum > 0 && member.isAlive()) hurt(member, sum * web.rule.share, BastionDamageTypes.of(member.level(), BastionDamageTypes.TURRET_RESONANCE));
        }
    }

    /** Everyone else between the threads. */
    private static void zone(ServerLevel level, Web web) {
        List<Vec3> nodes = web.members.stream().map(Entity::position).toList();
        if (nodes.isEmpty()) return;
        AABB area = new AABB(nodes.get(0), nodes.get(0));
        for (Vec3 node : nodes) area = area.minmax(new AABB(node, node));
        DamageSource source = BastionDamageTypes.of(level, BastionDamageTypes.TURRET_SHOCK);
        for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, area.inflate(web.rule.reach + 0.5, ZONE_HEIGHT, web.rule.reach + 0.5),
                e -> TIED.get(e) != web && web.canHit.test(e))) {
            if (!inside(foe.position(), nodes, web.rule.reach + foe.getBbWidth() / 2)) continue;
            if (hurt(foe, web.rule.zoneDamage, source)) slow(foe, web.rule.zoneInterval + 2, web.rule.slow);
        }
    }

    /** {@code member} blows up where it is and leaves the web. */
    private static void burst(ServerLevel level, Web web, LivingEntity member) {
        web.members.remove(member);
        TIED.remove(member);
        Rule rule = web.rule;
        Vec3 at = member.getBoundingBox().getCenter();
        BastionNetwork.sendNear(level, at, new ResonanceBurst(web.id, member.getId(), at, (float) rule.blastRadius, rule.color));
        DamageSource source = BastionDamageTypes.of(level, BastionDamageTypes.TURRET_SHOCK);
        for (LivingEntity target : Splash.around(level, at, rule.blastRadius, web.canHit, null)) {
            if (hurt(target, rule.blastDamage, source)) TurretStun.stun(target, rule.stunTicks, rule.color);
        }
    }

    /** Beside the vanilla hurt cooldown: a player's blow on a tied foe still lands. False when it was refused (a claim mod...). */
    private static boolean hurt(LivingEntity target, float amount, DamageSource source) {
        return unshared(() -> Hitscan.aside(target, () -> Hitscan.damage(target, source, amount))) || amount <= 0;
    }

    /**
     * Whether {@code point} lies in the web spun between {@code nodes}: in the area they enclose seen from above, and not far
     * above or below them, or within {@code reach} of a thread: from the first node to each other one, and along the edge
     * between neighbours seen from the first (the strings IonWebEffects draws).
     */
    public static boolean inside(Vec3 point, List<Vec3> nodes, double reach) {
        Vec3 hub = nodes.get(0);
        double low = Double.MAX_VALUE, high = -Double.MAX_VALUE;
        for (Vec3 node : nodes) {
            low = Math.min(low, node.y);
            high = Math.max(high, node.y);
            if (near(point, hub, node, reach)) return true;
        }
        if (nodes.size() < 3) return false;
        List<Vec3> rim = new ArrayList<>(nodes.subList(1, nodes.size()));
        rim.sort(Comparator.comparingDouble(n -> Math.atan2(n.z - hub.z, n.x - hub.x)));
        for (int i = 0; i < rim.size(); i++) {
            Vec3 a = rim.get(i), b = rim.get((i + 1) % rim.size());
            if (spans(hub, a, b) && near(point, a, b, reach)) return true;
        }
        return point.y >= low - ZONE_HEIGHT && point.y <= high + ZONE_HEIGHT && enclosed(point, nodes);
    }

    /** Whether the web spans from {@code a} on to {@code b}: neighbours less than a half turn apart, seen from {@code hub} from above. */
    public static boolean spans(Vec3 hub, Vec3 a, Vec3 b) {
        double turn = Math.atan2(b.z - hub.z, b.x - hub.x) - Math.atan2(a.z - hub.z, a.x - hub.x);
        if (turn < 0) turn += 2 * Math.PI;
        return turn > 0.02 && turn < Math.PI * 0.98;
    }

    /** Within {@code reach} of the thread from a to b seen from above, and ZONE_HEIGHT of it up or down. */
    private static boolean near(Vec3 p, Vec3 a, Vec3 b, double reach) {
        double dx = b.x - a.x, dz = b.z - a.z, length = dx * dx + dz * dz;
        double t = length < 1e-6 ? 0 : Math.max(0, Math.min(1, ((p.x - a.x) * dx + (p.z - a.z) * dz) / length));
        double x = a.x + t * dx - p.x, z = a.z + t * dz - p.z;
        return x * x + z * z <= reach * reach && Math.abs(p.y - (a.y + t * (b.y - a.y))) <= ZONE_HEIGHT;
    }

    /** Seen from above: some of the nodes lie to every side of {@code p}, i.e. no half turn round it is free of them. */
    private static boolean enclosed(Vec3 p, List<Vec3> nodes) {
        if (nodes.size() < 3) return false;
        double[] angles = nodes.stream().mapToDouble(n -> Math.atan2(n.z - p.z, n.x - p.x)).sorted().toArray();
        double gap = angles[0] + 2 * Math.PI - angles[angles.length - 1];
        for (int i = 1; i < angles.length; i++) gap = Math.max(gap, angles[i] - angles[i - 1]);
        return gap < Math.PI;
    }

    // --- walking slower ---------------------------------------------------------------------------

    private static void slow(LivingEntity entity, int ticks, float share) {
        SLOW.merge(entity, ticks, Math::max);
        AttributeInstance speed = entity.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && share > 0 && speed.getModifier(SLOWED) == null) {
            speed.addTransientModifier(new AttributeModifier(SLOWED, "Bastion ion web", -share, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    private static void release(LivingEntity entity) {
        AttributeInstance speed = entity.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(SLOWED);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || SLOW.isEmpty()) return;
        SLOW.entrySet().removeIf(entry -> {
            entry.setValue(entry.getValue() - 1);
            if (entry.getValue() > 0 && !entry.getKey().isRemoved()) return false;
            release(entry.getKey());
            return true;
        });
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        SLOW.keySet().forEach(IonWebs::release);
        SLOW.clear();
        TIED.clear();
        WEBS.clear();
    }
}
