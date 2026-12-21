package dev.bastion.client;

import dev.bastion.client.vfx.VfxManager;
import dev.bastion.client.vfx.VfxParams;
import dev.bastion.client.vfx.VfxPresets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Entities stunned by Static Shock (TurretStun, told by StunSync): blue sparks crackle over the body every other tick
 * until the stun runs out. Your own stun is not drawn in first person.
 */
public final class StunEffects {
    private static final Map<Integer, Integer> STUNNED = new HashMap<>();
    /** Each stunned entity's spark colour (ARGB), the stunning weapon's energy_color. */
    private static final Map<Integer, Integer> COLORS = new HashMap<>();

    private StunEffects() {
    }

    public static void set(int entityId, int ticks, int color) {
        if (ticks <= 0) {
            STUNNED.remove(entityId);
            COLORS.remove(entityId);
        } else {
            STUNNED.put(entityId, ticks);
            COLORS.put(entityId, 0xFF000000 | color);
        }
    }

    public static void tick(ClientLevel level) {
        Minecraft mc = Minecraft.getInstance();
        for (Iterator<Map.Entry<Integer, Integer>> it = STUNNED.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Integer> entry = it.next();
            Entity entity = level.getEntity(entry.getKey());
            if (entity == null || !entity.isAlive() || entry.getValue() <= 1) {
                COLORS.remove(entry.getKey());
                it.remove();
                continue;
            }
            entry.setValue(entry.getValue() - 1);
            if (entry.getValue() % 2 != 0 || entity == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
            RandomSource random = level.random;
            AABB box = entity.getBoundingBox();
            Vec3 at = new Vec3(box.minX + box.getXsize() * random.nextFloat(), box.minY + box.getYsize() * (0.1 + 0.8 * random.nextFloat()),
                    box.minZ + box.getZsize() * random.nextFloat());
            Vec3 out = at.subtract(box.getCenter()).normalize();
            VfxManager.play(VfxPresets.TESLA_SPARKLE, at, out.lengthSqr() < 1e-6 ? new Vec3(0, 1, 0) : out, VfxParams.of().color(COLORS.getOrDefault(entry.getKey(), 0xFF86A8FF)).seed(random.nextLong()));
        }
    }

    public static void clear() {
        STUNNED.clear();
        COLORS.clear();
    }
}
