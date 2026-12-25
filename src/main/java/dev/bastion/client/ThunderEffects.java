package dev.bastion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bastion.Bastion;
import dev.bastion.client.render.ArcRenderer;
import dev.bastion.client.render.BastionRenderTypes;
import dev.bastion.client.render.BeamRenderer;
import dev.bastion.client.render.SoftBeam;
import dev.bastion.client.vfx.DynamicLightManager;
import dev.bastion.client.vfx.VfxManager;
import dev.bastion.client.vfx.VfxParams;
import dev.bastion.client.vfx.VfxPresets;
import dev.bastion.config.BastionClientConfig;
import dev.bastion.network.TurretFireEvent;
import dev.bastion.network.TurretImpactEvent;
import dev.bastion.registry.BastionSounds;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Thunderhead Obelisk on the client (spec 2026-12-13; strikes and fields anew in 0.6.9, user 2026-12-25), Bastion's own
 * lightning, never vanilla's. While it charges, arcs leap from the four pylons (muzzle_1..4) to the spire tip (muzzle_0) and
 * a thin ion signal climbs from the tip into the sky, taller as the charge fills; on the shot a wide signal flashes up.
 * Each strike (THUNDER_STRIKE) is a storm's: a cloud gathers where the bolt comes from and is lit up from inside, the bolt
 * keeps its one channel through three strokes, its branches burning in the first only, and breaks into beads as it goes out;
 * where it lands, light runs out over the ground and sparks are flung up. A Static Field (STATIC_FIELD) is what it left in
 * the ground: a Lichtenberg figure that shoots out from the middle to the rim anew at every pulse, over a dark blue haze
 * that ends where the field does, needles of light standing along that rim (user 2026-12-13: the area must read at a
 * glance). It lies on the ground as that rises and falls; everything on it stays plain to see.
 */
public final class ThunderEffects {
    private static final double FAR_SOUND_DISTANCE = 48;
    private static final int MAX_FIELDS = 32, MAX_STRIKES = 24;
    private static final List<Field> FIELDS = new ArrayList<>();
    private static final List<Strike> STRIKES = new ArrayList<>();
    private static final ResourceLocation CLOUD = Bastion.id("textures/vfx/blast_smoke.png"), HAZE = Bastion.id("textures/vfx/storm_haze.png"), WAVE = Bastion.id("textures/vfx/storm_wave.png");
    private static final ResourceLocation[] FIGURES = {Bastion.id("textures/vfx/storm_figure_0.png"), Bastion.id("textures/vfx/storm_figure_1.png"), Bastion.id("textures/vfx/storm_figure_2.png")};
    private static final int WHITE = 0xF6F8FF, DEEP = 0x2438B4, SLATE = 0x4A5270;
    /** A field fades over its last FADE ticks; a new figure every PULSE (= static_pulse_ticks), out at the rim after RUN. */
    private static final int FADE = 10, PULSE = 10, RUN = 3;
    /** A strike's channel, its sparks and its cloud, in ticks. */
    private static final int BOLT_LIFE = 15, SPARK_LIFE = 13, CLOUD_LIFE = 44;
    /** Farther off, fewer needles stand on the rim. */
    private static final double NEAR = 36;

    private static final class Field {
        final Vec3 centre;
        final double radius;
        final int life, color, turn;
        final Ground ground;
        int age;

        Field(Vec3 centre, double radius, int ticks, int color, Ground ground, int turn) {
            this.centre = centre;
            this.radius = radius;
            this.life = ticks;
            this.color = color & 0xFFFFFF;
            this.ground = ground;
            this.turn = turn;
        }
    }

    private static final class Strike {
        final Vec3 at;
        final double radius;
        final int color;
        final List<Vec3> channel;
        final List<List<Vec3>> branches = new ArrayList<>();
        final List<Vec3> sparks = new ArrayList<>();
        final long seed;
        final boolean cloud;
        final Ground ground;
        int age;

