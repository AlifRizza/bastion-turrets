package dev.bastion.turret;

import dev.bastion.Bastion;
import dev.bastion.config.BastionConfig;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.StunSync;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Static Shock (spec 2026-12-13): the stun of the Tesla Coil Mk2's bolts, the Thunderhead's strikes and its Static Field.
 * Bastion's own, not a vanilla MobEffect (no effect icon, milk does not clear it). A stunned entity does not walk (its
 * movement speed is cut to nothing; gravity and knockback still move it), holds no target (so it neither chases nor
 * shoots, and a creeper's fuse falls back) and its own blows land nowhere. Bosses (forge:bosses) are never stunned, only
 * staggered, by the Oblivion Rail-Cannon ({@link #stagger}). A
 * stun never stacks or lengthens a running one, and once it ends the entity is immune for stunImmunityTicks, so a ring
 * of coils cannot hold a mob forever. Server side; clients only learn who is stunned for how long (StunSync).
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID)
public final class TurretStun {
    private static final UUID FROZEN = UUID.fromString("4c7a1f2e-93b5-4d1e-8a0c-5e2f7b6d9a31");
    private static final Map<LivingEntity, Stun> STUNS = new WeakHashMap<>();

    /** Tesla blue (RGB), the sparks' colour when the stunning weapon gives none. */
    public static final int TESLA_BLUE = 0x86A8FF;

    private static final class Stun {
        int ticks, immune, color;
        /** Ticks until it can be staggered again, the stagger under way included; frozen: it is staggered, not merely stunned. */
        int staggerLock;
        boolean frozen;
    }

    private TurretStun() {
    }

    /** Stuns {@code entity} for {@code ticks}; false (and nothing happens) for a boss, a stunned or an immune entity. */
    public static boolean stun(LivingEntity entity, int ticks) {
        return stun(entity, ticks, TESLA_BLUE);
    }

    /** As above; clients draw the sparks in {@code color} (RGB, the weapon's energy_color). */
    public static boolean stun(LivingEntity entity, int ticks, int color) {
        if (ticks <= 0 || entity.level().isClientSide || !entity.isAlive() || entity.getType().is(Tags.EntityTypes.BOSSES)) return false;
        Stun stun = STUNS.computeIfAbsent(entity, e -> new Stun());
        if (stun.ticks > 0 || stun.immune > 0) return false;
        begin(entity, stun, ticks, color);
        return true;
    }

    /**
     * Holds {@code entity} for {@code ticks}, bosses too, then lets no turret stagger it for {@code immuneTicks} (Oblivion
     * Rail-Cannon; user 2026-12-24). It does not tick at all meanwhile: bosses that attack or fly by their own code stop as
     * well, and nothing is left on them when the world is saved or closed in the middle of it. A boss bar its owner updates in
     * its own tick (the Wither's) stands still too and shows the hit only when the stagger ends.
     */
    public static boolean stagger(LivingEntity entity, int ticks, int immuneTicks, int color) {
        if (ticks <= 0 || entity.level().isClientSide || !entity.isAlive() || entity instanceof net.minecraft.world.entity.player.Player) return false;
        Stun stun = STUNS.computeIfAbsent(entity, e -> new Stun());
        if (stun.staggerLock > 0) return false;
        stun.staggerLock = ticks + immuneTicks;
        stun.frozen = true;
        begin(entity, stun, Math.max(ticks, stun.ticks), color);
        return true;
    }

    private static void begin(LivingEntity entity, Stun stun, int ticks, int color) {
        stun.ticks = ticks;
        stun.color = color;
        AttributeInstance speed = entity.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(FROZEN) == null) {
            speed.addTransientModifier(new AttributeModifier(FROZEN, "Bastion stun", -1.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        entity.setDeltaMovement(0, entity.getDeltaMovement().y, 0);
        hold(entity);
        sync(entity, ticks, color);
    }

    public static boolean isStunned(LivingEntity entity) {
        Stun stun = STUNS.get(entity);
        return stun != null && stun.ticks > 0;
    }

    /** In the immunity after a stun: stun() does nothing. */
    public static boolean immune(LivingEntity entity) {
        Stun stun = STUNS.get(entity);
        return stun != null && stun.ticks <= 0 && stun.immune > 0;
    }

    /** Drops the mob's target and path; runs every tick before its AI so no goal picks them up again. */
    private static void hold(LivingEntity entity) {
        if (entity instanceof Mob mob) {
            mob.setTarget(null);
            mob.getNavigation().stop();
            // Brain mobs (piglins, hoglins) aim from their memory, not the target field: a piglin would still fire its crossbow.
            if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, net.minecraft.world.entity.ai.memory.MemoryStatus.REGISTERED)) {
                mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            }
        }
    }

    private static void release(LivingEntity entity) {
        AttributeInstance speed = entity.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(FROZEN);
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        // Every living entity every tick: skip the lookup while no one is stunned.
        if (STUNS.isEmpty() || event.getEntity().level().isClientSide) return;
        LivingEntity entity = event.getEntity();
        Stun stun = STUNS.get(entity);
        if (stun == null || stun.ticks <= 0) return;
        hold(entity);
        if (stun.frozen && entity.isAlive()) {
            event.setCanceled(true);
            if (entity.invulnerableTime > 0) entity.invulnerableTime--; // what its own tick counts down: blows still land on it
            if (entity.hurtTime > 0) entity.hurtTime--;
        }
    }

    /** A stunned entity's own blows (it is the direct attacker) land nowhere. */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        // Server only: in singleplayer the client thread fires this too, and a lookup in the map races the server's tick.
        if (event.getEntity().level().isClientSide) return;
        if (event.getSource().getDirectEntity() instanceof LivingEntity attacker && isStunned(attacker)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || STUNS.isEmpty()) return;
        for (Iterator<Map.Entry<LivingEntity, Stun>> it = STUNS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<LivingEntity, Stun> entry = it.next();
            LivingEntity entity = entry.getKey();
            Stun stun = entry.getValue();
            if (entity.isRemoved() || !entity.isAlive()) {
                release(entity);
                it.remove();
            } else if (stun.ticks > 0) {
                // Its swell goal keeps the target it started with; set here, after its AI, the fuse falls back next tick.
                if (entity instanceof Creeper creeper) creeper.setSwellDir(-1);
                if (--stun.ticks == 0) {
                    release(entity); // no "free again" packet: clients count the stun down themselves (StunEffects)
                    stun.immune = BastionConfig.STUN_IMMUNITY_TICKS.get();
                    stun.frozen = false;
                }
            } else if (stun.immune > 0) {
                stun.immune--;
            }
            if (stun.staggerLock > 0) stun.staggerLock--;
            if (stun.ticks <= 0 && stun.immune <= 0 && stun.staggerLock <= 0) it.remove();
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        STUNS.keySet().forEach(TurretStun::release);
        STUNS.clear();
    }

    private static void sync(LivingEntity entity, int ticks, int color) {
        BastionNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), new StunSync(entity.getId(), ticks, color));
    }
}
