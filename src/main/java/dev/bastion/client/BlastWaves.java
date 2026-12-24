package dev.bastion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bastion.Bastion;
import dev.bastion.client.render.ArcRenderer;
import dev.bastion.client.render.BastionRenderTypes;
import dev.bastion.client.vfx.VfxManager;
import dev.bastion.config.BastionClientConfig;
import dev.bastion.network.TurretImpactEvent;
import dev.bastion.turret.targeting.LineOfSight;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Every rocket-type blast (user 2026-12-22): Salvo Pods, Hydra missiles, the Javelin, the Mortar, the Cluster Battery and the
 * Hive drones' dive.
 * Reads as a bomb, never as the Repulsor's smooth bubble (user 15:50), and smooth, not pixelated (user 17:15): a flash, a
 * ball of rolling fire that cools into smoke (ray-marched flipbooks, tools/gen_textures.py blast_sheets, neighbouring frames
 * cross-faded), hot jets, a front of flame that snaps over the ground to the blast's real radius and breaks up, and a ring
 * of dust in the ground's colour rolling out behind it. Meshes interpolated every frame, no particles; the sparks, light and
 * shake are the blast's VfxPreset. Nothing here touches damage.
 * <p>
 * Plasma (user 17:45) goes the same way in its energy colour but reads as electric, not as green fire: a white-hot heart in
 * a tangle of bright threads (gen_textures.py plasma_sheets), lightning that re-strikes every tick, and at the end only
 * threads tearing apart in a thin haze: no black smoke, no dust.
 */
public final class BlastWaves {
    private static final int MAX = 160, CROWD = 30, SEGMENTS = 96, PROBES = 10, FRAMES = 16;
    private static final int EARTH = 0x5A4632, SMOKE = 0x6A625C;
    private static final ResourceLocation SMOKE_SHEET = Bastion.id("textures/vfx/blast_smoke.png"), FIRE_SHEET = Bastion.id("textures/vfx/blast_fire.png"),
            PLASMA_BODY = Bastion.id("textures/vfx/plasma_body.png"), PLASMA_CORE = Bastion.id("textures/vfx/plasma_core.png"), GLOW = Bastion.id("textures/vfx/blast_glow.png"), FRONT = Bastion.id("textures/vfx/blast_front.png");
    private static final List<Wave> WAVES = new ArrayList<>();

    /** Ticks the front takes out and to burn out, ticks the dust lives and how high it is thrown (blocks), jets, clouds of fire and smoke (or of plasma), ticks they live. */
    private record Look(int grow, int fade, int dust, double height, int jets, int clouds, int smoke) {
    }

    /** The colours of a blast from its first instant to its last, and what its front leaves dark on the ground. */
    private record Palette(int hot, int main, int dark, int scorched) {
        static final Palette FIRE = new Palette(0xFFF6E4, 0xFF8A2C, 0x3A140A, 0x140C08);

        static Palette energy(int colour) {
            return new Palette(mix(colour, 0xFFFFFF, 0.88f), colour & 0xFFFFFF, mix(0, colour, 0.22f), mix(0, colour, 0.08f));
        }
    }

    /** What of a cloud is drawn: smoke under everything (for plasma a thin haze), then its fire, or its plasma and the white in it. */
    private enum Layer {SMOKE, FIRE, PLASMA, CORE}

    private static final Look ROCKET = new Look(4, 6, 26, 2.0, 14, 8, 80), SMALL = new Look(3, 5, 20, 1.2, 8, 5, 60), JAVELIN = new Look(6, 9, 40, 4.0, 24, 13, 120),
            BOMBLET = new Look(3, 4, 18, 1.1, 6, 3, 50), VOLLEY = new Look(8, 6, 34, 2.6, 0, 0, 0), SPLIT = new Look(3, 4, 0, 0, 8, 4, 45),
            PLASMA = new Look(5, 8, 0, 0, 12, 9, 30), PLASMA_SMALL = new Look(2, 4, 0, 0, 6, 2, 13);

    private record Jet(Vec3 direction, double length, double width) {
    }

    /** A cloud of fire and smoke: how far it is thrown and then rises, its half size, tilt, mirrored or not, ticks it lives. */
    private record Cloud(Vec3 way, double rise, double size, float tilt, boolean mirrored, float life) {
    }

    /** A roll of dust: its direction round the ring, how far out and up of the full way, half size, tilt, mirrored or not. */
    private record Dust(double angle, double reach, double lift, double size, float tilt, boolean mirrored) {
    }

    /** One cloud or roll of dust as drawn this frame; {@code far}: squared distance to the camera. */
    private record Puff(Wave wave, Vec3 at, double floor, double half, float tilt, boolean mirrored, float frame, int rgb, float alpha, int light, double far) {
    }

