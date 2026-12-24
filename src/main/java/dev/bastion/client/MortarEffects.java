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
import dev.bastion.registry.BastionSounds;
import dev.bastion.turret.targeting.LineOfSight;
import dev.bastion.weapon.FirePatches;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Burning ground on the client (the server burns whoever stands in it, FirePatches): the Mortars' fires and the trail of a
 * Cataclysm Firestorm. Round and smooth (user 2026-12-24: as good as the rocket blasts, the Thunderhead and plasma), and as
 * wide as it burns: fire runs outwards from where the shell burst over ground that chars, small embers
 * glowing here and there (user: no cracks, it is no magma); knee-high tongues (they must not hide the mobs) of rolling flame stand all over it (a ray-marched flipbook that loops, tools/gen_textures.py
 * flame_sheet, neighbouring frames cross-faded), low ones close together mark its edge, thin smoke and embers rise. It dies
 * from the edge inwards and leaves the ground charred. One FIRE_PATCH event starts it; nothing else is synced.
 */
public final class MortarEffects {
    private static final ResourceLocation FLAME = Bastion.id("textures/vfx/flame_tongue.png"), CHAR = Bastion.id("textures/vfx/fire_char.png"),
            EMBERS = Bastion.id("textures/vfx/fire_embers.png"), SMOKE = Bastion.id("textures/vfx/blast_smoke.png");
    /** Ticks its charred ground takes to fade after the fire is out: a Mortar's, a storm's trail's. */
    private static final int COOL = 200, TRAIL_COOL = 60;
    private static final int FIRE = 0xFFFF8F3A, MAX_PATCHES = 192, SEGMENTS = 32, RINGS = 3, FRAMES = 16;
    /** Ticks the fire takes from the middle to its edge, a tongue to stand up. */
    private static final float SPREAD = 9, RISE = 7;
    /** Ticks a tongue's flipbook takes for one loop. */
    private static final float LOOP = 19;
    /** With more tongues than MANY in sight the far ones are drawn at half the cost; every CROWD of them thins them out further. */
    private static final int MANY = 350, CROWD = 700;
    /** The char texture's rim lies at 1 / this of its half width. */
    private static final float CHAR_SCALE = 1.1f;
    private static final List<Patch> PATCHES = new ArrayList<>();

    /** One tongue: where it stands, its share of the radius, size, phase, mirrored or not. */
    private record Tongue(Vec3 at, float out, float width, float height, float phase, boolean mirrored) {
    }

    /** One tongue as drawn this frame. */
    private record Lit(Tongue tongue, float strength, double far) {
    }

    private static final class Patch {
        final Vec3 center;
        final float radius;
        final int ticks, seed;
        final boolean trail;
        final List<Tongue> tongues = new ArrayList<>();
        /** Height of the floor over the middle's, ring by ring (the middle itself is 0). */
        final float[][] floor = new float[RINGS][SEGMENTS + 1];
        /** How far out (share of the radius) the picture reaches there: a wall stops it. */
        final float[][] far = new float[RINGS][SEGMENTS + 1];
        int age;

        Patch(ClientLevel level, Vec3 center, float radius, int ticks, boolean trail) {
            this.center = center;
            this.radius = radius;
            this.ticks = ticks;
            this.trail = trail;
            this.seed = center.hashCode();
            for (int ring = 0; ring < RINGS; ring++) {
                double out = radius * (ring + 1) / RINGS;
                for (int i = 0; i < SEGMENTS; i++) {
                    double turn = i * 2 * Math.PI / SEGMENTS, y = floor(level, center, center.add(Math.cos(turn) * out, 0, Math.sin(turn) * out));
                    floor[ring][i] = Double.isNaN(y) ? ring == 0 ? 0 : floor[ring - 1][i] : (float) (y - center.y);
                    far[ring][i] = Double.isNaN(y) || ring > 0 && far[ring - 1][i] < ring / (float) RINGS - 0.01f ? ring == 0 ? 0.1f : far[ring - 1][i] : (ring + 1) / (float) RINGS;
                }
                floor[ring][SEGMENTS] = floor[ring][0];
                far[ring][SEGMENTS] = far[ring][0];
            }
            RandomSource random = RandomSource.create(seed);
            int count = Math.round(radius * radius * (trail ? 7f : 11f)), edge = trail ? 0 : Math.round(radius * 9);
            double turn = random.nextDouble() * 2 * Math.PI;
            for (int i = 0; i < count + edge; i++) { // a sunflower, nudged: no gaps and no rows; then low ones close together along the edge
                boolean rim = i >= count;
                float out = rim ? 0.97f : (float) Math.sqrt((i + 0.5) / count);
                double a = rim ? turn + (i - count + 0.4 * random.nextDouble()) * 2 * Math.PI / edge : turn + i * 2.399963 + (random.nextDouble() - 0.5) * 0.5, r = rim ? (0.94 + 0.05 * random.nextDouble()) * radius : Math.min(0.97, out + (random.nextDouble() - 0.5) * 0.12) * radius;
                Vec3 at = center.add(Math.cos(a) * r, 0, Math.sin(a) * r);
                double y = floor(level, center, at);
                if (Double.isNaN(y)) continue; // over an edge: nothing there to burn on
                float size = (0.72f + 0.5f * random.nextFloat()) * (1 - 0.34f * out * out) * (trail ? 0.85f : 1);
                boolean broad = rim || i % 5 < 2; // low and wide ones between the tall ones close the gaps: a bed of fire, not a row of candles
                tongues.add(new Tongue(new Vec3(at.x, y, at.z), out, (broad ? 1.25f : 0.8f) * size, (broad ? 0.5f : 0.85f) * size * (0.85f + 0.4f * random.nextFloat()), random.nextFloat(), random.nextBoolean()));
            }
        }

