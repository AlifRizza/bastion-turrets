package dev.bastion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bastion.Bastion;
import dev.bastion.client.render.BastionRenderTypes;
import dev.bastion.client.vfx.DynamicLightManager;
import dev.bastion.client.vfx.VfxManager;
import dev.bastion.client.vfx.VfxParams;
import dev.bastion.client.vfx.VfxPresets;
import dev.bastion.config.BastionClientConfig;
import dev.bastion.network.StormSync;
import dev.bastion.network.TurretImpactEvent;
import dev.bastion.registry.BastionSounds;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The Cataclysm Firestorm's tornado on the client (server: Firestorm; its trail: MortarEffects). A funnel eight blocks high,
 * narrow at the foot and open at the top, never the Supernova's hanging ball: a wall of flame streaks that climb as they go
 * round (gen_textures.py storm_wall), a yellow-white core, ribbons of fire wound round it, rolling clouds that rise as fire and
 * leave as black smoke, embers, and a skirt of dust in the ground's colour as wide as it hurts. Its top trails behind its
 * foot, so it bends the way it walks. StormSync gives its place every few ticks; it glides between them.
 */
public final class FirestormEffects {
    private static final ResourceLocation FIRE_WALL = Bastion.id("textures/vfx/storm_fire.png"), SMOKE_WALL = Bastion.id("textures/vfx/storm_smoke.png"),
            FIRE = Bastion.id("textures/vfx/blast_fire.png"), SMOKE = Bastion.id("textures/vfx/blast_smoke.png"), GLOW = Bastion.id("textures/vfx/blast_glow.png"),
            FRONT = Bastion.id("textures/vfx/blast_front.png");
    private static final int EARTH = 0x5A4632, JOINTS = 7, ROWS = 20, SIDES = 36, CLOUDS = 52, SKIRT = 20, EMBERS = 60, RIBBONS = 6;
    private static final double HEIGHT = 9.6;
    /** Ticks it takes to rise out of the blast and to come apart. */
    private static final float GROW = 12, FADE = 16;
    private static final Map<Integer, Storm> STORMS = new HashMap<>();

    private static final class Storm {
        final int id, seed;
        final float radius;
        /** Its spine from the foot (0) to the top, now and a tick ago. */
        final Vec3[] spine = new Vec3[JOINTS], last = new Vec3[JOINTS];
        Vec3 synced, speed = Vec3.ZERO;
        int age, sinceSync, left, earth = EARTH;
        final Set<Integer> thrown = new HashSet<>();

        Storm(int id, Vec3 at, float radius, int left) {
            this.id = id;
            this.seed = id * 7919;
            this.radius = radius;
            this.left = left;
            this.synced = at;
            for (int i = 0; i < JOINTS; i++) spine[i] = last[i] = at;
        }

        float strength(float partialTick) {
            return Mth.clamp(Math.min((age + partialTick) / GROW, (left - partialTick) / FADE), 0, 1);
        }
    }

    /** One cloud as drawn this frame. */
    private record Cloud(Vec3 at, double floor, double half, float tilt, boolean mirrored, float frame, int rgb, float alpha, int light, boolean fire, double far) {
    }

    private FirestormEffects() {
    }

    /** Reads its pictures once a world is there, not in the middle of the first storm (a stutter). */
    public static void preload() {
        for (ResourceLocation picture : List.of(FIRE_WALL, SMOKE_WALL, FIRE, SMOKE, GLOW, FRONT)) Minecraft.getInstance().getTextureManager().getTexture(picture);
    }

    // --- its life -------------------------------------------------------------------------------

    public static void blast(ClientLevel level, TurretImpactEvent event) {
        Vec3 at = event.pos();
        BlastWaves.start(level, TurretImpactEvent.JAVELIN_BLAST, at, new Vec3(0, 1, 0), 3.5 * event.scale(), 3.5 * event.scale());
        VfxManager.play(VfxPresets.FIRESTORM_BURST, at, new Vec3(0, 1, 0), VfxParams.of().color(0xFFFF8F3A).seed(at.hashCode()));
        level.playLocalSound(at.x, at.y, at.z, BastionSounds.FIRESTORM_BURST.get(), SoundSource.HOSTILE, 4f, 0.95f + level.random.nextFloat() * 0.1f, false);
    }

