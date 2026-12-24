package dev.bastion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bastion.Bastion;
import dev.bastion.client.render.BastionRenderTypes;
import dev.bastion.client.vfx.VfxManager;
import dev.bastion.client.vfx.VfxParams;
import dev.bastion.client.vfx.VfxPresets;
import dev.bastion.config.BastionClientConfig;
import dev.bastion.network.TurretImpactEvent;
import dev.bastion.projectile.TurretRocketEntity;
import dev.bastion.registry.BastionSounds;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Harbinger's volley (spec 2026-12-24 railgun-hydra, 4): every missile draws a thin white thread of smoke behind a point of
 * light, forty-eight of them winding through one another, and ends in a small quick burst. Light enough for a few
 * volleys at once: one ribbon a missile, no particles in flight, and only some bursts get smoke of their own.
 */
public final class SwarmEffects {
    /** Points a thread keeps (one a tick) and the ticks it hangs on after its missile. */
    private static final int POINTS = 34, LINGER = 34, MAX_THREADS = 288, MAX_POPS = 160, POP = 9, SMOKY = 14, SOUNDS_PER_TICK = 2;
    private static final int FLAME = 0xFFB45A, HOT = 0xFFF3DC;
    private static final ResourceLocation SMOKE = Bastion.id("textures/vfx/tracer.png"), GLOW = Bastion.id("textures/vfx/blast_glow.png");
    private static final Map<Integer, Thread> THREADS = new HashMap<>();
    private static final List<Pop> POPS = new ArrayList<>();
    private static long soundTick;
    private static int sounds, smoky;

    private static final class Thread {
        final List<Vec3> points = new ArrayList<>(POINTS + 1);
        TurretRocketEntity missile;
        int gone;
    }

    private static final class Pop {
        final Vec3 at;
        final float size;
        int age;

        Pop(Vec3 at, float size) {
            this.at = at;
            this.size = size;
        }
    }

    private SwarmEffects() {
    }

    /** Each tick for each missile in the air (RocketEffects). */
    static void follow(TurretRocketEntity missile, Vec3 tail) {
        Thread thread = THREADS.get(missile.getId());
        if (thread == null || thread.missile != missile) {
            if (missile.tickCount <= 1) pop(missile.position(), 0.55f); // out of its cell; one without a thread comes by here every tick
            if (THREADS.size() >= MAX_THREADS || VfxManager.quality() == BastionClientConfig.VfxQuality.LOW && missile.getId() % 3 != 0) return;
            thread = new Thread();
            thread.missile = missile;
            THREADS.put(missile.getId(), thread);
        }
        thread.points.add(tail);
        if (thread.points.size() > POINTS) thread.points.remove(0);
    }

    private static void pop(Vec3 at, float size) {
        if (POPS.size() >= MAX_POPS) POPS.remove(0);
        POPS.add(new Pop(at, size));
    }

    /** One missile bursts. */
    static void blast(ClientLevel level, TurretImpactEvent event) {
        Vec3 at = event.pos();
        pop(at, 1.5f * Math.max(0.6f, event.scale() * 1.6f));
        VfxManager.play(VfxPresets.MICRO_BLAST, at, new Vec3(0, 1, 0), VfxParams.of().scale(0.8f).color(0xFF000000 | FLAME).normal(event.normal()).seed(at.hashCode()));
        if (smoky < SMOKY) { // a full little blast while there are few
            smoky++;
            BlastWaves.start(level, TurretImpactEvent.MISSILE_BLAST, at, event.normal(), event.scale() * 3.5 * 0.8, 2.1);
        }
        if (level.getGameTime() != soundTick) {
            soundTick = level.getGameTime();
            sounds = 0;
        }
        if (sounds++ < SOUNDS_PER_TICK) {
            level.playLocalSound(at.x, at.y, at.z, BastionSounds.MISSILE_EXPLODE.get(), SoundSource.HOSTILE, 0.9f, 1.15f + level.random.nextFloat() * 0.3f, false);
        }
    }

    public static void tick() {
        if (smoky > 0 && Minecraft.getInstance().level != null && Minecraft.getInstance().level.getGameTime() % 2 == 0) smoky--;
        THREADS.values().removeIf(t -> t.missile.isRemoved() && (++t.gone > LINGER || t.points.size() < 2));
        POPS.removeIf(p -> ++p.age >= POP);
    }

