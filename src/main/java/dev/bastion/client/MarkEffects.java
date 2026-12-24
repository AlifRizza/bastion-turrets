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
 * Hunter's Mark (turret.HuntersMark, spec 2026-12-24, 4): four thin red brackets that snap shut round the body and a split
 * diamond over its head, always facing the camera. Behind blocks it still shows, dimmer. Drawn by us, not the vanilla Glowing
 * outline.
 */
public final class MarkEffects {
    private static final int MOST = 64, SNAP = 7, FADE = 16, SOUNDS_PER_TICK = 2;
    private static final double SEEN = 128;
    private static final int RED = 0xFF1E36, HOT = 0xFFE6E2;
    private static final ResourceLocation LINE = Bastion.id("textures/vfx/arc.png"), GLOW = Bastion.id("textures/vfx/blast_glow.png");
    private static final Map<Integer, Mark> MARKED = new HashMap<>();
    private static long soundTick;
    private static int sounds;

    private static final class Mark {
        int ticks, age;
        Entity entity;
    }

    private MarkEffects() {
    }

    public static void set(int entityId, int ticks) {
        if (ticks <= 0) {
            MARKED.remove(entityId);
            return;
        }
        Mark mark = MARKED.computeIfAbsent(entityId, id -> new Mark());
        mark.ticks = ticks;
        mark.age = 0; // snaps shut again with every hit
        mark.entity = null; // the server means whoever has this id now
        ClientLevel level = Minecraft.getInstance().level;
        Entity entity = level == null ? null : level.getEntity(entityId);
        if (entity == null) return;
        if (level.getGameTime() != soundTick) {
            soundTick = level.getGameTime();
            sounds = 0;
        }
        if (sounds++ < SOUNDS_PER_TICK) {
            level.playLocalSound(entity.getX(), entity.getY(0.5), entity.getZ(), BastionSounds.REAPER_MARK.get(), SoundSource.HOSTILE, 0.7f,
                    0.96f + level.random.nextFloat() * 0.08f, false);
        }
    }

    public static void tick(ClientLevel level) {
        MARKED.entrySet().removeIf(entry -> {
            Mark mark = entry.getValue();
            Entity entity = level.getEntity(entry.getKey());
            mark.age++;
            if (mark.entity == null) mark.entity = entity;
            return --mark.ticks <= 0 || entity != mark.entity || entity == null && mark.age > 40 || entity != null && (entity.isRemoved() || !entity.isAlive());
        });
    }

    public static void clear() {
        MARKED.clear();
    }

    /** One mark on the screen: its middle (camera space), the half size of the frame, how far its brackets are still open, opacity. */
    private record Seen(Vec3 at, float wide, float high, float open, float flash, float alpha, double far) {
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick, ClientLevel level) {
        if (MARKED.isEmpty()) return;
        Vec3 cam = camera.getPosition();
        Vector3f look = camera.getLookVector(), left = camera.getLeftVector(), up = camera.getUpVector();
        List<Seen> seen = new ArrayList<>();
        MARKED.forEach((id, mark) -> {
            Entity entity = level.getEntity(id);
            if (entity == null || entity.isInvisible() || entity == camera.getEntity() && !camera.isDetached()) return;
            AABB box = entity.getBoundingBox();
            Vec3 at = entity.getPosition(partialTick).add(0, box.getYsize() * 0.5, 0).subtract(cam);
            double far = at.length();
            if (far > SEEN || at.x * look.x() + at.y * look.y() + at.z * look.z() < -box.getSize()) return;
            // Pulled out in front of the body, and shrunk to match, so neither the body nor the ground cuts into it.
            double pull = Math.min(far * 0.5, box.getXsize() * 0.5 + 0.45), near = far < 1e-3 ? 1 : (far - pull) / far;
            float t = Mth.clamp((mark.age + partialTick) / SNAP, 0, 1), shut = 1 - (1 - t) * (1 - t) * (1 - t);
            float breath = 1 + 0.018f * Mth.sin((mark.age + partialTick) * 0.22f);
            float alpha = Mth.clamp((mark.age + partialTick) / 2, 0, 1) * Mth.clamp((mark.ticks - partialTick) / FADE, 0, 1);
            seen.add(new Seen(at.scale(near), (float) ((box.getXsize() * 0.62 + 0.2) * near) * breath, (float) ((box.getYsize() * 0.5 + 0.2) * near) * breath,
                    1 - shut, Math.max(0, 1 - (mark.age + partialTick) / (SNAP + 5f)), alpha, far));
        });
        if (seen.isEmpty()) return;
        seen.sort(Comparator.comparingDouble(Seen::far));
        int most = VfxManager.quality() == BastionClientConfig.VfxQuality.LOW ? MOST / 3 : MOST;
        List<Seen> drawn = seen.size() > most ? seen.subList(0, most) : seen;
        List<List<Vec3>> lines = new ArrayList<>(drawn.size() * 7); // seven strokes a mark, worked out once for every pass
        for (Seen s : drawn) lines(lines, s, left, up);
        Matrix4f pose = poseStack.last().pose();
        for (int pass = 0; pass < 4; pass++) { // through walls, then in the open: a dark edge, solid red (light alone would wash out by day), a hot middle
            VertexConsumer buffer = buffers.getBuffer(pass == 0 ? BastionRenderTypes.throughWalls(LINE) : pass < 3 ? BastionRenderTypes.translucentGlow(LINE) : BastionRenderTypes.additiveGlow(LINE));
            for (int i = 0; i < drawn.size(); i++) {
                Seen s = drawn.get(i);
                float width = (float) (Math.min(0.1, 0.06 + 0.025 * s.wide) * Math.max(1, Math.min(2, s.far / 18)));
                for (int line = 0; line < 7; line++) {
                    ArcRenderer.strip(buffer, pose, Vec3.ZERO, lines.get(i * 7 + line), width * (line == 6 ? 1.7f : 1) * (pass == 0 ? 1.5f : pass == 1 ? 2.0f : pass == 2 ? 1.4f : 0.42f),
                            pass == 1 ? 0x2A0006 : pass == 3 ? HOT : ImplosionEffects.mix(RED, HOT, pass == 2 ? 0.6f * s.flash : 0),
                            s.alpha * (pass == 0 ? 0.8f : pass == 1 ? 0.7f : pass == 2 ? 1 : 0.35f + 0.65f * s.flash));
                }
            }
        }
        VertexConsumer glow = buffers.getBuffer(BastionRenderTypes.smoothGlow(GLOW));
        for (Seen s : drawn) {
            if (s.flash > 0) card(glow, pose, s.at, left, up, (s.wide + s.high) * 1.1f, RED, s.alpha * 0.32f * s.flash);
        }
    }

