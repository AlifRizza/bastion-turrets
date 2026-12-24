package dev.bastion.turret;

import dev.bastion.Bastion;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.SearSync;
import dev.bastion.weapon.Hitscan;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Ionized Searing, what a Plasma Cannon's blast leaves on everyone it hurt (spec 2026-12-24, 3.2): every second its damage,
 * straight through armor (turret_sear), and 30 % slower; under a Supernova Cannon's it also has no armor at all. Not a
 * fire: water does not put it out and fire-immune mobs take it. Bastion's own like TurretBurn (no MobEffect, milk does not
 * clear it), nothing of it is saved with the entity. It does not stack: the longest time and the highest damage hold.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID)
public final class Searing {
    private static final int DAMAGE_INTERVAL = 20, RESYNC_MARGIN = 10;
    private static final double SLOW = -0.3;
    private static final UUID SLOWED = UUID.fromString("5d2a7c1e-93b4-4f0a-8c67-1be0d94f2a11"), STRIPPED = UUID.fromString("c0f1b6a4-2e7d-4b59-9a3c-7d85e6120f32");
    private static final Map<LivingEntity, Sear> SEARED = new WeakHashMap<>();

    /** What a blast gives: damage per second, how long (ticks), whether the armor is gone meanwhile, its colour (RGB). */
    public record Rule(float damagePerSecond, int ticks, boolean strips, int color) {
    }

    private static final class Sear {
        int ticks, stripTicks, synced, timer = DAMAGE_INTERVAL, color;
        float damagePerSecond;
    }

    private Searing() {
    }

    public static void sear(LivingEntity entity, Rule rule) {
        if (entity.level().isClientSide || rule.ticks <= 0) return;
        Sear sear = SEARED.computeIfAbsent(entity, e -> new Sear());
        boolean changed = rule.strips && sear.stripTicks <= 0 || sear.ticks <= 0;
        sear.ticks = Math.max(sear.ticks, rule.ticks);
        if (rule.strips) sear.stripTicks = Math.max(sear.stripTicks, rule.ticks);
        sear.damagePerSecond = Math.max(sear.damagePerSecond, rule.damagePerSecond);
        sear.color = rule.color;
        if (changed) apply(entity, sear);
        if (changed || sear.ticks - sear.synced > RESYNC_MARGIN) sync(entity, sear);
    }

    public static boolean seared(LivingEntity entity) {
        return SEARED.containsKey(entity);
    }

    /** Takes it off again at once (a blast whose damage something refused leaves nothing). */
    public static void end(LivingEntity entity) {
        if (SEARED.remove(entity) == null) return;
        cool(entity);
        BastionNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), new SearSync(entity.getId(), 0, false, 0));
    }

    /** What clients are told about it now; null for one that is not seared. */
    @Nullable
    public static SearSync view(LivingEntity entity) {
        Sear sear = SEARED.get(entity);
        return sear == null ? null : new SearSync(entity.getId(), sear.ticks, sear.stripTicks > 0, sear.color);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || SEARED.isEmpty()) return;
        for (LivingEntity entity : List.copyOf(SEARED.keySet())) { // a copy: its damage may kill, and a death may sear or cool others
            Sear sear = SEARED.get(entity);
            if (sear == null) continue;
            if (entity.isRemoved() || !entity.isAlive()) {
                SEARED.remove(entity);
                cool(entity);
                continue;
            }
            sear.synced--;
            if (--sear.timer <= 0) {
                sear.timer = DAMAGE_INTERVAL;
                Hitscan.aside(entity, () -> Hitscan.damage(entity, BastionDamageTypes.of(entity.level(), BastionDamageTypes.TURRET_SEAR), sear.damagePerSecond));
            }
            if (sear.stripTicks > 0 && --sear.stripTicks == 0) {
                apply(entity, sear);
                sync(entity, sear);
            }
            if (--sear.ticks <= 0) { // no "over" packet: clients count it down themselves
                SEARED.remove(entity);
                cool(entity);
            }
        }
    }

    /** A player comes into sight of a seared entity. */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (SEARED.isEmpty() || !(event.getTarget() instanceof LivingEntity entity) || !(event.getEntity() instanceof ServerPlayer player)) return;
        SearSync view = view(entity);
        if (view != null) BastionNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), view);
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        SEARED.keySet().forEach(Searing::cool);
        SEARED.clear();
    }

    private static void apply(LivingEntity entity, Sear sear) {
        modify(entity, Attributes.MOVEMENT_SPEED, SLOWED, SLOW);
        modify(entity, Attributes.ARMOR, STRIPPED, sear.stripTicks > 0 ? -1 : 0);
    }

    private static void cool(LivingEntity entity) {
        modify(entity, Attributes.MOVEMENT_SPEED, SLOWED, 0);
        modify(entity, Attributes.ARMOR, STRIPPED, 0);
    }

    private static void modify(LivingEntity entity, Attribute attribute, UUID id, double share) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) return;
        instance.removeModifier(id);
        if (share != 0) instance.addTransientModifier(new AttributeModifier(id, "Bastion searing", share, AttributeModifier.Operation.MULTIPLY_TOTAL));
    }

    private static void sync(LivingEntity entity, Sear sear) {
        sear.synced = sear.ticks;
        BastionNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), view(entity));
    }
}
