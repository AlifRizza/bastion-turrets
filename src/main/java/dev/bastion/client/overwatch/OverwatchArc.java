package dev.bastion.client.overwatch;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bastion.client.MarkEffects;
import dev.bastion.client.render.BastionRenderTypes;
import dev.bastion.client.render.SoftBeam;
import dev.bastion.registry.BastionWeaponTypes;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.weapon.Ballistics;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponType;
import dev.bastion.weapon.types.ClusterBatteryWeapon;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Overwatch arc indicator (PLAN "Overwatch Link"; anew in 0.6.9, user 2026-12-25): for a weapon that lobs its shots, a ribbon
 * of light along the very path the shot will fly, lights running down it towards the target, and where it lands a ring as
 * wide as what it does there, lying on the ground as that rises and falls, rings closing in on its middle and a beam of light
 * standing on it. All of it also shows faintly through hills and walls. Red when it cannot fire there: no path, the ring in
 * pieces round a cross.
 */
public final class OverwatchArc {
    private static final int RED = 0xFF3A30, WHITE = 0xFFFFFF;
    /** Blocks between two of the lights that run along the path, how long each is, and how far it goes a tick. */
    private static final double GAP = 7, COMET = 2.6, PACE = 0.55;

    private OverwatchArc() {
    }

    /** What is drawn this frame: the paths of the shots, thinner ones where a volley opens up, and the ring they end in. */
    private record Aim(List<List<Vec3>> paths, List<List<Vec3>> fans, Vec3 landing, List<Vec3> ring, double radius, int colour, boolean ok) {
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick, ClientLevel level) {
        TurretBaseBlockEntity base = OverwatchClient.turret(level);
        Vec3 point = OverwatchClient.aimPoint();
        WeaponData data = base == null ? null : base.inventory().weaponData();
        WeaponType type = data == null ? null : BastionWeaponTypes.REGISTRY.get().getValue(data.type());
        if (point == null || type == null) return;
        Aim aim = type instanceof ClusterBatteryWeapon ? cluster(level, base, data, point) : type.ballistic() ? lob(level, base, data, point) : null;
        if (aim == null) return;
        Matrix4f pose = poseStack.last().pose();
        Vec3 cam = camera.getPosition();
        Vector3f left = camera.getLeftVector(), up = camera.getUpVector();
        double now = level.getGameTime() % 24000 + (double) partialTick;
        draw(buffers.getBuffer(BastionRenderTypes.smoothThrough(SoftBeam.GLOW)), pose, cam, aim, now, 0.28f, left, up);
        shade(buffers.getBuffer(BastionRenderTypes.smoothLit(SoftBeam.GLOW)), pose, cam, aim);
        draw(buffers.getBuffer(BastionRenderTypes.smoothGlow(SoftBeam.GLOW)), pose, cam, aim, now, 1, left, up);
    }

    /** One shell's path, to the first block in its way. */
    private static Aim lob(ClientLevel level, TurretBaseBlockEntity base, WeaponData data, Vec3 point) {
        Ballistics.Launch launch = OverwatchClient.canFire() ? Ballistics.solve(base, data, point) : null;
        // What it does there: its blast, or the fire it leaves when that reaches farther.
        double radius = Math.max(data.params().getOrDefault("blast_radius", 0.8f), data.params().getOrDefault("patch_radius", 0f));
        if (launch == null) return new Aim(List.of(), List.of(), point, ring(level, point, radius), radius, RED, false);
        double gravity = data.param("gravity");
        List<Vec3> path = new ArrayList<>(List.of(launch.muzzle()));
        for (double t = 1; ; t++) {
            Vec3 last = path.get(path.size() - 1), next = launch.at(Math.min(t, launch.ticks()), gravity);
            BlockHitResult hit = level.clip(new ClipContext(last, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, Minecraft.getInstance().player));
            boolean blocked = hit.getType() != HitResult.Type.MISS;
            path.add(blocked ? hit.getLocation() : next);
            if (blocked || t >= launch.ticks()) break;
        }
        Vec3 landing = path.get(path.size() - 1);
        return new Aim(List.of(path), List.of(), landing, ring(level, landing, radius), radius, data.energyColor() & 0xFFFFFF, true);
    }

