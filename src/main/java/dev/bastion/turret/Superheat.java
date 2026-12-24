package dev.bastion.turret;

import dev.bastion.Bastion;
import dev.bastion.config.BastionConfig;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.SuperheatSync;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Superheated (spec 2026-12-23): the stacks the Plasma Repeaters and the Hyperion leave on what they hit. Each melts part
 * of its armour and makes everything, turrets or not, hurt it more; the Mk2 and the Hyperion slow it as well. The stacks
 * last superheatTicks after the last one and go together. After a Plasma Meltdown the entity is molten: the full debuff
 * without stacks, and none can be added until that ends. Bastion's own, not a vanilla MobEffect (no icon, milk does not
 * clear it), and nothing of it is saved with the entity. Bosses and players take it like any other. Server side; clients
 * learn the stacks from SuperheatSync and count the time down themselves.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID)
public final class Superheat {
    /** The most stacks any turret leaves; a molten entity counts as having them all. */
    public static final int FULL = 8;
    private static final UUID MELTED = UUID.fromString("0b6f2c64-51ad-4a0e-9d57-6f1f5d2f7c11");
    private static final UUID SLOWED = UUID.fromString("a4d0c9b2-7e33-4f56-8b0a-2c9e41d7f3a8");
    private static final double SLOW = -0.15, HEAVY_SLOW = -0.3; // Slowness I and II
    /** Clients hear of a longer life only when theirs would run out this much too early. */
    private static final int RESYNC_MARGIN = 20;
    private static final Map<LivingEntity, Heat> HEATED = new WeakHashMap<>();

    private static final class Heat {
        int stacks, ticks, synced;
        boolean slows, molten;

        int effective() {
            return molten ? FULL : stacks;
        }
    }

    /** The numbers all Superheating turrets share (BastionConfig superheat*). */
    public record Numbers(double armor, double maxArmorLoss, double damage, int ticks, int slowStacks, int heavySlowStacks) {
        public static Numbers config() {
            return new Numbers(BastionConfig.SUPERHEAT_ARMOR.get(), BastionConfig.SUPERHEAT_MAX_ARMOR_LOSS.get(), BastionConfig.SUPERHEAT_DAMAGE.get(),
                    BastionConfig.SUPERHEAT_TICKS.get(), BastionConfig.SUPERHEAT_SLOW_STACKS.get(), BastionConfig.SUPERHEAT_HEAVY_SLOW_STACKS.get());
        }
    }

    /** The server's numbers on a client that joined one (WeaponDataSync); null: this game's own config counts. */
    @Nullable
    private static volatile Numbers servers;

    private Superheat() {
    }

    /** What tooltips show. */
    public static Numbers shown() {
        Numbers numbers = servers;
        return numbers == null ? Numbers.config() : numbers;
    }

    public static void accept(@Nullable Numbers numbers) {
        servers = numbers;
    }

    /**
     * Adds {@code stacks}, up to {@code cap}; more stacks than that stay, and any hit renews their life. {@code slows}: this
     * turret's stacks slow too, and from then on so do all on this entity. Nothing happens to a molten one. An entity this
     * very hit killed is still counted (Meltdown reads it), until the end of the tick.
     */
    public static void add(LivingEntity entity, int stacks, int cap, boolean slows) {
        if (entity.level().isClientSide || cap <= 0) return;
        Heat heat = HEATED.computeIfAbsent(entity, e -> new Heat());
        if (heat.molten) return;
        int before = heat.stacks;
        heat.stacks = Math.max(before, Math.min(cap, before + stacks));
        heat.ticks = BastionConfig.SUPERHEAT_TICKS.get();
        boolean changed = heat.stacks != before || slows && !heat.slows;
        heat.slows |= slows;
        if (changed) apply(entity, heat);
        if (changed || heat.ticks - heat.synced > Math.min(RESYNC_MARGIN, heat.ticks / 4)) sync(entity, heat);
    }

    /** The stacks go; for {@code ticks} the entity is molten instead. */
    public static void melt(LivingEntity entity, int ticks) {
        if (entity.level().isClientSide || ticks <= 0) return;
        Heat heat = HEATED.computeIfAbsent(entity, e -> new Heat());
        heat.stacks = 0;
        heat.molten = heat.slows = true;
        heat.ticks = ticks;
        apply(entity, heat);
        sync(entity, heat);
    }

    public static int stacks(LivingEntity entity) {
        Heat heat = HEATED.get(entity);
        return heat == null ? 0 : heat.stacks;
    }

    public static boolean molten(LivingEntity entity) {
        Heat heat = HEATED.get(entity);
        return heat != null && heat.molten;
    }

    /** What clients are told about it now; null for a cool entity. */
    @Nullable
    public static SuperheatSync view(LivingEntity entity) {
        Heat heat = HEATED.get(entity);
        return heat == null ? null : new SuperheatSync(entity.getId(), heat.stacks, heat.ticks, heat.molten);
    }

    private static void apply(LivingEntity entity, Heat heat) {
        int stacks = heat.effective();
        modify(entity, Attributes.ARMOR, MELTED, -Math.min(BastionConfig.SUPERHEAT_MAX_ARMOR_LOSS.get(), stacks * BastionConfig.SUPERHEAT_ARMOR.get()));
        modify(entity, Attributes.MOVEMENT_SPEED, SLOWED, !heat.slows || stacks < BastionConfig.SUPERHEAT_SLOW_STACKS.get() ? 0
                : stacks < BastionConfig.SUPERHEAT_HEAVY_SLOW_STACKS.get() ? SLOW : HEAVY_SLOW);
    }

    private static void modify(LivingEntity entity, Attribute attribute, UUID id, double share) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) return;
        instance.removeModifier(id);
        if (share != 0) instance.addTransientModifier(new AttributeModifier(id, "Bastion superheat", share, AttributeModifier.Operation.MULTIPLY_TOTAL));
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (HEATED.isEmpty() || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Heat heat = HEATED.get(event.getEntity());
        if (heat != null) event.setAmount(event.getAmount() * (float) (1 + heat.effective() * BastionConfig.SUPERHEAT_DAMAGE.get()));
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || HEATED.isEmpty()) return;
        for (Iterator<Map.Entry<LivingEntity, Heat>> it = HEATED.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<LivingEntity, Heat> entry = it.next();
            LivingEntity entity = entry.getKey();
            Heat heat = entry.getValue();
            heat.synced--;
            boolean gone = entity.isRemoved() || !entity.isAlive();
            if (!gone && --heat.ticks > 0) continue;
            it.remove(); // no "cool again" packet: clients count the time down themselves
            cool(entity);
        }
    }

    /** A player comes into sight of a hot entity. */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (HEATED.isEmpty() || !(event.getTarget() instanceof LivingEntity entity) || !(event.getEntity() instanceof ServerPlayer player)) return;
        SuperheatSync view = view(entity);
        if (view != null) BastionNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), view);
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        HEATED.keySet().forEach(Superheat::cool);
        HEATED.clear();
    }

    private static void cool(LivingEntity entity) {
        modify(entity, Attributes.ARMOR, MELTED, 0);
        modify(entity, Attributes.MOVEMENT_SPEED, SLOWED, 0);
    }

    private static void sync(LivingEntity entity, Heat heat) {
        heat.synced = heat.ticks;
        BastionNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), view(entity));
    }
}
