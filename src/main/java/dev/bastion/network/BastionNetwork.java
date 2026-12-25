package dev.bastion.network;

import dev.bastion.Bastion;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Single packet channel for every packet in PLAN 4.8. Turret messages to nearby players are queued and leave once per
 * tick as one TurretEvents packet per player ({@link #sendNear}).
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID)
public final class BastionNetwork {
    private static final String PROTOCOL = "23"; // 15 (0.6.0): TurretImpactEvent normals as floats, BurnSync's colour, TurretFireEvent's execute flag, PodSync; 16 (0.6.1): StunSync; 17 (0.6.2): ClusterSplit, shrapnel and bomblet impact kinds; 18 (0.6.3): SuperheatSync, MeltdownBurst, SearSync, ClusterSplit's colour, implosion and supernova impact kinds; 19 (0.6.4): DeflectEvent; 20 (0.6.5): MarkSync, RicochetLeg; 21 (0.6.6): StormSync, round fires, the Firestorm's blast; 22 (0.6.7): FractureSync, RailBeamEvent, 16 locks; 23 (0.6.8): IonWebEvent, ResonanceBurst
    /** Every S->C turret packet only reaches players this close (PLAN 4.8). */
    public static final double BROADCAST_RADIUS = 96;

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            Bastion.id("main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    /** For whoever is near the line from {@code from} to {@code end} (one point for most messages). */
    private record Queued(Vec3 from, Vec3 end, Object message) {
    }

    private static final Map<ResourceKey<Level>, List<Queued>> QUEUE = new HashMap<>();

    /** Called from the mod constructor so the channel exists before any connection. */
    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(TurretEvents.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TurretEvents::encode).decoder(TurretEvents::decode).consumerMainThread(TurretEvents::handle).add();
        CHANNEL.messageBuilder(WeaponDataSync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(WeaponDataSync::encode).decoder(WeaponDataSync::decode).consumerMainThread(WeaponDataSync::handle).add();
        CHANNEL.messageBuilder(TurretConfigUpdate.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TurretConfigUpdate::encode).decoder(TurretConfigUpdate::decode).consumerMainThread(TurretConfigUpdate::handle).add();
        CHANNEL.messageBuilder(BurnSync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(BurnSync::encode).decoder(BurnSync::decode).consumerMainThread(BurnSync::handle).add();
        CHANNEL.messageBuilder(WorkstationAction.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(WorkstationAction::encode).decoder(WorkstationAction::decode).consumerMainThread(WorkstationAction::handle).add();
        CHANNEL.messageBuilder(HubRoster.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HubRoster::encode).decoder(HubRoster::decode).consumerMainThread(HubRoster::handle).add();
        CHANNEL.messageBuilder(HubAction.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(HubAction::encode).decoder(HubAction::decode).consumerMainThread(HubAction::handle).add();
        CHANNEL.messageBuilder(WorkstationFill.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(WorkstationFill::encode).decoder(WorkstationFill::decode).consumerMainThread(WorkstationFill::handle).add();
        CHANNEL.messageBuilder(OverwatchRequest.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(OverwatchRequest::encode).decoder(OverwatchRequest::decode).consumerMainThread(OverwatchRequest::handle).add();
        CHANNEL.messageBuilder(OverwatchInput.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(OverwatchInput::encode).decoder(OverwatchInput::decode).consumerMainThread(OverwatchInput::handle).add();
        CHANNEL.messageBuilder(OverwatchView.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OverwatchView::encode).decoder(OverwatchView::decode).consumerMainThread(OverwatchView::handle).add();
        CHANNEL.messageBuilder(OverwatchStatus.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OverwatchStatus::encode).decoder(OverwatchStatus::decode).consumerMainThread(OverwatchStatus::handle).add();
        CHANNEL.messageBuilder(OverwatchLocks.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OverwatchLocks::encode).decoder(OverwatchLocks::decode).consumerMainThread(OverwatchLocks::handle).add();
        CHANNEL.messageBuilder(ResearchSync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ResearchSync::encode).decoder(ResearchSync::decode).consumerMainThread(ResearchSync::handle).add();
        CHANNEL.messageBuilder(ResearchRequest.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ResearchRequest::encode).decoder(ResearchRequest::decode).consumerMainThread(ResearchRequest::handle).add();
        CHANNEL.messageBuilder(StunSync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StunSync::encode).decoder(StunSync::decode).consumerMainThread(StunSync::handle).add();
        CHANNEL.messageBuilder(SuperheatSync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SuperheatSync::encode).decoder(SuperheatSync::decode).consumerMainThread(SuperheatSync::handle).add();
        CHANNEL.messageBuilder(SearSync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SearSync::encode).decoder(SearSync::decode).consumerMainThread(SearSync::handle).add();
        CHANNEL.messageBuilder(MarkSync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MarkSync::encode).decoder(MarkSync::decode).consumerMainThread(MarkSync::handle).add();
        CHANNEL.messageBuilder(FractureSync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FractureSync::encode).decoder(FractureSync::decode).consumerMainThread(FractureSync::handle).add();
    }

    /** Queues a turret message (one of TurretEvents' kinds) for players within BROADCAST_RADIUS of {@code pos}. */
    public static void sendNear(ServerLevel level, BlockPos pos, Object message) {
        sendNear(level, Vec3.atCenterOf(pos), message);
    }

    public static void sendNear(ServerLevel level, Vec3 pos, Object message) {
        sendAlong(level, pos, pos, message);
    }

    /** As sendNear, for something as long as a Rail-Cannon's shot: players within BROADCAST_RADIUS of any point of the line. */
    public static void sendAlong(ServerLevel level, Vec3 from, Vec3 end, Object message) {
        QUEUE.computeIfAbsent(level.dimension(), k -> new ArrayList<>()).add(new Queued(from, end, message));
    }

    /** Whether {@code player} is within BROADCAST_RADIUS of the line (public for the GameTests). */
    public static boolean inReach(Vec3 player, Vec3 from, Vec3 end) {
        Vec3 way = end.subtract(from);
        double along = way.lengthSqr() < 1e-9 ? 0 : Mth.clamp(player.subtract(from).dot(way) / way.lengthSqr(), 0, 1);
        return from.add(way.scale(along)).distanceToSqr(player) < BROADCAST_RADIUS * BROADCAST_RADIUS;
    }

    /** End of each level tick: everything queued this tick, in order, one packet per player (more past MAX_MESSAGES). */
    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        List<Queued> queued = QUEUE.remove(level.dimension());
        if (queued == null) return;
        for (ServerPlayer player : level.players()) {
            List<Object> near = new ArrayList<>();
            for (Queued q : queued) if (inReach(player.position(), q.from, q.end)) near.add(q.message);
            for (int i = 0; i < near.size(); i += TurretEvents.MAX_MESSAGES) {
                TurretEvents packet = new TurretEvents(List.copyOf(near.subList(i, Math.min(near.size(), i + TurretEvents.MAX_MESSAGES))));
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        QUEUE.clear();
    }
}