    /** A Cluster Battery's volley: the four rockets' paths to where they split, from there a fan down to the area their bomblets cover. */
    private static Aim cluster(ClientLevel level, TurretBaseBlockEntity base, WeaponData data, Vec3 point) {
        ClusterBatteryWeapon.Volley volley = OverwatchClient.canFire() ? ClusterBatteryWeapon.crosshairVolley(base) : null;
        if (volley == null) {
            double radius = data.param("spread_radius");
            return new Aim(List.of(), List.of(), point, ring(level, point, radius), radius, RED, false);
        }
        double gravity = data.param("gravity");
        Vec3 moved = point.subtract(volley.centre()).scale(1.0 / volley.ticks()); // planned once a tick: carried along with the crosshair in between
        List<Vec3> ring = ring(level, point, volley.spread());
        List<List<Vec3>> paths = new ArrayList<>(), fans = new ArrayList<>();
        for (int i = 0; i < volley.mouths().size(); i++) {
            Ballistics.Launch launch = new Ballistics.Launch(volley.mouths().get(i), volley.velocities().get(i), volley.ticks());
            List<Vec3> path = new ArrayList<>();
            for (int t = 0; t <= volley.ticks(); t++) path.add(launch.at(t, gravity).add(moved.scale(t)));
            paths.add(path);
            Vec3 split = path.get(path.size() - 1);
            int nearest = 0; // each opens over its own quarter of the ring
            for (int k = 1; k < ring.size(); k++) if (ring.get(k).distanceToSqr(split) < ring.get(nearest).distanceToSqr(split)) nearest = k;
            for (int k = -1; k <= 1; k++) fans.add(List.of(split, ring.get(Math.floorMod(nearest + k * ring.size() / 12, ring.size() - 1))));
        }
        return new Aim(paths, fans, point, ring, volley.spread(), data.energyColor() & 0xFFFFFF, true);
    }

