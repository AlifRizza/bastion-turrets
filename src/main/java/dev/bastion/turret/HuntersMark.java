package dev.bastion.turret;

import dev.bastion.Bastion;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.MarkSync;
import dev.bastion.projectile.TurretArrowEntity;
import dev.bastion.unit.BroodSpiderEntity;
import dev.bastion.unit.HiveDroneEntity;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;

/**
 * Hunter's Mark (spec 2026-12-24): what survives a shot of the Longshot Mk2 or the Reaper Marksman is hurt more by every
 * other Bastion turret for a while (DamageBonus adds it to Superheated's bonus). One mark per entity, the last marker's:
 * a new hit starts it over, nothing stacks. Bastion's own, not the vanilla Glowing effect; not saved with the entity.
 * Server side; clients learn of it from MarkSync and count the time down themselves.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID)
public final class HuntersMark {
    /** Every damage type a turret deals (data/bastion/tags/damage_type/turret.json). */
    public static final TagKey<DamageType> TURRET = TagKey.create(Registries.DAMAGE_TYPE, Bastion.id("turret"));
    private static final Map<LivingEntity, Mark> MARKED = new WeakHashMap<>();
    /** The marking turret whose hit is being dealt right now, else null. */
    @Nullable
    private static GlobalPos firing;

    private static final class Mark {
        GlobalPos marker;
        float bonus;
        int ticks;
    }

    private HuntersMark() {
    }

    public static void mark(LivingEntity entity, GlobalPos marker, float bonus, int ticks) {
        if (entity.level().isClientSide || ticks <= 0 || !(bonus > 0)) return;
        Mark mark = MARKED.computeIfAbsent(entity, e -> new Mark());
        mark.marker = marker;
        mark.bonus = bonus;
        mark.ticks = ticks;
        BastionNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), view(entity));
    }

    /** Deals {@code hit} as a shot of the turret at {@code marker}: its own mark does nothing for it. */
    public static boolean from(GlobalPos marker, BooleanSupplier hit) {
        GlobalPos outer = firing;
        firing = marker;
        try {
            return hit.getAsBoolean();
        } finally {
            firing = outer;
        }
    }

    /** How much more {@code source} hurts it because of its mark (0.25 = 25 %). */
    public static double bonus(LivingEntity entity, DamageSource source) {
        if (MARKED.isEmpty()) return 0;
        Mark mark = MARKED.get(entity);
        return mark == null || mark.marker.equals(firing) || !fromTurret(source) ? 0 : mark.bonus;
    }

    /** The Volley Launcher's arrows and a Brood spider's bite hurt with vanilla's damage types, so those go by who hits. */
    private static boolean fromTurret(DamageSource source) {
        if (source.is(TURRET)) return true;
        Entity direct = source.getDirectEntity();
        return direct instanceof TurretArrowEntity || direct instanceof BroodSpiderEntity || direct instanceof HiveDroneEntity;
    }

    /** What clients are told about it now; null for an entity without a mark. */
    @Nullable
    public static MarkSync view(LivingEntity entity) {
        Mark mark = MARKED.get(entity);
        return mark == null ? null : new MarkSync(entity.getId(), mark.ticks);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || MARKED.isEmpty()) return;
        MARKED.entrySet().removeIf(entry -> !entry.getKey().isAlive() || --entry.getValue().ticks <= 0);
    }

    /** A player comes into sight of a marked entity. */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (MARKED.isEmpty() || !(event.getTarget() instanceof LivingEntity entity) || !(event.getEntity() instanceof ServerPlayer player)) return;
        MarkSync view = view(entity);
        if (view != null) BastionNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), view);
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        MARKED.clear();
    }
}
