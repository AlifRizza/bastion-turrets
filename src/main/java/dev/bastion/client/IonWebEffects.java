package dev.bastion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bastion.client.render.BastionRenderTypes;
import dev.bastion.client.render.SoftBeam;
import dev.bastion.client.vfx.VfxManager;
import dev.bastion.client.vfx.VfxParams;
import dev.bastion.client.vfx.VfxPresets;
import dev.bastion.config.BastionClientConfig;
import dev.bastion.network.IonWebEvent;
import dev.bastion.network.ResonanceBurst;
import dev.bastion.registry.BastionSounds;
import dev.bastion.weapon.IonWebs;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Phased Ion Resonator (spec 2026-12-25, 4): everything is a standing wave. A thread is a string that swings between still,
 * bright points, two strands mirroring each other, not a jagged bolt; the Web Zone is a thin film between the threads with
 * ripples running out from the main target; the swing gets tighter and whiter just before the web goes; and a blast is
 * three thin rings on different axes, like an atom's orbits. The mobs inside stay plain to see.
 */
public final class IonWebEffects {
    private static final int WHITE = 0xF4F7FF, DEEP = 0x5B6CFF;
    private static final int GROW = 4, BURST = 11, SHOT = 9, MAX_WEBS = 24, MAX_BURSTS = 64, MAX_JUMPS = 40, SOUNDS_PER_TICK = 2, FILM_OUT = 6, FILM_ACROSS = 4;
    /** Farther off, strings and rings are drawn in fewer pieces and without the finest layers. */
    private static final double NEAR = 22;
    private static final Map<Integer, Web> WEBS = new HashMap<>();
    private static final List<Burst> BURSTS = new ArrayList<>();
    private static final List<Shot> SHOTS = new ArrayList<>();
    private static final Map<BlockPos, Sphere> SPHERES = new HashMap<>();
    private static long soundTick;
    private static int sounds;

    /** One tied mob; it keeps its last place once its entity is gone. */
    private static final class Node {
        final int id;
        Vec3 at;

        Node(int id) {
            this.id = id;
        }
    }

    private static final class Web {
        final List<Node> nodes = new ArrayList<>();
        final int ticks, color;
        int age;

        Web(int ticks, int color) {
            this.ticks = ticks;
            this.color = color;
        }
    }

    private static final class Burst {
        final Vec3 at;
        final float radius, turn;
        /** The ground under it (far below when there is none): its rings close towards it instead of being cut off by it. */
        final double ground;
        final int color;
        int age;

        Burst(Vec3 at, float radius, int color, float turn, double ground) {
            this.ground = ground;
            this.at = at;
            this.radius = radius;
            this.color = color;
            this.turn = turn;
        }
    }

    private static final class Shot {
        final Vec3 from, to;
        final int color;
        final float size;
        int age;

        Shot(Vec3 from, Vec3 to, int color, float size) {
            this.size = size;
            this.from = from;
            this.to = to;
            this.color = color;
        }
    }

    /** The ball of a Resonator in sight: set anew every tick (ClientTurret). */
    private static final class Sphere {
        Vec3 at;
        List<Vec3> tips = List.of();
        float charge, before;
        int color, unfed;
    }

    private IonWebEffects() {
    }

    // --- what happens ----------------------------------------------------------------------------------

    public static void web(ClientLevel level, IonWebEvent event) {
        if (WEBS.size() >= MAX_WEBS) return;
        Web web = new Web(event.ticks(), event.color() & 0xFFFFFF);
        for (int id : event.members()) {
            Node node = new Node(id);
            Entity entity = level.getEntity(id);
            if (entity == null) continue;
            node.at = entity.getBoundingBox().getCenter();
            web.nodes.add(node);
        }
        if (web.nodes.isEmpty()) return;
        WEBS.put(event.web(), web);
        Vec3 at = web.nodes.get(0).at;
        level.playLocalSound(at.x, at.y, at.z, BastionSounds.ION_RESONATOR_WEB.get(), SoundSource.HOSTILE, 1.1f, 0.97f + level.random.nextFloat() * 0.06f, false);
    }

