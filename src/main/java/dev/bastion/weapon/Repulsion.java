package dev.bastion.weapon;

import dev.bastion.config.BastionConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.function.Predicate;

/**
 * The Repulsors' push (PLAN "Repulsor & Repulsor Dome"): no damage, a launch away from a point so the mob lands about
 * {@code blocks} away on flat ground. Heavy mobs (config repulsorHeavyMobs) go repulsorHeavyMobPush of that; others are
 * shortened by their knockback resistance (1 = not moved at all). The hop is the same for all, so the distance scales
 * evenly.
 */
public final class Repulsion {
    /** Horizontal launch speed (blocks/tick) per block of travel at lift 0.35; measured by repulsionTravelsAsSet. */
    public static final double SPEED_PER_BLOCK = 0.2;

    private Repulsion() {
    }

    /** Volume (width x width x height, cubic blocks) of the biggest body a storm still lifts all the way: a spider's, not a horse's. */
    private static final double LIGHT = 1.8;

    /**
     * How well a storm lifts {@code body} (Cataclysm Firestorm, user 2026-12-24: by size and weight), 0 not at all .. 1 fully: LIGHT over
     * the body's volume, less its knockback resistance. Bosses and repulsorHeavyMobs never. A mount counts with its riders, the
     * heaviest of them.
     */
    public static double lift(Entity body) {
        double lift = body instanceof LivingEntity living ? liftOne(living) : 1;
        for (Entity rider : body.getIndirectPassengers()) if (rider instanceof LivingEntity living) lift = Math.min(lift, liftOne(living));
        return lift;
    }

    private static double liftOne(LivingEntity mob) {
        if (mob.getType().is(Tags.EntityTypes.BOSSES) || heavy(mob)) return 0;
        double volume = mob.getBbWidth() * mob.getBbWidth() * mob.getBbHeight();
        return Math.min(1, LIGHT / Math.max(volume, 1e-3)) * (1 - Mth.clamp(mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1));
    }

    /** A boat or a mount someone else sits in too, who is no target or a boss: it stays where it is (Implosion, Firestorm). */
    static boolean carriesOthers(Entity body, LivingEntity entity, Predicate<Entity> canHit) {
        for (Entity rider : body.getIndirectPassengers()) {
            if (rider instanceof LivingEntity living && (living.getType().is(Tags.EntityTypes.BOSSES) || living != entity && !canHit.test(living))) return true;
        }
        return false;
    }

    /** Too big or heavy for the Repulsor (config repulsorHeavyMobs): iron golems, ravagers, wardens, whatever packs add. */
    public static boolean heavy(LivingEntity entity) {
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        return id != null && BastionConfig.REPULSOR_HEAVY_MOBS.get().contains(id.toString());
    }

    /**
     * Pushes {@code target} horizontally away from {@code from} (or along {@code fallback} when it stands right on that
     * point), {@code lift} up. False when it resists knockback fully and did not move.
     */
    public static boolean push(LivingEntity target, Vec3 from, Vec3 fallback, float blocks, float lift) {
        return push(target, from, fallback, blocks, lift, 1);
    }

    /** @param heavyShare how much of repulsorHeavyMobPush a heavy mob gets: 1 the Dome's, 0 = this one cannot move it */
    public static boolean push(LivingEntity target, Vec3 from, Vec3 fallback, float blocks, float lift, float heavyShare) {
        double keep = heavy(target) ? BastionConfig.REPULSOR_HEAVY_PUSH.get() * heavyShare
                : 1 - Mth.clamp(target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1);
        if (keep <= 0) return false;
        Vec3 away = new Vec3(target.getX() - from.x, 0, target.getZ() - from.z);
        if (away.lengthSqr() < 1e-4) away = new Vec3(fallback.x, 0, fallback.z);
        away = away.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : away.normalize(); // straight up or down: any way out
        double speed = blocks * SPEED_PER_BLOCK * keep;
        target.setDeltaMovement(away.x * speed, lift, away.z * speed);
        target.hasImpulse = true;
        target.hurtMarked = true; // the new motion reaches clients at once
        return true;
    }
}