        Strike(Vec3 top, Vec3 at, double radius, int color, long seed, Ground ground) {
            this.at = at;
            this.radius = radius;
            this.color = color & 0xFFFFFF;
            this.seed = seed;
            this.ground = ground;
            RandomSource random = RandomSource.create(seed);
            double height = top.y - at.y;
            cloud = height > 14;
            Vec3 from = top.add((random.nextDouble() - 0.5) * 0.25 * height, 0, (random.nextDouble() - 0.5) * 0.25 * height); // it never falls quite straight
            channel = ArcRenderer.bolt(from, at, 0.075f, 6, random);
            for (int i = 0; i < 7; i++) {
                Vec3 start = channel.get((int) (channel.size() * (0.12 + 0.68 * random.nextDouble())));
                double angle = random.nextDouble() * 2 * Math.PI, down = (start.y - at.y) * (0.25 + 0.4 * random.nextDouble()), out = down * (0.45 + 0.6 * random.nextDouble());
                branches.add(ArcRenderer.bolt(start, start.add(Math.cos(angle) * out, -down, Math.sin(angle) * out), 0.09f, 4, random));
            }
            for (int i = 0; i < 14; i++) {
                double angle = random.nextDouble() * 2 * Math.PI, out = 0.10 + 0.24 * random.nextDouble();
                sparks.add(new Vec3(Math.cos(angle) * out, 0.22 + 0.36 * random.nextDouble(), Math.sin(angle) * out));
            }
        }
    }

