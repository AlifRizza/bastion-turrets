package dev.bastion.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bastion.Bastion;
import dev.bastion.client.ImplosionEffects;
import dev.bastion.client.MarkEffects;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * What rockets and missiles leave behind (PLAN 5.2 ribbon): a soft-edged, camera-facing strip of smoke through the points each
 * one passed, widening, rising and fading as they age, so the trail hangs in the air for a moment after the rocket is gone.
 * As dark as the world is where it hangs. At the nozzle burns its engine: a point of light and a tapering tongue of flame,
 * the look of the Harbinger's small missiles (SwarmEffects) at each one's own size (user 2026-12-25).
 * Fed every tick by RocketEffects; the early game's turret arrows leave a thin pale wind streak through it (EarlyEffects),
 * without an engine.
 */
public final class SmokeTrailRenderer {
    private static final ResourceLocation SMOKE = SoftBeam.GLOW;
    private static final int MAX_TRAILS = 192;
    /** Pieces a bent stretch between two ticks is drawn in. */
    private static final int BEND = 4;
    private static final int FLAME = 0xFFB45A, HOT = 0xFFF3DC, EMBER = 0xFF7A1E;
    private static final Map<Integer, Trail> TRAILS = new HashMap<>();

    /** What trails: ticks the smoke hangs, blocks across, its colour, and the size of the engine's light (0: none) and whether it burns with a tongue. */
    public enum Kind {
        ROCKET(50, 0.7f, 0xD2D6DB, 0.62f, true), MISSILE(34, 0.42f, 0xECEEF2, 0.5f, true), COLUMN(120, 1.7f, 0xC6CACF, 1.15f, true),
        SHELL(28, 0.42f, 0xE2E5E9, 0.2f, false), WIND(7, 0.12f, 0xE8ECEF, 0, false);

        final int life, rgb;
        final float width, engine;
        final boolean burns;

        Kind(int life, float width, int rgb, float engine, boolean burns) {
            this.life = life;
            this.width = width;
            this.rgb = rgb;
            this.engine = engine;
            this.burns = burns;
        }
    }

    /** {@code light}: the packed light where it was left, asked once (a rounded trail asked for it thousands of times a frame). */
    private record Point(Vec3 pos, double born, double distance, int light) {
    }

    private static final class Trail {
        final ArrayDeque<Point> points = new ArrayDeque<>(); // newest first
        final Kind kind;
        final Entity from;
        /** From its middle back to the nozzle. */
        final double back;
        long fed;
        /** The rocket exploded: its last point is the blast, never draw it from the (vanishing) entity again. */
        boolean ended;

        Trail(Kind kind, Entity from, double back) {
            this.kind = kind;
            this.from = from;
            this.back = back;
        }
    }

    private SmokeTrailRenderer() {
    }

    /** {@code from} passed {@code tail} this tick; {@code id}: its trail (ended with {@link #end}). */
    public static void add(int id, Entity from, Vec3 tail, Kind kind, long gameTime) {
        Trail trail = TRAILS.get(id);
        if (trail != null && trail.ended) return; // exploded: the entity may linger a tick on the client
        if (trail == null) {
            if (TRAILS.size() >= MAX_TRAILS && !dropOldest()) return;
            trail = new Trail(kind, from, tail.distanceTo(from.getBoundingBox().getCenter()));
            TRAILS.put(id, trail);
        }
        Point last = trail.points.peekFirst();
        double distance = last == null ? 0 : last.distance + last.pos.distanceTo(tail);
        trail.points.addFirst(new Point(tail, gameTime, distance, LevelRenderer.getLightColor(from.level(), BlockPos.containing(tail))));
        trail.fed = gameTime;
    }

    /**
     * Rocket {@code id} exploded at {@code at}. The server removes it a tick before it would reach that point, so its
     * trail runs on into the blast here (by id: in a salvo the nearest trail is often another missile's).
     */
    public static void end(int id, Vec3 at, long gameTime) {
        Trail trail = TRAILS.get(id);
        if (trail == null || trail.ended || trail.points.isEmpty()) return;
        Point last = trail.points.peekFirst();
        trail.points.addFirst(new Point(at, gameTime, last.distance + last.pos.distanceTo(at), last.light));
        trail.ended = true;
    }

