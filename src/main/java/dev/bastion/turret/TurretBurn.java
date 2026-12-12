package dev.bastion.turret;

import dev.bastion.Bastion;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.BurnSync;
import dev.bastion.weapon.Hitscan;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Burning left by the Flamethrower: Bastion's own fire, not vanilla's (whose look is the vanilla flame overlay). Each
 * second the entity takes turret_burn damage until the time runs out; water, rain and bubbles put it out. The damage
 * type is in minecraft:is_fire, so fire-immune mobs and Fire Resistance ignore it. Server side; clients only learn who
 * burns, for how long and in what colour (BurnSync) and draw the flames themselves.
 * <p>
 * Burns do not stack: the longest time and the highest damage per second hold, and the colour is the strongest burn's
 * (a mob a Blue Inferno set burning stays blue while a Flamethrower's weaker orange flames lick it too; spec 2026-11-22).
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID)
public final class TurretBurn {
    /** Bastion fire orange (RGB): the Flamethrower's flames and the Mortar's fire patches. */
    public static final int FIRE = 0xFF7A1E;
    private static final int DAMAGE_INTERVAL = 20;
    /** Refreshes only reach clients once their copy would run this much short. */
    private static final int RESYNC_MARGIN = 20;
    private static final Map<LivingEntity, Burn> BURNING = new WeakHashMap<>();

    private static final class Burn {
        int ticks, synced, timer = DAMAGE_INTERVAL, color = FIRE;
        float damagePerSecond;
    }

    private TurretBurn() {
    }

    /** Sets the entity burning in Bastion fire orange (the Mortar's patches); see the coloured one. */
    public static void ignite(LivingEntity entity, int ticks, float damagePerSecond) {
        ignite(entity, ticks, damagePerSecond, FIRE);
    }

    /**
     * Sets the entity burning for at least {@code ticks}; a fresh fire deals its first damage a second later. A stronger
     * burn (more damage per second) brings its {@code color} (RGB); clients hear of it only when the burn grows or
     * changes colour, never on every pulse of a stream.
     */
    public static void ignite(LivingEntity entity, int ticks, float damagePerSecond, int color) {
        if (immune(entity) || entity.isInWaterRainOrBubble()) return;
        Burn burn = BURNING.computeIfAbsent(entity, e -> new Burn());
        boolean recolour = damagePerSecond > burn.damagePerSecond && color != burn.color;
        if (damagePerSecond > burn.damagePerSecond) burn.color = color;
        burn.ticks = Math.max(burn.ticks, ticks);
        burn.damagePerSecond = Math.max(burn.damagePerSecond, damagePerSecond);
        if (burn.ticks - burn.synced > RESYNC_MARGIN || recolour) sync(entity, burn.ticks, burn.color);
        burn.synced = Math.max(burn.synced, burn.ticks);
    }

    /** The colour (RGB) {@code entity} burns in, or -1 if it is not burning. */
    public static int color(LivingEntity entity) {
        Burn burn = BURNING.get(entity);
        return burn == null || burn.ticks <= 0 ? -1 : burn.color;
    }

    public static boolean isBurning(LivingEntity entity) {
        Burn burn = BURNING.get(entity);
        return burn != null && burn.ticks > 0;
    }

    /** Fire would not hurt it: fire-immune (blazes, striders...) or under Fire Resistance. */
    public static boolean immune(Entity entity) {
        return entity.fireImmune() || entity instanceof LivingEntity living && living.hasEffect(MobEffects.FIRE_RESISTANCE);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || BURNING.isEmpty()) return;
        for (Iterator<Map.Entry<LivingEntity, Burn>> it = BURNING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<LivingEntity, Burn> entry = it.next();
            LivingEntity entity = entry.getKey();
            Burn burn = entry.getValue();
            if (entity.isRemoved() || !entity.isAlive()) {
                it.remove();
                continue;
            }
            if (immune(entity) || entity.isInWaterRainOrBubble() || --burn.ticks <= 0) {
                it.remove();
                sync(entity, 0, burn.color);
                continue;
            }
            burn.synced--;
            if (--burn.timer <= 0) {
                burn.timer = DAMAGE_INTERVAL;
                Hitscan.damage(entity, BastionDamageTypes.of(entity.level(), BastionDamageTypes.TURRET_BURN), burn.damagePerSecond);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        BURNING.clear();
    }

    private static void sync(LivingEntity entity, int ticks, int color) {
        BastionNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), new BurnSync(entity.getId(), ticks, color));
    }
}