    /** The floor round a point: the height of every block column's top within reach, NaN where there is none (a hole, a wall). */
    private record Ground(int x0, int z0, int size, float[] tops) {
        static Ground of(ClientLevel level, Vec3 centre, double reach) {
            int x0 = Mth.floor(centre.x - reach), z0 = Mth.floor(centre.z - reach), size = Math.max(Mth.floor(centre.x + reach) - x0, Mth.floor(centre.z + reach) - z0) + 1;
            float[] tops = new float[size * size];
            for (int i = 0; i < tops.length; i++) {
                Vec3 on = new Vec3(x0 + i % size + 0.5, centre.y, z0 + i / size + 0.5);
                BlockHitResult hit = level.clip(new ClipContext(on.add(0, 1.6, 0), on.add(0, -2.6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
                tops[i] = hit.getType() == HitResult.Type.MISS || hit.isInside() ? Float.NaN : (float) hit.getLocation().y;
            }
            return new Ground(x0, z0, size, tops);
        }

        float top(double x, double z) {
            int i = Mth.floor(x) - x0, k = Mth.floor(z) - z0;
            return i < 0 || k < 0 || i >= size || k >= size ? Float.NaN : tops[k * size + i];
        }
    }

    private ThunderEffects() {
    }

    /** Each tick while charging: pylon arcs to the spire, the signal climbing. */
    public static void charging(ClientLevel level, ClientTurret client, float progress, int color) {
        Vec3 tip = client.muzzles[0];
        if (tip == null) return;
        RandomSource random = level.random;
        if (level.getGameTime() % 2 == 0) BeamRenderer.spawn(tip, tip.add(0, 4 + 36 * progress * progress, 0), color, 0.05f + 0.1f * progress, 3);
        if (random.nextFloat() < 0.25f + 0.6f * progress) {
            Vec3 pylon = client.muzzles[1 + random.nextInt(4)];
            if (pylon != null) ArcRenderer.spawn(() -> pylon, () -> tip.add(0, -1.2 - random.nextFloat() * 1.5, 0), color, 0.05f, 2, 1, 1, 0.25f, random.nextLong());
        }
    }

    /** Each tick while idle and armed: now and then a spark between a pylon and the obelisk. */
    public static void idle(ClientLevel level, ClientTurret client, int color) {
        RandomSource random = level.random;
        Vec3 pylon = client.muzzles[1 + random.nextInt(4)], tip = client.muzzles[0];
        if (pylon == null || tip == null || random.nextInt(60) != 0) return;
        Vec3 to = new Vec3(tip.x, pylon.y + 0.6 + random.nextFloat(), tip.z);
        ArcRenderer.spawn(() -> pylon, () -> to, color, 0.03f, 2, 1, 0, 0.3f, random.nextLong());
        level.playLocalSound(pylon.x, pylon.y, pylon.z, BastionSounds.TESLA_CRACKLE.get(), SoundSource.HOSTILE, 0.3f, 0.75f + random.nextFloat() * 0.1f, false);
    }

    /** The shot: the charge released, a wide ion signal into the sky. */
    public static void signal(ClientLevel level, TurretFireEvent event, Vec3 tip, int color) {
        BeamRenderer.spawn(tip, tip.add(0, 80, 0), color, 0.45f, 14);
        VfxManager.play(VfxPresets.TESLA_DISCHARGE, tip, new Vec3(0, 1, 0), VfxParams.of().color(color).seed(event.seed()));
        DynamicLightManager.add(tip, 14, 6);
    }

    public static void impact(ClientLevel level, TurretImpactEvent event) {
        Vec3 at = event.pos();
        int color = 0xFF000000 | event.source(); // the weapon's energy_color
        long seed = Double.doubleToLongBits(at.x * 31 + at.z) ^ level.getGameTime();
        if (event.kind() == TurretImpactEvent.STATIC_FIELD) {
            if (FIELDS.size() >= MAX_FIELDS) FIELDS.remove(0);
            double radius = event.normal().x;
            FIELDS.add(new Field(at, radius, Math.round(event.scale() * 20), color, Ground.of(level, at, radius), (int) (seed & 0xFFFF)));
            DynamicLightManager.add(at.add(0, 0.5, 0), 9, Math.round(event.scale() * 20));
            return;
        }
        if (STRIKES.size() >= MAX_STRIKES) STRIKES.remove(0);
        STRIKES.add(new Strike(at.add(0, event.normal().y, 0), at, event.scale(), color, seed, Ground.of(level, at, event.scale() * 1.5)));
        DynamicLightManager.add(at.add(0, 1, 0), 15, 8);
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        boolean far = player.position().distanceTo(at) > FAR_SOUND_DISTANCE;
        RandomSource random = RandomSource.create(seed);
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance((far ? BastionSounds.THUNDERHEAD_STRIKE_TAIL : BastionSounds.THUNDERHEAD_STRIKE).get(),
                SoundSource.HOSTILE, far ? 2.5f : 1.6f, 0.94f + random.nextFloat() * 0.12f, random, at.x, at.y, at.z));
    }

    public static void tick(ClientLevel level) {
        STRIKES.removeIf(s -> ++s.age >= (s.cloud ? CLOUD_LIFE : BOLT_LIFE));
        FIELDS.removeIf(f -> ++f.age >= f.life);
        for (Field f : FIELDS) {
            if (f.age % 10 != 0) continue;
            level.playLocalSound(f.centre.x, f.centre.y, f.centre.z, BastionSounds.TESLA_CRACKLE.get(), SoundSource.HOSTILE, 0.35f, 0.65f + level.random.nextFloat() * 0.1f, false);
        }
    }

    // --- drawing ---------------------------------------------------------------------------------------

    /** Once per frame (VfxManager, after particles): the clouds, the fields on the ground, then the bolts and their sparks. */
    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick) {
        ClientLevel level = Minecraft.getInstance().level;
        if (FIELDS.isEmpty() && STRIKES.isEmpty() || level == null) return;
        Matrix4f pose = poseStack.last().pose();
        Vec3 cam = camera.getPosition();
        Vector3f left = camera.getLeftVector(), up = camera.getUpVector();
        // Fields and strikes behind the camera cost nothing; a bolt is 40 blocks tall.
        List<Field> fields = FIELDS.stream().filter(f -> ImplosionEffects.seen(camera, f.centre, f.radius + 2)).toList();
        List<Strike> strikes = STRIKES.stream().filter(s -> ImplosionEffects.seen(camera, s.at, 45)).toList();
        boolean low = VfxManager.quality() == BastionClientConfig.VfxQuality.LOW;
        if (!low) {
            VertexConsumer cloud = null;
            for (Strike s : strikes) {
                if (!s.cloud) continue;
                if (cloud == null) cloud = buffers.getBuffer(BastionRenderTypes.smoothLit(CLOUD));
                cloud(cloud, pose, cam, left, up, s, partialTick, LevelRenderer.getLightColor(level, BlockPos.containing(s.channel.get(0))));
            }
        }
        if (!fields.isEmpty()) {
            VertexConsumer haze = buffers.getBuffer(BastionRenderTypes.smoothLit(HAZE));
            for (Field f : fields) haze(haze, pose, cam, f, partialTick);
            for (int i = 0; i < FIGURES.length; i++) {
                VertexConsumer figure = null;
                for (Field f : fields) for (int back = 1; back >= 0; back--) {
                    int pulse = f.age / PULSE - back;
                    if (pulse < 0 || Math.floorMod(pulse + f.turn, FIGURES.length) != i) continue;
                    if (figure == null) figure = buffers.getBuffer(BastionRenderTypes.smoothGlow(FIGURES[i]));
                    figure(figure, pose, cam, f, pulse, partialTick);
                }
            }
            VertexConsumer glow = buffers.getBuffer(BastionRenderTypes.smoothGlow(SoftBeam.GLOW));
            for (Field f : fields) needles(glow, pose, cam, f, partialTick, low);
        }
        if (strikes.isEmpty()) return;
        VertexConsumer waves = buffers.getBuffer(BastionRenderTypes.smoothGlow(WAVE));
        for (Strike s : strikes) wave(waves, pose, cam, s, partialTick);
        VertexConsumer body = buffers.getBuffer(BastionRenderTypes.smoothLit(SoftBeam.GLOW));
        for (Strike s : strikes) if (s.age < BOLT_LIFE) bolt(body, true, pose, cam, s, partialTick, low, left, up);
        VertexConsumer glow = buffers.getBuffer(BastionRenderTypes.smoothGlow(SoftBeam.GLOW));
        for (Strike s : strikes) {
            if (s.age >= BOLT_LIFE) continue;
            float lit = strokes(s.age + partialTick);
            if (s.cloud && !low) {
                Vec3 top = s.channel.get(0).subtract(cam);
                MarkEffects.card(glow, pose, top, left, up, 13, s.color, 0.75f * lit);
                MarkEffects.card(glow, pose, top, left, up, 5, WHITE, 0.6f * lit);
            }
            bolt(glow, false, pose, cam, s, partialTick, low, left, up);
            landing(glow, pose, cam, s, partialTick, lit, left, up);
        }
    }