    /** At the limit the smoke of the rocket gone longest makes room; false when all of them are flying. */
    private static boolean dropOldest() {
        Integer oldest = null;
        long fed = Long.MAX_VALUE;
        for (Map.Entry<Integer, Trail> entry : TRAILS.entrySet()) {
            Trail trail = entry.getValue();
            if (!trail.ended && trail.from.isAlive() || trail.fed >= fed) continue;
            oldest = entry.getKey();
            fed = trail.fed;
        }
        return oldest != null && TRAILS.remove(oldest) != null;
    }

    public static void tick(long gameTime) {
        for (Iterator<Trail> it = TRAILS.values().iterator(); it.hasNext(); ) {
            Trail trail = it.next();
            while (!trail.points.isEmpty() && gameTime - trail.points.peekLast().born > trail.kind.life) trail.points.removeLast();
            if (trail.points.isEmpty() && gameTime - trail.fed > 2) it.remove();
        }
    }

    public static void clear() {
        TRAILS.clear();
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick, ClientLevel level) {
        if (TRAILS.isEmpty()) return;
        Matrix4f pose = poseStack.last().pose();
        Vec3 cam = camera.getPosition();
        double now = level.getGameTime() + (double) partialTick;
        float day = level.getSkyDarken(partialTick);
        VertexConsumer smoke = buffers.getBuffer(BastionRenderTypes.translucentGlow(SMOKE));
        List<Engine> engines = new ArrayList<>();
        for (Map.Entry<Integer, Trail> entry : TRAILS.entrySet()) {
            Trail trail = entry.getValue();
            if (trail.points.isEmpty()) continue;
            // A flying rocket is drawn between its last two tick positions: start the ribbon at its nozzle as drawn
            // and leave out this tick's point, which already lies ahead of it.
            Entity rocket = trail.from;
            boolean flying = !trail.ended && rocket.isAlive() && now - trail.fed < 2; // a Javelin out of sight at the top is fed no more, and moves far off a tick later
            List<Point> points = new ArrayList<>(trail.points.size() + 1);
            if (flying) {
                Point newest = trail.points.peekFirst();
                // Where its model is drawn now, turned as it is: the last tick's nozzle lay beside it in a bend.
                Vec3 tail = trail.kind.engine > 0 ? rocket.getPosition(partialTick).add(0, rocket.getBbHeight() / 2, 0).subtract(rocket.getDeltaMovement().normalize().scale(trail.back))
                        : rocket.getPosition(partialTick).add(newest.pos.subtract(rocket.position()));
                points.add(new Point(tail, now, newest.distance - newest.pos.distanceTo(tail), newest.light));
            }
            for (Point point : trail.points) if (!flying || point.born < level.getGameTime()) points.add(point);
            List<Point> path = rounded(spaced(points, trail.kind.width));
            ribbon(smoke, pose, cam, trail.kind, path, now, flying && trail.kind.burns, day);
            if (flying && trail.kind.engine > 0) engines.add(new Engine(path, trail.kind, entry.getKey()));
        }
        // Each pass is written completely before the next buffer is asked for (switching ends the batch). The flame's body first
        // covers what is behind it: light alone turned white against a bright sky. (Its own render type: one with the smoke, the
        // two were sorted into each other in stripes.)
        VertexConsumer body = buffers.getBuffer(BastionRenderTypes.smoothLit(SoftBeam.GLOW));
        for (Engine engine : engines) flame(body, pose, cam, engine, now, 1.15f, 1.1f, EMBER, 0.85f);
        VertexConsumer glow = buffers.getBuffer(BastionRenderTypes.smoothGlow(SoftBeam.GLOW));
        Vector3f left = camera.getLeftVector(), up = camera.getUpVector();
        for (Engine engine : engines) {
            flame(glow, pose, cam, engine, now, 1, 0.8f, FLAME, 0.5f);
            flame(glow, pose, cam, engine, now, 0.5f, 0.45f, HOT, 0.85f);
            Vec3 at = engine.path.get(0).pos.subtract(cam);
            float size = engine.kind.engine * (float) Mth.clamp(at.length() / 32, 1, 1.8); // still a point of light far off
            MarkEffects.card(glow, pose, at, left, up, size, FLAME, 0.7f);
            MarkEffects.card(glow, pose, at, left, up, size * 0.4f, HOT, 1);
        }
    }

    /** A rocket's flame as drawn this frame: from the nozzle back along {@code path}. */
    private record Engine(List<Point> path, Kind kind, int id) {
    }

