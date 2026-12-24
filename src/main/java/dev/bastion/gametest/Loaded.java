package dev.bastion.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Chunks show their entities to searches (shots, blasts, storms) only once they tick, and they get there on other threads:
 * GameTest ticks run flat out, so on a busy machine a fixed number of ticks was sometimes over before that.
 */
final class Loaded {
    private Loaded() {
    }

    /** Waits (real time, 10 s at most) until the chunk at {@code at}, in the world, ticks its entities. */
    static void await(GameTestHelper helper, Vec3 at) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = BlockPos.containing(at);
        long end = System.nanoTime() + 10_000_000_000L;
        while (!level.isPositionEntityTicking(pos)) {
            if (System.nanoTime() > end) throw new IllegalStateException("the chunk at " + pos + " never ticked its entities");
            if (level.getChunkSource().pollTask()) continue;
            try {
                Thread.sleep(1);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}