    /** The four brackets (chamfered corners), then the diamond's upper and lower half and its heart. */
    private static void lines(List<List<Vec3>> out, Seen s, Vector3f left, Vector3f up) {
        double grow = 1 + 0.85 * s.open, roll = 0.5 * s.open, cos = Math.cos(roll), sin = Math.sin(roll);
        double arm = Math.min(s.wide, s.high) * 0.62, cut = arm * 0.36;
        double[][] corner = {{s.wide, s.high - arm}, {s.wide, s.high - arm * 0.68}, {s.wide, s.high - cut}, {s.wide - cut, s.high}, {s.wide - arm * 0.68, s.high}, {s.wide - arm, s.high}};
        for (int i = 0; i < 4; i++) {
            double sx = i % 2 == 0 ? 1 : -1, sy = i < 2 ? 1 : -1;
            List<Vec3> line = new ArrayList<>(corner.length);
            for (double[] p : corner) {
                double x = p[0] * sx * grow, y = p[1] * sy * grow;
                line.add(on(s.at, x * cos - y * sin, x * sin + y * cos, left, up));
            }
            out.add(line);
        }
        double top = s.high + 0.36 + 0.5 * s.open, w = 0.15, h = 0.2;
        for (int half : new int[]{1, -1}) {
            List<Vec3> line = new ArrayList<>(5);
            for (double[] p : new double[][]{{-w, 0.035}, {-w * 0.5, h * 0.5 + 0.02}, {0, h}, {w * 0.5, h * 0.5 + 0.02}, {w, 0.035}}) line.add(on(s.at, p[0], top + p[1] * half, left, up));
            out.add(line);
        }
        List<Vec3> core = new ArrayList<>(5); // its solid heart
        for (int i = -2; i <= 2; i++) core.add(on(s.at, 0, top + i * h * 0.24, left, up));
        out.add(core);
    }

    private static Vec3 on(Vec3 at, double x, double y, Vector3f left, Vector3f up) {
        return at.add(left.x() * x + up.x() * y, left.y() * x + up.y() * y, left.z() * x + up.z() * y);
    }

    public static void card(VertexConsumer buffer, Matrix4f pose, Vec3 at, Vector3f left, Vector3f up, float size, int rgb, float alpha) {
        for (int i = 0; i < 4; i++) {
            float l = i == 0 || i == 3 ? -size : size, u = i < 2 ? -size : size;
            Vec3 p = on(at, l, u, left, up);
            ImplosionEffects.vertex(buffer, pose, p.x, p.y, p.z, rgb, alpha, l < 0 ? 0 : 1, u < 0 ? 1 : 0);
        }
    }
}
