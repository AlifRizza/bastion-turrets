package dev.bastion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bastion.Bastion;
import dev.bastion.client.render.ArcRenderer;
import dev.bastion.client.render.BastionRenderTypes;
import dev.bastion.client.vfx.VfxManager;
import dev.bastion.client.vfx.VfxParams;
import dev.bastion.client.vfx.VfxPresets;
import dev.bastion.config.BastionClientConfig;
import dev.bastion.network.ClusterSplit;
import dev.bastion.network.TurretImpactEvent;
import dev.bastion.registry.BastionSounds;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * What a Plasma Cannon's ball does where it lands (spec 2026-12-24, 4): everything runs INWARD first. Threads of light wind
 * into the middle, a vortex turns on the ground as wide as the pull reaches and shrinks with it, the core gets smaller and
 * whiter; then the blast (PlasmaEffects.blast, as before). A Supernova Cannon's core is a dark star with a glowing disc
 * round it and jets out of its poles; it ends in a flash, a pillar of light, that disc torn outward, and fragments that
 * fly out as comets and leave plasma crawling over the ground. Drawn once per frame from the lists below: none of it
 * spends the particle budget. No dome (the Repulsor's) and no ring that runs outward on its own (the other blasts').
 */
public final class ImplosionEffects {
    private static final int MAX_WELLS = 24, MAX_NOVAS = 8, MAX_COMETS = 96, MAX_POOLS = 64;
    private static final int NOVA_LIFE = 26, POOL_IN = 5, POOL_OUT = 16, TAIL = 5;
    private static final int WHITE = 0xF2FFF5;
    private static final double SEEN = 112;
    /** A pool's disc: so many sides, two rings of quads, fading out over the outer one. */
    private static final int SIDES = 28;
    private static final float[] RING_REACH = {0, 0.7f, 1.02f}, RING_LIGHT = {1, 0.9f, 0};
    private static final ResourceLocation ORB = Bastion.id("textures/vfx/orb.png"), STREAK = Bastion.id("textures/vfx/arc.png"), FLARE = Bastion.id("textures/vfx/flare.png"),
            GLOW = Bastion.id("textures/vfx/blast_glow.png"), VORTEX = Bastion.id("textures/vfx/vortex.png"), WEB = Bastion.id("textures/vfx/plasma_web.png");
    private static final Vec3 EAST = new Vec3(1, 0, 0), SOUTH = new Vec3(0, 0, 1), UP = new Vec3(0, 1, 0);

    private static final List<Well> WELLS = new ArrayList<>();
    private static final List<Nova> NOVAS = new ArrayList<>();
    private static final List<Comet> COMETS = new ArrayList<>();
    private static final List<Pool> POOLS = new ArrayList<>();
    private static long lastLanding;

    /** A thread of light on its way in: from where round the core, how high and how far out, when it starts, how long it takes (ticks), how far round it winds. */
    private record Mote(double angle, double height, double reach, float start, float time, double wind, float width) {
    }

    private static final class Well {
        final Vec3 at;
        /** The ground below it, null when it hangs in the air. */
        @Nullable
        final Vec3 ground;
        final double radius;
        final int life, color;
        final boolean holds;
        final float shift;
        final List<Mote> motes = new ArrayList<>();
        int age;

        Well(ClientLevel level, Vec3 at, double radius, int life, boolean holds, int color) {
            this.at = at;
            this.radius = radius;
            this.life = Math.max(1, life);
            this.holds = holds;
            this.color = color;
            this.ground = below(level, at, holds ? 5 : 3); // a holding one's core floats 3 up
            RandomSource random = level.random;
            this.shift = random.nextFloat() * Mth.TWO_PI;
            int count = (holds ? 96 : 60) / (VfxManager.quality() == BastionClientConfig.VfxQuality.LOW ? 3 : 1);
            for (int i = 0; i < count; i++) {
                float start = holds ? random.nextFloat() * 14 - 4 : random.nextFloat() * life * 0.45f;
                motes.add(new Mote(i * Mth.TWO_PI / count + random.nextDouble() * 0.3, random.nextDouble() * (ground == null ? 2 : 1.2) - (ground == null ? 1 : 0.2),
                        0.55 + 0.5 * random.nextDouble(), start, holds ? 9 + random.nextFloat() * 7 : this.life - start, 1.3 + 1.4 * random.nextDouble(), 0.065f + 0.075f * random.nextFloat()));
            }
        }
    }

    private static final class Nova {
        final Vec3 at;
        final double radius;
        final int color;
        final float shift;
        int age;