    /** One layer of the flame: a flickering tongue that tapers off along the way the rocket came, round its bends too. */
    private static void flame(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Engine engine, double now, float longer, float wider, int rgb, float alpha) {
        if (!engine.kind.burns || engine.path.size() < 2) return;
        float size = engine.kind.engine, flicker = 1 + (float) (0.1 * Math.sin(now * 2.7 + engine.id) + 0.07 * Math.sin(now * 4.9 + engine.id * 1.7));
        double length = (1.2 + 2.6 * size) * longer * flicker, done = 0;
        Vec3 last = engine.path.get(0).pos;
        List<Vec3> line = new ArrayList<>();
        line.add(last);
        for (int i = 1; i < engine.path.size() && done < length; i++) {
            Vec3 next = engine.path.get(i).pos, step = next.subtract(last);
            double far = step.length();
            if (far < 1e-3) continue;
            double use = Math.min(far, length - done);
            int parts = (int) Math.ceil(use / 0.4); // fine enough for it to taper roundly
            for (int p = 1; p <= parts; p++) line.add(last.add(step.scale(use * p / parts / far)));
            done += use;
            last = next;
        }
        SoftBeam.line(buffer, pose, cam, line, size * 0.5f * wider, rgb, alpha, Math.min(size * 0.3, done * 0.2), done * 0.8, 40);
    }

    /** {@code points} with the bends rounded: a turning missile's ticks lie blocks apart, and its trail showed the corners. */
    private static List<Point> rounded(List<Point> points) {
        int n = points.size();
        if (n < 3) return points;
        List<Point> round = new ArrayList<>(n * 2);
        for (int i = 0; i + 1 < n; i++) {
            Point a = points.get(Math.max(i - 1, 0)), b = points.get(i), c = points.get(i + 1), d = points.get(Math.min(i + 2, n - 1));
            round.add(b);
            Vec3 way = c.pos.subtract(b.pos).normalize();
            boolean straight = (a == b || way.dot(b.pos.subtract(a.pos).normalize()) > 0.9995) && (d == c || way.dot(d.pos.subtract(c.pos).normalize()) > 0.9995);
            if (straight) continue;
            for (int k = 1; k < BEND; k++) { // Catmull-Rom
                double t = (double) k / BEND, t2 = t * t, t3 = t2 * t;
                Vec3 at = a.pos.scale(-0.5 * t3 + t2 - 0.5 * t).add(b.pos.scale(1.5 * t3 - 2.5 * t2 + 1))
                        .add(c.pos.scale(-1.5 * t3 + 2 * t2 + 0.5 * t)).add(d.pos.scale(0.5 * t3 - 0.5 * t2));
                round.add(new Point(at, Mth.lerp(t, b.born, c.born), Mth.lerp(t, b.distance, c.distance), k * 2 < BEND ? b.light : c.light));
            }
        }
        round.add(points.get(n - 1));
        return round;
    }

    /**
     * {@code points} without those less than {@code step} past the one before or behind it: where the server corrects a
     * rocket's position it steps back a little, and a wide ribbon folded over itself there. Picked from the oldest on, so the
     * choice holds from frame to frame; the newest always stays.
     */
    private static List<Point> spaced(List<Point> points, double step) {
        List<Point> kept = new ArrayList<>(points.size());
        for (int i = points.size() - 1; i >= 0; i--) {
            int n = kept.size();
            Vec3 way = n == 0 ? null : points.get(i).pos.subtract(kept.get(n - 1).pos);
            boolean on = n == 0 || way.lengthSqr() >= step * step && (n < 2 || way.dot(kept.get(n - 1).pos.subtract(kept.get(n - 2).pos)) > 0);
            if (!on && i == 0 && n > 1) kept.remove(n - 1);
            if (on || i == 0) kept.add(points.get(i));
        }
        Collections.reverse(kept);
        return kept;
    }