    public static void burst(ClientLevel level, ResonanceBurst event) {
        Web web = WEBS.get(event.web());
        if (web != null && web.nodes.removeIf(node -> node.id == event.entity()) && web.nodes.isEmpty()) WEBS.remove(event.web()); // drawn before the next tick: a web is never empty
        if (BURSTS.size() >= MAX_BURSTS) BURSTS.remove(0);
        if (event.radius() <= 0) return; // it got away: only off the web
        int color = event.color() & 0xFFFFFF;
        BlockHitResult down = level.clip(new ClipContext(event.at(), event.at().add(0, -event.radius() - 1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
        BURSTS.add(new Burst(event.at(), event.radius(), color, level.random.nextFloat() * Mth.TWO_PI, down.getType() == HitResult.Type.MISS ? -1e9 : down.getLocation().y));
        VfxManager.play(VfxPresets.ION_BURST, event.at(), new Vec3(0, 1, 0), VfxParams.of().color(0xFF000000 | color).normal(new Vec3(0, 1, 0)).seed(event.entity()));
        if (level.getGameTime() != soundTick) {
            soundTick = level.getGameTime();
            sounds = 0;
        }
        if (sounds++ < SOUNDS_PER_TICK) {
            level.playLocalSound(event.at().x, event.at().y, event.at().z, BastionSounds.ION_RESONATOR_BURST.get(), SoundSource.HOSTILE, 1.2f, 0.92f + level.random.nextFloat() * 0.16f, false);
        }
    }

    public static void shot(Vec3 from, Vec3 to, int color) {
        SHOTS.add(new Shot(from, to, color & 0xFFFFFF, 1));
    }

    /** The Ion Projector Mk2's field where it jumped to: a small string to each it zaps, not the first field's straight beams. */
    static void jump(Vec3 from, Vec3 to, int color) {
        if (SHOTS.size() < MAX_JUMPS) SHOTS.add(new Shot(from, to, color & 0xFFFFFF, 0.55f));
    }

    /** {@code tips}: the ends of its pillars; {@code charge}: 0 at rest to 1 as it fires. */
    public static void sphere(BlockPos turret, Vec3 at, List<Vec3> tips, float charge, int color) {
        Sphere sphere = SPHERES.computeIfAbsent(turret, k -> new Sphere());
        sphere.at = at;
        sphere.tips = tips;
        sphere.before = sphere.unfed > 1 ? charge : sphere.charge;
        sphere.charge = charge;
        sphere.color = color & 0xFFFFFF;
        sphere.unfed = 0;
    }

    public static void tick(ClientLevel level) {
        for (Web web : WEBS.values()) web.nodes.removeIf(node -> level.getEntity(node.id) == null); // gone without a blast: exploded itself, despawned, out of sight
        WEBS.values().removeIf(web -> web.nodes.isEmpty() || ++web.age > web.ticks + 60);
        BURSTS.removeIf(burst -> ++burst.age >= BURST);
        SHOTS.removeIf(shot -> ++shot.age >= SHOT);
        SPHERES.values().removeIf(sphere -> ++sphere.unfed > 2);
    }

    public static void clear() {
        WEBS.clear();
        BURSTS.clear();
        SHOTS.clear();
        SPHERES.clear();
    }

    // --- drawing ---------------------------------------------------------------------------------------

    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick, ClientLevel level) {
        if (WEBS.isEmpty() && BURSTS.isEmpty() && SHOTS.isEmpty() && SPHERES.isEmpty()) return;
        Matrix4f pose = poseStack.last().pose();
        Vec3 cam = camera.getPosition();
        double now = level.getGameTime() + (double) partialTick;
        for (Web web : WEBS.values()) follow(level, web, partialTick);
        VertexConsumer film = buffers.getBuffer(BastionRenderTypes.smoothLit(SoftBeam.GLOW));
        for (Web web : WEBS.values()) film(film, pose, cam, web, now, partialTick);
        // Each once as a body of colour, which covers what is behind it (light alone turned white by day), then as light on top.
        Vector3f left = camera.getLeftVector(), up = camera.getUpVector();
        for (boolean body : new boolean[]{true, false}) {
            VertexConsumer buffer = body ? film : buffers.getBuffer(BastionRenderTypes.smoothGlow(SoftBeam.GLOW));
            for (Web web : WEBS.values()) threads(buffer, body, pose, cam, web, now, partialTick, left, up);
            for (Shot shot : SHOTS) shot(buffer, body, pose, cam, shot, now, partialTick, left, up);
            for (Sphere sphere : SPHERES.values()) sphere(buffer, body, pose, cam, sphere, now, partialTick, left, up);
            for (Burst burst : BURSTS) burst(buffer, body, pose, cam, burst, partialTick, left, up);
        }
    }

    private static void follow(ClientLevel level, Web web, float partialTick) {
        for (Node node : web.nodes) {
            Entity entity = level.getEntity(node.id);
            if (entity != null) node.at = entity.getPosition(partialTick).add(0, entity.getBbHeight() * 0.55, 0);
        }
    }

    private static boolean low() {
        return VfxManager.quality() == BastionClientConfig.VfxQuality.LOW;
    }

    /** 0 at first to 1 when the web is about to go: it tightens over its last second. */
    private static float strain(Web web, float partialTick) {
        return Mth.clamp((web.age + partialTick - web.ticks + 20) / 20, 0, 1);
    }

    private static float grown(Web web, float partialTick) {
        float t = Mth.clamp((web.age + partialTick) / GROW, 0, 1);
        return 1 - (1 - t) * (1 - t);
    }

    /** The others in order round the first one, seen from above. */
    private static List<Node> around(Web web) {
        Vec3 hub = web.nodes.get(0).at;
        List<Node> rim = new ArrayList<>(web.nodes.subList(1, web.nodes.size()));
        rim.sort(Comparator.comparingDouble(n -> Math.atan2(n.at.z - hub.z, n.at.x - hub.x)));
        return rim;
    }

    private static void film(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Web web, double now, float partialTick) {
        if (web.nodes.size() < 3 || low()) return;
        Vec3 hub = web.nodes.get(0).at;
        List<Node> rim = around(web);
        float grown = grown(web, partialTick), strain = strain(web, partialTick);
        for (int i = 0; i < rim.size(); i++) {
            Vec3 a = rim.get(i).at, b = rim.get((i + 1) % rim.size()).at;
            if (!IonWebs.spans(hub, a, b)) continue;
            Vec3[] last = null;
            for (int s = 0; s <= FILM_OUT; s++) {
                Vec3[] row = new Vec3[FILM_ACROSS + 1];
                for (int t = 0; t <= FILM_ACROSS; t++) row[t] = hub.lerp(a.lerp(b, (double) t / FILM_ACROSS), (double) s / FILM_OUT * grown);
                if (last != null) {
                    for (int t = 0; t < FILM_ACROSS; t++) {
                        filmPoint(buffer, pose, cam, last[t], hub, web, now, strain, grown);
                        filmPoint(buffer, pose, cam, row[t], hub, web, now, strain, grown);
                        filmPoint(buffer, pose, cam, row[t + 1], hub, web, now, strain, grown);
                        filmPoint(buffer, pose, cam, last[t + 1], hub, web, now, strain, grown);
                    }
                }
                last = row;
            }
        }
    }

    private static void filmPoint(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Vec3 at, Vec3 hub, Web web, double now, float strain, float grown) {
        double away = at.distanceTo(hub), wave = 0.5 + 0.5 * Math.sin(away * 2.1 - now * (0.42 + 0.5 * strain));
        double height = 0.09 * Math.sin(away * 2.1 - now * 0.42);
        float alpha = (float) (0.1 + 0.26 * wave * wave) * grown * (1 + 0.4f * strain);
        int rgb = ImplosionEffects.mix(DEEP, web.color, (float) wave);
        Vec3 p = at.add(0, height, 0).subtract(cam);
        buffer.vertex(pose, (float) p.x, (float) p.y, (float) p.z).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, Math.round(255 * Mth.clamp(alpha, 0, 1)))
                .uv(0.5f, 0.5f).uv2(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
    }

    private static void threads(VertexConsumer glow, boolean body, Matrix4f pose, Vec3 cam, Web web, double now, float partialTick, Vector3f left, Vector3f up) {
        float grown = grown(web, partialTick), strain = strain(web, partialTick);
        Vec3 hub = web.nodes.get(0).at;
        List<Node> rim = around(web);
        for (int i = 0; i < rim.size(); i++) {
            Node node = rim.get(i), next = rim.get((i + 1) % rim.size());
            string(glow, body, pose, cam, hub, hub.lerp(node.at, grown), now + node.id, 1, strain, web.color, 0.9f, left, up);
            if (!low() && rim.size() > 1 && grown >= 1 && IonWebs.spans(hub, node.at, next.at)) string(glow, body, pose, cam, node.at, next.at, now * 0.9 + node.id * 3, 0.75f, strain, web.color, 0.6f, left, up);
        }
        if (body) return;
        for (Node node : web.nodes) {
            Vec3 at = node.at.subtract(cam);
            float beat = 1 + 0.12f * Mth.sin((float) (now * (0.7 + strain) + node.id)), far = (float) Math.max(1, at.length() / 30);
            MarkEffects.card(glow, pose, at, left, up, (0.62f + 0.35f * strain) * beat * far, web.color, 0.42f + 0.3f * strain);
            MarkEffects.card(glow, pose, at, left, up, (0.2f + 0.12f * strain) * beat * far, WHITE, 0.8f);
        }
    }

    /**
     * A string from {@code from} to {@code to}: two strands swinging against each other between points that stand still, each
     * of those a small light. {@code strain} doubles the swing's pace and turns it white.
     */
    private static void string(VertexConsumer glow, boolean body, Matrix4f pose, Vec3 cam, Vec3 from, Vec3 to, double now, float size, float strain, int color, float alpha, Vector3f left, Vector3f up) {
        Vec3 way = to.subtract(from);
        double length = way.length();
        if (length < 0.15) return;
        way = way.scale(1 / length);
        Vec3 side = way.cross(Math.abs(way.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), over = side.cross(way);
        double off = from.lerp(to, 0.5).distanceTo(cam);
        int loops = Math.max(1, (int) Math.round(length * (0.75 + 0.45 * strain)));
        boolean fine = off < NEAR && !low();
        int steps = Mth.clamp(loops * (fine ? 8 : 4), 4, 96);
        double swing = Math.cos(now * (0.85 + 1.1 * strain)) * 0.17 * size * (1 + 0.5 * strain), sway = Math.sin(now * (0.6 + 0.8 * strain)) * 0.08 * size;
        List<Vec3> one = new ArrayList<>(steps + 1), two = new ArrayList<>(steps + 1);
        for (int i = 0; i <= steps; i++) {
            double s = (double) i / steps, wave = Math.sin(s * loops * Math.PI);
            Vec3 on = from.lerp(to, s), out = over.scale(wave * swing).add(side.scale(wave * sway));
            one.add(on.add(out));
            two.add(on.subtract(out));
        }
        int hot = ImplosionEffects.mix(color, WHITE, 0.45f + 0.5f * strain);
        double ends = Math.min(0.3, length / 4);
        if (body) {
            int deep = ImplosionEffects.mix(DEEP, color, 0.5f * strain);
            SoftBeam.line(glow, pose, cam, one, 0.15f * size, deep, alpha, ends, ends, 26);
            SoftBeam.line(glow, pose, cam, two, 0.15f * size, deep, alpha, ends, ends, 26);
            return;
        }
        SoftBeam.line(glow, pose, cam, one, 0.045f * size, hot, 0.75f * alpha, ends, ends, 26);
        SoftBeam.line(glow, pose, cam, two, 0.045f * size, hot, 0.75f * alpha, ends, ends, 26);
        if (!fine) return;
        SoftBeam.draw(glow, pose, cam, from, to, 0.36f * size, color, 0.24f * alpha, ends, ends, 30);
        for (int i = 1; i < loops; i++) MarkEffects.card(glow, pose, from.lerp(to, (double) i / loops).subtract(cam), left, up, 0.12f * size, WHITE, 0.75f * alpha);
    }

    private static void shot(VertexConsumer glow, boolean body, Matrix4f pose, Vec3 cam, Shot shot, double now, float partialTick, Vector3f left, Vector3f up) {
        float t = (shot.age + partialTick) / SHOT, fade = (1 - t) * (1 - t);
        double length = shot.from.distanceTo(shot.to), ends = Math.min(0.8, length / 3);
        string(glow, body, pose, cam, shot.from, shot.to, now * 1.6, shot.size * (1.5f + 1.6f * t), 0.3f, shot.color, 0.85f * fade, left, up);
        if (body) {
            SoftBeam.draw(glow, pose, cam, shot.from, shot.to, shot.size * 0.6f * (1 - 0.4f * t), DEEP, 0.85f * fade, ends, ends, 30);
            return;
        }
        SoftBeam.draw(glow, pose, cam, shot.from, shot.to, shot.size * 0.9f * (1 - 0.4f * t), shot.color, 0.4f * fade, ends, ends, 30);
        SoftBeam.draw(glow, pose, cam, shot.from, shot.to, shot.size * 0.22f * (1 - 0.6f * t), WHITE, fade, ends, ends, 30);
        MarkEffects.card(glow, pose, shot.from.subtract(cam), left, up, shot.size * 1.9f * (1 - 0.5f * t), shot.color, 0.8f * fade);
        MarkEffects.card(glow, pose, shot.to.subtract(cam), left, up, shot.size * 1.3f * (0.6f + 0.8f * t), shot.color, 0.8f * fade);
        MarkEffects.card(glow, pose, shot.to.subtract(cam), left, up, shot.size * 0.5f * (1 - t), WHITE, fade);
    }

    /** The ball: a soft light that quivers, and while it charges a string from each pillar into it. */
    private static void sphere(VertexConsumer glow, boolean body, Matrix4f pose, Vec3 cam, Sphere sphere, double now, float partialTick, Vector3f left, Vector3f up) {
        float charge = Mth.lerp(partialTick, sphere.before, sphere.charge);
        Vec3 at = sphere.at.subtract(cam);
        double off = at.length();
        if (off > 0.8) at = at.scale((off - 0.42) / off); // before the model's ball, which it wraps in light, behind the pillars this side of it
        double quiver = 0.03 * Math.sin(now * 2.3) + 0.02 * Math.sin(now * 3.7 + 1);
        float size = (float) (0.5 + quiver + 0.35 * charge);
        if (body) MarkEffects.card(glow, pose, at, left, up, size * 1.25f, DEEP, 0.95f);
        else {
            MarkEffects.card(glow, pose, at, left, up, size * 2.1f, sphere.color, 0.3f + 0.35f * charge);
            MarkEffects.card(glow, pose, at, left, up, size * 1.05f, sphere.color, 0.6f);
            MarkEffects.card(glow, pose, at, left, up, size * 0.6f, WHITE, 0.55f + 0.45f * charge);
        }
        if (charge <= 0.02f) return;
        for (int i = 0; i < sphere.tips.size(); i++) {
            Vec3 tip = sphere.tips.get(i);
            string(glow, body, pose, cam, tip, tip.lerp(sphere.at, Math.min(1, charge * 1.6)), now * 1.3 + i * 5, 0.55f + 0.3f * charge, charge, sphere.color, 0.9f * charge, left, up);
        }
    }

    /** The arcs of a closed ring that lie above {@code ground}; its first and last point are the same. */
    private static List<List<Vec3>> above(List<Vec3> ring, double ground) {
        int n = ring.size() - 1, start = 0;
        while (start < n && ring.get(start).y > ground) start++; // from a point below, so no arc is split at the ring's seam
        List<List<Vec3>> arcs = new ArrayList<>();
        List<Vec3> arc = new ArrayList<>();
        for (int i = 0; i <= n; i++) {
            Vec3 point = ring.get((start + i) % n);
            if (point.y > ground) arc.add(point);
            else if (!arc.isEmpty()) {
                if (arc.size() > 1) arcs.add(arc);
                arc = new ArrayList<>();
            }
        }
        return arcs;
    }

    /** Three thin rings on their own axes, out to the blast's reach and gone, round a short flash. */
    private static void burst(VertexConsumer glow, boolean body, Matrix4f pose, Vec3 cam, Burst burst, float partialTick, Vector3f left, Vector3f up) {
        float t = (burst.age + partialTick) / BURST, out = 1 - (1 - t) * (1 - t) * (1 - t), fade = 1 - t * t;
        float radius = burst.radius * out;
        boolean fine = burst.at.distanceTo(cam) < NEAR && !low();
        for (int ring = 0; ring < 3; ring++) {
            double turn = burst.turn + ring * Math.PI * 2 / 3 + t * 0.9, lean = 1.05; // each plane leans the same way off the vertical, a third of a turn on
            Vec3 normal = new Vec3(Math.sin(lean) * Math.cos(turn), Math.cos(lean), Math.sin(lean) * Math.sin(turn));
            Vec3 a = normal.cross(new Vec3(0, 1, 0)).normalize(), b = normal.cross(a);
            int steps = fine ? 48 : 24;
            List<Vec3> points = new ArrayList<>(steps + 1);
            for (int i = 0; i <= steps; i++) {
                double angle = Math.PI * 2 * i / steps, r = radius * (1 + 0.018 * (1 - t) * Math.sin(angle * 6 + t * 14)); // it rings as it goes
                points.add(burst.at.add(a.scale(Math.cos(angle) * r)).add(b.scale(Math.sin(angle) * r)));
            }
            boolean whole = points.stream().allMatch(p -> p.y > burst.ground);
            for (List<Vec3> arc : whole ? List.of(points) : above(points, burst.ground)) {
                double ends = whole ? 0 : 0.5;
                if (body) SoftBeam.line(glow, pose, cam, arc, 0.34f * (1 - 0.65f * t), DEEP, 0.9f * fade, ends, ends, 30);
                else {
                    if (fine) SoftBeam.line(glow, pose, cam, arc, 0.42f * (1 - 0.6f * t), burst.color, 0.4f * fade, ends, ends, 30);
                    SoftBeam.line(glow, pose, cam, arc, 0.06f * (1 - 0.4f * t), WHITE, 0.7f * fade, ends, ends, 30);
                }
            }
        }
        if (body) return;
        float flash = Math.max(0, 1 - t * 2.2f);
        MarkEffects.card(glow, pose, burst.at.subtract(cam), left, up, burst.radius * (0.5f + 0.6f * out), burst.color, 0.75f * flash);
        MarkEffects.card(glow, pose, burst.at.subtract(cam), left, up, radius * 1.1f, burst.color, 0.28f * (1 - t) * (1 - t));
        MarkEffects.card(glow, pose, burst.at.subtract(cam), left, up, burst.radius * 0.28f, WHITE, flash);
    }
}