    private static final class Wave {
        /** {@code face}: the wall or ceiling it burst on (zero: none, or the floor, which {@code ground} stands for), {@code plane} blocks along it. */
        final Vec3 at, ground, face;
        final double radius, size, plane;
        final Look look;
        final Palette palette;
        final int earthColour, life;
        /** Per segment: how far the floor halfway out and at the edge lies above the ground in the middle. */
        final float[][] floor = new float[2][SEGMENTS];
        /** Per segment of the circle: how far the front runs ahead or lags, when it burns through. */
        final float[] reach = new float[SEGMENTS], hold = new float[SEGMENTS];
        final float shift;
        final List<Jet> jets = new ArrayList<>();
        final List<Cloud> clouds = new ArrayList<>();
        final List<Dust> dust = new ArrayList<>();
        int age, pace = 1;

        Wave(Vec3 at, Vec3 ground, Vec3 face, double plane, double radius, double size, Look look, Palette palette, int earthColour, RandomSource random) {
            this.at = at;
            this.ground = ground;
            this.face = face;
            this.plane = plane;
            this.radius = radius;
            this.size = size;
            this.look = look;
            this.palette = palette;
            this.earthColour = earthColour;
            this.life = Math.max(Math.max(look.dust, look.grow + look.fade), Math.round(look.smoke * 1.2f));
            this.shift = random.nextFloat();
            float a = random.nextFloat() * Mth.TWO_PI, b = random.nextFloat() * Mth.TWO_PI, c = random.nextFloat() * Mth.TWO_PI,
                    d = random.nextFloat() * Mth.TWO_PI, e = random.nextFloat() * Mth.TWO_PI;
            for (int i = 0; i < SEGMENTS; i++) { // only smooth curves: noise per segment showed as corners
                float turn = i * Mth.TWO_PI / SEGMENTS;
                reach[i] = 0.95f + 0.05f * Mth.sin(3 * turn + a) + 0.04f * Mth.sin(7 * turn + b) + 0.02f * Mth.sin(13 * turn + c);
                hold[i] = 0.66f + 0.2f * Mth.sin(4 * turn + d) + 0.14f * Mth.sin(9 * turn + e);
            }
        }

        float time(float partialTick) {
            return age + partialTick * pace;
        }

        boolean plasma() {
            return look == PLASMA || look == PLASMA_SMALL;
        }
    }

    private BlastWaves() {
    }

    /** One blast at {@code at}, on a block's {@code face} (zero: on a mob, in the air): its waves reach {@code radius}, its fireball fits a rocket's for {@code size} 3.5; {@code kind} as in TurretImpactEvent. */
    public static void start(ClientLevel level, int kind, Vec3 at, Vec3 face, double radius, double size) {
        start(level, at, face, radius, size, Palette.FIRE, switch (kind) {
            case TurretImpactEvent.JAVELIN_BLAST -> JAVELIN;
            case TurretImpactEvent.ROCKET_BLAST -> ROCKET;
            case TurretImpactEvent.BOMBLET_BLAST -> BOMBLET;
            default -> SMALL; // missiles, mortar shells, diving drones
        });
    }

    /** One wide front under a whole Cluster Battery volley, over its bomblets' own small ones. */
    static void volley(ClientLevel level, Vec3 middle, double radius) {
        start(level, middle, Vec3.ZERO, radius, 0, Palette.FIRE, VOLLEY);
    }

    /** A Cluster Battery rocket bursting open in the air. */
    static void split(ClientLevel level, Vec3 at) {
        start(level, at, Vec3.ZERO, 2, 1.8, Palette.FIRE, SPLIT);
    }

    /**
     * A ball of plasma bursting at {@code at}, on a block's {@code face} (zero: on a mob, in the air): the Cannon's explosion
     * out to its blast radius, or {@code small}, one of the Repeater's splashes.
     */
    static void plasma(ClientLevel level, Vec3 at, Vec3 face, double radius, int colour, boolean small) {
        radius = Math.max(0.7, radius);
        Vec3 middle = at.add(face.scale(0.2));
        start(level, at, face, radius, radius * (small ? 0.92 : 1.15), Palette.energy(colour), small ? PLASMA_SMALL : PLASMA);
        RandomSource random = level.random;
        int arcs = VfxManager.quality() == BastionClientConfig.VfxQuality.LOW ? 2 : small ? 4 : 10;
        for (int i = 0; i < arcs; i++) { // every other one runs out flat along the ground or the wall, the rest leap off it
            boolean flat = i % 2 == 0;
            Vec3 way = off(face, direction(i, arcs, flat && face.y > 0.5 ? 0 : random.nextDouble() * 1.8 - 0.9, random));
            if (flat) way = way.subtract(face.scale(way.dot(face)));
            Vec3 end = level.clip(new ClipContext(middle, at.add(face.scale(0.08)).add(way.scale(radius * (0.75 + 0.35 * random.nextDouble()))),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null)).getLocation();
            ArcRenderer.spawn(() -> middle, () -> end, colour, small ? 0.03f : 0.075f, small ? 2 + random.nextInt(2) : 4 + random.nextInt(6), 1, small ? 0 : 1, flat ? 0.1f : 0.2f, random.nextLong());
        }
    }