    public static void clear() {
        THREADS.clear();
        POPS.clear();
        smoky = 0;
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick, ClientLevel level) {
        if (THREADS.isEmpty() && POPS.isEmpty()) return;
        Matrix4f pose = poseStack.last().pose();
        Vec3 cam = camera.getPosition();
        Vector3f left = camera.getLeftVector(), up = camera.getUpVector();
        float day = 1 - 0.72f * Mth.clamp(level.getSkyDarken(partialTick) < 1 ? 1 - level.getSkyDarken(partialTick) : 0, 0, 1);
        int grey = Math.round(236 * day), smoke = grey << 16 | grey << 8 | Math.min(255, grey + 8);
        VertexConsumer threads = buffers.getBuffer(BastionRenderTypes.translucentGlow(SMOKE));
        for (Thread t : THREADS.values()) thread(threads, pose, cam, t, partialTick, smoke);
        VertexConsumer glow = buffers.getBuffer(BastionRenderTypes.smoothGlow(GLOW));
        for (Thread t : THREADS.values()) {
            if (t.missile.isRemoved()) continue;
            Vec3 way = t.missile.getDeltaMovement().normalize(), at = t.missile.getPosition(partialTick).subtract(way.scale(0.32)).subtract(cam); // its engine, not its body
            float far = (float) Math.max(1, Math.min(2.4, at.length() / 24)); // still a point of light far off
            MarkEffects.card(glow, pose, at, left, up, 0.42f * far, FLAME, 0.8f);
            MarkEffects.card(glow, pose, at, left, up, 0.16f * far, HOT, 1);
        }
        for (Pop p : POPS) {
            float t = (p.age + partialTick) / POP, a = (1 - t) * (1 - t);
            MarkEffects.card(glow, pose, p.at.subtract(cam), left, up, p.size * (0.55f + 0.75f * t), FLAME, 0.75f * a);
            if (t < 0.5f) MarkEffects.card(glow, pose, p.at.subtract(cam), left, up, p.size * 0.5f * (1 - t), HOT, 1 - 2 * t);
        }
    }

    /** A camera-facing ribbon: thin and glowing at the missile, wider and fainter the older it is. */
    private static void thread(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Thread t, float partialTick, int smoke) {
        int n = t.points.size();
        boolean flying = !t.missile.isRemoved();
        if (n < 2) return;
        float old = flying ? 0 : (t.gone + partialTick) / LINGER, all = (1 - old) * (1 - old);
        Vec3 lastA = null, lastB = null;
        float lastAlpha = 0;
        int lastColour = smoke;
        for (int i = 0; i <= n; i++) {
            if (i == n && !flying) break;
            Vec3 point = (i == n ? t.missile.getPosition(partialTick) : t.points.get(i)).subtract(cam);
            Vec3 before = i == 0 ? null : t.points.get(i - 1).subtract(cam), after = i + 1 < n ? t.points.get(i + 1).subtract(cam) : null;
            Vec3 way = (after == null ? point : after).subtract(before == null ? point : before);
            Vec3 side = way.cross(point);
            if (side.lengthSqr() < 1e-8) continue;
            float age = (float) (n - i) / POINTS; // 0 at the missile
            float width = (0.06f + 0.24f * age + 0.2f * old) * (float) Math.max(1, Math.min(2.2, point.length() / 26));
            side = side.normalize().scale(width);
            float alpha = all * (i == 0 ? 0 : Math.min(1, 1.15f * (1 - 0.7f * age)));
            int colour = flying && n - i < 3 ? ImplosionEffects.mix(FLAME, smoke, (n - i) / 3f) : smoke;
            Vec3 a = point.add(side), b = point.subtract(side);
            if (lastA != null) {
                ImplosionEffects.vertex(buffer, pose, lastA.x, lastA.y, lastA.z, lastColour, lastAlpha, 0.5f, 0);
                ImplosionEffects.vertex(buffer, pose, a.x, a.y, a.z, colour, alpha, 0.5f, 0);
                ImplosionEffects.vertex(buffer, pose, b.x, b.y, b.z, colour, alpha, 0.5f, 1);
                ImplosionEffects.vertex(buffer, pose, lastB.x, lastB.y, lastB.z, lastColour, lastAlpha, 0.5f, 1);
            }
            lastA = a;
            lastB = b;
            lastAlpha = alpha;
            lastColour = colour;
        }
    }
}
