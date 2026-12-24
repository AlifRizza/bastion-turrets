package dev.bastion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bastion.Bastion;
import dev.bastion.client.render.ArcRenderer;
import dev.bastion.client.render.BastionRenderTypes;
import dev.bastion.client.vfx.VfxManager;
import dev.bastion.config.BastionClientConfig;
import dev.bastion.registry.BastionSounds;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fractured (turret.Fracture, spec 2026-12-24 railgun-hydra, 4): the body is broken like armoured glass round a bullet hole.
 * Ice-white cracks run out from its middle, a broken ring joins them, and a few splinters hang loose round it. It breaks open with
 * a flash on every hit and closes again as the fracture ends. Superheated is green and on the skin, a Hunter's Mark is a red frame.
 */
public final class FractureEffects {
    private static final int MOST = 48, OPEN = 5, FADE = 20, SPOKES = 8, SPLINTERS = 6, SOUNDS_PER_TICK = 2;
    private static final double SEEN = 128;
    private static final int ICE = 0x8CC4FF, WHITE = 0xF4FBFF, DARK = 0x0A1830;
    private static final ResourceLocation LINE = Bastion.id("textures/vfx/arc.png"), GLOW = Bastion.id("textures/vfx/blast_glow.png");
    private static final Map<Integer, Crack> CRACKED = new HashMap<>();
    private static long soundTick;
    private static int sounds;

    private static final class Crack {
        int ticks, age;
        Entity entity;
    }

    private record Seen(Vec3 at, double wide, double high, float open, float flash, float alpha, int id, float time, double far) {
    }

    private FractureEffects() {
    }

    public static void fractured(int entityId, int ticks) {
        Crack crack = CRACKED.computeIfAbsent(entityId, id -> new Crack());
        crack.ticks = ticks;
        crack.age = 0;
        crack.entity = null; // the server means whoever has this id now
        ClientLevel level = Minecraft.getInstance().level;
        Entity entity = level == null ? null : level.getEntity(entityId);
        if (entity == null) return;
        if (level.getGameTime() != soundTick) {
            soundTick = level.getGameTime();
            sounds = 0;
        }
        if (sounds++ < SOUNDS_PER_TICK) {
            level.playLocalSound(entity.getX(), entity.getY(0.5), entity.getZ(), BastionSounds.FRACTURE_CRACK.get(), SoundSource.HOSTILE, 0.9f, 0.94f + level.random.nextFloat() * 0.12f, false);
        }
    }

    public static void tick(ClientLevel level) {
        CRACKED.entrySet().removeIf(entry -> {
            Crack crack = entry.getValue();
            Entity entity = level.getEntity(entry.getKey());
            crack.age++;
            if (crack.entity == null) crack.entity = entity;
            return --crack.ticks <= 0 || entity != crack.entity || entity == null && crack.age > 40 || entity != null && (entity.isRemoved() || !entity.isAlive());
        });
    }

    public static void clear() {
        CRACKED.clear();
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick, ClientLevel level) {
        if (CRACKED.isEmpty()) return;
        Vec3 cam = camera.getPosition();
        Vector3f look = camera.getLookVector(), left = camera.getLeftVector(), up = camera.getUpVector();
        List<Seen> seen = new ArrayList<>();
        CRACKED.forEach((id, crack) -> {
            Entity entity = level.getEntity(id);
            if (entity == null || entity.isInvisible() || entity == camera.getEntity() && !camera.isDetached()) return;
            AABB box = entity.getBoundingBox();
            Vec3 at = entity.getPosition(partialTick).add(0, box.getYsize() * 0.55, 0).subtract(cam);
            double far = at.length();
            if (far > SEEN || at.x * look.x() + at.y * look.y() + at.z * look.z() < -box.getSize()) return;
            double pull = Math.min(far * 0.5, box.getXsize() * 0.8 + 0.35), near = far < 1e-3 ? 1 : (far - pull) / far; // just in front of the body, shrunk to match
            float age = crack.age + partialTick, t = Mth.clamp(age / OPEN, 0, 1);
            seen.add(new Seen(at.scale(near), box.getXsize() * 0.62 * near, box.getYsize() * 0.44 * near, 1 - (1 - t) * (1 - t), Math.max(0, 1 - age / 7),
                    Mth.clamp((crack.ticks - partialTick) / FADE, 0, 1), id, age, far));
        });
        if (seen.isEmpty()) return;
        seen.sort(Comparator.comparingDouble(Seen::far));
        int most = VfxManager.quality() == BastionClientConfig.VfxQuality.LOW ? MOST / 3 : MOST;
        List<Seen> drawn = seen.size() > most ? seen.subList(0, most) : seen;
        List<List<List<Vec3>>> lines = new ArrayList<>(drawn.size());
        for (Seen s : drawn) lines.add(lines(s, left, up));
        Matrix4f pose = poseStack.last().pose();
        for (int pass = 0; pass < 3; pass++) { // a dark rim so it reads by day, the crack, its white heart
            VertexConsumer buffer = buffers.getBuffer(pass < 2 ? BastionRenderTypes.translucentGlow(LINE) : BastionRenderTypes.additiveGlow(LINE));
            for (int i = 0; i < drawn.size(); i++) {
                Seen s = drawn.get(i);
                float width = (float) (Math.min(0.085, 0.035 + 0.02 * (s.wide + s.high)) * Math.max(1, Math.min(2, s.far / 20)));
                List<List<Vec3>> all = lines.get(i);
                for (int line = 0; line < all.size(); line++) {
                    float thin = line < SPOKES ? 1 : line < 2 * SPOKES ? 0.6f : 0.8f;
                    ArcRenderer.strip(buffer, pose, Vec3.ZERO, all.get(line), width * thin * (pass == 0 ? 2.1f : pass == 1 ? 1.35f : 0.5f), pass == 0 ? DARK : pass == 1 ? ICE : WHITE,
                            s.alpha * (pass == 0 ? 0.5f : pass == 1 ? 0.95f : 0.6f + 0.4f * s.flash));
                }
            }
        }
        VertexConsumer glow = buffers.getBuffer(BastionRenderTypes.smoothGlow(GLOW));
        for (Seen s : drawn) {
            MarkEffects.card(glow, pose, s.at, left, up, (float) ((s.wide + s.high) * (0.32 + 0.9 * s.flash)), s.flash > 0.5f ? WHITE : ICE, s.alpha * (0.16f + 0.6f * s.flash));
        }
    }

