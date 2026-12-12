package dev.bastion.client;

import dev.bastion.client.render.BeamRenderer;
import dev.bastion.client.vfx.DynamicLightManager;
import dev.bastion.client.vfx.VfxManager;
import dev.bastion.client.vfx.VfxParams;
import dev.bastion.client.vfx.VfxPresets;
import dev.bastion.network.TurretFireEvent;
import dev.bastion.registry.BastionSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/**
 * Laser Rifle on the client. While charging, sparks of light stream into the emitter (the orb itself is
 * LaserChargeRenderer). The shot: the beam to where it stopped (BeamRenderer), a flash at the emitter, an impact on every
 * target it passed through, a glowing burn where it hit a block, smoke lingering along its path, a crack.
 */
public final class LaserEffects {
    private static final double FAR_SOUND_DISTANCE = 32;

    private LaserEffects() {
    }

    /** Each tick while charging: light streaming in from around the emitter, more of it as the charge fills. */
    public static void gathering(ClientLevel level, ClientTurret client, float progress, int color) {
        Vec3 emitter = client.muzzles[0];
        if (emitter == null) return;
        VfxManager.play(VfxPresets.LASER_GATHER, emitter, new Vec3(0, 1, 0),
                VfxParams.of().color(color).scale(0.6f + 0.6f * progress).seed(level.random.nextLong()));
    }

    /**
     * One tick of a Laser Scythe sweep (shots[0]: where the beam ends; the rest: who it burnt this tick). Short-lived
     * beams, one a tick, overlap into a fading fan; where it meets a wall it scorches a line (a mark every tick, sparks every
     * other). A mob's first hit of the sweep gets the Laser Rifle's impact, its later ones (it burns every tick the beam is
     * on it) a few sparks. {@code first}: the sweep's first tick, which flashes at the emitter and plays the sweep. One
     * dynamic light every other tick (PLAN 9: 24). PLAN 9 budget: about 90 particles a sweep for the wall, 18 a mob plus 3
     * a later hit.
     */
    public static void sweep(ClientLevel level, TurretFireEvent event, Vec3 emitter, int color, boolean first) {
        if (event.shots().isEmpty()) return;
        TurretFireEvent.Shot end = event.shots().get(0);
        Vec3 direction = end.end().subtract(emitter).normalize();
        BeamRenderer.spawn(emitter, end.end(), color, 0.28f, 6);
        if (first) VfxManager.play(VfxPresets.LASER_MUZZLE, emitter, direction, VfxParams.of().color(color).seed(event.seed()));
        for (int i = 1; i < event.shots().size(); i++) {
            TurretFireEvent.Shot hit = event.shots().get(i);
            VfxManager.play(hit.blockState() <= 1 ? VfxPresets.LASER_IMPACT : VfxPresets.LASER_GRAZE, hit.end(), hit.normal().reverse(),
                    VfxParams.of().color(color).normal(hit.normal()).seed(event.seed() + i));
        }
        boolean even = level.getGameTime() % 2 == 0;
        if (end.hit() == TurretFireEvent.BLOCK) {
            int blockColor = 0xFF000000 | Block.stateById(end.blockState()).getMapColor(level, net.minecraft.core.BlockPos.containing(end.end())).col;
            VfxParams params = VfxParams.of().color(color).normal(end.normal()).blockColor(blockColor).seed(event.seed() + 99);
            VfxManager.play(VfxPresets.LASER_SCORCH, end.end(), end.normal().reverse(), params);
            if (even) VfxManager.play(VfxPresets.LASER_SWEEP_END, end.end(), end.normal().reverse(), params);
        }
        if (even) DynamicLightManager.add(emitter.add(end.end().subtract(emitter).scale(0.5)), 12, 4);
        var player = Minecraft.getInstance().player;
        if (!first || player == null) return;
        boolean far = player.position().distanceTo(emitter) > FAR_SOUND_DISTANCE;
        RandomSource random = RandomSource.create(event.seed());
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance((far ? BastionSounds.LASER_FIRE_TAIL : BastionSounds.LASER_SCYTHE_SWEEP).get(),
                SoundSource.HOSTILE, far ? 1.6f : 1.1f, 0.96f + random.nextFloat() * 0.08f, random, emitter.x, emitter.y, emitter.z));
    }

    /** shots[0] is where the beam ended; the rest are the targets it went through. */
    public static void fire(ClientLevel level, TurretFireEvent event, Vec3 emitter, int color) {
        if (event.shots().isEmpty()) return;
        TurretFireEvent.Shot end = event.shots().get(0);
        Vec3 direction = end.end().subtract(emitter).normalize();
        BeamRenderer.spawn(emitter, end.end(), color, 0.24f, 16);
        VfxParams params = VfxParams.of().color(color).seed(event.seed());
        VfxManager.play(VfxPresets.LASER_MUZZLE, emitter, direction, params);
        for (int i = 1; i < event.shots().size(); i++) {
            TurretFireEvent.Shot hit = event.shots().get(i);
            VfxManager.play(VfxPresets.LASER_IMPACT, hit.end(), hit.normal().reverse(), VfxParams.of().color(color).normal(hit.normal()).seed(event.seed() + i));
        }
        if (end.hit() == TurretFireEvent.BLOCK) {
            int blockColor = 0xFF000000 | Block.stateById(end.blockState()).getMapColor(level, net.minecraft.core.BlockPos.containing(end.end())).col;
            VfxManager.play(VfxPresets.LASER_END, end.end(), end.normal().reverse(),
                    VfxParams.of().color(color).normal(end.normal()).blockColor(blockColor).seed(event.seed() + 99));
        }
        double length = end.end().distanceTo(emitter);
        for (int k = 1; k <= 4; k++) { // the air along the beam smokes for a moment, and the beam lights its path
            Vec3 at = emitter.add(direction.scale(length * k / 5));
            VfxManager.play(VfxPresets.LASER_TRAIL, at, direction, VfxParams.of().seed(event.seed() + k));
            if (k % 2 == 0) DynamicLightManager.add(at, 12, 4);
        }
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        boolean far = player.position().distanceTo(emitter) > FAR_SOUND_DISTANCE;
        RandomSource random = RandomSource.create(event.seed());
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance((far ? BastionSounds.LASER_FIRE_TAIL : BastionSounds.LASER_FIRE).get(),
                SoundSource.HOSTILE, far ? 1.6f : 1.1f, 0.94f + random.nextFloat() * 0.12f, random, emitter.x, emitter.y, emitter.z));
    }
}