        Nova(Vec3 at, double radius, int color, float shift) {
            this.at = at;
            this.radius = radius;
            this.color = color;
            this.shift = shift;
        }
    }

    private static final class Comet {
        final int bullet;
        final Vec3 from, to;
        final double high;
        final float life;
        final int color;
        int age;

        Comet(int bullet, Vec3 from, Vec3 to, double high, float life, int color) {
            this.bullet = bullet;
            this.from = from;
            this.to = to;
            this.high = high;
            this.life = Math.max(1, life);
            this.color = color;
        }

        Vec3 at(double p) {
            p = Mth.clamp(p, 0, 1);
            return from.lerp(to, p).add(0, high * 4 * p * (1 - p), 0);
        }
    }

    private static final class Pool {
        /** Its wavering edge, seen from its centre. */
        final float[] rimX = new float[SIDES], rimZ = new float[SIDES];
        final Vec3 centre;
        final double radius;
        final int life, pulse, color;
        final float shift;
        int age;

        Pool(Vec3 centre, double radius, int life, int pulse, int color, float shift) {
            this.centre = centre;
            this.radius = radius;
            this.life = life;
            this.pulse = Math.max(1, pulse);
            this.color = color;
            this.shift = shift;
            for (int i = 0; i < SIDES; i++) {
                double a = i * 2 * Math.PI / SIDES, r = radius * (0.97 + 0.05 * Math.sin(3 * a + shift) + 0.03 * Math.sin(7 * a - shift));
                rimX[i] = (float) (Math.cos(a) * r);
                rimZ[i] = (float) (Math.sin(a) * r);
            }
        }
    }

    private ImplosionEffects() {
    }

    // --- what the server tells ------------------------------------------------------------------

    public static void impact(ClientLevel level, TurretImpactEvent event) {
        Vec3 at = event.pos();
        int color = event.source() & 0xFFFFFF;
        RandomSource random = level.random;
        switch (event.kind()) {
            case TurretImpactEvent.IMPLOSION -> {
                boolean holds = event.normal().y > 0.5;
                add(WELLS, MAX_WELLS, new Well(level, at, event.normal().x, Math.round(event.scale()), holds, color));
                VfxManager.play(holds ? VfxPresets.SINGULARITY : VfxPresets.IMPLOSION, at, UP, VfxParams.of().color(0xFF000000 | color).seed(at.hashCode()));
                float speed = holds ? Mth.clamp(30 / Math.max(1, event.scale()), 0.5f, 2f) : 1; // cut to its 1.5 s of hold: ends on the supernova
                level.playLocalSound(at.x, at.y, at.z, (holds ? BastionSounds.SUPERNOVA_HOLD : BastionSounds.PLASMA_CANNON_IMPLODE).get(), SoundSource.HOSTILE,
                        holds ? 2.6f : 1.5f, holds ? speed : 0.94f + random.nextFloat() * 0.12f, false);
            }
            case TurretImpactEvent.PLASMA_BLAST -> {
                WELLS.removeIf(w -> w.at.distanceToSqr(at) < 0.01);
                PlasmaEffects.blast(level, at, event.normal(), color, event.scale());
            }
            case TurretImpactEvent.SUPERNOVA -> {
                WELLS.removeIf(w -> w.at.distanceToSqr(at) < 0.01);
                add(NOVAS, MAX_NOVAS, new Nova(at, event.scale(), color, random.nextFloat() * Mth.TWO_PI));
                BlastWaves.plasma(level, at, Vec3.ZERO, event.scale(), color, false);
                VfxManager.play(VfxPresets.SUPERNOVA, at, UP, VfxParams.of().color(0xFF000000 | color).seed(at.hashCode()));
                Vec3 ground = below(level, at, 4);
                if (ground != null) VfxManager.play(VfxPresets.PLASMA_SCORCH_BIG, ground, UP.reverse(), VfxParams.of().color(0xFF000000 | color).normal(UP).scale(event.scale() / 4.5f).seed(at.hashCode() + 1));
                level.playLocalSound(at.x, at.y, at.z, BastionSounds.SUPERNOVA_BURST.get(), SoundSource.HOSTILE, 5f, 0.95f + random.nextFloat() * 0.1f, false);
            }
            case TurretImpactEvent.PLASMA_POOL -> {
                add(POOLS, MAX_POOLS, new Pool(at, event.normal().x, Math.round(event.scale() * 20), Math.round((float) event.normal().y), color, random.nextFloat() * 10));
                BlastWaves.plasma(level, at.add(0, 0.2, 0), UP, event.normal().x * 0.8, color, true);
                VfxManager.play(VfxPresets.PLASMA_HIT, at, UP, VfxParams.of().color(0xFF000000 | color).normal(UP).seed(at.hashCode()));
                if (Math.abs(level.getGameTime() - lastLanding) < 2) return; // eight land almost at once: some of them sound
                lastLanding = level.getGameTime();
                level.playLocalSound(at.x, at.y, at.z, BastionSounds.PLASMA_CANNON_HIT.get(), SoundSource.HOSTILE, 0.8f, 1.35f + random.nextFloat() * 0.2f, false);
            }
            default -> {
            }
        }
    }

