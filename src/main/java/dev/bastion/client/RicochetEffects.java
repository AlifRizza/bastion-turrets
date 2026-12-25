package dev.bastion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bastion.Bastion;
import dev.bastion.client.render.ArcRenderer;
import dev.bastion.client.render.BastionRenderTypes;
import dev.bastion.client.render.SoftBeam;
import dev.bastion.client.render.TracerRenderer;
import dev.bastion.client.vfx.VfxManager;
import dev.bastion.client.vfx.VfxParams;
import dev.bastion.client.vfx.VfxPresets;
import dev.bastion.network.RicochetLeg;
import dev.bastion.registry.BastionSounds;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The Reaper Marksman's bullet after its first hit (weapon.Ricochet, spec 2026-12-24, 4): a hot head with spinning fins that
 * sweeps in a smooth curve from target to target, leaving one unbroken ribbon for a moment so the whole hunt can be read, and
 * a sharp slash of light through whoever it hits. Hotter, amber to white, with every turn.
 */
public final class RicochetEffects {
    private static final int LIFE = 13, SAMPLES = 5, SLASH = 6, FLASH = 5, MOST = 64;
    private static final int[] HEAT = {0xFFA338, 0xFFBE62, 0xFFE0A8, 0xFFF6E6};
    private static final int WHITE = 0xFFFFFF;
    private static final ResourceLocation STREAK = Bastion.id("textures/vfx/arc.png"), GLOW = Bastion.id("textures/vfx/blast_glow.png");
    private static final Map<Integer, Flight> FLIGHTS = new LinkedHashMap<>();
    private static final List<Slash> SLASHES = new ArrayList<>();
    private static final List<Flash> FLASHES = new ArrayList<>();
    private static int clock;

    private record Point(Vec3 at, float born) {
    }

    private record Slash(Vec3 at, Vec3 direction, int step, int born) {
    }

    /** A leg and when, on this client's clock, the server's bullet gets to its end: the head runs behind and catches up. */
    private record Turn(RicochetLeg leg, int due) {
    }

    private record Flash(Vec3 at, Vec3 direction, int born) {
    }

    private static final class Flight {
        /** What the server sent and the head has not started on yet. */
        final Deque<Turn> legs = new ArrayDeque<>();
        /** Where the head has been, oldest first. */
        final Deque<Point> trail = new ArrayDeque<>();
        /** The straight shot has arrived: the first turn may start. */
        boolean landed, ended;
        @Nullable
        RicochetLeg leg;
        Vec3 from, direction, control, to, head;
        int age, ticks, waited, step;

        /** On its curve, {@code t} 0..1: it leaves the way it came and bends round to the target. */
        Vec3 at(double t) {
            double u = 1 - t;
            return from.scale(u * u).add(control.scale(2 * u * t)).add(to.scale(t * t));
        }
    }

    private RicochetEffects() {
    }

    public static void leg(RicochetLeg message) {
        Flight flight = FLIGHTS.get(message.bullet());
        if (flight == null) {
            Vec3 way = TracerRenderer.direction(message.bullet());
            Flight made = new Flight();
            made.direction = way != null ? way : message.to().subtract(message.from()).normalize();
            flight = made;
            if (FLIGHTS.size() >= MOST) FLIGHTS.remove(FLIGHTS.keySet().iterator().next());
            FLIGHTS.put(message.bullet(), made);
            TracerRenderer.onLanding(message.bullet(), () -> made.landed = true);
        }
        flight.legs.add(new Turn(message, clock + message.ticks()));
    }

    /** Light cut through a target along the bullet's way; {@code step} 0 = the straight shot. */
    public static void slash(Vec3 at, Vec3 direction, int step) {
        if (SLASHES.size() >= MOST) SLASHES.remove(0);
        SLASHES.add(new Slash(at, direction, Math.min(step, 3), clock)); // it grows with the first turns only: the last mobs stay in sight
    }

    /** The shot leaving the barrel: a long tongue of light ahead, short ones out of the brake's sides. */
    public static void flash(Vec3 muzzle, Vec3 direction) {
        if (FLASHES.size() >= MOST) FLASHES.remove(0);
        FLASHES.add(new Flash(muzzle, direction, clock));
    }