    /** How bright a strike burns: three strokes down the same channel, each weaker, the last one lingering. */
    private static float strokes(float t) {
        float first = (float) Math.exp(-t / 1.5), second = t < 3 ? 0 : 0.85f * (float) Math.exp(-(t - 3) / 1.3), third = t < 6 ? 0 : 0.7f * (float) Math.exp(-(t - 6) / 2.6);
        return Math.max(first, Math.max(second, third));
    }

    private static void bolt(VertexConsumer buffer, boolean body, Matrix4f pose, Vec3 cam, Strike s, float partialTick, boolean low, Vector3f left, Vector3f up) {
        float t = s.age + partialTick, lit = strokes(t), beads = Mth.clamp((t - 7.5f) / 4, 0, 1), held = lit * (1 - beads);
        double fadeIn = s.cloud ? 7 : 1;
        if (body) { // a body of deep blue, which shows against a bright sky
            SoftBeam.line(buffer, pose, cam, s.channel, 0.85f, DEEP, 0.85f * held, fadeIn, 0.2, 34);
        } else {
            SoftBeam.line(buffer, pose, cam, s.channel, 1.9f, s.color, 0.34f * held, fadeIn, 0.6, 40);
            SoftBeam.line(buffer, pose, cam, s.channel, 0.64f, s.color, 0.95f * held, fadeIn, 0.15, 34);
            SoftBeam.line(buffer, pose, cam, s.channel, 0.30f, WHITE, Math.min(1, 1.3f * held), fadeIn, 0.05, 34);
            if (beads > 0) for (int i = 2; i < s.channel.size(); i += 2) { // it breaks up into beads of light that go out one by one
                float hash = Mth.frac(i * 0.618f + (s.seed & 255) * 0.01f), own = Mth.clamp((BOLT_LIFE - t) / 4 - 0.7f * hash, 0, 1) * Math.min(1, beads * 2);
                Vec3 at = s.channel.get(i).subtract(cam);
                float far = (float) Math.max(1, at.length() / 34);
                MarkEffects.card(buffer, pose, at, left, up, (0.30f + 0.22f * hash) * far, s.color, 0.8f * own);
                MarkEffects.card(buffer, pose, at, left, up, 0.13f * far, WHITE, 0.9f * own);
            }
        }
        float first = (float) Math.exp(-t / 1.7);
        if (first < 0.05f) return;
        for (int i = 0; i < (low ? 3 : s.branches.size()); i++) {
            List<Vec3> branch = s.branches.get(i);
            double length = branch.get(0).distanceTo(branch.get(branch.size() - 1));
            if (body) SoftBeam.line(buffer, pose, cam, branch, 0.42f, DEEP, 0.7f * first, 0.2, length * 0.8, 34);
            else {
                SoftBeam.line(buffer, pose, cam, branch, 0.30f, s.color, 0.8f * first, 0.2, length * 0.8, 34);
                SoftBeam.line(buffer, pose, cam, branch, 0.11f, WHITE, 0.9f * first, 0.2, length * 0.8, 34);
            }
        }
    }