    /** {@code way}, turned back where it would go into the block behind {@code face}. */
    private static Vec3 off(Vec3 face, Vec3 way) {
        double into = way.dot(face);
        return into < 0 ? way.subtract(face.scale(2 * into)) : way;
    }

    private static void start(ClientLevel level, Vec3 hit, Vec3 face, double radius, double size, Palette palette, Look look) {
        if (radius < 0.5) return;
        Vec3 at = hit.add(face.scale(0.2)); // off the face, so a blast on a wall or a ceiling finds the ground below it
        RandomSource random = level.random;
        BlockHitResult down = level.clip(new ClipContext(at.add(0, 0.1, 0), at.add(0, -radius * 0.7, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
        Vec3 ground = down.getType() == HitResult.Type.BLOCK && !down.isInside() ? down.getLocation().add(0, 0.05, 0) : null; // in the air: no front, no dust
        int earth = EARTH;
        if (ground != null) {
            MapColor colour = level.getBlockState(down.getBlockPos()).getMapColor(level, down.getBlockPos());
            if (colour != MapColor.NONE) earth = mix((colour == MapColor.GRASS ? MapColor.DIRT : colour).col, EARTH, 0.3f); // under grass it is dirt that flies
        }
        if (WAVES.size() >= MAX) WAVES.remove(Collections.max(WAVES, Comparator.comparingDouble(w -> w.age / (double) w.life))); // the one nearest its end
        boolean wall = face.y < 0.5 && face.lengthSqr() > 0.5;
        Wave wave = new Wave(at, ground, wall ? face : Vec3.ZERO, hit.dot(face), radius, size, look, palette, earth, random);
        if (ground != null && look != BOMBLET && look != PLASMA_SMALL) follow(level, wave);
        for (int i = 0; i < look.jets; i++) {
            wave.jets.add(new Jet(off(face, direction(i, look.jets, ground != null ? 0.12 + 0.75 * random.nextDouble() * random.nextDouble() : random.nextDouble() * 1.8 - 0.9, random)), // on the ground: mostly low
                    radius * (0.75 + 0.65 * random.nextDouble()), 0.12 + radius * 0.053 * (0.5 + random.nextDouble())));
        }
        for (int i = 0; i < look.clouds; i++) { // the first and biggest in the middle, the rest thrown out around it
            Vec3 way = i == 0 ? wall ? face.scale(0.3 * size) : new Vec3(0, 0.12 * size, 0)
                    : off(face, direction(i, look.clouds - 1, ground != null ? 0.1 + 0.8 * random.nextDouble() : random.nextDouble() * 1.6 - 0.8, random)).scale(size * (0.38 + 0.3 * random.nextDouble()));
            wave.clouds.add(new Cloud(way, face.y < -0.5 ? 0 : size * (0.4 + 0.48 * random.nextDouble()), size * (i == 0 ? 0.95 : 0.5 + 0.25 * random.nextDouble()),
                    (random.nextFloat() - 0.5f) * 0.9f, random.nextBoolean(), look.smoke * (0.8f + 0.4f * random.nextFloat())));
        }
        int rolls = ground == null || look.dust == 0 ? 0 : look == BOMBLET ? 8 : Mth.clamp((int) Math.round(2 * Math.PI * radius / 1.1), 8, 28);
        for (int i = 0; i < rolls; i++) {
            wave.dust.add(new Dust((i + 0.6 * random.nextDouble()) * 2 * Math.PI / rolls, 0.85 + 0.25 * random.nextDouble(), 0.5 + 0.5 * random.nextDouble(),
                    radius * Math.max(0.2, 0.46 - 0.02 * radius) * (0.8 + 0.4 * random.nextDouble()), (random.nextFloat() - 0.5f) * 0.9f, random.nextBoolean()));
        }
        WAVES.add(wave);
    }

    /** The {@code i}-th of {@code count} directions round the blast, climbing by {@code rise} (-1..1). */
    private static Vec3 direction(int i, int count, double rise, RandomSource random) {
        double turn = (i + random.nextDouble()) * 2 * Math.PI / count, flat = Math.sqrt(Math.max(0, 1 - rise * rise));
        return new Vec3(Math.cos(turn) * flat, rise, Math.sin(turn) * flat);
    }

    /** Lets the rings follow a slope: the floor at PROBES points halfway out and at the edge. Behind a wall, under a roof or past a drop steeper than 1:1 they go on level. */
    private static void follow(ClientLevel level, Wave w) {
        double step = w.radius / 2;
        float[][] probes = new float[2][PROBES];
        for (int i = 0; i < PROBES; i++) {
            double turn = i * 2 * Math.PI / PROBES;
            Vec3 out = new Vec3(Math.cos(turn) * step, 0, Math.sin(turn) * step), last = w.ground;
            for (int ring = 0; ring < 2; ring++) {
                Vec3 next = last.add(out), top = next.add(0, step + 0.1, 0);
                if (LineOfSight.clear(level, last.add(0, 0.1, 0), top)) {
                    BlockHitResult hit = level.clip(new ClipContext(top, next.add(0, -step - 0.1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
                    if (hit.getType() == HitResult.Type.BLOCK) next = hit.getLocation().add(0, 0.05, 0);
                }
                probes[ring][i] = (float) (next.y - w.ground.y);
                last = next;
            }
        }
        for (int s = 0; s < SEGMENTS; s++) {
            float p = s * (float) PROBES / SEGMENTS;
            int i = (int) p;
            for (int ring = 0; ring < 2; ring++) w.floor[ring][s] = Mth.lerp(p - i, probes[ring][i], probes[ring][(i + 1) % PROBES]);
        }
    }

    /** The floor under a segment {@code radius} blocks out, above the ground in the middle. */
    private static double floor(Wave w, int segment, double radius) {
        int s = segment % SEGMENTS;
        double t = 2 * radius / w.radius;
        return t <= 1 ? w.floor[0][s] * t : Mth.lerp(Math.min(t - 1, 1), w.floor[0][s], w.floor[1][s]);
    }

    /** With more than CROWD blasts at once the smoke of the older ones clears up to four times as fast: it would hide the fight and is what costs frames. */
    public static void tick() {
        int crowd = Math.min(4, 1 + (WAVES.size() - 1) / CROWD);
        WAVES.removeIf(w -> (w.age += w.pace) >= w.life);
        for (Wave w : WAVES) w.pace = w.age < w.look.grow + w.look.fade ? 1 : crowd;
    }

    public static void clear() {
        WAVES.clear();
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick) {
        ClientLevel level = Minecraft.getInstance().level;
        if (WAVES.isEmpty() || level == null) return;
        View view = View.of(poseStack, camera);
        Vec3 ahead = new Vec3(camera.getLookVector());
        List<Wave> seen = new ArrayList<>(WAVES);
        seen.removeIf(w -> w.at.subtract(view.cam).dot(ahead) < -2 * Math.max(w.radius, w.size)); // all of it behind the camera
        boolean low = VfxManager.quality() == BastionClientConfig.VfxQuality.LOW; // half the clouds, no dust, no jets
        List<Puff> smoke = new ArrayList<>(), ball = new ArrayList<>(), body = new ArrayList<>(), core = new ArrayList<>();
        for (Wave w : seen) {
            // Lit anew every frame: the blast's own flash is gone long before the smoke.
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(w.ground != null ? w.ground.add(0, 0.5, 0) : w.at));
            if (!low) dust(smoke, view, w, partialTick, light);
            clouds(smoke, view, w, partialTick, light, low, Layer.SMOKE);
            if (!w.plasma()) clouds(ball, view, w, partialTick, LightTexture.FULL_BRIGHT, low, Layer.FIRE);
            else {
                clouds(body, view, w, partialTick, LightTexture.FULL_BRIGHT, low, Layer.PLASMA);
                clouds(core, view, w, partialTick, LightTexture.FULL_BRIGHT, low, Layer.CORE);
            }
        }
        draw(buffers, BastionRenderTypes.smoothLit(SMOKE_SHEET), view, smoke, false); // dust and smoke together
        VertexConsumer dark = buffers.getBuffer(BastionRenderTypes.smoothLit(FRONT)); // soot under the fire: contrast on a bright floor by day
        for (Wave w : seen) front(dark, view, w, partialTick, 1.25, w.palette.scorched, 0.7f, false);
        VertexConsumer fire = buffers.getBuffer(BastionRenderTypes.smoothGlow(FRONT));
        for (Wave w : seen) {
            float heat = heat(w, partialTick);
            front(fire, view, w, partialTick, 1, heat > 0.6f ? mix(w.palette.main, w.palette.hot, (heat - 0.6f) / 0.4f) : mix(w.palette.dark, w.palette.main, heat / 0.6f), 1, true);
        }
        draw(buffers, BastionRenderTypes.smoothLit(FIRE_SHEET), view, ball, false);
        draw(buffers, BastionRenderTypes.smoothLit(PLASMA_BODY), view, body, false);
        draw(buffers, BastionRenderTypes.smoothGlow(PLASMA_CORE), view, core, true);
        VertexConsumer glow = buffers.getBuffer(BastionRenderTypes.smoothGlow(GLOW));
        for (Wave w : seen) {
            if (!low) jets(glow, view, w, partialTick);
            flash(glow, view, w, partialTick);
        }
    }

    /** The camera for one frame: where it is, its right and its up. */
    record View(Matrix4f pose, Vec3 cam, Vec3 right, Vec3 up, float[] grid) {
        static View of(PoseStack poseStack, Camera camera) {
            return new View(poseStack.last().pose(), camera.getPosition(), new Vec3(camera.getLeftVector()).reverse(), new Vec3(camera.getUpVector()), new float[13 * 13 * 4]);
        }
    }

    /** 1 as it bursts, 0 once the front is out. */
    private static float heat(Wave w, float partialTick) {
        return Mth.clamp(1 - (w.time(partialTick)) / (w.look.grow + w.look.fade), 0, 1);
    }

    /** Out hard and stopping short: most of the way in the first third. */
    private static double burst(double t) {
        double left = 1 - Mth.clamp(t, 0, 1);
        return 1 - left * left * left * left;
    }

    // --- fire and smoke -------------------------------------------------------------------------

    /** Clouds of gas thrown out of the blast, rising and swelling: burning on the inside for the first part of their life, smoke for all of it. */
    private static void clouds(List<Puff> puffs, View view, Wave w, float partialTick, int light, boolean low, Layer layer) {
        int count = low ? (w.clouds.size() + 1) / 2 : w.clouds.size();
        for (int i = 0; i < count; i++) {
            Cloud c = w.clouds.get(i);
            int segment = (int) ((Math.atan2(c.way.z, c.way.x) / (2 * Math.PI) + 1) * SEGMENTS); // floor() wraps it
            double flat = Math.sqrt(c.way.x * c.way.x + c.way.z * c.way.z);
            if (layer == Layer.PLASMA || layer == Layer.CORE) { // flung out, then drawing in a little as it tears apart
                float t = (w.time(partialTick)) / (c.life * 0.8f);
                if (t >= 1) continue;
                puff(puffs, view, w, w.at.add(c.way.scale(burst(t * 2.6))).add(0, 0.3 * c.rise * t, 0), under(w, segment, flat * burst(t * 2.6)), c.size * (0.35 + 0.65 * burst(t * 3.2)) * (1 - 0.12 * t),
                        c.tilt + (c.mirrored ? 0.6f : -0.6f) * t, c.mirrored, (float) Math.pow(t, 0.85) * (FRAMES - 1),
                        layer == Layer.CORE ? w.palette.hot : w.palette.main, layer == Layer.CORE ? i == 0 ? 0.8f : 0.45f : 0.95f, light);
                continue;
            }
            boolean fire = layer == Layer.FIRE;
            float t = (w.time(partialTick)) / c.life, frame = (float) Math.pow(t, 0.8) * (FRAMES - 1) * (fire ? 2 : 1); // the fire sheet covers the first half of the smoke's
            if (t >= 1 || fire && frame >= FRAMES - 1) continue;
            Vec3 at = w.at.add(c.way.scale(burst(t * 3.2))).add(0, c.rise * Math.pow(t, 0.8) * (w.plasma() ? 0.35 : 1), 0);
            double half = c.size * (0.35 + 0.65 * burst(t * 4) + 0.25 * t);
            float tilt = c.tilt + (c.mirrored ? 0.25f : -0.25f) * t;
            float fade = Mth.clamp((1 - t) * 3, 0, 1);
            double floor = under(w, segment, flat * burst(t * 3.2));
            if (w.plasma()) puff(puffs, view, w, at, floor, half * 0.9, tilt, c.mirrored, frame, mix(0, w.palette.main, 0.5f), 0.32f * fade * Math.min(1, t * 6), LightTexture.FULL_BRIGHT);
            else puff(puffs, view, w, at, floor, half, tilt, c.mirrored, frame, fire ? 0xFFFFFF : SMOKE, fire ? 0.95f : 0.94f * fade, light);
        }
    }

    /** Dust rolling out over the ground behind the front, thrown up and settling, in the ground's colour. */
    private static void dust(List<Puff> puffs, View view, Wave w, float partialTick, int light) {
        float t = (w.time(partialTick)) / Math.max(1, w.look.dust);
        if (t >= 1) return;
        float alpha = 0.62f * Mth.clamp((1 - t) * 1.5f, 0, 1) * Mth.clamp(t * 8, 0, 1);
        double up = 0.4 * w.look.height * Math.sin(Math.PI * Math.sqrt(t));
        for (Dust d : w.dust) {
            double out = w.radius * (0.25 + 0.85 * burst(t * 0.8)) * d.reach, half = d.size * (0.55 + 0.75 * burst(t * 0.7));
            double floor = under(w, (int) (d.angle / (2 * Math.PI) * SEGMENTS), out);
            puff(puffs, view, w, new Vec3(w.ground.x + Math.cos(d.angle) * out, floor + half * 0.3 + up * d.lift, w.ground.z + Math.sin(d.angle) * out),
                    floor, half, d.tilt, d.mirrored, 5 + 9 * t, w.earthColour, alpha, light);
        }
    }

    /** The height of the floor under a cloud. */
    private static double under(Wave w, int segment, double radius) {
        return w.ground == null ? Double.NEGATIVE_INFINITY : w.ground.y + floor(w, segment, radius);
    }

    private static void puff(List<Puff> puffs, View view, Wave w, Vec3 at, double floor, double half, float tilt, boolean mirrored, float frame, int rgb, float alpha, int light) {
        puffs.add(new Puff(w, at, floor, half, tilt, mirrored, Mth.clamp(frame, 0, FRAMES - 1), rgb, alpha, light, at.distanceToSqr(view.cam)));
    }

    /**
     * Whole clouds from far to near (the render type must not sort: it would shuffle their tiles), each between two frames of
     * its flipbook. Drawn over each other the two would let more through halfway than at either frame (a flicker), so the lower
     * one's share is raised to keep the whole at {@code alpha}, less so for the thin late frames. {@code glow} (additive) just
     * adds up. A cloud the camera stands in thins out instead of filling the screen.
     */
    private static void draw(MultiBufferSource buffers, RenderType type, View view, List<Puff> puffs, boolean glow) {
        if (puffs.isEmpty()) return;
        puffs.sort(Comparator.comparingDouble(Puff::far).reversed());
        VertexConsumer buffer = buffers.getBuffer(type);
        for (Puff p : puffs) {
            float alpha = p.alpha * (float) Mth.clamp((Math.sqrt(p.far) - 0.5) / p.half, 0.15, 1);
            int first = (int) p.frame;
            if (alpha < 0.02f) continue;
            if (p.wave.pace > 1) { // a crowd: the nearer frame alone, half the pixels to fill
                frame(buffer, view, p, Math.round(p.frame), alpha);
                continue;
            }
            float over = alpha * (p.frame - first);
            frame(buffer, view, p, first, glow ? alpha - over : (alpha - over) / (1 - over * (1 - p.frame / (FRAMES - 1))));
            if (over > 0.004f) frame(buffer, view, p, first + 1, over);
        }
    }

    private static void frame(VertexConsumer buffer, View view, Puff p, int frame, float alpha) {
        card(buffer, view, p.wave.face, p.wave.plane, p.at, p.floor, p.half, p.tilt, p.mirrored, 3, p.half * 0.5, p.rgb, alpha, p.light, frame % 4 / 4f, frame / 4 / 4f, 0.25f);
    }

    /**
     * A square facing the camera. Where it would cut into the floor or the wall it is split into {@code n} x {@code n} tiles and
     * faded out over {@code soft} blocks towards it, gone half a tile before it, so no hard line shows. A square lying along the
     * surface (seen from straight above) does not cut it and is not faded.
     */
    private static void card(VertexConsumer buffer, View view, Vec3 face, double plane, Vec3 at, double floor, double half, float tilt, boolean mirrored, int n, double soft,
                             int rgb, float alpha, int light, float u, float v, float size) {
        double cos = Math.cos(tilt), sin = Math.sin(tilt), margin = half / n, reach = half * 1.42 + soft + margin;
        Vec3 right = view.right.scale(cos).add(view.up.scale(sin)), up = view.up.scale(cos).subtract(view.right.scale(sin)), c = at.subtract(view.cam);
        double steep = Math.max(0.05, Math.hypot(right.y, up.y)), across = Math.max(0.05, Math.hypot(right.dot(face), up.dot(face)));
        boolean near = c.lengthSqr() < 48 * 48, wall = near && face != Vec3.ZERO && at.dot(face) - plane < reach * across, ground = near && at.y - floor < reach * steep; // too far off to see it
        if (!wall && !ground) n = 1;
        float[] grid = view.grid; // per corner: x, y, z, fade
        for (int a = 0, k = 0; a <= n; a++) {
            for (int b = 0; b <= n; b++, k += 4) {
                double r = (a * 2.0 / n - 1) * half, s = (b * 2.0 / n - 1) * half;
                double x = c.x + right.x * r + up.x * s, y = c.y + right.y * r + up.y * s, z = c.z + right.z * r + up.z * s;
                double left = ground ? ((y + view.cam.y - floor) / steep - margin) / soft : 1;
                if (wall) left = Math.min(left, (((x + view.cam.x) * face.x + (y + view.cam.y) * face.y + (z + view.cam.z) * face.z - plane) / across - margin) / soft);
                grid[k] = (float) x;
                grid[k + 1] = (float) y;
                grid[k + 2] = (float) z;
                grid[k + 3] = (float) Mth.clamp(left, 0, 1);
            }
        }
        int row = (n + 1) * 4;
        for (int a = 0; a < n; a++) {
            for (int b = 0; b < n; b++) {
                int k = a * row + b * 4;
                if (grid[k + 3] + grid[k + 7] + grid[k + row + 3] + grid[k + row + 7] <= 0) continue;
                for (int i = 0; i < 4; i++) { // (0,0) (0,1) (1,1) (1,0)
                    int da = i >> 1, db = (i + 1) >> 1 & 1, g = k + da * row + db * 4;
                    float x = (a + da) / (float) n, y = (b + db) / (float) n;
                    vertex(buffer, view.pose, grid[g], grid[g + 1], grid[g + 2], rgb, alpha * grid[g + 3], u + (mirrored ? 1 - x : x) * size, v + (1 - y) * size, light);
                }
            }
        }
    }

    // --- front, jets, flash ---------------------------------------------------------------------

    /** The front of flame: every part of the circle has its own reach and goes out at its own time, so it breaks into arcs instead of fading whole. */
    private static void front(VertexConsumer buffer, View view, Wave w, float partialTick, double width, int edge, float alpha, boolean fire) {
        float heat = heat(w, partialTick);
        if (heat <= 0 || w.ground == null || w.look == SPLIT) return;
        double out = w.radius * burst((w.time(partialTick)) / w.look.grow), trail = w.radius * (0.3 + 0.3 * heat) * width, lip = w.radius * 0.08;
        double high = w.radius * 0.3 * heat;
        int inside = mix(edge, w.palette.dark, 0.5f), step = w.look == PLASMA_SMALL || w.look == BOMBLET ? 2 : 1; // coarser shows corners
        float tiles = Math.max(1, Math.round(2 * Math.PI * w.radius / 8)) / (float) SEGMENTS; // the texture repeats about every 8 blocks, without a seam
        Vec3 c = w.ground.subtract(view.cam);
        for (int i = 0; i < SEGMENTS; i += step) {
            int j = i + step;
            float a = alpha * burning(w, i, heat), b = alpha * burning(w, j, heat);
            if (a <= 0 && b <= 0) continue;
            double ra = out * w.reach[i], rb = out * w.reach[j % SEGMENTS];
            float u = w.shift + i * tiles, v = w.shift + j * tiles;
            flat(buffer, view, c, w, i, Math.max(0, ra - trail), 0, inside, a, u, 0);
            flat(buffer, view, c, w, i, ra, 0, edge, a, u, 0.8f);
            flat(buffer, view, c, w, j, rb, 0, edge, b, v, 0.8f);
            flat(buffer, view, c, w, j, Math.max(0, rb - trail), 0, inside, b, v, 0);
            flat(buffer, view, c, w, i, ra, 0, edge, a, u, 0.8f);
            flat(buffer, view, c, w, i, ra + lip, 0, edge, a, u, 1);
            flat(buffer, view, c, w, j, rb + lip, 0, edge, b, v, 1);
            flat(buffer, view, c, w, j, rb, 0, edge, b, v, 0.8f);
            if (!fire) continue; // and flames standing up on it: from eye level the ring is a thin line
            flat(buffer, view, c, w, i, ra, 0, edge, a * 0.9f, u + 0.3f, 0.78f);
            flat(buffer, view, c, w, i, ra + lip * 1.5, high, edge, 0, u + 0.3f, 0.1f);
            flat(buffer, view, c, w, j, rb + lip * 1.5, high, edge, 0, v + 0.3f, 0.1f);
            flat(buffer, view, c, w, j, rb, 0, edge, b * 0.9f, v + 0.3f, 0.78f);
        }
    }

    /** How strongly the front still burns at a segment, 0..1. */
    private static float burning(Wave w, int segment, float heat) {
        float t = Mth.clamp((heat - (1 - w.hold[segment % SEGMENTS]) * 0.7f) * 2.4f, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static void flat(VertexConsumer buffer, View view, Vec3 c, Wave w, int segment, double radius, double height, int colour, float alpha, float u, float v) {
        double angle = segment * 2 * Math.PI / SEGMENTS;
        vertex(buffer, view.pose, c.add(Math.cos(angle) * radius, floor(w, segment, radius) + height, Math.sin(angle) * radius), colour, alpha, u, v, LightTexture.FULL_BRIGHT);
    }

    /** Jets of hot gas and splinters out of the middle: fast, then all but stopped, thinning out from behind. */
    private static void jets(VertexConsumer buffer, View view, Wave w, float partialTick) {
        float t = (w.time(partialTick)) / (w.look.grow + w.look.fade);
        if (t >= 1) return;
        Palette p = w.palette;
        int colour = t < 0.35f ? mix(p.hot, p.main, t / 0.35f) : mix(p.main, p.dark, (t - 0.35f) / 0.65f);
        for (Jet jet : w.jets) {
            Vec3 head = w.at.add(jet.direction.scale(jet.length * burst(t * 1.3))).subtract(view.cam), tail = w.at.add(jet.direction.scale(jet.length * 0.8 * t)).subtract(view.cam);
            Vec3 axis = head.subtract(tail), side = axis.cross(tail);
            if (axis.lengthSqr() < 1e-4 || side.lengthSqr() < 1e-8) continue;
            side = side.normalize().scale(jet.width);
            head = head.add(axis.scale(0.15)); // the glow fades towards its own ends
            tail = tail.subtract(axis.scale(0.15));
            float alpha = 1 - t * t;
            vertex(buffer, view.pose, tail.add(side), colour, alpha, 0, 0, LightTexture.FULL_BRIGHT);
            vertex(buffer, view.pose, tail.subtract(side), colour, alpha, 0, 1, LightTexture.FULL_BRIGHT);
            vertex(buffer, view.pose, head.subtract(side), colour, alpha, 1, 1, LightTexture.FULL_BRIGHT);
            vertex(buffer, view.pose, head.add(side), colour, alpha, 1, 0, LightTexture.FULL_BRIGHT);
        }
    }

    /** The first instant: a white-hot flash in a wide warm halo. */
    private static void flash(VertexConsumer buffer, View view, Wave w, float partialTick) {
        float t = (w.time(partialTick)) / (w.look.grow + 3);
        if (t >= 1 || w.size <= 0) return;
        Vec3 c = w.at.add(0, w.size * 0.15, 0);
        glow(buffer, view, w, c, w.size * (1 + 0.5 * burst(t)), mix(w.palette.hot, w.palette.main, t), 0.95f * (1 - t) * (1 - t));
        glow(buffer, view, w, c, w.size * 2.4, w.palette.main, 0.4f * (1 - t));
    }

    private static void glow(VertexConsumer buffer, View view, Wave w, Vec3 at, double half, int colour, float alpha) {
        card(buffer, view, w.face, w.plane, at, w.ground == null ? Double.NEGATIVE_INFINITY : w.ground.y, half, 0, false, w.look == BOMBLET || w.look == PLASMA_SMALL ? 6 : 12, half * 0.12,
                colour, alpha, LightTexture.FULL_BRIGHT, 0, 0, 1);
    }

    /**
     * One cloud of a flipbook sheet for the burning ground and the fire tornado: between two frames, soft where it meets the
     * {@code floor}, thinner when the camera stands in it. {@code coarse}: the nearer frame alone, half the pixels to
     * fill (many at once). The caller draws from far to near.
     */
    static void cloud(VertexConsumer buffer, View view, Vec3 at, double floor, double half, float tilt, boolean mirrored, float frame, int rgb, float alpha, int light, boolean coarse) {
        alpha *= (float) Mth.clamp((Math.sqrt(at.distanceToSqr(view.cam)) - 0.5) / half, 0.15, 1);
        if (alpha < 0.02f) return;
        frame = Mth.clamp(coarse ? Math.round(frame) : frame, 0, FRAMES - 1);
        int first = (int) frame;
        float over = alpha * (frame - first);
        card(buffer, view, Vec3.ZERO, 0, at, floor, half, tilt, mirrored, 3, half * 0.5, rgb, (alpha - over) / (1 - over * (1 - frame / (FRAMES - 1))), light, first % 4 / 4f, first / 4 / 4f, 0.25f);
        if (over > 0.004f) card(buffer, view, Vec3.ZERO, 0, at, floor, half, tilt, mirrored, 3, half * 0.5, rgb, over, light, (first + 1) % 4 / 4f, (first + 1) / 4 / 4f, 0.25f);
    }

    /** The round glow with no edge, {@code half} blocks across, fading into the {@code floor}. */
    static void halo(VertexConsumer buffer, View view, Vec3 at, double floor, double half, int rgb, float alpha) {
        card(buffer, view, Vec3.ZERO, 0, at, floor, half, 0, false, 8, half * 0.12, rgb, alpha, LightTexture.FULL_BRIGHT, 0, 0, 1);
    }

    /** In the format of BastionRenderTypes.smoothLit and smoothGlow. */
    static void vertex(VertexConsumer buffer, Matrix4f pose, Vec3 p, int rgb, float alpha, float u, float v, int light) {
        vertex(buffer, pose, (float) p.x, (float) p.y, (float) p.z, rgb, alpha, u, v, light);
    }

    /** All of it in one call: the buffer's fast path for this format, several times cheaper than element by element. */
    private static void vertex(VertexConsumer buffer, Matrix4f m, float x, float y, float z, int rgb, float alpha, float u, float v, int light) {
        buffer.vertex(m.m00() * x + m.m10() * y + m.m20() * z + m.m30(), m.m01() * x + m.m11() * y + m.m21() * z + m.m31(), m.m02() * x + m.m12() * y + m.m22() * z + m.m32(),
                (rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, alpha, u, v, OverlayTexture.NO_OVERLAY, light, 0, 1, 0);
    }

    static int mix(int from, int to, float t) {
        t = Mth.clamp(t, 0, 1);
        int r = Math.round(Mth.lerp(t, from >> 16 & 255, to >> 16 & 255)), g = Math.round(Mth.lerp(t, from >> 8 & 255, to >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(t, from & 255, to & 255));
    }
}
