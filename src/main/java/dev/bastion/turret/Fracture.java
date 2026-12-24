package dev.bastion.turret;

import dev.bastion.Bastion;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.FractureSync;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Structural Fracture (Railgun Mk2, Oblivion Rail-Cannon; spec 2026-12-24): whatever a slug cracked open takes more damage from
 * everything, players and the gun that did it included (DamageBonus adds it up with the other debuffs). A new hit starts it
 * over, never stacks it. No potion effect, so milk and healing do not take it off.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID)
public final class Fracture {
    private static final Map<LivingEntity, Crack> CRACKED = new WeakHashMap<>();

    private static final class Crack {
        float bonus;
        int ticks;
    }

    private Fracture() {
    }

    public static void apply(LivingEntity entity, float bonus, int ticks) {
        if (entity.level().isClientSide || !entity.isAlive() || ticks <= 0 || !(bonus > 0)) return;
        Crack crack = CRACKED.computeIfAbsent(entity, e -> new Crack());
        crack.bonus = Math.max(crack.bonus, bonus); // a Mk2's hit neither weakens a Rail-Cannon's nor cuts it short
        crack.ticks = Math.max(crack.ticks, ticks);
        BastionNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), view(entity));
    }

    /** How much more anything hurts it (0.2 = 20 %). */
    public static double bonus(LivingEntity entity) {
        if (CRACKED.isEmpty()) return 0;
        Crack crack = CRACKED.get(entity);
        return crack == null ? 0 : crack.bonus;
    }

    /** What clients are told about it now; null for an entity that is whole. */
    @Nullable
    public static FractureSync view(LivingEntity entity) {
        Crack crack = CRACKED.get(entity);
        return crack == null ? null : new FractureSync(entity.getId(), crack.ticks);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || CRACKED.isEmpty()) return;
        CRACKED.entrySet().removeIf(entry -> !entry.getKey().isAlive() || --entry.getValue().ticks <= 0);
    }

    /** A player comes into sight of a fractured entity. */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (CRACKED.isEmpty() || !(event.getTarget() instanceof LivingEntity entity) || !(event.getEntity() instanceof ServerPlayer player)) return;
        FractureSync view = view(entity);
        if (view != null) BastionNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), view);
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        CRACKED.clear();
    }
}
