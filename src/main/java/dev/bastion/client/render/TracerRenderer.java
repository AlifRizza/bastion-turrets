package dev.bastion.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bastion.Bastion;
import dev.bastion.client.vfx.VfxManager;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Visual bullets (PLAN 5.3): a glowing stretched streak (or a plasma ball) that travels at a fixed speed, trailing a
 * short ribbon, then fires {@code onArrive} (the impact). Turret bullets (dev.bastion.weapon.Bullets) fly their whole
 * path until the server's impact for their id cuts them short ({@link #land}). The early sling shots fly as lit sprites
 * instead ({@link #spawnPellet}).
 */
public final class TracerRenderer {
    private static final ResourceLocation ORB = Bastion.id("textures/vfx/orb.png");
    private static final int MAX_ACTIVE = 512;
    private static final int FADE_TICKS = 3;
    /** Camera distance from which tracers are drawn ever wider (SoftBeam). */
    private static final double WIDEN = 12;
    private static final List<Tracer> ACTIVE = new ArrayList<>();
    private static final Map<Integer, Tracer> BULLETS = new HashMap<>();

    /** Where a bullet ended, from the server: plays its impact. */
    @FunctionalInterface
    public interface Landing {
        void land(Vec3 end, Vec3 normal, int hit, int blockState);

        /** The end is known (the impact packet came), before the tracer arrives: visuals that must not overshoot it trim now. */
        default void known(Vec3 end) {
        }
    }

    private TracerRenderer() {
    }

    /** A streak from {@code from} to {@code to} taking {@code durationTicks}. */
    public static void spawn(Vec3 from, Vec3 to, int argb, float width, int durationTicks, @Nullable Runnable onArrive) {
        add(new Tracer(-1, from, to, argb, width, from.distanceTo(to) / Math.max(1, durationTicks), onArrive, null, true, 0, -1));
    }

    /** Bullet {@code id} flying {@code speed} blocks per tick along its whole path to {@code end}. */
    public static void spawnBullet(int id, Vec3 from, Vec3 end, double speed, int argb, float width, Landing landing) {
        track(new Tracer(id, from, end, argb, width, speed, null, landing, true, 0, -1));
    }

    /**
     * An energy bolt (Ion Rifle): a thick streak whose ribbon trails {@code trailBlocks} behind a glowing ball of
     * {@code radius} at its head, so it reads nothing like a bullet's thin tracer.
     */
    public static void spawnBolt(int id, Vec3 from, Vec3 end, double speed, int argb, float width, float radius, float trailBlocks,
                                 Landing landing) {
        track(new Tracer(id, from, end, argb, width, speed, null, landing, true, radius, points(trailBlocks, speed)));
    }

    /** A glowing ball of {@code radius} instead of a streak (Plasma Repeater, Plasma Cannon and its fragments). */
    public static void spawnOrb(int id, Vec3 from, Vec3 end, double speed, int argb, float radius, float trailBlocks, Landing landing) {
        track(new Tracer(id, from, end, argb, radius, speed, null, landing, false, radius, points(trailBlocks, speed)));
    }

    /**
     * Bullet {@code id} as a lit sprite instead of a glowing streak (the early sling shots: a stone, a snow clump, a potato
     * chunk): {@code size} across, spinning {@code spin} radians a tick and tumbling, dark at night like the world around
     * it. {@code puff}, if any, runs at it every tick of its flight (a wisp of dust or frost).
     */
    public static void spawnPellet(int id, Vec3 from, Vec3 end, double speed, ResourceLocation sprite, float size, float spin,
                                   @Nullable Consumer<Vec3> puff, Landing landing) {
        Tracer pellet = new Tracer(id, from, end, -1, size, speed, null, landing, false, 0, 1); // no streak, ball or ribbon
        pellet.sprite = sprite;
        pellet.spin = spin;
        pellet.puff = puff;
        track(pellet);
    }

    /** The way bullet {@code id}'s tracer flies; null when it has none any more. */
    @Nullable
    public static Vec3 direction(int id) {
        Tracer tracer = BULLETS.get(id);
        return tracer == null ? null : tracer.direction;
    }

    /**
     * Runs {@code task} when bullet {@code id}'s tracer lands (the Ion Rifle's beams), or now when
     * it has no tracer (dropped over the cap, never spawned). The server sends these before the bullet's own impact.
     */
    public static void onLanding(int id, Runnable task) {
        Tracer tracer = BULLETS.get(id);
        if (tracer == null) task.run();
        else tracer.then.add(task);
    }

    /** The server's impact for bullet {@code id}: its tracer stops there and plays the impact on arrival. */
    public static void land(int id, Vec3 end, Vec3 normal, int hit, int blockState) {
        Tracer tracer = BULLETS.remove(id);
        if (tracer == null) return; // already gone (dropped over the cap)
        tracer.setEnd(end);
        tracer.landing.known(end);
        tracer.onArrive = () -> {
            tracer.landing.land(end, normal, hit, blockState);
            tracer.then.forEach(Runnable::run);
        };
    }

    private static int points(float blocks, double speed) {
        return Math.max(2, (int) Math.ceil(blocks / Math.max(speed, 1e-3)));
    }

    private static void track(Tracer tracer) {
        add(tracer);
        BULLETS.put(tracer.id, tracer);
    }

    private static void add(Tracer tracer) {
        if (ACTIVE.size() >= MAX_ACTIVE) {
            Tracer old = ACTIVE.remove(0);
            remove(old);
            if (!old.arrived) old.then.forEach(Runnable::run); // a dropped ion bolt still shows its beams
        }
        ACTIVE.add(tracer);
    }

    private static void remove(Tracer tracer) {
        if (tracer.id >= 0) BULLETS.remove(tracer.id, tracer);
    }

    public static void tick() {
        List<Runnable> arrivals = new ArrayList<>();
        for (Iterator<Tracer> it = ACTIVE.iterator(); it.hasNext(); ) {
            Tracer t = it.next();
            t.age++;
            t.trail.addFirst(t.head(t.age));
            int max = t.trailPoints > 0 ? t.trailPoints : VfxManager.trailLength();
            while (t.trail.size() > max) t.trail.removeLast();
            if (t.puff != null && !t.arrived) t.puff.accept(t.head(t.age));
            if (!t.arrived && t.age >= t.arrival()) {
                t.arrived = true;
                if (t.onArrive != null) arrivals.add(t.onArrive);
            }
            if (t.arrived && t.age > t.arrival() + FADE_TICKS) {
                it.remove();
                remove(t);
            }
        }
        // After the loop: an impact may spawn tracers of its own.
        arrivals.forEach(Runnable::run);
    }

    public static void clear() {
        ACTIVE.clear();
        BULLETS.clear();
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick) {
        if (ACTIVE.isEmpty()) return;
        Matrix4f pose = poseStack.last().pose();
        Vec3 cam = camera.getPosition();
        boolean orbs = ACTIVE.stream().anyMatch(t -> t.orb > 0);
        if (orbs) {
            // Energy bolts (Ion Rifle): a deep halo round the streak and its ribbon, alpha-blended so it reads against a bright sky.
            VertexConsumer deep = buffers.getBuffer(BastionRenderTypes.smoothLit(SoftBeam.GLOW));
            for (Tracer t : ACTIVE) {
                if (!t.streak || t.orb <= 0) continue;
                int shade = ArcRenderer.deepen(t.argb);
                ribbon(deep, pose, cam, t, partialTick, 0.9f, shade, 0.4f);
                streak(deep, pose, cam, t, partialTick, 1.5f, shade, 0.6f);
            }
        }
        VertexConsumer buffer = buffers.getBuffer(BastionRenderTypes.smoothGlow(SoftBeam.GLOW));
        for (Tracer t : ACTIVE) {
            ribbon(buffer, pose, cam, t, partialTick, 0.7f, t.argb, 0.45f);
            if (!t.streak) continue;
            streak(buffer, pose, cam, t, partialTick, 1.4f, t.argb, 0.9f); // glow
            streak(buffer, pose, cam, t, partialTick, 0.55f, 0xFFFFFF, 1); // white-hot core
        }
        pellets(poseStack, buffers, camera, partialTick);
        if (!orbs) return;
        // Plasma balls: a deep halo (reads by day), a coloured glow and a white core, breathing a little.
        Quaternionf facing = camera.rotation();
        VertexConsumer halo = buffers.getBuffer(BastionRenderTypes.translucentGlow(ORB));
        for (Tracer t : ACTIVE) {
            if (t.orb <= 0) continue;
            float r = pulse(t, partialTick);
            LaserChargeRenderer.billboard(halo, pose, cam, facing, t.head(t.age + partialTick), r * 2.4f, r * 2.4f,
                    ArcRenderer.deepen(t.argb), 0.45f * alpha(t, partialTick));
        }
        VertexConsumer glow = buffers.getBuffer(BastionRenderTypes.additiveGlow(ORB));
        for (Tracer t : ACTIVE) {
            if (t.orb <= 0) continue;
            float r = pulse(t, partialTick), a = alpha(t, partialTick);
            Vec3 head = t.head(t.age + partialTick);
            LaserChargeRenderer.billboard(glow, pose, cam, facing, head, r * 1.5f, r * 1.5f, t.argb, a);
            LaserChargeRenderer.billboard(glow, pose, cam, facing, head, r * 0.65f, r * 0.65f, 0xFFFFFF, a);
        }
    }

    /** About one tick of travel, never longer than the path already flown (no streak behind the gun): a long tail, a rounded nose. */
    private static void streak(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Tracer t, float partialTick, float scale, int rgb, float alpha) {
        Vec3 head = t.head(t.age + partialTick);
        double length = Math.min(t.speed * 0.85, head.distanceTo(t.from)), nose = Math.min(0.12 * length, 6 * t.width);
        SoftBeam.draw(buffer, pose, cam, head.subtract(t.direction.scale(length)), head, t.width * scale, rgb, alpha * alpha(t, partialTick), length - nose, nose, WIDEN);
    }

    /** Where it has been: a fainter tail behind the streak (bullets fly straight, so its ends are enough). */
    private static void ribbon(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Tracer t, float partialTick, float scale, int rgb, float alpha) {
        if (t.trail.size() < 2) return;
        Vec3 newest = t.trail.peekFirst(), oldest = t.trail.peekLast();
        double length = newest.distanceTo(oldest);
        SoftBeam.draw(buffer, pose, cam, oldest, newest, t.width * scale, rgb, alpha * alpha(t, partialTick), 0.9 * length, 0.1 * length, WIDEN);
    }

    /**
     * The sling shots in flight, one batch per sprite: alpha-blended and lit by the world where each one is (dark at night,
     * not a glow). Gone the moment they land (the impact takes over); one that ran
     * out of range with nothing hit fades out where it stopped, as a tracer does, instead of blinking out mid-air.
     */
    private static void pellets(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick) {
        Matrix4f pose = poseStack.last().pose();
        Vec3 cam = camera.getPosition();
        Vector3f left = camera.getLeftVector(), up = camera.getUpVector();
        BlockAndTintGetter level = camera.getEntity().level();
        Set<ResourceLocation> drawn = new HashSet<>();
        for (Tracer first : ACTIVE) {
            if (first.sprite == null || !drawn.add(first.sprite)) continue;
            VertexConsumer buffer = buffers.getBuffer(BastionRenderTypes.translucentLit(first.sprite));
            for (Tracer t : ACTIVE) {
                float time = t.age + partialTick;
                if (!first.sprite.equals(t.sprite) || time >= t.arrival() && t.onArrive != null) continue; // landed (no onArrive: ran out of range)
                float alpha = alpha(t, partialTick);
                Vec3 head = t.head(time);
                // Turned by its spin; one side squashes and stretches back as if the lump tumbles over.
                float angle = t.spin * time + t.id, r = t.width * 0.5f, tumble = r * (0.7f + 0.3f * Math.abs(Mth.cos(angle * 0.6f)));
                float c = Mth.cos(angle), s = Mth.sin(angle);
                Vector3f a = new Vector3f(left).mul(c).add(new Vector3f(up).mul(s)).mul(tumble);
                Vector3f b = new Vector3f(up).mul(c).sub(new Vector3f(left).mul(s)).mul(r);
                Vec3 p = head.subtract(cam);
                int light = LevelRenderer.getLightColor(level, BlockPos.containing(head));
                corner(buffer, pose, p, a, b, -1, -1, 0, 1, light, alpha);
                corner(buffer, pose, p, a, b, 1, -1, 1, 1, light, alpha);
                corner(buffer, pose, p, a, b, 1, 1, 1, 0, light, alpha);
                corner(buffer, pose, p, a, b, -1, 1, 0, 0, light, alpha);
            }
        }
    }

    private static void corner(VertexConsumer buffer, Matrix4f pose, Vec3 p, Vector3f a, Vector3f b, int sa, int sb, float u, float v, int light,
                               float alpha) {
        buffer.vertex(pose, (float) p.x + sa * a.x() + sb * b.x(), (float) p.y + sa * a.y() + sb * b.y(), (float) p.z + sa * a.z() + sb * b.z())
                .color(1f, 1f, 1f, alpha).uv(u, v).uv2(light).endVertex();
    }

    private static float alpha(Tracer t, float partialTick) {
        float time = t.age + partialTick, arrival = t.arrival();
        return time <= arrival ? 1 : Mth.clamp(1 - (time - arrival) / FADE_TICKS, 0, 1);
    }

    /** A plasma ball's radius, breathing ~8 %. */
    private static float pulse(Tracer t, float partialTick) {
        return t.orb * (1 + 0.08f * Mth.sin((t.age + partialTick) * 0.9f));
    }

    private static final class Tracer {
        final int id;
        final Vec3 from;
        final double speed;
        final int argb;
        final float width;
        /** Draws the stretched streak (bullets, ion bolts); plasma balls have only the ball and the ribbon. */
        final boolean streak;
        /** Radius of the glowing ball at the head (plasma, ion bolt); 0 = none. */
        final float orb;
        /** Ribbon length in ticks of travel; 0 or less = the quality preset's. */
        final int trailPoints;
        /** An early sling shot's lit sprite (spawnPellet), its spin in radians a tick and its per-tick puff; null = none. */
        @Nullable
        ResourceLocation sprite;
        float spin;
        @Nullable
        Consumer<Vec3> puff;
        @Nullable
        final Landing landing;
        final ArrayDeque<Vec3> trail = new ArrayDeque<>();
        /** Tasks chained to the landing (TracerRenderer#onLanding). */
        final List<Runnable> then = new ArrayList<>();
        Vec3 direction;
        double length;
        @Nullable
        Runnable onArrive;
        int age;
        boolean arrived;

        Tracer(int id, Vec3 from, Vec3 to, int argb, float width, double speed, @Nullable Runnable onArrive, @Nullable Landing landing,
               boolean streak, float orb, int trailPoints) {
            this.id = id;
            this.from = from;
            this.argb = argb;
            this.width = width;
            this.speed = Math.max(speed, 1e-3);
            this.onArrive = onArrive;
            this.landing = landing;
            this.streak = streak;
            this.orb = orb;
            this.trailPoints = trailPoints;
            setEnd(to);
        }

        void setEnd(Vec3 to) {
            length = from.distanceTo(to);
            direction = length < 1e-6 ? new Vec3(0, 0, 1) : to.subtract(from).scale(1 / length);
        }

        /** Ticks until the head reaches the end. */
        float arrival() {
            return (float) Math.max(1, length / speed);
        }

        Vec3 head(float time) {
            return from.add(direction.scale(Math.min(time * speed, length)));
        }
    }
}