    public static void sync(StormSync message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        Storm storm = STORMS.get(message.id());
        if (storm == null) {
            if (message.ticksLeft() <= 0) return;
            storm = new Storm(message.id(), message.at(), message.radius(), message.ticksLeft());
            STORMS.put(message.id(), storm);
            Minecraft.getInstance().getSoundManager().play(new Roar(storm));
            return;
        }
        storm.speed = storm.sinceSync == 0 ? storm.speed : message.at().subtract(storm.synced).scale(1.0 / Math.max(1, storm.sinceSync));
        storm.synced = message.at();
        storm.sinceSync = 0;
        storm.left = message.ticksLeft();
    }

    public static void tick(ClientLevel level) {
        STORMS.values().removeIf(storm -> {
            storm.age++;
            storm.sinceSync++;
            System.arraycopy(storm.spine, 0, storm.last, 0, JOINTS);
            // On along its way between two packets, but not for long: a lost one must not send it off.
            Vec3 goal = storm.synced.add(storm.speed.scale(Math.min(storm.sinceSync, 5)));
            storm.spine[0] = storm.spine[0].lerp(goal, 0.5);
            for (int i = 1; i < JOINTS; i++) storm.spine[i] = storm.spine[i].lerp(storm.spine[i - 1], 0.42);
            if (storm.age % 5 == 1) storm.earth = earth(level, storm.spine[0]);
            float on = storm.strength(0);
            DynamicLightManager.add(storm, storm.spine[0].add(0, 2, 0), Math.round(15 * on), 2);
            thrown(level, storm);
            return --storm.left <= 0;
        });
    }

