package dev.bastion.weapon;

import dev.bastion.Bastion;
import dev.bastion.config.BastionConfig;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.TurretImpactEvent;
import dev.bastion.turret.TurretBurn;
import dev.bastion.turret.targeting.LineOfSight;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Mortar fire (user decision 2026-10-07; round since 0.6.6): where a shell lands, the ground within a radius burns with
 * Bastion's own fire for a while. Everyone standing in it burns, not only the turret's targets (fire does not choose): the
 * custom burn (TurretBurn), which keeps going burn_ticks after they leave it and spares fire-immune mobs. Burnable blocks
 * in it catch real vanilla fire, the user's exception to PLAN 1 NO-VANILLA, unless the server config turns that off
 * (mortarBlockFire). The trail of a Cataclysm Firestorm burns valid targets only and lights nothing. Overlapping fires do
 * not add up. Clients get one FIRE_PATCH event and draw the flames themselves. Not saved.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID)
public final class FirePatches {
    private static final int BURN_INTERVAL = 5;
    /** Share of its life over which it goes out. */
    public static final float OUT = 0.3f;
    /** It reaches over what is lower than this many blocks, not through walls. Clients draw it by the same. */
    public static final double OVER = 1;
    private static final Map<ResourceKey<Level>, List<Active>> ACTIVE = new HashMap<>();

    /** A fire: its radius in blocks, how long it burns, the burn it gives, and whether burnable blocks catch real fire. */
    public record Patch(float radius, int ticks, int burnTicks, float burnDamage, boolean ignites) {
    }

    private static final class Active {
        final Vec3 centre;
        final AABB area;
        final Patch patch;
        @Nullable
        final Predicate<Entity> canHit;
        int age;

        Active(Vec3 centre, Patch patch, @Nullable Predicate<Entity> canHit) {
            this.centre = centre;
            this.area = new AABB(centre, centre).inflate(patch.radius(), 0, patch.radius()).expandTowards(0, 1.5, 0).expandTowards(0, -0.5, 0);
            this.patch = patch;
            this.canHit = canHit;
        }

        /** Standing in what still burns of it, by the nearest edge of its box, and no wall between: what looks on fire burns. */
        boolean touches(Entity entity) {
            AABB box = entity.getBoundingBox();
            return Splash.distance(new Vec3(centre.x, box.minY, centre.z), box) <= patch.radius() * reach(patch.ticks(), age)
                    && LineOfSight.clear(entity.level(), centre.add(0, OVER, 0), box.getCenter());
        }
    }

    private FirePatches() {
    }

    /** How much of its radius still burns {@code age} ticks on, 0..1: it goes out from the edge inwards. Clients draw it by the same. */
    public static float reach(int ticks, float age) {
        return Mth.clamp((ticks - age) / (ticks * OUT * 0.75f), 0, 1);
    }

    /** @param canHit whom it burns; null = everyone */
    public static void start(ServerLevel level, Vec3 at, Patch patch, @Nullable Predicate<Entity> canHit) {
        // On the ground below a burst in the air or on a mob, so the fire lies where feet are.
        BlockHitResult down = level.clip(new ClipContext(at.add(0, 0.1, 0), at.add(0, -4, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, null));
        Vec3 ground = down.getType() == HitResult.Type.BLOCK ? down.getLocation() : at;
        ACTIVE.computeIfAbsent(level.dimension(), k -> new ArrayList<>()).add(new Active(ground, patch, canHit));
        if (patch.ignites() && BastionConfig.MORTAR_BLOCK_FIRE.get()) igniteBlocks(level, ground, patch.radius());
        BastionNetwork.sendNear(level, ground, new TurretImpactEvent(ground, TurretImpactEvent.FIRE_PATCH, patch.ticks() / 20f,
                new Vec3(patch.radius(), canHit == null ? 0 : 1, 0), -1));
    }

    /** Vanilla fire in every free spot of the round (one block up and down too) that touches something burnable. */
    private static void igniteBlocks(ServerLevel level, Vec3 ground, float radius) {
        BlockPos center = BlockPos.containing(ground.add(0, 0.05, 0)); // the air block standing on the ground
        int r = (int) Math.ceil(radius);
        for (BlockPos spot : BlockPos.betweenClosed(center.offset(-r, -1, -r), center.offset(r, 1, r))) {
            double dx = spot.getX() + 0.5 - ground.x, dz = spot.getZ() + 0.5 - ground.z;
            if (dx * dx + dz * dz > radius * radius || !level.isEmptyBlock(spot) || !LineOfSight.clear(level, ground.add(0, OVER, 0), Vec3.atCenterOf(spot))) continue;
            for (Direction side : Direction.values()) {
                BlockPos next = spot.relative(side);
                if (level.getBlockState(next).isFlammable(level, next, side.getOpposite()) && BaseFireBlock.canBePlacedAt(level, spot, side)) {
                    level.setBlock(spot, BaseFireBlock.getState(level, spot), Block.UPDATE_ALL_IMMEDIATE);
                    break;
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        List<Active> active = ACTIVE.get(level.dimension());
        if (active == null || active.isEmpty()) return;
        active.removeIf(fire -> {
            if (fire.age++ % BURN_INTERVAL == 0) {
                for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, fire.area,
                        e -> e.isAlive() && !e.isSpectator() && fire.touches(e) && (fire.canHit == null || fire.canHit.test(e)))) {
                    TurretBurn.ignite(entity, fire.patch.burnTicks(), fire.patch.burnDamage());
                }
            }
            return fire.age >= fire.patch.ticks();
        });
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        ACTIVE.clear();
    }

    /** Centres of the fires burning within {@code within} blocks (horizontally) of {@code at}, for tests. */
    public static List<Vec3> near(ServerLevel level, Vec3 at, double within) {
        return ACTIVE.getOrDefault(level.dimension(), List.of()).stream().map(f -> f.centre).filter(c -> c.subtract(at).horizontalDistance() <= within).toList();
    }
}