        /** 0..1 at {@code out} of the radius: it gets there with the fire, and the edge goes out first. */
        float strength(float out, float partialTick) {
            float age = this.age + partialTick, in = (age - out * SPREAD) / RISE, left = (ticks - age) / (ticks * FirePatches.OUT) - 0.75f * out;
            return smooth(Math.min(in, Math.min(1, left / 0.25f)));
        }
    }

    private MortarEffects() {
    }

    /** Reads its pictures once a world is there, not in the middle of the first fire (a stutter). */
    public static void preload() {
        for (ResourceLocation picture : List.of(FLAME, CHAR, EMBERS, SMOKE)) Minecraft.getInstance().getTextureManager().getTexture(picture);
    }

    private static float smooth(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** The floor within a step of {@code at}'s height, NaN when there is none or a wall stands between it and the {@code middle}. */
    private static double floor(ClientLevel level, Vec3 middle, Vec3 at) {
        BlockHitResult hit = level.clip(new ClipContext(at.add(0, 1.1, 0), at.add(0, -1.3, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
        return hit.getType() == HitResult.Type.MISS || hit.isInside() || !LineOfSight.clear(level, middle.add(0, FirePatches.OVER, 0), hit.getLocation().add(0, 0.6, 0)) ? Double.NaN : hit.getLocation().y;
    }

    public static void firePatch(ClientLevel level, Vec3 center, float radius, int ticks, boolean trail) {
        if (radius <= 0 || ticks <= 0) return;
        if (PATCHES.size() >= MAX_PATCHES) PATCHES.remove(0);
        PATCHES.add(new Patch(level, center, radius, ticks, trail));
        if (!trail) level.playLocalSound(center.x, center.y, center.z, BastionSounds.FLAMETHROWER_IGNITE.get(), SoundSource.HOSTILE, 0.9f, 0.8f, false);
    }

    public static void tick(ClientLevel level) {
        RandomSource random = level.random;
        PATCHES.removeIf(p -> {
            if (p.age >= p.ticks) return ++p.age >= p.ticks + (p.trail ? TRAIL_COOL : COOL);
            float on = p.strength(0.3f, 0);
            if (random.nextFloat() < on * p.radius * p.radius * 0.05f) {
                double a = random.nextDouble() * 2 * Math.PI, r = Math.sqrt(random.nextDouble()) * p.radius;
                VfxManager.play(VfxPresets.FIRE_PATCH, p.center.add(Math.cos(a) * r, 0.5, Math.sin(a) * r), new Vec3(0, 1, 0), VfxParams.of().color(FIRE).seed(random.nextLong()));
            }
            if (!p.trail || p.seed % 3 == 0) DynamicLightManager.add(p, p.center.add(0, 0.6, 0), Math.round(8 + 6 * on), 2);
            if (!p.trail && p.age % 20 == 0 && on > 0.3f) {
                level.playLocalSound(p.center.x, p.center.y, p.center.z, BastionSounds.BURNING.get(), SoundSource.HOSTILE, 0.8f,
                        0.9f + random.nextFloat() * 0.2f, false);
            }
            p.age++;
            return false;
        });
    }

    public static void clear() {
        PATCHES.clear();
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick, ClientLevel level) {
        if (PATCHES.isEmpty()) return;
        BlastWaves.View view = BlastWaves.View.of(poseStack, camera);
        Vec3 ahead = new Vec3(camera.getLookVector());
        float time = level.getGameTime() % 24000 + partialTick; // small, or a float loses the parts of a tick on an old world
        boolean low = VfxManager.quality() == BastionClientConfig.VfxQuality.LOW; // half the tongues, no smoke
        List<Patch> seen = new ArrayList<>(PATCHES);
        seen.removeIf(p -> p.center.subtract(view.cam()).dot(ahead) < -p.radius - 2);
        VertexConsumer ground = buffers.getBuffer(BastionRenderTypes.smoothLit(CHAR));
        for (Patch p : seen) {
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(p.center.add(0, 0.5, 0)));
            // The char stays when the fire is out, and fades slowly.
            disc(ground, view, p, p.radius * Math.min(1, 0.2f + (p.age + partialTick) / SPREAD) * CHAR_SCALE, 0xFFFFFF, smooth((p.ticks + (p.trail ? TRAIL_COOL : COOL) - p.age - partialTick) / (p.trail ? TRAIL_COOL : COOL * 0.8f)), light);
        }
        VertexConsumer embers = buffers.getBuffer(BastionRenderTypes.smoothGlow(EMBERS));
        for (Patch p : seen) {
            float beat = 0.86f + 0.14f * Mth.sin(time * 0.21f + p.seed);
            disc(embers, view, p, p.radius * Math.min(1, 0.2f + (p.age + partialTick) / SPREAD) * CHAR_SCALE, 0xFFFFFF, beat * smooth((p.ticks + 30 - p.age - partialTick) / (p.ticks * FirePatches.OUT + 30)), LightTexture.FULL_BRIGHT); // the last embers outlive the flames
        }
        int all = 0;
        for (Patch p : seen) if (p.age < p.ticks) all += p.tongues.size();
        int step = Mth.clamp(1 + all / CROWD, low ? 2 : 1, 4); // fires all over the place: fewer and bigger tongues
        if (!low && step < 3) {
            VertexConsumer smoke = buffers.getBuffer(BastionRenderTypes.smoothLit(SMOKE));
            for (Patch p : seen) if (!p.trail) smoke(smoke, view, p, time, partialTick, level);
        }
        List<Lit> lit = new ArrayList<>();
        for (Patch p : seen) {
            for (int i = 0; i < p.tongues.size() && p.age < p.ticks; i += step) {
                Tongue t = p.tongues.get(i);
                float strength = p.strength(t.out, partialTick);
                if (strength > 0.03f) lit.add(new Lit(t, strength, t.at.distanceToSqr(view.cam())));
            }
        }
        lit.sort(Comparator.comparingDouble(Lit::far).reversed());
        VertexConsumer flames = buffers.getBuffer(BastionRenderTypes.smoothLit(FLAME));
        boolean many = lit.size() > MANY;
        for (Lit l : lit) tongue(flames, view, l, time, many && l.far > 12 * 12, 1 + 0.22f * (step - 1));
    }

    /** The picture laid over the floor, following its steps. */
    private static void disc(VertexConsumer buffer, BlastWaves.View view, Patch p, float radius, int rgb, float alpha, int light) {
        if (alpha < 0.02f) return;
        Vec3 c = p.center.subtract(view.cam()).add(0, 0.03, 0);
        double turned = p.seed % 628 / 100.0;
        for (int ring = 0; ring < RINGS; ring++) {
            for (int i = 0; i < SEGMENTS; i++) {
                corner(buffer, view, p, c, radius, ring, i, turned, rgb, alpha, light);
                corner(buffer, view, p, c, radius, ring + 1, i, turned, rgb, alpha, light);
                corner(buffer, view, p, c, radius, ring + 1, i + 1, turned, rgb, alpha, light);
                corner(buffer, view, p, c, radius, ring, i + 1, turned, rgb, alpha, light);
            }
        }
    }

    private static void corner(VertexConsumer buffer, BlastWaves.View view, Patch p, Vec3 c, float radius, int ring, int i, double turned, int rgb, float alpha, int light) {
        double angle = i * 2 * Math.PI / SEGMENTS, out = ring == 0 ? 0 : p.far[ring - 1][i % SEGMENTS];
        double y = ring == 0 ? 0 : p.floor[ring - 1][i % SEGMENTS];
        BlastWaves.vertex(buffer, view.pose(), c.add(Math.cos(angle) * out * radius, y, Math.sin(angle) * out * radius), rgb, alpha,
                (float) (0.5 + 0.5 * out * Math.cos(angle + turned)), (float) (0.5 + 0.5 * out * Math.sin(angle + turned)), light);
    }

    /** An upright picture turned to the camera, between two frames of its loop ({@code coarse}: the nearer one alone). */
    private static void tongue(VertexConsumer buffer, BlastWaves.View view, Lit lit, float time, boolean coarse, float scale) {
        Tongue t = lit.tongue;
        Vec3 foot = t.at.subtract(view.cam());
        double flat = foot.horizontalDistance();
        if (flat < 1e-3) return;
        float frame = (time / LOOP + t.phase) % 1 * FRAMES, over = frame - (int) frame;
        double beat = 1 + 0.10 * Math.sin(time * 0.37 + t.phase * 40), half = scale * t.width * (0.55 + 0.45 * lit.strength) * 0.62, high = t.height * lit.strength * beat;
        Vec3 side = new Vec3(-foot.z / flat * half, 0, foot.x / flat * half), up = new Vec3(0, high, 0);
        if (view.up().y < 0.9) up = up.add(view.up().multiply(1, 0, 1).scale(high * 0.7)); // from above they lean back, or only their edges would show
        float alpha = Math.min(1, lit.strength * 1.6f) * (float) Mth.clamp((Math.sqrt(lit.far) - 0.4) / 1.2, 0.2, 1);
        int first = (int) frame % FRAMES;
        if (coarse) {
            sheet(buffer, view, foot, side, up, t.mirrored, over < 0.5f ? first : (first + 1) % FRAMES, alpha);
            return;
        }
        sheet(buffer, view, foot, side, up, t.mirrored, first, alpha * (1 - over) / (1 - alpha * over));
        sheet(buffer, view, foot, side, up, t.mirrored, (first + 1) % FRAMES, alpha * over);
    }

    private static void sheet(VertexConsumer buffer, BlastWaves.View view, Vec3 foot, Vec3 side, Vec3 up, boolean mirrored, int frame, float alpha) {
        if (alpha < 0.01f) return;
        float u0 = frame % 4 / 4f + 0.002f, u1 = u0 + 0.246f, v0 = frame / 4 / 4f + 0.002f, v1 = v0 + 0.246f;
        if (mirrored) {
            float u = u0;
            u0 = u1;
            u1 = u;
        }
        BlastWaves.vertex(buffer, view.pose(), foot.subtract(side), 0xFFFFFF, alpha, u0, v1, LightTexture.FULL_BRIGHT);
        BlastWaves.vertex(buffer, view.pose(), foot.add(side), 0xFFFFFF, alpha, u1, v1, LightTexture.FULL_BRIGHT);
        BlastWaves.vertex(buffer, view.pose(), foot.add(side).add(up), 0xFFFFFF, alpha, u1, v0, LightTexture.FULL_BRIGHT);
        BlastWaves.vertex(buffer, view.pose(), foot.subtract(side).add(up), 0xFFFFFF, alpha, u0, v0, LightTexture.FULL_BRIGHT);
    }

    /** Thin smoke climbing off it, a few puffs at a time, each from its own spot. */
    private static void smoke(VertexConsumer buffer, BlastWaves.View view, Patch p, float time, float partialTick, ClientLevel level) {
        float on = p.strength(0.2f, partialTick);
        if (on < 0.05f) return;
        int light = LevelRenderer.getLightColor(level, BlockPos.containing(p.center.add(0, 1.5, 0))), puffs = Math.round(4 + 2.4f * p.radius);
        for (int i = 0; i < puffs; i++) {
            float life = (time / 46 + i / (float) puffs + p.seed % 31 / 31f) % 1;
            double a = i * 2.4 + p.seed, r = p.radius * 0.7 * Math.sqrt((i + 0.5) / puffs);
            Vec3 at = p.center.add(Math.cos(a) * r + 0.5 * life, 0.6 + 2.4 * life, Math.sin(a) * r);
            BlastWaves.cloud(buffer, view, at, p.center.y, 0.55 + 1.1 * life, (float) a + life, i % 2 == 0, 3 + 11 * life, 0x5A524C, 0.18f * on * smooth(life * 5) * smooth((1 - life) * 2.2f), light, false);
        }
    }
}