    public static void tick(ClientLevel level) {
        clock++;
        FLASHES.removeIf(flash -> clock - flash.born > FLASH);
        SLASHES.removeIf(slash -> clock - slash.born > SLASH);
        for (Iterator<Flight> it = FLIGHTS.values().iterator(); it.hasNext(); ) {
            Flight flight = it.next();
            while (!flight.trail.isEmpty() && clock - flight.trail.peekFirst().born > LIFE + 1) flight.trail.removeFirst();
            if (flight.ended ? flight.trail.isEmpty() : ++flight.waited > 60) {
                it.remove();
                continue;
            }
            if (flight.landed && !flight.ended) fly(level, flight);
        }
    }

    private static void fly(ClientLevel level, Flight flight) {
        // It lost its target on the way: the same turn again, from where the head is.
        Turn next = flight.legs.peek();
        if (flight.leg == null || next != null && next.leg.step() == flight.leg.step()) {
            if (next == null) return;
            start(level, flight, flight.legs.poll());
        }
        flight.waited = 0;
        Entity target = flight.leg.target() < 0 ? null : level.getEntity(flight.leg.target());
        if (target != null && target.isAlive()) flight.to = target.getBoundingBox().getCenter();
        int ticks = flight.ticks;
        for (int i = 1; i <= SAMPLES; i++) {
            flight.trail.addLast(new Point(flight.at(ease((flight.age + (double) i / SAMPLES) / ticks)), clock - 1 + (float) i / SAMPLES));
        }
        flight.age++;
        flight.head = flight.trail.peekLast().at;
        if (flight.age < ticks) return;
        Vec3 way = flight.to.subtract(flight.control);
        if (way.lengthSqr() > 1e-6) flight.direction = way.normalize();
        if (flight.leg.target() < 0) {
            flight.ended = true;
            return;
        }
        slash(flight.to, flight.direction, flight.leg.step());
        VfxManager.play(VfxPresets.REAPER_IMPACT, flight.to, flight.direction, VfxParams.of().color(0xFF000000 | heat(flight.leg.step())).normal(flight.direction.reverse()).seed(clock * 31L + flight.leg.target()));
        flight.leg = null;
    }

    private static void start(ClientLevel level, Flight flight, Turn turn) {
        RicochetLeg leg = turn.leg;
        boolean first = flight.head == null;
        flight.from = first ? leg.from() : flight.head;
        flight.leg = leg;
        flight.to = leg.to();
        flight.age = 0;
        flight.ticks = Mth.clamp(turn.due - clock + 1, 2, Math.max(2, leg.ticks()));
        flight.step = leg.step();
        double far = flight.from.distanceTo(flight.to);
        flight.control = flight.from.add(flight.direction.scale(leg.target() < 0 ? far * 0.5 : Math.min(far * 0.55, 3)));
        if (first) { // the ribbon starts on the straight shot, so the first bend shows
            for (int i = 12; i >= 0; i--) flight.trail.addLast(new Point(flight.from.subtract(flight.direction.scale(i * 0.7)), clock - 1 - i * 0.35f));
        }
        if (leg.target() >= 0) {
            level.playLocalSound(flight.from.x, flight.from.y, flight.from.z, BastionSounds.REAPER_TURN.get(), SoundSource.HOSTILE, 1.1f,
                    Math.min(1.6f, 0.86f + 0.16f * leg.step()), false);
        }
    }

    /** It gathers speed out of the bend. */
    private static double ease(double t) {
        return t * (0.72 + 0.28 * t);
    }

    private static int heat(int step) {
        return HEAT[Mth.clamp(step, 0, HEAT.length - 1)];
    }