    /**
     * The strip through {@code points} (newest first), each sized and faded by its own age. Neighbouring segments share
     * the edge at their common point (sideways from the averaged direction there), so the ribbon bends without seams. A
     * bent trail seen along its length turns its sideways from point to point and twisted into a fan of dark spikes: it
     * thins out where it turns that fast. A straight one keeps its sideways at any angle and stays whole.
     */
    private static void ribbon(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Kind kind, List<Point> points, double now, boolean burning, float day) {
        int n = points.size();
        if (n < 2) return;
        Vec3[] at = new Vec3[n], side = new Vec3[n]; // side: the unit sideways, null looking right along it
        float[] age = new float[n], shown = new float[n], half = new float[n];
        int[] colour = new int[n];
        for (int i = 0; i < n; i++) {
            age[i] = (float) Math.max(0, now - points.get(i).born);
            at[i] = rise(points.get(i).pos, age[i]);
        }
        for (int i = 0; i < n; i++) {
            Vec3 along = at[Math.max(i - 1, 0)].subtract(at[Math.min(i + 1, n - 1)]);
            Vec3 s = along.normalize().cross(cam.subtract(at[i]).normalize());
            double across = s.length();
            side[i] = across < 1e-5 ? null : s.scale(1 / across);
        }
        for (int i = 0; i < n; i++) {
            double turn = Math.min(together(side, i, i - 1), together(side, i, i + 1));
            shown[i] = alpha(kind, age[i]) * (float) Mth.clamp((turn - 0.5) / 0.4, 0, 1); // whole up to 25 degrees, gone at 60
            double seen = 0.011 * at[i].distanceTo(cam); // a thin one stays a line far off
            half[i] = 0.5f * (float) Math.max(width(kind, age[i], points.get(i).distance), Math.min(seen, 2.2 * kind.width));
            int smoke = shade(kind.rgb, points.get(i).light, day);
            colour[i] = burning && age[i] < 3 ? ImplosionEffects.mix(FLAME, smoke, age[i] / 3) : smoke;
        }
        for (int i = 0; i + 1 < n; i++) {
            if (side[i] == null || side[i + 1] == null) continue;
            Vec3 a = at[i], b = at[i + 1];
            Vec3 sa = side[i].scale(half[i]), sb = side[i + 1].scale(half[i + 1]);
            float alphaA = shown[i], alphaB = shown[i + 1];
            if (alphaA <= 0 && alphaB <= 0) continue;
            vertex(buffer, pose, b.add(sb).subtract(cam), colour[i + 1], alphaB, 0);
            vertex(buffer, pose, b.subtract(sb).subtract(cam), colour[i + 1], alphaB, 1);
            vertex(buffer, pose, a.subtract(sa).subtract(cam), colour[i], alphaA, 1);
            vertex(buffer, pose, a.add(sa).subtract(cam), colour[i], alphaA, 0);
        }
    }

    /** The cosine of the turn from sideways {@code i} to {@code j}; 1 past the ends. */
    private static double together(Vec3[] side, int i, int j) {
        if (j < 0 || j >= side.length) return 1;
        return side[i] == null || side[j] == null ? 0 : side[i].dot(side[j]);
    }

    /** Smoke drifts up a little as it ages. */
    private static Vec3 rise(Vec3 pos, float age) {
        return pos.add(0, age * 0.012, 0);
    }

    /** Thin at the nozzle, billowing out to about two and a half times as wide; a thick one swells and narrows a little along its way. */
    private static float width(Kind kind, float age, double distance) {
        float t = Mth.clamp(age / kind.life, 0, 1);
        float billow = 1 + 0.16f * Math.min(1, kind.width) * Mth.sqrt(t) * (float) (Math.sin(distance * 1.3) + Math.sin(distance * 0.57 + 2));
        return kind.width * (0.7f + 1.8f * Mth.sqrt(t)) * billow;
    }

    /** Fades in over the first two ticks (the flame is there), then thins out to nothing. */
    private static float alpha(Kind kind, float age) {
        float t = Mth.clamp(age / kind.life, 0, 1);
        return 0.95f * Mth.clamp(age / 2f, 0.3f, 1) * (1 - t) * Mth.sqrt(1 - t);
    }

    /** The smoke's colour in this light: never quite black, bluish at night. */
    private static int shade(int rgb, int light, float day) {
        float sky = LightTexture.sky(light) / 15f * day, lit = Math.max(LightTexture.block(light) / 15f, sky);
        return ImplosionEffects.mix(0x34363E, rgb, Mth.clamp(lit, 0, 1));
    }

    private static void vertex(VertexConsumer buffer, Matrix4f pose, Vec3 p, int rgb, float alpha, float v) {
        ImplosionEffects.glow(buffer, pose, p.x, p.y, p.z, rgb, alpha, 0.5f, v);
    }
}