    /** The light running out over the ground from where it landed. */
    private static void wave(VertexConsumer glow, Matrix4f pose, Vec3 cam, Strike s, float partialTick) {
        float run = (s.age + partialTick) / 7, left = 1 - run;
        if (run < 1) carpet(glow, pose, cam, s.at, s.ground, s.radius * 1.45 * (1 - 0.85 * left * left), 0, r -> 0.9f * left * left, s.color, 1);
    }

    /** Where it lands: a burst of light, and sparks thrown up that fall back. */
    private static void landing(VertexConsumer glow, Matrix4f pose, Vec3 cam, Strike s, float partialTick, float lit, Vector3f left, Vector3f up) {
        float t = s.age + partialTick;
        Vec3 at = s.at.add(0, 0.35, 0).subtract(cam);
        MarkEffects.card(glow, pose, at, left, up, (float) (s.radius * 1.15), s.color, 0.8f * lit);
        MarkEffects.card(glow, pose, at, left, up, (float) (s.radius * 0.42), WHITE, lit);
        for (Vec3 way : s.sparks) {
            Vec3 now = spark(s, way, t), before = spark(s, way, Math.max(0, t - 1.1));
            float bright = Mth.clamp((SPARK_LIFE - t) / 6, 0, 1);
            if (bright <= 0 || now.distanceToSqr(before) < 1e-4) continue;
            SoftBeam.draw(glow, pose, cam, before, now, 0.085f, s.color, 0.9f * bright, 0.4, 0.06, 20);
            SoftBeam.draw(glow, pose, cam, before, now, 0.035f, WHITE, bright, 0.25, 0.04, 20);
        }
    }

    private static Vec3 spark(Strike s, Vec3 way, double t) {
        Vec3 at = s.at.add(way.scale(t)).add(0, 0.05 - 0.026 * t * t, 0);
        float top = s.ground.top(at.x, at.z);
        return Float.isNaN(top) ? at : new Vec3(at.x, Math.max(at.y, top + 0.04), at.z);
    }

    /** The storm cloud it comes out of: gathers in a moment, drifts apart slowly. */
    private static void cloud(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Vector3f left, Vector3f up, Strike s, float partialTick, int light) {
        float t = s.age + partialTick, life = t / CLOUD_LIFE;
        float alpha = 0.72f * Mth.clamp(t / 2.5f, 0, 1) * Mth.clamp((1 - life) * 1.8f, 0, 1);
        int rgb = ImplosionEffects.mix(SLATE, s.color, 0.55f * (t < BOLT_LIFE ? strokes(t) : 0));
        RandomSource random = RandomSource.create(s.seed);
        for (int i = 0; i < 9; i++) {
            double angle = i * 2.4 + random.nextDouble(), out = (i == 0 ? 0 : 2.2 + 3.6 * random.nextDouble()) * (0.75 + 0.5 * life), half = (3.6 + 1.8 * random.nextDouble()) * (0.8 + 0.4 * life);
            Vec3 at = s.channel.get(0).add(Math.cos(angle) * out, 0.8 + 1.2 * random.nextDouble(), Math.sin(angle) * out).subtract(cam);
            float frame = Math.min(14.99f, 3 + 8 * life + 2 * random.nextFloat()), turn = random.nextFloat() * Mth.TWO_PI + 0.15f * life;
            puff(buffer, pose, at, left, up, half, turn, (int) frame, rgb, alpha * (1 - Mth.frac(frame)), light);
            puff(buffer, pose, at, left, up, half, turn, (int) frame + 1, rgb, alpha * Mth.frac(frame), light);
        }
    }