    public static void clear() {
        FLIGHTS.clear();
        SLASHES.clear();
        FLASHES.clear();
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick) {
        if (FLIGHTS.isEmpty() && SLASHES.isEmpty() && FLASHES.isEmpty()) return;
        Vec3 cam = camera.getPosition();
        Matrix4f pose = poseStack.last().pose();
        float now = clock - 1 + partialTick;
        record Shown(List<Vec3> points, int rgb, boolean flying, float alpha) {
        }
        List<Shown> shown = new ArrayList<>();
        for (Flight flight : FLIGHTS.values()) {
            List<Vec3> points = new ArrayList<>();
            float newest = -1000;
            for (Iterator<Point> it = flight.trail.descendingIterator(); it.hasNext(); ) {
                Point p = it.next();
                if (p.born > now || p.born < now - LIFE) continue;
                newest = Math.max(newest, p.born);
                points.add(p.at);
            }
            if (points.size() < 2) continue;
            float rest = Math.max(0, now - newest - 1f / SAMPLES); // since the head was last seen moving
            shown.add(new Shown(points, heat(flight.step), rest < 0.6f && !(flight.ended && flight.leg != null && flight.leg.target() < 0 && rest > 0), 1 - rest / LIFE));
        }
        for (int pass = 0; pass < 3; pass++) {
            VertexConsumer buffer = buffers.getBuffer(pass == 0 ? BastionRenderTypes.translucentGlow(STREAK) : BastionRenderTypes.additiveGlow(STREAK));
            for (Shown s : shown) {
                ribbon(buffer, pose, cam, s.points, pass == 0 ? 0.62f : pass == 1 ? 0.40f : 0.14f, pass == 0 ? 0x5A2400 : pass == 1 ? s.rgb : WHITE,
                        s.alpha * (pass == 0 ? 0.55f : 1));
            }
        }
        VertexConsumer lines = buffers.getBuffer(BastionRenderTypes.additiveGlow(STREAK));
        for (Shown s : shown) if (s.flying) fins(lines, pose, cam, s.points, s.rgb, now);
        Vector3f left = camera.getLeftVector(), up = camera.getUpVector();
        VertexConsumer glow = buffers.getBuffer(BastionRenderTypes.smoothGlow(GLOW));
        for (Slash slash : SLASHES) slash(glow, pose, cam, slash, now);
        for (Flash flash : FLASHES) tongues(glow, pose, cam, flash, now);
        for (Shown s : shown) {
            if (!s.flying) continue;
            Vec3 at = s.points.get(0).subtract(cam);
            MarkEffects.card(glow, pose, at, left, up, 0.62f, s.rgb, 0.75f);
            MarkEffects.card(glow, pose, at, left, up, 0.24f, WHITE, 1);
        }
        for (Flash flash : FLASHES) {
            float t = (now - flash.born + 1) / FLASH;
            if (t < 0 || t > 1) continue;
            MarkEffects.card(glow, pose, flash.at.add(flash.direction.scale(0.25)).subtract(cam), left, up, 1.5f + 0.9f * t, HEAT[0], (1 - t) * (1 - t));
            MarkEffects.card(glow, pose, flash.at.add(flash.direction.scale(0.15)).subtract(cam), left, up, 0.75f, HEAT[2], (1 - t) * (1 - t));
        }
        for (Slash slash : SLASHES) {
            float t = (now - slash.born + 1) / SLASH;
            if (t < 0 || t > 1) continue;
            MarkEffects.card(glow, pose, slash.at.subtract(cam), left, up, (0.8f + 0.25f * slash.step) * (0.6f + 0.6f * t), heat(slash.step), (1 - t) * (1 - t));
        }
    }

