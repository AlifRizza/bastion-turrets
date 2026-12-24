package dev.bastion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bastion.Bastion;
import dev.bastion.client.overwatch.OverwatchClient;
import dev.bastion.client.render.ArcRenderer;
import dev.bastion.client.render.BastionRenderTypes;
import dev.bastion.client.render.SoftBeam;
import dev.bastion.client.render.TrailRenderer;
import dev.bastion.client.vfx.VfxManager;
import dev.bastion.client.vfx.VfxParams;
import dev.bastion.client.vfx.VfxPresets;
import dev.bastion.config.BastionClientConfig;
import dev.bastion.network.RailBeamEvent;
import dev.bastion.registry.BastionSounds;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.targeting.LineOfSight;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.types.RailgunWeapon;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The Oblivion Rail-Cannon (spec 2026-12-24 railgun-hydra, 4). Charging: the air is drawn into its mouth in streaks, arcs climb
 * the rings, a white sun swells between the claws, and a giant behind a wall lights up through it. The shot: a thick blue-white
 * line, shock rings running out along it, a glowing hole in every wall face it went through, then plasma that hangs in the air and hisses out.
 */
public final class OblivionEffects {
    public static final int BLUE = 0xFF9CCBFF;
    private static final int DEEP = 0x2E5FE0, WHITE = 0xFFFFFF, LIFE = 36, HOLE_LIFE = 50, SHOCK_LIFE = 11, RING_SEGMENTS = 28, MAX_BEAMS = 12, MAX_HOLES = 64, MAX_STREAKS = 220;
    private static final double RING_GAP = 7, RING_SPEED = 22;
    private static final ResourceLocation LINE = Bastion.id("textures/vfx/arc.png"), STREAK = Bastion.id("textures/vfx/tracer.png"), GLOW = Bastion.id("textures/vfx/blast_glow.png");
    private static final List<Beam> BEAMS = new ArrayList<>();
    private static final List<Hole> HOLES = new ArrayList<>();
    /** Where it left the gun and met someone: a wave that bursts outwards there. */
    private static final List<Hole> SHOCKS = new ArrayList<>();
    private static final List<Streak> STREAKS = new ArrayList<>();
    private static final List<Sun> SUNS = new ArrayList<>();
    private static final List<Ghost> GHOSTS = new ArrayList<>();

    /** A part of the line in the open, from the gun or a wall to the next wall or its end: drawn as one, the wall would cut it off flat. */
    private record Stretch(Vec3 from, Vec3 to, boolean first, boolean last) {
    }

    private static final class Beam {
        final List<Stretch> open = new ArrayList<>();
        final Vec3 from, way, side, up;
        final double length;
        final long seed;
        /** No flash at the mouth: the viewer looks along the barrel, from just behind it. */
        boolean sighted;
        int age;

        Beam(Vec3 from, Vec3 end, long seed) {
            Vec3 line = end.subtract(from);
            this.from = from;
            this.length = Math.max(0.1, line.length());
            this.way = line.scale(1 / length);
            this.side = way.cross(Math.abs(way.y) < 0.95 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0)).normalize();
            this.up = side.cross(way);
            this.seed = seed;
        }

