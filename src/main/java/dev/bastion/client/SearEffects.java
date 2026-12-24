package dev.bastion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bastion.Bastion;
import dev.bastion.client.render.ArcRenderer;
import dev.bastion.client.render.BastionRenderTypes;
import dev.bastion.client.vfx.VfxManager;
import dev.bastion.config.BastionClientConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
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
 * Ionized Searing (turret.Searing, spec 2026-12-24, 4): ions circle the body on two tilted orbits like electrons, each with
 * a short tail, and flare with every second's damage; a body whose armor is gone has a third orbit and whiter ions.
 * Neither cracks (Superheated), flames (burning) nor sparks (stunned).
 */
public final class SearEffects {
    private static final int MOST = 40, IONS = 3, TAIL = 5, FADE = 10, SEEN = 56;
    /** Past this many blocks the ions are only points of light: their tails would be a pixel wide. */
    private static final double TAILS = 26;
    private static final int WHITE = 0xF2FFF5;
    private static final ResourceLocation STREAK = Bastion.id("textures/vfx/arc.png"), GLOW = Bastion.id("textures/vfx/blast_glow.png");
    private static final Map<Integer, Sear> SEARED = new HashMap<>();

    private static final class Sear {
        int ticks, age, color;
        boolean stripped;
        Entity entity;
    }

    private SearEffects() {
    }

    public static void set(int entityId, int ticks, boolean stripped, int color) {
        if (ticks <= 0) {
            SEARED.remove(entityId);
            return;
        }
        Sear sear = SEARED.computeIfAbsent(entityId, id -> new Sear());
        sear.ticks = ticks;
        sear.stripped = stripped;
        sear.color = color & 0xFFFFFF;
        sear.entity = null; // the server means whoever has this id now
    }

    public static void tick(ClientLevel level) {
        SEARED.entrySet().removeIf(entry -> {
            Sear sear = entry.getValue();
            Entity entity = level.getEntity(entry.getKey());
            sear.age++;
            if (sear.entity == null) sear.entity = entity;
            return --sear.ticks <= 0 || entity != sear.entity || entity == null && sear.age > 40 || entity != null && (entity.isRemoved() || !entity.isAlive());
        });
    }