    /** One picture of the smoke sheet (4 x 4), facing the camera. */
    private static void puff(VertexConsumer buffer, Matrix4f pose, Vec3 at, Vector3f left, Vector3f up, double half, float turn, int frame, int rgb, float alpha, int light) {
        float cos = Mth.cos(turn), sin = Mth.sin(turn), u = frame % 4 / 4f, v = frame / 4 / 4f;
        for (int i = 0; i < 4; i++) {
            float a = i == 0 || i == 3 ? -1 : 1, b = i < 2 ? -1 : 1;
            double l = (a * cos - b * sin) * half, h = (a * sin + b * cos) * half;
            buffer.vertex(pose, (float) (at.x + left.x() * l + up.x() * h), (float) (at.y + left.y() * l + up.y() * h), (float) (at.z + left.z() * l + up.z() * h))
                    .color((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, Mth.clamp(alpha, 0, 1))
                    .uv(u + (a < 0 ? 0.002f : 0.248f), v + (b < 0 ? 0.248f : 0.002f)).uv2(light).normal(0, 1, 0).endVertex();
        }
    }

    // --- a field on the ground ---

    private static float fade(Field f, float partialTick) {
        return Mth.clamp((f.life - f.age - partialTick) / FADE, 0, 1);
    }

    /** Dark blue, thin over the middle, deeper towards the rim and gone just past it: the area reads at a glance, by day too. */
    private static void haze(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Field f, float partialTick) {
        float t = f.age + partialTick, left = 1 - Mth.clamp(t / 5, 0, 1), strong = fade(f, partialTick) * (0.78f - 0.16f * (t % PULSE) / PULSE);
        carpet(buffer, pose, cam, f.centre, f.ground, f.radius * 1.03 * (1 - 0.9 * left * left), 0, r -> strong, DEEP, 1);
    }

    /** The figure of one pulse: out from the middle to the rim, burning, then dying down under the next one. */
    private static void figure(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Field f, int pulse, float partialTick) {
        float t = f.age + partialTick - pulse * PULSE;
        boolean running = t < RUN;
        double front = f.radius * 1.2 * t / RUN;
        float glow = fade(f, partialTick) * (0.88f + 0.12f * Mth.sin(t * 2.7f + pulse))
                * (t < PULSE ? 0.42f + 0.58f * (float) Math.exp(-Math.max(0, t - RUN) / 2.2) : 0.42f * Mth.clamp(1 - (t - PULSE) / RUN, 0, 1));
        if (glow < 0.01f) return;
        double turn = Mth.frac(Math.abs(Math.sin((pulse + 1) * 12.9898 + f.turn)) * 43758.5453) * 2 * Math.PI;
        CarpetLight light = r -> running ? glow * Mth.clamp((float) ((front - r) / 0.9), 0, 1) : glow;
        carpet(buffer, pose, cam, f.centre, f.ground, f.radius, turn, light, f.color, running ? 2 : 1);
        if (t < RUN + 3) carpet(buffer, pose, cam, f.centre, f.ground, f.radius, turn, r -> 0.8f * light.at(r) * Mth.clamp(1 - (t - RUN) / 3, 0, 1), WHITE, running ? 2 : 1);
    }

    /** Needles of light along the rim, each growing and shrinking to a beat of its own: the edge, seen from the side. */
    private static void needles(VertexConsumer glow, Matrix4f pose, Vec3 cam, Field f, float partialTick, boolean low) {
        float t = f.age + partialTick, fade = fade(f, partialTick) * Mth.clamp((t - 3) / 3, 0, 1);
        int count = (int) Math.round(f.radius * (low || f.centre.distanceTo(cam) > NEAR ? 3 : 6));
        float pulse = 1 + 0.6f * (float) Math.exp(-(t % PULSE) / 3);
        for (int i = 0; i < count; i++) {
            float own = Mth.frac(i * 0.754877f + f.turn * 0.0137f), beat = 0.5f + 0.5f * Mth.sin(t * (0.55f + 0.5f * own) + own * 40);
            if (beat < 0.15f) continue;
            double angle = (i + 0.6 * own) * 2 * Math.PI / count, out = f.radius * (0.965 + 0.03 * own);
            double x = f.centre.x + Math.cos(angle) * out, z = f.centre.z + Math.sin(angle) * out;
            float top = f.ground.top(x, z);
            if (Float.isNaN(top)) continue;
            Vec3 foot = new Vec3(x, top + 0.02, z);
            double tall = (0.22 + 0.5 * own) * beat * pulse, lean = 0.10 * Math.sin(t * 0.8 + i);
            Vec3 tip = foot.add(Math.cos(angle + 1.57) * lean, tall, Math.sin(angle + 1.57) * lean);
            SoftBeam.draw(glow, pose, cam, foot, tip, 0.10f, f.color, 0.75f * beat * fade, 0.03, tall * 0.9, 18);
            SoftBeam.draw(glow, pose, cam, foot, tip, 0.035f, WHITE, 0.8f * beat * fade, 0.02, tall * 0.9, 18);
        }
    }

    @FunctionalInterface
    private interface CarpetLight {
        float at(double out);
    }

    /** How much of a storm picture's square its disc takes up (tools/gen_textures.py STORM_DISC). */
    private static final double DISC = 0.8;

    /**
     * A storm picture laid on the ground, its disc {@code radius} wide and turned by {@code turn}: a piece on top of every block
     * column under it, so it ends with the block and never hangs over an edge. Each piece in {@code parts} x {@code parts}, lit as
     * {@code light} says at every corner.
     */
    private static void carpet(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Vec3 centre, Ground ground, double radius, double turn, CarpetLight light, int rgb, int parts) {
        double lift = 0.02 + 0.0015 * centre.distanceTo(cam), cos = Math.cos(turn) * 0.5 * DISC / radius, sin = Math.sin(turn) * 0.5 * DISC / radius; // off the ground, more so far away, where depths run together
        for (int i = 0; i < ground.tops.length; i++) {
            float top = ground.tops[i];
            if (Float.isNaN(top)) continue;
            // From the middle, cut to the square round the disc.
            double x = ground.x0 + i % ground.size - centre.x, z = ground.z0 + i / ground.size - centre.z;
            double x0 = Math.max(x, -radius), x1 = Math.min(x + 1, radius), z0 = Math.max(z, -radius), z1 = Math.min(z + 1, radius);
            if (x1 <= x0 || z1 <= z0) continue;
            double nearX = Mth.clamp(0, x0, x1), nearZ = Mth.clamp(0, z0, z1);
            if (nearX * nearX + nearZ * nearZ > radius * radius) continue;
            double y = top + lift - cam.y;
            for (int part = 0; part < parts * parts; part++) {
                double a0 = Mth.lerp((double) (part % parts) / parts, x0, x1), a1 = Mth.lerp((part % parts + 1.0) / parts, x0, x1);
                double b0 = Mth.lerp((double) (part / parts) / parts, z0, z1), b1 = Mth.lerp((part / parts + 1.0) / parts, z0, z1);
                for (int c = 0; c < 4; c++) {
                    double a = c < 2 ? a0 : a1, b = c == 0 || c == 3 ? b0 : b1;
                    ImplosionEffects.vertex(buffer, pose, centre.x + a - cam.x, y, centre.z + b - cam.z, rgb, light.at(Math.sqrt(a * a + b * b)), (float) (0.5 + a * cos - b * sin), (float) (0.5 + a * sin + b * cos));
                }
            }
        }
    }

    public static void clear() {
        FIELDS.clear();
        STRIKES.clear();
    }
}