        Vec3 at(double along, double x, double y) {
            return from.add(way.scale(along)).add(side.scale(x)).add(up.scale(y));
        }
    }

    private static final class Hole {
        final Vec3 at, side, up;
        int age;

        Hole(Vec3 at, Beam beam) {
            this.at = at;
            this.side = beam.side;
            this.up = beam.up;
        }
    }

    private static final class Streak {
        final Vec3 from, to;
        final int life;
        int age;

        Streak(Vec3 from, Vec3 to, int life) {
            this.from = from;
            this.to = to;
            this.life = life;
        }
    }

    /** The light at a mouth, and a giant seen through a wall: set anew every tick while a gun charges. */
    private record Sun(Vec3 at, float progress) {
    }

    private record Ghost(LivingEntity entity, float progress) {
    }

    private OblivionEffects() {
    }

    // --- the shot -------------------------------------------------------------------------------

    public static void beam(RailBeamEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        long seed = level.random.nextLong();
        Beam beam = new Beam(event.from(), event.end(), seed);
        // The holes are where it went in and came out, in turn; a barrel that stands in a wall starts with one where it came out.
        BlockPos mouth = BlockPos.containing(event.from());
        boolean walledIn = level.getBlockState(mouth).getCollisionShape(level, mouth).toAabbs().stream().anyMatch(box -> box.move(mouth).contains(event.from()));
        Vec3 start = walledIn ? null : beam.at(-0.5, 0, 0);
        boolean first = true;
        for (Vec3 hole : event.holes()) {
            if (start == null) {
                start = hole;
                continue;
            }
            beam.open.add(new Stretch(start, hole, first, false));
            start = null;
            first = false;
        }
        if (start != null) beam.open.add(new Stretch(start, event.end(), first, true));
        BlockPos own = OverwatchClient.turretPos();
        beam.sighted = own != null && OverwatchClient.hidesWeapon(own) && Vec3.atCenterOf(own).closerThan(event.from(), 10);
        if (BEAMS.size() >= MAX_BEAMS) BEAMS.remove(0);
        BEAMS.add(beam);
        VfxParams params = VfxParams.of().color(BLUE).normal(beam.way.reverse()).blockColor(0xFF6A6E78);
        if (!beam.sighted) VfxManager.play(VfxPresets.RAIL_MUZZLE, event.from(), beam.way, VfxParams.of().color(BLUE).scale(1.9f).seed(seed));
        shock(new Hole(event.from().add(beam.way), beam));
        for (Vec3 at : event.holes()) {
            if (HOLES.size() >= MAX_HOLES) HOLES.remove(0);
            HOLES.add(new Hole(at, beam));
        }
        for (int i = 0; i < Math.min(10, event.holes().size()); i++) {
            Vec3 out = i % 2 == 0 ? beam.way.reverse() : beam.way; // stone flies out of both ends of each tunnel
            VfxManager.play(VfxPresets.RAIL_GROUND, event.holes().get(i), out.reverse(), VfxParams.of().color(BLUE).normal(out).blockColor(0xFF000000
                    | level.getBlockState(net.minecraft.core.BlockPos.containing(event.holes().get(i).subtract(out.scale(0.3)))).getMapColor(level, net.minecraft.core.BlockPos.containing(event.holes().get(i))).col).scale(0.8f).seed(seed + 40 + i));
        }
        for (int i = 0; i < Math.min(8, event.hits().size()); i++) {
            Vec3 at = event.hits().get(i);
            VfxManager.play(VfxPresets.RAIL_IMPACT, at, beam.way, params.scale(i == 0 ? 1.5f : 1.1f).seed(seed + 20 + i));
            shock(new Hole(at, beam));
            level.playLocalSound(at.x, at.y, at.z, BastionSounds.OBLIVION_IMPACT.get(), SoundSource.HOSTILE, i == 0 ? 2.6f : 1.4f, 0.94f + level.random.nextFloat() * 0.12f, false);
        }
        if (VfxManager.quality() == BastionClientConfig.VfxQuality.LOW) return;
        int arcs = (int) Math.min(16, 4 + beam.length / 6);
        for (int i = 0; i < arcs; i++) { // the air along it discharges
            double d = level.random.nextDouble() * Math.max(1, beam.length - 4), r = 0.25 + 0.5 * level.random.nextDouble(), a = level.random.nextDouble() * 2 * Math.PI, b = a + 1 + level.random.nextDouble() * 2;
            Vec3 one = beam.at(d, Math.cos(a) * r, Math.sin(a) * r), two = beam.at(d + 2 + 3 * level.random.nextDouble(), Math.cos(b) * r, Math.sin(b) * r);
            ArcRenderer.spawn(() -> one, () -> two, BLUE, 0.07f, 8 + level.random.nextInt(14), 2, 1, 0.35f, level.random.nextLong());
        }
    }

    private static void shock(Hole hole) {
        if (SHOCKS.size() >= 24) SHOCKS.remove(0);
        SHOCKS.add(hole);
    }

    // --- charging -------------------------------------------------------------------------------

    /** Each tick while it charges. */
    public static void charging(ClientLevel level, ClientTurret client, TurretBaseBlockEntity turret, float progress, int color) {
        Vec3 mouth = client.muzzles[0], breech = client.muzzles[1];
        if (mouth == null || breech == null) return;
        RandomSource random = level.random;
        Vec3 way = mouth.subtract(breech).normalize();
        if (!OverwatchClient.hidesWeapon(turret.getBlockPos())) SUNS.add(new Sun(mouth, progress)); // it would hang before the crosshair
        boolean low = VfxManager.quality() == BastionClientConfig.VfxQuality.LOW;
        int streaks = low ? 1 : 1 + Math.round(5 * progress);
        for (int i = 0; i < streaks && STREAKS.size() < MAX_STREAKS; i++) { // drawn in from all round, most of it from ahead
            Vec3 out = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().add(way.scale(0.7)).normalize();
            double along = random.nextInt(3) == 0 ? random.nextDouble() : 1;
            Vec3 to = breech.add(mouth.subtract(breech).scale(along));
            STREAKS.add(new Streak(to.add(out.scale(2.5 + 4 * random.nextDouble())), to, 6 + random.nextInt(6)));
        }
        if (progress > 0.2f && random.nextFloat() < (low ? 0.4f : 0.5f + progress)) { // from ring to ring, further along the more it is charged
            Vec3 side = way.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(way);
            int arcs = low ? 1 : 1 + random.nextInt(1 + Math.round(2 * progress));
            for (int i = 0; i < arcs; i++) {
                double t = random.nextDouble() * Math.min(1, progress * 1.3), a = random.nextDouble() * 2 * Math.PI, r = 0.86 - 0.2 * t;
                Vec3 round = side.scale(Math.cos(a) * r).add(up.scale(Math.sin(a) * r)), next = side.scale(Math.cos(a + 0.7) * r).add(up.scale(Math.sin(a + 0.7) * r));
                Vec3 one = breech.add(mouth.subtract(breech).scale(t)).add(round), two = breech.add(mouth.subtract(breech).scale(Math.min(1, t + 0.17))).add(next);
                ArcRenderer.spawn(() -> one, () -> two, BLUE, 0.06f + 0.05f * progress, 3, 1, 1, 0.3f, random.nextLong());
            }
        }
        WeaponData data = turret.inventory().weaponData();
        if (data != null && level.getEntity(turret.clientTargetId()) instanceof LivingEntity target && RailgunWeapon.giant(target, data)
                && !LineOfSight.clear(level, mouth, target.getBoundingBox().getCenter()) && !LineOfSight.clear(level, mouth, target.getEyePosition())) {
            GHOSTS.add(new Ghost(target, progress));
        }
    }

    /** Before the turrets tick: their suns and ghosts of the last tick go. */
    public static void beforeTurrets() {
        SUNS.clear();
        GHOSTS.clear();
    }

    public static void tick() {
        BEAMS.removeIf(b -> ++b.age >= LIFE);
        HOLES.removeIf(h -> ++h.age >= HOLE_LIFE);
        SHOCKS.removeIf(h -> ++h.age >= SHOCK_LIFE);
        STREAKS.removeIf(s -> ++s.age >= s.life);
    }

    public static void clear() {
        BEAMS.clear();
        HOLES.clear();
        SHOCKS.clear();
        STREAKS.clear();
        SUNS.clear();
        GHOSTS.clear();
    }

    // --- drawing --------------------------------------------------------------------------------

    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick) {
        if (BEAMS.isEmpty() && HOLES.isEmpty() && SHOCKS.isEmpty() && STREAKS.isEmpty() && SUNS.isEmpty()) return;
        Matrix4f pose = poseStack.last().pose();
        Vec3 cam = camera.getPosition();
        Vector3f left = camera.getLeftVector(), up = camera.getUpVector();
        if (!GHOSTS.isEmpty()) {
            VertexConsumer through = buffers.getBuffer(BastionRenderTypes.throughWalls(LINE));
            for (Ghost g : GHOSTS) ghost(through, pose, g, cam, left, up, partialTick);
        }
        VertexConsumer halo = buffers.getBuffer(BastionRenderTypes.translucentGlow(LINE));
        for (Beam b : BEAMS) {
            float age = b.age + partialTick;
            rings(halo, pose, cam, b, age, true);
            residue(halo, pose, cam, b, age, true);
        }
        for (Hole h : SHOCKS) shock(halo, pose, cam, h, h.age + partialTick, true);
        VertexConsumer body = buffers.getBuffer(BastionRenderTypes.smoothGlow(GLOW));
        for (Beam b : BEAMS) {
            float age = b.age + partialTick, fade = fade(age);
            for (Stretch s : b.open) {
                float in = s.first ? 1 : 0.3f, out = s.last ? 1 : 0.3f; // drawn out at the gun and at its end, short and round at a wall
                SoftBeam.draw(body, pose, cam, s.from, s.to, 2.3f * width(age), DEEP, 0.85f * fade, 7 * in, 5 * out, 30);
                SoftBeam.draw(body, pose, cam, s.from, s.to, 1.25f * width(age), BLUE, Math.min(1, 1.3f * fade), 5 * in, 4 * out, 30);
                SoftBeam.draw(body, pose, cam, s.from, s.to, 0.68f * width(age), WHITE, Math.min(1, 1.8f * fade), 3.5 * in, 3 * out, 30);
            }
        }
        VertexConsumer bright = buffers.getBuffer(BastionRenderTypes.additiveGlow(STREAK));
        for (Streak s : STREAKS) {
            float t = (s.age + partialTick) / s.life, head = t * t, tail = Math.max(0, head - 0.28f);
            TrailRenderer.segment(bright, pose, cam, s.from.lerp(s.to, tail), s.from.lerp(s.to, Math.min(1, head + 0.06f)), 0.05f, BLUE, 0.75f * Mth.sin(Mth.PI * Math.min(1, t)));
        }
        VertexConsumer lines = buffers.getBuffer(BastionRenderTypes.additiveGlow(LINE));
        for (Beam b : BEAMS) {
            rings(lines, pose, cam, b, b.age + partialTick, false);
            residue(lines, pose, cam, b, b.age + partialTick, false);
        }
        for (Hole h : SHOCKS) shock(lines, pose, cam, h, h.age + partialTick, false);
        for (Hole h : HOLES) {
            float t = (h.age + partialTick) / HOLE_LIFE, a = (1 - t) * (1 - t);
            circle(lines, pose, cam, h.at, h.side, h.up, 0.42 + 0.1 * t, 0.13f, t < 0.25f ? WHITE : BLUE, a);
            circle(lines, pose, cam, h.at, h.side, h.up, 0.2, 0.2f, BLUE, 0.8f * a);
        }
        VertexConsumer glow = buffers.getBuffer(BastionRenderTypes.smoothGlow(GLOW));
        for (Hole h : HOLES) {
            float t = (h.age + partialTick) / HOLE_LIFE;
            MarkEffects.card(glow, pose, h.at.subtract(cam), left, up, 1.1f, BLUE, 0.55f * (1 - t) * (1 - t));
        }
        for (Sun s : SUNS) {
            float p = s.progress, beat = 1 + 0.08f * Mth.sin((float) (p * p * 160)), size = (0.25f + 1.15f * p * p) * beat;
            MarkEffects.card(glow, pose, s.at.subtract(cam), left, up, size * 1.9f, BLUE, 0.25f + 0.45f * p);
            MarkEffects.card(glow, pose, s.at.subtract(cam), left, up, size * 0.75f, WHITE, 0.3f + 0.7f * p);
        }
        for (Beam b : BEAMS) {
            float flash = Math.max(0, 1 - (b.age + partialTick) / 6);
            if (flash > 0 && !b.sighted) MarkEffects.card(glow, pose, b.from.subtract(cam), left, up, 4.2f * flash, WHITE, flash);
        }
    }

    /** Full for four ticks, then falling off. */
    private static float fade(float age) {
        float t = Mth.clamp((age - 4) / 13, 0, 1);
        return (1 - t) * (1 - t);
    }

    private static float width(float age) {
        return age < 2 ? 1.4f : Math.max(0.1f, 1.15f - 0.07f * age);
    }

    /** Shock rings that run out along the line and widen; flattened cones, the wider the further from the gun. */
    private static void rings(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Beam b, float age, boolean dark) {
        for (double d = 1.5; d < b.length; d += d < 8 ? 2.6 : RING_GAP) {
            float own = age - (float) (d / RING_SPEED) - 0.5f, t = own / 12;
            if (t <= 0 || t >= 1) continue;
            double r = 0.7 + (d < 8 ? 3.4 - 0.25 * d : 2.3) * (1 - (1 - t) * (1 - t));
            circle(buffer, pose, cam, b.at(d - 0.8 * t, 0, 0), b.side, b.up, r, (dark ? 0.62f : 0.3f) * (1 - 0.5f * t), dark ? DEEP : BLUE, (dark ? 0.45f : 0.9f) * (1 - t) * (1 - t));
        }
    }

    /** Two waves at a right angle, one across the line and one along the ground. */
    private static void shock(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Hole h, float age, boolean dark) {
        float t = Mth.clamp(age / SHOCK_LIFE, 0, 1), a = (1 - t) * (1 - t);
        double r = 0.4 + 4.4 * (1 - (1 - t) * (1 - t) * (1 - t));
        circle(buffer, pose, cam, h.at, h.side, h.up, 0.8 * r, (dark ? 0.8f : 0.4f) * (1 - 0.6f * t), dark ? DEEP : WHITE, (dark ? 0.5f : 0.9f) * a);
        circle(buffer, pose, cam, h.at, new Vec3(1, 0, 0), new Vec3(0, 0, 1), r, (dark ? 0.7f : 0.34f) * (1 - 0.6f * t), dark ? DEEP : BLUE, (dark ? 0.5f : 0.9f) * a);
    }

    /** What is left hanging in the air: two strands that writhe wider and break up. */
    private static void residue(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Beam b, float age, boolean dark) {
        if (age < 4) return;
        float t = (age - 4) / (LIFE - 4), a = (1 - t) * (1 - t);
        double step = Math.max(0.4, b.length / 300); // fine enough that the strands bend instead of kinking
        for (int strand = 0; strand < 3; strand++) {
            List<Vec3> run = new ArrayList<>();
            for (int i = 0; i * step <= b.length; i++) {
                double d = i * step, s = b.seed % 1000 + strand * 57;
                boolean gone = Math.sin(d * 0.9 + s) + Math.sin(d * 0.37 + s * 1.7) < -1.5 + 2.7 * t; // more and more gaps
                double r = 0.1 + 0.55 * t, w = Math.sin(d * 1.3 + s + age * 0.16) * r, h = Math.cos(d * 1.05 + s * 0.7 - age * 0.13) * r + 0.35 * t;
                if (!gone) run.add(b.at(d, w, h));
                if ((gone || (i + 1) * step > b.length) && !run.isEmpty()) {
                    if (run.size() > 1) ArcRenderer.strip(buffer, pose, cam, run, (dark ? 0.42f : 0.2f) * (1 - 0.6f * t), dark ? DEEP : strand == 0 ? WHITE : BLUE, dark ? 0.55f * a : a);
                    run = new ArrayList<>();
                }
            }
        }
    }

    private static void circle(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Vec3 middle, Vec3 side, Vec3 up, double radius, float width, int rgb, float alpha) {
        List<Vec3> points = new ArrayList<>(RING_SEGMENTS + 1);
        for (int i = 0; i <= RING_SEGMENTS; i++) {
            double a = 2 * Math.PI * i / RING_SEGMENTS;
            points.add(middle.add(side.scale(Math.cos(a) * radius)).add(up.scale(Math.sin(a) * radius)));
        }
        ArcRenderer.strip(buffer, pose, cam, points, width, rgb, alpha);
    }

    /** A giant behind a wall: scan lines filling its outline, brighter as the shot comes. */
    private static void ghost(VertexConsumer buffer, Matrix4f pose, Ghost g, Vec3 cam, Vector3f left, Vector3f up, float partialTick) {
        double w = g.entity.getBbWidth() * 0.55, h = g.entity.getBbHeight();
        Vec3 feet = g.entity.getPosition(partialTick);
        Vec3 across = new Vec3(left.x(), 0, left.z()).normalize();
        int rows = 14;
        for (int i = 0; i <= rows; i++) {
            double y = (double) i / rows, wide = w * (y > 0.78 ? 0.55 : y < 0.42 ? 0.72 : 1) * Math.sqrt(Math.max(0.12, 1 - Math.pow(2 * y - 1, 6)));
            float pulse = 0.55f + 0.45f * Mth.sin((float) (y * 9 - g.progress * 60));
            Vec3 at = feet.add(0, y * h, 0);
            ArcRenderer.strip(buffer, pose, cam, List.of(at.add(across.scale(-wide)), at, at.add(across.scale(wide))), (float) (h / rows * 0.62), BLUE, (0.25f + 0.6f * g.progress) * pulse);
        }
    }
}