    /** A closed circle on the ground round {@code centre}: at each point as high as the floor is there, within reach of a step or two. */
    private static List<Vec3> ring(ClientLevel level, Vec3 centre, double radius) {
        int points = Mth.clamp((int) (radius * 14), 32, 96);
        double reach = Math.min(4, 1 + radius / 3), height = centre.y;
        List<Vec3> ring = new ArrayList<>(points + 1);
        for (int i = 0; i < points; i++) {
            double a = i * 2 * Math.PI / points;
            Vec3 at = centre.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
            BlockHitResult floor = level.clip(new ClipContext(at.add(0, reach, 0), at.add(0, -reach, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
            if (floor.getType() != HitResult.Type.MISS && !floor.isInside()) height = floor.getLocation().y; // over a hole it goes on as high as it was
            ring.add(new Vec3(at.x, height + 0.07, at.z));
        }
        ring.add(ring.get(0));
        return ring;
    }

    /** Under the light, a dark edge: it stands out from a bright sky and a bright floor. */
    private static void shade(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Aim aim) {
        int dark = (aim.colour >> 16 & 255) / 4 << 16 | (aim.colour >> 8 & 255) / 5 << 8 | (aim.colour & 255) / 5;
        for (List<Vec3> path : aim.paths) SoftBeam.line(buffer, pose, cam, path, 0.26f, dark, 0.62f, 2.5, 0.3, 14);
        for (List<Vec3> fan : aim.fans) SoftBeam.draw(buffer, pose, cam, fan.get(0), fan.get(1), 0.11f, aim.colour, 0.8f, 0.5, 1.5, 14); // light alone turned white against the sky
        if (aim.ok) SoftBeam.line(buffer, pose, cam, aim.ring, 0.30f, dark, 0.7f, 0, 0, 14);
        else for (List<Vec3> piece : pieces(aim.ring)) SoftBeam.line(buffer, pose, cam, piece, 0.30f, dark, 0.7f, 0.3, 0.3, 14);
    }

    private static void draw(VertexConsumer glow, Matrix4f pose, Vec3 cam, Aim aim, double now, float strength, Vector3f left, Vector3f up) {
        boolean one = aim.paths.size() <= 1;
        for (List<Vec3> path : aim.paths) {
            SoftBeam.line(glow, pose, cam, path, one ? 0.21f : 0.16f, aim.colour, 0.62f * strength, 2.5, 0.3, 14);
            SoftBeam.line(glow, pose, cam, path, one ? 0.07f : 0.05f, WHITE, 0.55f * strength, 2.5, 0.3, 14);
            double length = 0;
            for (int i = 1; i < path.size(); i++) length += path.get(i).distanceTo(path.get(i - 1));
            for (double head = now * PACE % GAP; head < length; head += GAP) {
                List<Vec3> comet = stretch(path, head - COMET, head);
                if (comet.size() < 2) continue;
                float near = (float) Mth.clamp(head / 4, 0, 1);
                SoftBeam.line(glow, pose, cam, comet, 0.30f, aim.colour, 0.9f * strength * near, COMET * 0.85, 0.35, 14);
                SoftBeam.line(glow, pose, cam, comet, 0.12f, WHITE, strength * near, COMET * 0.8, 0.25, 14);
            }
        }
        for (List<Vec3> fan : aim.fans) SoftBeam.draw(glow, pose, cam, fan.get(0), fan.get(1), 0.10f, aim.colour, 0.14f * strength, 0.5, 1.5, 14);
        if (!aim.ok) {
            for (List<Vec3> piece : pieces(aim.ring)) {
                SoftBeam.line(glow, pose, cam, piece, 0.22f, aim.colour, 0.9f * strength, 0.3, 0.3, 14);
                SoftBeam.line(glow, pose, cam, piece, 0.07f, WHITE, 0.5f * strength, 0.3, 0.3, 14);
            }
            double arm = Math.min(0.55 * aim.radius, 1.6) * Math.sqrt(0.5);
            for (int side : new int[]{-1, 1}) {
                Vec3 a = aim.landing.add(-arm, 0.1, -arm * side), b = aim.landing.add(arm, 0.1, arm * side);
                SoftBeam.draw(glow, pose, cam, a, b, 0.24f, aim.colour, 0.95f * strength, 0.3, 0.3, 14);
                SoftBeam.draw(glow, pose, cam, a, b, 0.07f, WHITE, 0.55f * strength, 0.3, 0.3, 14);
            }
            return;
        }
        float beat = 0.85f + 0.15f * Mth.sin((float) now * 0.35f);
        SoftBeam.line(glow, pose, cam, aim.ring, 0.24f, aim.colour, 0.9f * beat * strength, 0, 0, 14);
        SoftBeam.line(glow, pose, cam, aim.ring, 0.07f, WHITE, 0.8f * strength, 0, 0, 14);
        for (int i = 0; i < 2; i++) { // rings of light closing in on the middle
            double in = (now / 26 + i * 0.5) % 1;
            List<Vec3> closing = new ArrayList<>(aim.ring.size());
            for (Vec3 p : aim.ring) closing.add(p.lerp(aim.landing.add(0, 0.07, 0), in));
            SoftBeam.line(glow, pose, cam, closing, 0.15f, aim.colour, (float) (0.6 * Math.sin(Math.PI * in)) * strength, 0, 0, 14);
        }
        double turn = now * 0.02, reach = Math.min(1.1, 0.25 + 0.2 * aim.radius); // four marks turning round it, pointing in
        for (int i = 0; i < 4; i++) {
            double a = turn + i * Math.PI / 2;
            Vec3 on = aim.ring.get((int) (Mth.positiveModulo(a / (2 * Math.PI), 1.0) * (aim.ring.size() - 1)));
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a)), foot = new Vec3(aim.landing.x, on.y, aim.landing.z).add(out.scale(aim.radius));
            SoftBeam.draw(glow, pose, cam, foot.add(out.scale(reach)), foot.subtract(out.scale(reach * 0.35)), 0.20f, aim.colour, 0.95f * strength, reach * 0.9, 0.15, 14);
            SoftBeam.draw(glow, pose, cam, foot.add(out.scale(reach)), foot.subtract(out.scale(reach * 0.35)), 0.06f, WHITE, 0.8f * strength, reach * 0.9, 0.1, 14);
        }
        double tall = 2.5 + 0.35 * aim.radius;
        SoftBeam.draw(glow, pose, cam, aim.landing, aim.landing.add(0, tall, 0), 0.26f, aim.colour, 0.55f * beat * strength, 0.05, tall * 0.95, 14);
        SoftBeam.draw(glow, pose, cam, aim.landing, aim.landing.add(0, tall * 0.8, 0), 0.08f, WHITE, 0.6f * strength, 0.05, tall * 0.75, 14);
        Vec3 middle = aim.landing.add(0, 0.12, 0).subtract(cam);
        float far = (float) Math.max(1, middle.length() / 14);
        MarkEffects.card(glow, pose, middle, left, up, 0.55f * far, aim.colour, 0.75f * strength);
        MarkEffects.card(glow, pose, middle, left, up, 0.2f * far, WHITE, 0.9f * strength);
    }

    /** The ring in eight pieces with gaps between them. */
    private static List<List<Vec3>> pieces(List<Vec3> ring) {
        List<List<Vec3>> pieces = new ArrayList<>();
        int each = (ring.size() - 1) / 8;
        for (int i = 0; i < 8; i++) pieces.add(ring.subList(i * each, i * each + Math.max(3, each * 2 / 3 + 1)));
        return pieces;
    }

    /** The part of {@code path} between {@code from} and {@code to} blocks along it. */
    private static List<Vec3> stretch(List<Vec3> path, double from, double to) {
        List<Vec3> part = new ArrayList<>();
        double along = 0;
        for (int i = 1; i < path.size() && along < to; i++) {
            Vec3 a = path.get(i - 1), b = path.get(i);
            double length = a.distanceTo(b), end = along + length;
            if (length > 1e-6 && end > from) {
                if (part.isEmpty()) part.add(a.lerp(b, Mth.clamp((from - along) / length, 0, 1)));
                part.add(a.lerp(b, Math.min(1, (to - along) / length)));
            }
            along = end;
        }
        return part;
    }
}