    /** The Supernova's fragments: comets that arc over the crowd. The server flies them straight; they land together. */
    static void scatter(ClusterSplit message) {
        for (int i = 0; i < message.ends().length; i++) {
            Vec3 to = message.ends()[i];
            double far = to.distanceTo(message.at());
            add(COMETS, MAX_COMETS, new Comet(message.bullets()[i], message.at(), to, 1.6 + 0.15 * far, (float) (far / Math.max(0.05, message.speeds()[i])), message.color() & 0xFFFFFF));
        }
    }

    /** A fragment met something before its mark (a wall): its comet ends with it. */
    static void landed(int bullet) {
        COMETS.removeIf(c -> c.bullet == bullet);
    }

    private static <T> void add(List<T> list, int most, T one) {
        if (list.size() >= most) list.remove(0);
        list.add(one);
    }

    @Nullable
    private static Vec3 below(ClientLevel level, Vec3 at, double deep) {
        BlockHitResult down = level.clip(new ClipContext(at.add(0, 0.1, 0), at.add(0, -deep, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
        return down.getType() == HitResult.Type.BLOCK && !down.isInside() ? down.getLocation() : null;
    }

    public static void tick(ClientLevel level) {
        RandomSource random = level.random;
        WELLS.removeIf(w -> ++w.age > w.life + 3); // its blast ends it; without one (out of range) it just goes
        for (Well w : WELLS) { // the ground feeds the dark star
            if (!w.holds || w.ground == null || w.age % 3 != 0 || w.age >= w.life) continue;
            double a = random.nextDouble() * 2 * Math.PI, r = w.radius * (0.25 + 0.6 * random.nextDouble());
            Vec3 foot = w.ground.add(Math.cos(a) * r, 0.05, Math.sin(a) * r);
            ArcRenderer.spawn(() -> foot, () -> w.at, 0xFF000000 | w.color, 0.07f, 4, 1, 1, 0.2f, random.nextLong());
        }
        NOVAS.removeIf(n -> ++n.age >= NOVA_LIFE);
        COMETS.removeIf(c -> ++c.age >= c.life);
        POOLS.removeIf(p -> ++p.age >= p.life);
        for (Pool p : POOLS) {
            if (p.age > p.life - POOL_OUT || random.nextInt(9) != 0) continue;
            double a = random.nextDouble() * 2 * Math.PI, r = p.radius * Math.sqrt(random.nextDouble()) * 0.9;
            VfxManager.play(VfxPresets.SUPERHEAT_STEAM, p.centre.add(Math.cos(a) * r, 0.1, Math.sin(a) * r), UP, VfxParams.of().color(0xFF000000 | p.color).seed(random.nextLong()));
        }
    }

    public static void clear() {
        WELLS.clear();
        NOVAS.clear();
        COMETS.clear();
        POOLS.clear();
    }

    // --- on the ground, under everything else ---------------------------------------------------

    public static void renderGround(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick) {
        if (POOLS.isEmpty() && WELLS.isEmpty()) return;
        Matrix4f pose = poseStack.last().pose();
        Vec3 cam = camera.getPosition();
        List<Pool> pools = POOLS.stream().filter(p -> seen(camera, p.centre, p.radius)).toList();
        List<Well> wells = WELLS.stream().filter(w -> seen(camera, w.at, w.radius + 2)).toList();
        if (!pools.isEmpty()) {
            VertexConsumer deep = buffers.getBuffer(BastionRenderTypes.translucentGlow(ORB)); // dark under the threads: they read by day
            for (Pool p : pools) {
                Vec3 c = p.centre.add(0, 0.045, 0).subtract(cam);
                float a = shown(p, partialTick);
                JavelinEffects.ring(deep, pose, c, 0, p.radius * 0.72, 0.5f, 0.5f, mix(0, p.color, 0.13f), 0.78f * a);
                JavelinEffects.ring(deep, pose, c, p.radius * 0.72, p.radius * 1.08, 0.5f, 1, mix(0, p.color, 0.13f), 0.78f * a);
            }
            VertexConsumer web = buffers.getBuffer(BastionRenderTypes.smoothGlow(WEB));
            for (Pool p : pools) {
                float t = p.age + partialTick, a = shown(p, partialTick), beat = Math.max(0, 1 - t % p.pulse / 6);
                Vec3 c = p.centre.add(0, 0.055, 0).subtract(cam);
                web(web, pose, c, p, 2.6f, t * 0.010f + p.shift, -t * 0.006f, p.color, a * (0.75f + 0.25f * beat));
                web(web, pose, c, p, 1.7f, -t * 0.013f, t * 0.009f + p.shift, mix(p.color, WHITE, 0.65f), a * (0.30f + 0.45f * beat));
            }
            VertexConsumer rim = buffers.getBuffer(BastionRenderTypes.additiveGlow(ORB));
            for (Pool p : pools) {
                double r = p.radius * grown(p, partialTick);
                JavelinEffects.ring(rim, pose, p.centre.add(0, 0.06, 0).subtract(cam), Math.max(0, r - 0.13), r + 0.13, 0, 1, p.color, 0.42f * shown(p, partialTick));
            }
        }
        if (wells.isEmpty()) return;
        VertexConsumer dark = buffers.getBuffer(BastionRenderTypes.smoothLit(VORTEX));
        for (Well w : wells) if (w.ground != null) vortex(dark, pose, cam, w, partialTick, 1.04, mix(0, w.color, 0.18f), 0.95f);
        VertexConsumer light = buffers.getBuffer(BastionRenderTypes.smoothGlow(VORTEX));
        for (Well w : wells) {
            if (w.ground == null) continue;
            vortex(light, pose, cam, w, partialTick, 1, w.color, 0.85f);
            vortex(light, pose, cam, w, partialTick, 0.55, mix(w.color, WHITE, 0.6f), 0.8f * progress(w, partialTick));
        }
        VertexConsumer lines = buffers.getBuffer(BastionRenderTypes.additiveGlow(ORB));
        for (Well w : wells) { // the pull itself: thin rings that run in, never out
            if (w.ground == null) continue;
            float t = w.age + partialTick, turn = w.holds ? 11 : w.life;
            for (int i = 0; i < 2; i++) {
                float q = t / turn + i * 0.5f;
                if (!w.holds && q > 1) continue;
                q -= Mth.floor(q);
                double r = w.radius * Math.pow(1 - q, 1.4);
                JavelinEffects.ring(lines, pose, w.ground.add(0, 0.07, 0).subtract(cam), Math.max(0, r - 0.11), r + 0.11, 0, 1, w.color, 0.75f * Mth.sin(q * Mth.PI) * fade(w, partialTick));
            }
        }
    }

    private static float grown(Pool p, float partialTick) {
        float g = Mth.clamp((p.age + partialTick) / POOL_IN, 0, 1);
        return 1 - (1 - g) * (1 - g);
    }

    private static float shown(Pool p, float partialTick) {
        return grown(p, partialTick) * Mth.clamp((p.life - p.age - partialTick) / POOL_OUT, 0, 1);
    }

    /** Whether anything within {@code reach} of {@code at} can be on screen, near enough to matter. */
    private static boolean seen(Camera camera, Vec3 at, double reach) {
        Vec3 to = at.subtract(camera.getPosition());
        Vector3f look = camera.getLookVector();
        return to.lengthSqr() < SEEN * SEEN && to.x * look.x() + to.y * look.y() + to.z * look.z() > -reach;
    }

    /** Threads over the pool's disc, {@code scale} blocks a tile, fading to its edge, which wavers a little. */
    private static void web(VertexConsumer buffer, Matrix4f pose, Vec3 c, Pool p, float scale, float driftU, float driftV, int rgb, float alpha) {
        for (int ring = 0; ring < 2; ring++) {
            for (int i = 0; i < SIDES; i++) {
                corner(buffer, pose, c, p, i, ring, scale, driftU, driftV, rgb, alpha);
                corner(buffer, pose, c, p, i, ring + 1, scale, driftU, driftV, rgb, alpha);
                corner(buffer, pose, c, p, i + 1, ring + 1, scale, driftU, driftV, rgb, alpha);
                corner(buffer, pose, c, p, i + 1, ring, scale, driftU, driftV, rgb, alpha);
            }
        }
    }

    private static void corner(VertexConsumer buffer, Matrix4f pose, Vec3 c, Pool p, int side, int ring, float scale, float driftU, float driftV, int rgb, float alpha) {
        float x = p.rimX[side % SIDES] * RING_REACH[ring], z = p.rimZ[side % SIDES] * RING_REACH[ring];
        vertex(buffer, pose, c.x + x, c.y, c.z + z, rgb, alpha * RING_LIGHT[ring], x / scale + driftU, z / scale + driftV);
    }

    /** 0 as it opens, 1 as it goes off. */
    private static float progress(Well w, float partialTick) {
        return Mth.clamp((w.age + partialTick) / w.life, 0, 1);
    }

    private static float fade(Well w, float partialTick) {
        float t = w.age + partialTick;
        return Mth.clamp(t / (w.holds ? 5 : 2), 0, 1) * Mth.clamp((w.life + 3 - t) / 3, 0, 1);
    }

    private static void vortex(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Well w, float partialTick, double share, int rgb, float alpha) {
        float t = w.age + partialTick, k = progress(w, partialTick);
        double size = w.radius * share * (w.holds ? 1.08 - 0.12 * k : 1.12 - 0.5 * k * k), turn = w.shift - t * (w.holds ? 0.16 : 0.24) / Math.sqrt(share) - 2.5 * k * k;
        disc(buffer, pose, w.ground.add(0, 0.05 + 0.01 * (1 - share), 0).subtract(cam), EAST, SOUTH, size, turn, rgb, alpha * fade(w, partialTick));
    }

    // --- in the air -----------------------------------------------------------------------------

    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick) {
        if (WELLS.isEmpty() && NOVAS.isEmpty() && COMETS.isEmpty()) return;
        List<Well> wells = WELLS.stream().filter(w -> seen(camera, w.at, w.radius + 2)).toList();
        Matrix4f pose = poseStack.last().pose();
        Vec3 cam = camera.getPosition();
        Vector3f left = camera.getLeftVector(), up = camera.getUpVector();
        VertexConsumer deep = buffers.getBuffer(BastionRenderTypes.translucentGlow(STREAK)); // under the light: it reads against a bright day
        for (Well w : wells) motes(deep, pose, cam, w, partialTick, 2.4f, true);
        for (Comet c : COMETS) comet(deep, pose, cam, c, partialTick, 0.7f, mix(0, c.color, 0.35f), 0.7f);
        VertexConsumer bright = buffers.getBuffer(BastionRenderTypes.additiveGlow(STREAK));
        for (Well w : wells) motes(bright, pose, cam, w, partialTick, 1, false);
        for (Comet c : COMETS) {
            comet(bright, pose, cam, c, partialTick, 0.42f, c.color, 0.9f);
            comet(bright, pose, cam, c, partialTick, 0.14f, WHITE, 1);
        }
        for (Nova n : NOVAS) pillar(bright, pose, cam, n, partialTick);
        VertexConsumer glow = buffers.getBuffer(BastionRenderTypes.smoothGlow(GLOW));
        for (Comet c : COMETS) {
            Vec3 at = c.at((c.age + partialTick) / c.life).subtract(cam);
            billboard(glow, pose, at, left, up, 1.1f, 1.1f, c.color, 0.95f);
            billboard(glow, pose, at, left, up, 0.42f, 0.42f, WHITE, 1);
        }
        for (Well w : wells) core(glow, pose, cam, left, up, w, partialTick);
        for (Nova n : NOVAS) {
            float t = n.age + partialTick, k = 1 - Mth.clamp(t / 9, 0, 1), r = (float) n.radius;
            billboard(glow, pose, n.at.subtract(cam), left, up, r * (0.9f + 0.05f * t), r * (0.9f + 0.05f * t), n.color, k * k);
            billboard(glow, pose, n.at.subtract(cam), left, up, r * 0.62f * k, r * 0.62f * k, WHITE, k);
        }
        VertexConsumer torn = buffers.getBuffer(BastionRenderTypes.smoothGlow(VORTEX));
        for (Nova n : NOVAS) { // its disc, torn outward
            float t = n.age + partialTick, k = Mth.clamp(t / 13, 0, 1), out = 1 - (1 - k) * (1 - k);
            if (k >= 1) continue;
            Vec3[] tilt = tilt(n.shift, 0.36);
            disc(torn, pose, n.at.subtract(cam), tilt[0], tilt[1], Mth.lerp(out, 3, n.radius * 1.55), n.shift + 1.6 * out, mix(WHITE, n.color, k), 1.0f * (1 - k));
            disc(torn, pose, n.at.subtract(cam), EAST, SOUTH, Mth.lerp(out, 2, n.radius * 1.25), -n.shift + 2.2 * out, n.color, 0.9f * (1 - k));
        }
        boolean star = false;
        for (Well w : wells) star |= w.holds;
        if (star) {
            VertexConsumer behind = buffers.getBuffer(BastionRenderTypes.smoothGlow(VORTEX));
            for (Well w : wells) if (w.holds) accretion(behind, pose, cam, w, partialTick);
            VertexConsumer black = buffers.getBuffer(BastionRenderTypes.smoothLit(GLOW));
            for (Well w : wells) { // the star itself lets no light out
                if (!w.holds) continue;
                float s = hole(w, partialTick) * 2.0f;
                for (int i = 0; i < 3; i++) billboard(black, pose, w.at.subtract(cam), left, up, s, s, 0x000000, fade(w, partialTick));
            }
            VertexConsumer halo = buffers.getBuffer(BastionRenderTypes.additiveGlow(ORB));
            for (Well w : wells) if (w.holds) photons(halo, pose, w.at.subtract(cam), left, up, hole(w, partialTick), w.color, fade(w, partialTick) * (0.9f + 0.1f * Mth.sin((w.age + partialTick) * 1.7f)));
        }
        VertexConsumer flare = buffers.getBuffer(BastionRenderTypes.additiveGlow(FLARE));
        for (Nova n : NOVAS) {
            float k = 1 - Mth.clamp((n.age + partialTick) / 11, 0, 1);
            if (k > 0) billboardGlow(flare, pose, n.at.subtract(cam), left, up, (float) n.radius * 2.2f * k, 0.9f * k, mix(n.color, WHITE, 0.5f), k);
        }
        for (Well w : wells) {
            float k = Mth.clamp((progress(w, partialTick) - 0.6f) / 0.4f, 0, 1);
            if (k > 0) billboardGlow(flare, pose, w.at.subtract(cam), left, up, (w.holds ? 6.5f : 2.6f) * k * k, (w.holds ? 0.35f : 0.18f) * k, mix(w.color, WHITE, 0.4f), k * fade(w, partialTick));
        }
    }

    /** Half the width of the dark star: it fills up while it holds. */
    private static float hole(Well w, float partialTick) {
        float t = w.age + partialTick;
        return (0.35f + 0.5f * (float) Math.pow(progress(w, partialTick), 0.6)) * (1 + 0.05f * Mth.sin(t * 1.1f)) * Mth.clamp(t / 4, 0.1f, 1);
    }

    private static void motes(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Well w, float partialTick, float wide, boolean under) {
        float t = w.age + partialTick;
        float fade = fade(w, partialTick);
        for (Mote m : w.motes) {
            float p = (t - m.start) / m.time;
            if (p < 0) continue;
            if (w.holds) {
                if (t > w.life - m.time * (1 - (p - Mth.floor(p)))) continue; // none sets out that would not arrive
                p -= Mth.floor(p);
            } else if (p > 1) continue;
            List<Vec3> points = new ArrayList<>(TAIL);
            for (int i = 0; i < TAIL; i++) points.add(place(w, m, p - i * 0.055f * (0.5f + p)));
            float light = Mth.clamp(p * 5, 0, 1) * fade;
            ArcRenderer.strip(buffer, pose, cam, points, m.width * wide * (1.5f - 0.7f * p), under ? mix(0, w.color, 0.3f) : mix(w.color, WHITE, p * p), light * (under ? 0.42f : 1));
        }
    }

    /** Where a thread is: ever faster and ever tighter round, down to the core. */
    private static Vec3 place(Well w, Mote m, float p) {
        double q = Mth.clamp(p, 0, 1), in = q * q, r = w.radius * m.reach * (1 - in), a = m.angle - m.wind * in * (1 + in);
        double y = m.height * w.radius * 0.4 * (1 - in);
        Vec3 at = w.at.add(Math.cos(a) * r, y, Math.sin(a) * r);
        return w.ground != null && at.y < w.ground.y + 0.12 ? new Vec3(at.x, w.ground.y + 0.12, at.z) : at;
    }

    private static void core(VertexConsumer glow, Matrix4f pose, Vec3 cam, Vector3f left, Vector3f up, Well w, float partialTick) {
        float t = w.age + partialTick, k = progress(w, partialTick), fade = fade(w, partialTick), flicker = 0.92f + 0.08f * Mth.sin(t * 2.3f);
        Vec3 at = w.at.subtract(cam);
        if (w.holds) {
            float s = hole(w, partialTick);
            billboard(glow, pose, at, left, up, s * 5.2f, s * 5.2f, w.color, 0.75f * fade * flicker);
            billboard(glow, pose, at, left, up, s * 2.6f, s * 2.6f, mix(w.color, WHITE, 0.6f), 0.9f * fade * flicker);
            return;
        }
        float size = (float) w.radius * Mth.lerp(k, 0.60f, 0.24f); // it shrinks and whitens: all that light in less and less room
        billboard(glow, pose, at, left, up, size * 1.7f, size * 1.7f, w.color, (0.55f + 0.45f * k) * fade * flicker);
        billboard(glow, pose, at, left, up, size * (0.4f + 0.45f * k), size * (0.4f + 0.45f * k), WHITE, (0.5f + 0.5f * k) * fade);
    }

    /** The disc round the dark star, two of it turning at different speeds, and the jets out of its poles. */
    private static void accretion(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Well w, float partialTick) {
        float t = w.age + partialTick, k = progress(w, partialTick), fade = fade(w, partialTick);
        Vec3[] tilt = tilt(w.shift + t * 0.03, 0.30);
        double size = 2.4 + 1.8 * k;
        Vec3 at = w.at.subtract(cam);
        disc(buffer, pose, at, tilt[0], tilt[1], size, -t * 0.42, w.color, fade);
        disc(buffer, pose, at, tilt[0], tilt[1], size * 0.66, -t * 0.65 + 1, WHITE, 0.9f * fade);
        Vec3 pole = tilt[0].cross(tilt[1]).normalize();
        for (int s = -1; s <= 1; s += 2) {
            double length = s * (1.6 + 3.2 * k) * (0.9 + 0.1 * Math.sin(t * 1.9 + s));
            jet(buffer, pose, at, pole.scale(length), 0.55, w.color, 0.9f * fade);
        }
    }

    /** A soft spike from {@code at}: half of the vortex's haze stretched along it, seen from every side. */
    private static void jet(VertexConsumer buffer, Matrix4f pose, Vec3 at, Vec3 way, double wide, int rgb, float alpha) {
        Vec3 side = way.cross(at);
        if (side.lengthSqr() < 1e-6) return;
        side = side.normalize().scale(wide);
        Vec3 tip = at.add(way);
        vertex(buffer, pose, at.x - side.x, at.y - side.y, at.z - side.z, rgb, alpha, 0.30f, 0.42f);
        vertex(buffer, pose, at.x + side.x, at.y + side.y, at.z + side.z, rgb, alpha, 0.30f, 0.58f);
        vertex(buffer, pose, tip.x + side.x * 0.1, tip.y + side.y * 0.1, tip.z + side.z * 0.1, rgb, 0, 0.42f, 0.52f);
        vertex(buffer, pose, tip.x - side.x * 0.1, tip.y - side.y * 0.1, tip.z - side.z * 0.1, rgb, 0, 0.42f, 0.48f);
    }

    /** Light bent round the dark star: a thin bright ring that faces the camera. */
    private static void photons(VertexConsumer buffer, Matrix4f pose, Vec3 at, Vector3f left, Vector3f up, float radius, int rgb, float alpha) {
        int n = 32;
        for (int pass = 0; pass < 2; pass++) {
            float wide = pass == 0 ? 0.42f : 0.15f;
            int color = pass == 0 ? rgb : WHITE;
            for (int i = 0; i < n; i++) {
                float a0 = i * Mth.TWO_PI / n, a1 = (i + 1) * Mth.TWO_PI / n;
                float[][] corners = {{a0, radius * (1.1f - wide), 0}, {a0, radius * (1.1f + wide), 1}, {a1, radius * (1.1f + wide), 1}, {a1, radius * (1.1f - wide), 0}};
                for (float[] c : corners) {
                    float x = Mth.cos(c[0]) * c[1], y = Mth.sin(c[0]) * c[1];
                    glow(buffer, pose, at.x + left.x() * x + up.x() * y, at.y + left.y() * x + up.y() * y, at.z + left.z() * x + up.z() * y, color, alpha, 0.5f, c[2]);
                }
            }
        }
    }

    private static void pillar(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Nova n, float partialTick) {
        float k = Mth.clamp((n.age + partialTick) / 16, 0, 1), rise = Math.min(1, (n.age + partialTick) / 3), left = 1 - k;
        if (k >= 1) return;
        double high = n.radius * 2.4 * rise, low = -Math.min(2, n.radius * 0.3);
        List<Vec3> line = new ArrayList<>(8);
        for (int i = 0; i < 8; i++) line.add(n.at.add(0, Mth.lerp(i / 7.0, low, high), 0));
        ArcRenderer.strip(buffer, pose, cam, line, (float) n.radius * 0.55f * left, n.color, 0.85f * left);
        ArcRenderer.strip(buffer, pose, cam, line, (float) n.radius * 0.17f * left, WHITE, left);
    }

    private static void comet(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Comet c, float partialTick, float width, int rgb, float alpha) {
        double p = (c.age + partialTick) / c.life;
        List<Vec3> points = new ArrayList<>(7);
        for (int i = 0; i < 7; i++) points.add(c.at(p - i * 0.055));
        if (points.get(0).distanceToSqr(points.get(6)) > 1e-4) ArcRenderer.strip(buffer, pose, cam, points, width, rgb, alpha);
    }

    // --- shapes ---------------------------------------------------------------------------------

    /** Two axes of a plane tilted by {@code slope} towards {@code bearing}. */
    private static Vec3[] tilt(double bearing, double slope) {
        Vec3 out = new Vec3(Math.cos(bearing) * Math.cos(slope), Math.sin(slope), Math.sin(bearing) * Math.cos(slope)), across = new Vec3(-Math.sin(bearing), 0, Math.cos(bearing));
        return new Vec3[]{out, across};
    }

    /** A square sheet round {@code c} in the plane of {@code a} and {@code b}, turned by {@code turn}. */
    private static void disc(VertexConsumer buffer, Matrix4f pose, Vec3 c, Vec3 a, Vec3 b, double size, double turn, int rgb, float alpha) {
        double cos = Math.cos(turn) * size, sin = Math.sin(turn) * size;
        Vec3 u = a.scale(cos).add(b.scale(sin)), v = b.scale(cos).subtract(a.scale(sin));
        int[][] corners = {{-1, -1}, {-1, 1}, {1, 1}, {1, -1}};
        for (int[] k : corners) vertex(buffer, pose, c.x + u.x * k[0] + v.x * k[1], c.y + u.y * k[0] + v.y * k[1], c.z + u.z * k[0] + v.z * k[1], rgb, alpha, (k[0] + 1) / 2f, (k[1] + 1) / 2f);
    }

    private static final int[][] CARD = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};

    private static void billboard(VertexConsumer buffer, Matrix4f pose, Vec3 at, Vector3f left, Vector3f up, float wide, float high, int rgb, float alpha) {
        for (int[] k : CARD) vertex(buffer, pose, at.x + left.x() * wide * k[0] + up.x() * high * k[1], at.y + left.y() * wide * k[0] + up.y() * high * k[1],
                at.z + left.z() * wide * k[0] + up.z() * high * k[1], rgb, alpha, (k[0] + 1) / 2f, (1 - k[1]) / 2f);
    }

    private static void billboardGlow(VertexConsumer buffer, Matrix4f pose, Vec3 at, Vector3f left, Vector3f up, float wide, float high, int rgb, float alpha) {
        for (int[] k : CARD) glow(buffer, pose, at.x + left.x() * wide * k[0] + up.x() * high * k[1], at.y + left.y() * wide * k[0] + up.y() * high * k[1],
                at.z + left.z() * wide * k[0] + up.z() * high * k[1], rgb, alpha, (k[0] + 1) / 2f, (1 - k[1]) / 2f);
    }

    /** For the smooth types. */
    static void vertex(VertexConsumer buffer, Matrix4f pose, double x, double y, double z, int rgb, float alpha, float u, float v) {
        buffer.vertex(pose, (float) x, (float) y, (float) z).color((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, Mth.clamp(alpha, 0, 1))
                .uv(u, v).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
    }

    /** For additiveGlow and translucentGlow. */
    public static void glow(VertexConsumer buffer, Matrix4f pose, double x, double y, double z, int rgb, float alpha, float u, float v) {
        buffer.vertex(pose, (float) x, (float) y, (float) z).color((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, Mth.clamp(alpha, 0, 1))
                .uv(u, v).uv2(LightTexture.FULL_BRIGHT).endVertex();
    }

    public static int mix(int from, int to, float t) {
        int r = Math.round(Mth.lerp(t, from >> 16 & 255, to >> 16 & 255)), g = Math.round(Mth.lerp(t, from >> 8 & 255, to >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(t, from & 255, to & 255));
    }
}