    public static void clear() {
        SEARED.clear();
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick, ClientLevel level) {
        if (SEARED.isEmpty()) return;
        Vec3 cam = camera.getPosition();
        Vector3f look = camera.getLookVector(), left = camera.getLeftVector(), up = camera.getUpVector();
        /** {@code tails}: per ion the points of its tail, itself first; worked out once for all passes. */
        record Seen(Vec3 at, double wide, double high, Sear sear, double far, List<List<Vec3>> tails) {
        }
        List<Seen> seen = new ArrayList<>();
        SEARED.forEach((id, sear) -> {
            Entity entity = level.getEntity(id);
            if (entity == null || entity.isInvisible() || entity == camera.getEntity() && !camera.isDetached()) return;
            AABB box = entity.getBoundingBox();
            Vec3 at = entity.getPosition(partialTick).add(0, box.getYsize() * 0.52, 0), to = at.subtract(cam);
            double far = to.length();
            if (far > SEEN || to.x * look.x() + to.y * look.y() + to.z * look.z() < -box.getSize()) return;
            seen.add(new Seen(at, box.getXsize() * 0.5 + 0.32, box.getYsize() * 0.5, sear, far, new ArrayList<>()));
        });
        if (seen.isEmpty()) return;
        seen.sort(Comparator.comparingDouble(Seen::far));
        int most = VfxManager.quality() == BastionClientConfig.VfxQuality.LOW ? MOST / 3 : MOST;
        List<Seen> drawn = seen.size() > most ? seen.subList(0, most) : seen;
        for (Seen s : drawn) {
            for (int orbit = 0; orbit < orbits(s.sear); orbit++) {
                for (int ion = 0; ion < IONS; ion++) {
                    List<Vec3> tail = new ArrayList<>(TAIL);
                    for (int i = 0; i < (s.far < TAILS ? TAIL : 1); i++) tail.add(place(s.at, s.wide, s.high, s.sear, orbit, ion, partialTick, i * 0.21));
                    s.tails.add(tail);
                }
            }
        }
        Matrix4f pose = poseStack.last().pose();
        for (int pass = 0; pass < 3; pass++) { // dark under the light, the light, its white middle: type by type
            VertexConsumer buffer = buffers.getBuffer(pass == 0 ? BastionRenderTypes.translucentGlow(STREAK) : BastionRenderTypes.additiveGlow(STREAK));
            for (Seen s : drawn) {
                if (s.far >= TAILS) break; // nearest first
                float alpha = shown(s.sear, partialTick), beat = beat(s.sear, partialTick);
                for (List<Vec3> tail : s.tails) {
                    ArcRenderer.strip(buffer, pose, cam, tail, pass == 0 ? 0.20f : pass == 1 ? 0.11f : 0.045f, pass == 0 ? ImplosionEffects.mix(0, s.sear.color, 0.3f)
                            : pass == 1 ? s.sear.color : WHITE, alpha * (pass == 0 ? 0.6f : pass == 1 ? 0.9f : s.sear.stripped ? 1 : 0.55f + 0.45f * beat));
                }
            }
        }
        VertexConsumer glow = buffers.getBuffer(BastionRenderTypes.smoothGlow(GLOW));
        for (Seen s : drawn) {
            float alpha = shown(s.sear, partialTick), beat = beat(s.sear, partialTick), body = (float) (s.high + s.wide) * 0.95f;
            card(glow, pose, s.at.subtract(cam), left, up, body, s.sear.color, alpha * (0.13f + 0.30f * beat));
            for (List<Vec3> tail : s.tails) {
                Vec3 at = tail.get(0).subtract(cam);
                card(glow, pose, at, left, up, 0.21f + 0.10f * beat, s.sear.stripped ? ImplosionEffects.mix(s.sear.color, WHITE, 0.45f) : s.sear.color, alpha);
                card(glow, pose, at, left, up, 0.08f, WHITE, alpha);
            }
        }
    }

    private static int orbits(Sear sear) {
        return sear.stripped ? 3 : 2;
    }

    /** An ion {@code behind} (radians) its place on its orbit, which leans 35 degrees or so and slowly turns round the body. */
    private static Vec3 place(Vec3 at, double wide, double high, Sear sear, int orbit, int ion, float partialTick, double behind) {
        double t = sear.age + partialTick, sign = orbit % 2 == 0 ? 1 : -1;
        double a = sign * (t * 0.33 - behind) + ion * 2 * Math.PI / IONS + orbit * 1.1, lean = orbit == 2 ? 0 : sign * 0.95, bearing = t * 0.035 + orbit * 2.1;
        double x = Math.cos(a) * wide, z = Math.sin(a) * wide, y = Math.sin(a) * Math.min(high, 1.4) * Math.sin(lean);
        return at.add(x * Math.cos(bearing) - z * Math.sin(bearing), y, x * Math.sin(bearing) + z * Math.cos(bearing));
    }

    private static float shown(Sear sear, float partialTick) {
        return Mth.clamp((sear.age + partialTick) / 4, 0, 1) * Mth.clamp((sear.ticks - partialTick) / FADE, 0, 1);
    }

    /** 1 as each second's damage lands, gone 6 ticks later. */
    private static float beat(Sear sear, float partialTick) {
        float t = sear.age + partialTick;
        return t < 18 ? 0 : Math.max(0, 1 - t % 20 / 6);
    }

    private static void card(VertexConsumer buffer, Matrix4f pose, Vec3 at, Vector3f left, Vector3f up, float size, int rgb, float alpha) {
        for (int i = 0; i < 4; i++) {
            float l = i == 0 || i == 3 ? -size : size, u = i < 2 ? -size : size;
            ImplosionEffects.vertex(buffer, pose, at.x + left.x() * l + up.x() * u, at.y + left.y() * l + up.y() * u, at.z + left.z() * l + up.z() * u, rgb, alpha, l < 0 ? 0 : 1, u < 0 ? 1 : 0);
        }
    }
}
