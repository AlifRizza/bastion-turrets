package dev.bastion.weapon;

import dev.bastion.Bastion;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.TurretImpactEvent;
import dev.bastion.turret.TurretStun;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Thunderhead Static Fields (spec 2026-12-13): where a ground strike lands, a disc of radius blocks crackles on the ground
 * for ticks; every pulseTicks it hurts (turret_shock) and stuns (TurretStun) the turret's valid targets inside it, never
 * anyone else (unlike the Mortar's fire, FirePatches). Overlapping fields stack in full, each pulsing on its own (user
 * 2026-12-13 19:45); their stuns do not, TurretStun's immunity lets one through.
 * The target rule is taken when the field starts, so it runs out normally after its turret is gone. Not saved; clients
 * get one STATIC_FIELD event and draw it themselves.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID)
public final class StaticFields {
    private static final Map<ResourceKey<Level>, List<Active>> ACTIVE = new HashMap<>();

    /** A field: its radius (blocks), how long it lasts and pulses (ticks), the damage and stun of each pulse, its colour (RGB). */
    public record Field(double radius, int ticks, int pulseTicks, float damage, int stunTicks, int color) {
    }

    private static final class Active {
        final Vec3 centre;
        final Field field;
        final Predicate<Entity> canHit;
        int age;

        Active(Vec3 centre, Field field, Predicate<Entity> canHit) {
            this.centre = centre;
            this.field = field;
            this.canHit = canHit;
        }
    }

    private StaticFields() {
    }

    public static void start(ServerLevel level, Vec3 at, Field field, Predicate<Entity> canHit) {
        // On the ground below a strike on a mob's head or in the air, so the field lies where feet are.
        BlockHitResult down = level.clip(new ClipContext(at.add(0, 0.1, 0), at.add(0, -4, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, null));
        if (down.getType() != HitResult.Type.BLOCK) return; // no ground within 4 blocks: no field floating in the air
        Vec3 ground = down.getLocation();
        ACTIVE.computeIfAbsent(level.dimension(), k -> new ArrayList<>()).add(new Active(ground, field, canHit));
        BastionNetwork.sendNear(level, ground, new TurretImpactEvent(ground, TurretImpactEvent.STATIC_FIELD, field.ticks() / 20f,
                new Vec3(field.radius(), 0, 0), field.color()));
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        List<Active> active = ACTIVE.get(level.dimension());
        if (active == null || active.isEmpty()) return;
        active.removeIf(field -> {
            if (field.age++ % field.field.pulseTicks() == 0) pulse(level, field);
            return field.age >= field.field.ticks();
        });
    }

    private static void pulse(ServerLevel level, Active field) {
        double r = field.field.radius();
        AABB area = new AABB(field.centre, field.centre).inflate(r, 0, r).expandTowards(0, 2, 0).move(0, -0.5, 0);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, area, e -> e.isAlive() && !e.isSpectator() && field.canHit.test(e))) {
            if (entity.position().subtract(field.centre).horizontalDistance() > r) continue;
            Hitscan.damage(entity, BastionDamageTypes.of(level, BastionDamageTypes.TURRET_SHOCK), field.field.damage());
            TurretStun.stun(entity, field.field.stunTicks(), field.field.color());
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        ACTIVE.clear();
    }

    /** Fields in a level whose centre lies within {@code within} blocks (horizontally) of {@code at}, for tests. */
    public static int near(ServerLevel level, Vec3 at, double within) {
        List<Active> active = ACTIVE.get(level.dimension());
        return active == null ? 0 : (int) active.stream().filter(f -> f.centre.subtract(at).horizontalDistance() <= within && Math.abs(f.centre.y - at.y) < 3).count();
    }
}
