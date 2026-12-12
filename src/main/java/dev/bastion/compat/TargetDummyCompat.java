package dev.bastion.compat;

import dev.bastion.Bastion;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * MmmMmmMmmMmm's Target Dummy (user 2026-11-22: to measure a turret's DPS on it) shows its damage numbers and DPS only to
 * the players it tracks, and it tracks a player only when one hits it (or a tamed pet of one): turrets are not players,
 * so nobody would see their numbers. Before a turret hurts a dummy, every player within RADIUS of it is tracked, as if
 * they had hit it. Its DPS (on the action bar of those players) counts only while its combat tracker is in combat, which
 * vanilla starts only for a living attacker: a turret hit that lands starts it too ({@link #afterTurretHurt}). Every turret
 * damage goes through both hooks: Hitscan.damage, the Arrow Launcher's arrows, a Brood spider's bite. No dependency:
 * reflection on the dummy's own (unobfuscated) members and on CombatTracker's; off for good when they are not found.
 */
public final class TargetDummyCompat {
    private static final ResourceLocation DUMMY = new ResourceLocation("dummmmmmy", "target_dummy");
    private static final double RADIUS = 32;
    private static boolean broken, warned;
    private static Field trackerField, inCombat, combatStart, combatEnd, lastDamageTime;
    private static Method track;

    private TargetDummyCompat() {
    }

    /** Called with every target a turret is about to hurt: the players near a dummy see the numbers of this hit. */
    public static void beforeTurretHurt(Entity target) {
        if (!dummy(target) || !(target.level() instanceof ServerLevel level)) return;
        try {
            Object tracker = trackerField.get(target);
            for (ServerPlayer player : level.players()) {
                // a connection-less player (some mods' fake players) would fail inside the dummy's boss bar
                if (player.connection != null && player.distanceToSqr(target) <= RADIUS * RADIUS) track.invoke(tracker, player);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            warnOnce(e); // the dummy's own code failed this once: try again next hit
        }
    }

    /**
     * Called with every target a turret has just tried to hurt. What CombatTracker.recordDamage does for a living attacker
     * (shouldEnterCombat), done for the turret: a dummy that took this hit (recordDamage stamped this tick) and is in no
     * fight is in one from now, so it counts DPS; vanilla ends it 300 ticks after the last damage. A hit that landed nothing
     * (cancelled, recharging dummy, all absorbed) starts none: recordDamage never ran, so vanilla would never end it.
     */
    public static void afterTurretHurt(Entity target) {
        if (!dummy(target) || !(target instanceof LivingEntity dummy) || target.level().isClientSide) return;
        try {
            CombatTracker tracker = dummy.getCombatTracker();
            if (inCombat.getBoolean(tracker) || lastDamageTime.getInt(tracker) != dummy.tickCount) return;
            inCombat.setBoolean(tracker, true);
            combatStart.setInt(tracker, dummy.tickCount);
            combatEnd.setInt(tracker, dummy.tickCount);
            dummy.onEnterCombat();
        } catch (ReflectiveOperationException | RuntimeException e) {
            warnOnce(e);
        }
    }

    /** A Target Dummy, with the members the hooks use found (looked up once; none found: off for good). */
    private static boolean dummy(Entity target) {
        if (broken || !DUMMY.equals(ForgeRegistries.ENTITY_TYPES.getKey(target.getType()))) return false;
        if (track != null) return true;
        try {
            trackerField = target.getClass().getDeclaredField("playersTracker");
            trackerField.setAccessible(true);
            track = trackerField.getType().getDeclaredMethod("track", ServerPlayer.class);
            track.setAccessible(true);
            inCombat = ObfuscationReflectionHelper.findField(CombatTracker.class, "f_19281_");
            combatStart = ObfuscationReflectionHelper.findField(CombatTracker.class, "f_19279_");
            combatEnd = ObfuscationReflectionHelper.findField(CombatTracker.class, "f_19280_");
            lastDamageTime = ObfuscationReflectionHelper.findField(CombatTracker.class, "f_19278_");
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            broken = true;
            track = null;
            Bastion.LOGGER.warn("MmmMmmMmmMmm's Target Dummy changed; turret damage numbers and DPS on it stay hidden ({})", e.toString());
            return false;
        }
    }

    private static void warnOnce(Exception e) {
        if (warned) return;
        warned = true;
        Bastion.LOGGER.warn("A turret hit on MmmMmmMmmMmm's Target Dummy failed in its tracking ({}); later hits try again", e.toString());
    }
}