    /** One unbroken band through {@code points} (the head first), thinner and fainter towards its end. */
    private static void ribbon(VertexConsumer buffer, Matrix4f pose, Vec3 cam, List<Vec3> points, float width, int rgb, float alpha) {
        int n = points.size();
        Vec3 last = null, lastSide = null;
        float lastAlpha = 0;
        for (int i = 0; i < n; i++) {
            Vec3 at = points.get(i), way = points.get(Math.max(i - 1, 0)).subtract(points.get(Math.min(i + 1, n - 1))), side = way.cross(cam.subtract(at));
            if (side.lengthSqr() < 1e-10) continue;
            float left = 1 - (float) i / n;
            side = side.normalize().scale(width * 0.5 * (0.35 + 0.65 * left) * Math.max(1, at.distanceTo(cam) / 18));
            float here = alpha * Math.min(1, left * 1.5f);
            at = at.subtract(cam);
            if (last != null) {
                ImplosionEffects.glow(buffer, pose, last.x + lastSide.x, last.y + lastSide.y, last.z + lastSide.z, rgb, lastAlpha, 0.5f, 0);
                ImplosionEffects.glow(buffer, pose, last.x - lastSide.x, last.y - lastSide.y, last.z - lastSide.z, rgb, lastAlpha, 0.5f, 1);
                ImplosionEffects.glow(buffer, pose, at.x - side.x, at.y - side.y, at.z - side.z, rgb, here, 0.5f, 1);
                ImplosionEffects.glow(buffer, pose, at.x + side.x, at.y + side.y, at.z + side.z, rgb, here, 0.5f, 0);
            }
            last = at;
            lastSide = side;
            lastAlpha = here;
        }
    }

    /** Four short blades of light round the head, turning as it flies. */
    private static void fins(VertexConsumer buffer, Matrix4f pose, Vec3 cam, List<Vec3> points, int rgb, float now) {
        Vec3 head = points.get(0), way = head.subtract(points.get(1));
        if (way.lengthSqr() < 1e-8) return;
        way = way.normalize();
        Vec3 side = way.cross(Math.abs(way.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), over = way.cross(side);
        for (int i = 0; i < 4; i++) {
            double a = now * 0.9 + i * Math.PI / 2;
            Vec3 out = side.scale(Math.cos(a)).add(over.scale(Math.sin(a)));
            List<Vec3> blade = List.of(head.add(way.scale(0.28)).add(out.scale(0.05)), head.add(out.scale(0.26)), head.subtract(way.scale(0.22)).add(out.scale(0.36)), head.subtract(way.scale(0.5)).add(out.scale(0.38)));
            ArcRenderer.strip(buffer, pose, cam, blade, 0.1f, rgb, 0.95f);
        }
    }

    private static void tongues(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Flash flash, float now) {
        float t = (now - flash.born + 1) / FLASH, rest = 1 - t;
        if (t < 0 || t > 1) return;
        Vec3 way = flash.direction, side = way.cross(Math.abs(way.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), over = way.cross(side);
        double grow = Math.sqrt(t);
        tongue(buffer, pose, cam, flash.at, way.scale(1.4 + 2.2 * grow), 0.62f * rest, rest);
        for (int i = 0; i < 4; i++) { // out of the brake, a little back
            Vec3 out = (i < 2 ? side : over).scale(i % 2 == 0 ? 1 : -1).subtract(way.scale(0.45));
            tongue(buffer, pose, cam, flash.at.subtract(way.scale(0.12)), out.scale(0.5 + 0.75 * grow), 0.30f * rest, 0.9f * rest);
        }
    }

    private static void tongue(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Vec3 from, Vec3 way, float width, float alpha) {
        double length = way.length();
        SoftBeam.draw(buffer, pose, cam, from, from.add(way), width * 0.75f, HEAT[0], alpha, 0.2 * length, 0.75 * length, 16);
        SoftBeam.draw(buffer, pose, cam, from, from.add(way.scale(0.85)), width * 0.32f, WHITE, alpha, 0.2 * length, 0.6 * length, 16);
    }

    private static void slash(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Slash slash, float now) {
        float t = (now - slash.born + 1) / SLASH;
        if (t < 0 || t > 1) return;
        double back = 0.7 + 0.2 * slash.step, on = (1.3 + 0.45 * slash.step) * (0.45 + 0.55 * Math.sqrt(t));
        Vec3 from = slash.at.subtract(slash.direction.scale(back * (1 - t))), to = slash.at.add(slash.direction.scale(on));
        float left = 1 - t;
        SoftBeam.draw(buffer, pose, cam, from, to, (0.3f + 0.07f * slash.step) * left, heat(slash.step), left, 0.3, on, 16);
        SoftBeam.draw(buffer, pose, cam, from, to, 0.12f * left, WHITE, left, 0.3, on, 16);
    }
}