    /** A gust for everyone it sweeps up, once each: mobs near it that shoot upwards. */
    private static void thrown(ClientLevel level, Storm storm) {
        Vec3 at = storm.spine[0];
        for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(storm.radius, 3, storm.radius))) {
            if (mob.getY() - mob.yo < 0.16 || !storm.thrown.add(mob.getId())) continue;
            level.playLocalSound(mob.getX(), mob.getY(), mob.getZ(), BastionSounds.FIRESTORM_THROW.get(), SoundSource.HOSTILE, 0.9f, 0.9f + level.random.nextFloat() * 0.25f, false);
            break; // one a tick is plenty
        }
    }

    private static int earth(ClientLevel level, Vec3 at) {
        BlockHitResult down = level.clip(new ClipContext(at.add(0, 0.6, 0), at.add(0, -1.5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, null));
        if (down.getType() == HitResult.Type.MISS) return EARTH;
        MapColor colour = level.getBlockState(down.getBlockPos()).getMapColor(level, down.getBlockPos());
        return colour == MapColor.NONE ? EARTH : BlastWaves.mix((colour == MapColor.GRASS ? MapColor.DIRT : colour).col, EARTH, 0.35f);
    }

    public static void clear() {
        STORMS.clear();
    }

    /** The roar that walks with it. */
    private static final class Roar extends AbstractTickableSoundInstance {
        private final Storm storm;

        Roar(Storm storm) {
            super(BastionSounds.FIRESTORM_ROAR.get(), SoundSource.HOSTILE, SoundInstance.createUnseededRandom());
            this.storm = storm;
            this.looping = true;
            this.volume = 0.01f;
            place();
        }

        private void place() {
            x = storm.spine[0].x;
            y = storm.spine[0].y + 2;
            z = storm.spine[0].z;
        }

        @Override
        public void tick() {
            if (STORMS.get(storm.id) != storm) {
                stop();
                return;
            }
            place();
            volume = 2.6f * storm.strength(0);
            pitch = 0.92f + 0.10f * storm.strength(0) + 0.03f * Mth.sin(storm.age * 0.13f);
        }
    }

    // --- drawing --------------------------------------------------------------------------------

    /** What of a storm stays the same through one frame. */
    private record Shape(Storm storm, Vec3[] spine, float time, float on, double height, BlastWaves.View view) {
        /** Its axis at {@code s} (0 the foot, 1 the top): the spine, and a slow sway that grows upwards. */
        Vec3 axis(double s) {
            double at = Mth.clamp(s, 0, 1) * (JOINTS - 1);
            int i = Math.min((int) at, JOINTS - 2);
            Vec3 on = spine[i].lerp(spine[i + 1], at - i);
            double sway = 0.55 * s * s + 0.12 * s;
            return new Vec3(on.x + sway * Math.sin(time * 0.10 + s * 2.6 + storm.seed), spine[0].y + s * height, on.z + sway * Math.cos(time * 0.083 + s * 2.1 + storm.seed));
        }

        /** How wide the funnel is there. */
        double wide(double s) {
            return storm.radius * (0.30 + 0.24 * s + 0.86 * Math.pow(Math.max(0, s), 1.7)) * (0.55 + 0.45 * on) * (1 + 0.05 * Math.sin(time * 0.31 + s * 9));
        }

        /** Coming apart it thins from the foot up. */
        float solid(double s) {
            return storm.left < FADE ? Mth.clamp((float) (on * 1.8 - (1 - s) * 0.8), 0, 1) : Math.min(1, on * 1.4f);
        }
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick, ClientLevel level) {
        if (STORMS.isEmpty()) return;
        BlastWaves.View view = BlastWaves.View.of(poseStack, camera);
        boolean low = VfxManager.quality() == BastionClientConfig.VfxQuality.LOW; // half the clouds, no dust, no embers
        List<Shape> shapes = new ArrayList<>();
        for (Storm storm : STORMS.values()) {
            float on = storm.strength(partialTick);
            if (on <= 0.01f) continue;
            Vec3[] spine = new Vec3[JOINTS];
            for (int i = 0; i < JOINTS; i++) spine[i] = storm.last[i].lerp(storm.spine[i], partialTick);
            float rise = 1 - (1 - on) * (1 - on);
            shapes.add(new Shape(storm, spine, storm.age + partialTick, on, HEIGHT * (storm.left < FADE ? 1 : rise), view));
        }
        shapes.sort(Comparator.comparingDouble((Shape s) -> s.spine[0].distanceToSqr(view.cam())).reversed());
        boolean many = shapes.size() > 2; // several at once: fewer, bigger clouds at half the cost each
        for (Shape shape : shapes) {
            Storm storm = shape.storm;
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(shape.spine[0].add(0, 1, 0)));
            double axis = shape.axis(0.5).distanceToSqr(view.cam());
            List<Cloud> clouds = clouds(shape, light, low, many);
            VertexConsumer glow = buffers.getBuffer(BastionRenderTypes.smoothGlow(GLOW));
            BlastWaves.halo(glow, view, shape.spine[0].add(0, 0.7, 0), shape.spine[0].y, storm.radius * 2.1, 0xFF6A1C, 0.55f * shape.on);
            draw(buffers, view, clouds, axis, false, many);
            wall(buffers.getBuffer(BastionRenderTypes.smoothLit(SMOKE_WALL)), shape, 1.10, 0x1E1814, 0.62f, 0.017f, 0.012f, light, 0);
            wall(buffers.getBuffer(BastionRenderTypes.smoothLit(FIRE_WALL)), shape, 1.0, 0xFFFFFF, 0.92f, 0.030f, 0.030f, LightTexture.FULL_BRIGHT, 1);
            VertexConsumer core = buffers.getBuffer(BastionRenderTypes.smoothGlow(FIRE_WALL));
            wall(core, shape, 0.62, 0xFFD9A0, 0.85f, 0.047f, 0.052f, LightTexture.FULL_BRIGHT, 2);
            wall(core, shape, 0.30, 0xFFF3D8, 0.95f, 0.070f, 0.080f, LightTexture.FULL_BRIGHT, 2);
            VertexConsumer front = buffers.getBuffer(BastionRenderTypes.smoothGlow(FRONT));
            ribbons(front, shape);
            edge(front, shape);
            draw(buffers, view, clouds, axis, true, many);
            if (!low) embers(buffers.getBuffer(BastionRenderTypes.smoothGlow(GLOW)), shape);
        }
    }

    /**
     * One wall of the funnel. Where it is seen edge on it fades, so its outline is soft and it looks like gas, not like a tube.
     * {@code kind} 0: smoke, thicker towards the top; 1: fire; 2: the core, gone in the upper half.
     */
    private static void wall(VertexConsumer buffer, Shape shape, double width, int rgb, float alpha, float spin, float climb, int light, int kind) {
        Vec3 cam = shape.view.cam();
        float[] fade = new float[ROWS + 1];
        Vec3[] axis = new Vec3[ROWS + 1];
        double[] wide = new double[ROWS + 1];
        for (int j = 0; j <= ROWS; j++) {
            double s = j / (double) ROWS;
            axis[j] = shape.axis(s).subtract(cam);
            wide[j] = shape.wide(s) * width;
            float foot = Mth.clamp((float) s * 9, 0, 1), top = Mth.clamp((float) (1 - s) * (kind == 0 ? 3 : 2.4f), 0, 1);
            float body = kind == 0 ? (float) (0.25 + 0.75 * s) : kind == 1 ? (float) (1 - 0.35 * s) : Mth.clamp((float) (1.25 - 1.7 * s), 0, 1);
            fade[j] = alpha * shape.solid(s) * foot * top * top * (3 - 2 * top) * body;
        }
        float turn = shape.time * spin + kind * 0.37f, up = shape.time * climb;
        for (int j = 0; j < ROWS; j++) {
            for (int i = 0; i < SIDES; i++) {
                for (int k = 0; k < 4; k++) { // (j,i) (j,i+1) (j+1,i+1) (j+1,i)
                    int row = j + (k >> 1), side = i + (k + 1 >> 1 & 1);
                    double angle = side % SIDES * 2 * Math.PI / SIDES, x = Math.cos(angle), z = Math.sin(angle);
                    Vec3 a = axis[row];
                    double away = Math.sqrt(a.x * a.x + a.z * a.z), facing = away < 1e-3 ? 1 : Math.abs(a.x * x + a.z * z) / away;
                    float soft = Mth.clamp((float) facing * 2.1f, 0, 1);
                    // Inside it (the camera swept over) it thins out, or it would fill the screen.
                    float near = (float) Mth.clamp((away - wide[row] * 0.7) / 1.5 + Math.abs(a.y) * 0.05, 0.25, 1);
                    // Whole turns of the picture round it: the streaks lean as they climb. They run the way it whirls, upwards.
                    BlastWaves.vertex(buffer, shape.view.pose(), a.add(x * wide[row], 0, z * wide[row]), rgb, fade[row] * soft * soft * (3 - 2 * soft) * near,
                            side / (float) SIDES * (kind == 2 ? 2 : 1) - turn, row * 1.1f / ROWS - up, light);
                }
            }
        }
    }

    /** Ribbons of fire wound round the outside, thrown off a little further by every gust. */
    private static void ribbons(VertexConsumer buffer, Shape shape) {
        Vec3 cam = shape.view.cam();
        int steps = 30;
        for (int r = 0; r < RIBBONS; r++) {
            float phase = (shape.time * 0.016f + r / (float) RIBBONS) % 1; // each rises through it and starts anew at the foot
            double from = -0.15 + 0.75 * phase, length = 0.42 + 0.1 * (r % 3);
            float life = Mth.clamp(Math.min(phase * 6, (1 - phase) * 3), 0, 1) * shape.on;
            Vec3 lastLow = null, lastHigh = null;
            float lastAlpha = 0;
            for (int i = 0; i <= steps; i++) {
                double t = i / (double) steps, s = from + length * t;
                double angle = r * 2 * Math.PI / RIBBONS * 1.7 + s * 8.5 + shape.time * 0.42, out = shape.wide(s) * (1.06 + 0.14 * Math.sin(r + shape.time * 0.13)) + 0.06;
                Vec3 at = shape.axis(s).add(Math.cos(angle) * out, 0, Math.sin(angle) * out).subtract(cam);
                double half = (0.12 + 0.30 * Math.max(0, s)) * Math.sin(Math.PI * t);
                Vec3 lower = at.add(0, -half, 0), upper = at.add(Math.cos(angle) * half * 0.35, half, Math.sin(angle) * half * 0.35);
                float alpha = s < 0 || s > 1 ? 0 : life * (float) Math.sin(Math.PI * t) * shape.solid(s);
                if (i > 0) {
                    float u0 = (i - 1) / (float) steps * 0.6f + r * 0.23f - shape.time * 0.01f, u1 = i / (float) steps * 0.6f + r * 0.23f - shape.time * 0.01f;
                    BlastWaves.vertex(buffer, shape.view.pose(), lastLow, 0xFF7A1E, lastAlpha, u0, 0.25f, LightTexture.FULL_BRIGHT);
                    BlastWaves.vertex(buffer, shape.view.pose(), lastHigh, 0xFFE0A0, lastAlpha, u0, 0.95f, LightTexture.FULL_BRIGHT);
                    BlastWaves.vertex(buffer, shape.view.pose(), upper, 0xFFE0A0, alpha, u1, 0.95f, LightTexture.FULL_BRIGHT);
                    BlastWaves.vertex(buffer, shape.view.pose(), lower, 0xFF7A1E, alpha, u1, 0.25f, LightTexture.FULL_BRIGHT);
                }
                lastLow = lower;
                lastHigh = upper;
                lastAlpha = alpha;
            }
        }
    }

    /** Fire racing round on the ground, as wide as it hurts. */
    private static void edge(VertexConsumer buffer, Shape shape) {
        Vec3 c = shape.spine[0].subtract(shape.view.cam()).add(0, 0.06, 0);
        double out = shape.storm.radius * shape.on;
        int segments = 40;
        for (int i = 0; i < segments; i++) {
            for (int k = 0; k < 4; k++) {
                int s = i + (k >> 1);
                boolean far = k == 1 || k == 2;
                double angle = s * 2 * Math.PI / segments, r = far ? out * 1.03 : out * 0.62;
                float gust = 0.55f + 0.45f * Mth.sin((float) (3 * angle - shape.time * 0.5)); // three arms of it, not a drawn circle
                BlastWaves.vertex(buffer, shape.view.pose(), c.add(Math.cos(angle) * r, 0, Math.sin(angle) * r), far ? 0xFF9A3C : 0xC03A08, 0.75f * shape.on * gust,
                        s * 3f / segments - shape.time * 0.035f, far ? 0.90f : 0.15f, LightTexture.FULL_BRIGHT);
            }
        }
    }

    /** Rolling clouds carried up round it: fire below, smoke above and out over the top; and the dust at its foot. */
    private static List<Cloud> clouds(Shape shape, int light, boolean low, boolean many) {
        List<Cloud> out = new ArrayList<>();
        Storm storm = shape.storm;
        Vec3 cam = shape.view.cam();
        double floor = shape.spine[0].y;
        for (int i = 0; i < CLOUDS; i += low || many ? 2 : 1) {
            float share = hash(storm.seed + i * 31), life = (shape.time / 34 + i / (float) CLOUDS) % 1; // it takes 34 ticks to the top
            double s = 1.12 * Math.pow(life, 0.85), angle = share * 6.283 + life * 9 + shape.time * 0.12;
            double off = shape.wide(s) * (0.72 + 0.35 * hash(storm.seed + i * 57)) + (s > 0.85 ? (s - 0.85) * 3 : 0);
            Vec3 at = shape.axis(Math.min(s, 1)).add(Math.cos(angle) * off, s > 1 ? (s - 1) * shape.height : 0, Math.sin(angle) * off);
            double half = (0.50 + 1.15 * s) * (0.8 + 0.5 * share) * (0.6 + 0.4 * shape.on) * (many ? 1.2 : 1);
            float in = Mth.clamp(life * 7, 0, 1), away = Mth.clamp((1 - life) * 3.2f, 0, 1), solid = shape.solid(s);
            float tilt = (float) (share * 6 + life * 2.5), far = (float) at.distanceToSqr(cam);
            out.add(new Cloud(at, floor, half * 1.08, tilt, i % 2 == 0, 3 + 9 * life, 0x3A322D, 0.72f * in * away * solid * Mth.clamp((float) s * 2.2f - 0.25f, 0, 1), light, false, far));
            if (s < 0.80) out.add(new Cloud(at, floor, half, tilt, i % 2 == 0, 4 + 10 * life, 0xFFFFFF, 0.88f * in * Mth.clamp((float) (0.80 - s) * 5, 0, 1) * solid, LightTexture.FULL_BRIGHT, true, far - 0.01));
        }
        if (low) return out;
        for (int i = 0; i < SKIRT; i++) {
            float share = hash(storm.seed + i * 13 + 5), life = (shape.time / 18 + share) % 1;
            double angle = i * 2 * Math.PI / SKIRT + shape.time * 0.16 + life, off = storm.radius * (0.62 + 0.55 * life);
            Vec3 at = shape.spine[0].add(Math.cos(angle) * off, 0.18 + 0.75 * life, Math.sin(angle) * off);
            out.add(new Cloud(at, floor, 0.45 + 0.55 * life, share * 6, i % 2 == 0, 4 + 9 * life, storm.earth, 0.66f * Mth.clamp(life * 6, 0, 1) * (1 - life) * 1.6f * shape.on, light, false, at.distanceToSqr(cam)));
        }
        return out;
    }

    /** The clouds behind the funnel, or ({@code front}) those before it, from far to near; smoke and fire each in their own order. */
    private static void draw(MultiBufferSource buffers, BlastWaves.View view, List<Cloud> clouds, double axis, boolean front, boolean coarse) {
        List<Cloud> now = clouds.stream().filter(c -> c.far < axis == front && c.alpha > 0.02f).sorted(Comparator.comparingDouble(Cloud::far).reversed()).toList();
        for (boolean fire : new boolean[]{false, true}) {
            VertexConsumer buffer = null;
            for (Cloud c : now) {
                if (c.fire != fire) continue;
                if (buffer == null) buffer = buffers.getBuffer(BastionRenderTypes.smoothLit(fire ? FIRE : SMOKE));
                BlastWaves.cloud(buffer, view, c.at, c.floor, c.half, c.tilt, c.mirrored, c.frame, c.rgb, Math.min(1, c.alpha), c.light, coarse);
            }
        }
    }

    /** Sparks flung round and up, drawn out along their way. */
    private static void embers(VertexConsumer buffer, Shape shape) {
        for (int i = 0; i < EMBERS; i++) {
            float share = hash(shape.storm.seed + i * 17 + 3), life = (shape.time / (22 + 20 * share) + hash(i * 91 + 7)) % 1;
            Vec3 head = ember(shape, i, share, life), tail = ember(shape, i, share, life - 0.035f);
            Vec3 along = head.subtract(tail), side = along.cross(tail);
            if (side.lengthSqr() < 1e-8) continue;
            side = side.normalize().scale(0.035 + 0.035 * share);
            float alpha = shape.on * Mth.clamp(Math.min(life * 8, (1 - life) * 2.5f), 0, 1);
            int rgb = BlastWaves.mix(0xFFE2A8, 0xFF5A14, life);
            BlastWaves.vertex(buffer, shape.view.pose(), tail.add(side), rgb, alpha, 0, 0, LightTexture.FULL_BRIGHT);
            BlastWaves.vertex(buffer, shape.view.pose(), tail.subtract(side), rgb, alpha, 0, 1, LightTexture.FULL_BRIGHT);
            BlastWaves.vertex(buffer, shape.view.pose(), head.subtract(side), rgb, alpha, 1, 1, LightTexture.FULL_BRIGHT);
            BlastWaves.vertex(buffer, shape.view.pose(), head.add(side), rgb, alpha, 1, 0, LightTexture.FULL_BRIGHT);
        }
    }

    private static Vec3 ember(Shape shape, int i, float share, float life) {
        double s = 1.15 * Math.max(0, life), angle = i * 2.4 + life * (7 + 5 * share) + shape.time * 0.1, off = shape.wide(Math.min(s, 1)) * (1.05 + 0.5 * share) + 0.15 + 0.8 * life * share;
        return shape.axis(Math.min(s, 1)).add(Math.cos(angle) * off, s > 1 ? (s - 1) * shape.height : 0, Math.sin(angle) * off).subtract(shape.view.cam());
    }

    /** 0..1, the same for the same number. */
    private static float hash(int n) {
        n = (n << 13) ^ n;
        return ((n * (n * n * 15731 + 789221) + 1376312589) & 0x7FFFFFFF) / (float) 0x7FFFFFFF;
    }
}