    /** The jagged spokes, a side branch on each, then the broken ring and the loose splinters; the same for one mob from frame to frame. */
    private static List<List<Vec3>> lines(Seen s, Vector3f left, Vector3f up) {
        RandomSource random = RandomSource.create(s.id * 7919L);
        List<List<Vec3>> spokes = new ArrayList<>(), branches = new ArrayList<>(), rest = new ArrayList<>();
        double turn = random.nextDouble() * Math.PI, open = s.open;
        double[] angle = new double[SPOKES], reach = new double[SPOKES];
        for (int i = 0; i < SPOKES; i++) {
            angle[i] = turn + (i + (random.nextDouble() - 0.5) * 0.7) * 2 * Math.PI / SPOKES;
            reach[i] = 0.62 + 0.5 * random.nextDouble();
            List<Vec3> spoke = new ArrayList<>(5);
            double bend = 0;
            for (int k = 0; k <= 4; k++) {
                double r = (0.07 + reach[i] * k / 4) * open;
                spoke.add(on(s, r, angle[i] + bend, left, up));
                bend += (random.nextDouble() - 0.5) * 0.16;
            }
            spokes.add(spoke);
            double from = 0.45 + 0.25 * random.nextDouble(), side = (random.nextBoolean() ? 1 : -1) * (0.32 + 0.2 * random.nextDouble());
            branches.add(List.of(on(s, reach[i] * from * open, angle[i], left, up), on(s, reach[i] * (from + 0.2) * open, angle[i] + side * 0.6, left, up), on(s, reach[i] * (from + 0.34) * open, angle[i] + side, left, up)));
        }
        for (int ring = 0; ring < 2; ring++) for (int i = 0; i < SPOKES; i++) { // two broken rings of straight breaks from spoke to spoke, as in glass
            int next = (i + 1) % SPOKES;
            double to = angle[next] + (next == 0 ? 2 * Math.PI : 0), r = (ring == 0 ? 0.3 : 0.58) + 0.08 * random.nextDouble(), end = (ring == 0 ? 0.3 : 0.58) + 0.08 * random.nextDouble();
            if (random.nextInt(ring == 0 ? 6 : 3) != 0) rest.add(List.of(on(s, r * open, angle[i], left, up), on(s, (r + end) * 0.48 * open, (angle[i] + to) / 2, left, up), on(s, end * open, to, left, up)));
        }
        for (int i = 0; i < SPLINTERS; i++) { // they drift slowly round it and turn over
            double a = random.nextDouble() * 2 * Math.PI + s.time * 0.012 * (i % 2 == 0 ? 1 : -1), r = (1.02 + 0.28 * random.nextDouble() + 0.5 * s.flash) * open, spin = s.time * (0.05 + 0.05 * random.nextDouble()) + i, size = 0.07 + 0.06 * random.nextDouble();
            double x = Math.cos(a) * r * s.wide, y = Math.sin(a) * r * s.high, scale = Math.min(s.wide, s.high);
            rest.add(List.of(at(s, x + Math.cos(spin) * size * scale, y + Math.sin(spin) * size * scale, left, up), at(s, x, y, left, up), at(s, x - Math.cos(spin) * size * scale, y - Math.sin(spin) * size * scale, left, up)));
        }
        spokes.addAll(branches);
        spokes.addAll(rest);
        return spokes;
    }

    private static Vec3 on(Seen s, double r, double angle, Vector3f left, Vector3f up) {
        return at(s, Math.cos(angle) * r * s.wide, Math.sin(angle) * r * s.high, left, up);
    }

    private static Vec3 at(Seen s, double x, double y, Vector3f left, Vector3f up) {
        return s.at.add(left.x() * x + up.x() * y, left.y() * x + up.y() * y, left.z() * x + up.z() * y);
    }
}
