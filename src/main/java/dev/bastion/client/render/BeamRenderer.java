package dev.bastion.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * The Laser Rifle's beam: a straight shaft from the emitter to where it stopped, wide and white-hot the moment it fires,
 * then narrowing and fading over its life while energy streams along it. An alpha-blended halo in a deeper
 * shade (so it reads by day), the light, a white core, all of them SoftBeams: no edge along it and none at its ends.
 */
public final class BeamRenderer {
    private static final int MAX_ACTIVE = 64;
    private static final List<Beam> ACTIVE = new ArrayList<>();

    private BeamRenderer() {
    }

    public static void spawn(Vec3 from, Vec3 to, int argb, float width, int life) {
        if (ACTIVE.size() >= MAX_ACTIVE) ACTIVE.remove(0);
        ACTIVE.add(new Beam(from, to, argb, width, Math.max(2, life)));
    }

    public static void tick() {
        for (Iterator<Beam> it = ACTIVE.iterator(); it.hasNext(); ) {
            Beam beam = it.next();
            if (++beam.age > beam.life) it.remove();
        }
    }

    public static void clear() {
        ACTIVE.clear();
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick) {
        if (ACTIVE.isEmpty()) return;
        Matrix4f pose = poseStack.last().pose();
        Vec3 cam = camera.getPosition();
        VertexConsumer halo = buffers.getBuffer(BastionRenderTypes.smoothLit(SoftBeam.GLOW));
        for (Beam b : ACTIVE) shaft(halo, pose, cam, b, partialTick, 2.3f, ArcRenderer.deepen(b.argb), 0.5f);
        VertexConsumer light = buffers.getBuffer(BastionRenderTypes.smoothGlow(SoftBeam.GLOW));
        for (Beam b : ACTIVE) {
            shaft(light, pose, cam, b, partialTick, 1.5f, b.argb, 1f);
            shaft(light, pose, cam, b, partialTick, 0.62f, 0xFFFFFF, 1f);
            stream(light, pose, cam, b, partialTick);
        }
    }

    /** One pass, {@code scale} x the beam's current width to either side: out of the emitter, a little into what it hit. */
    private static void shaft(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Beam b, float partialTick, float scale, int rgb, float alpha) {
        Vec3 way = b.to.subtract(b.from).normalize();
        SoftBeam.draw(buffer, pose, cam, b.from.subtract(way.scale(0.2)), b.to.add(way.scale(0.3)), b.width(partialTick) * scale, rgb, alpha * b.strength(partialTick), 1.8, 0.9, 16);
    }

    /** Energy running along it: soft swellings, one every few blocks. */
    private static void stream(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Beam b, float partialTick) {
        Vec3 way = b.to.subtract(b.from);
        double length = way.length(), gap = Math.max(3.5, length / 20);
        if (length < 2) return;
        way = way.scale(1 / length);
        for (double d = (b.age + partialTick) * 2.4 % gap - 1; d < length; d += gap) {
            double from = Math.max(0, d), to = Math.min(length, d + 2.2);
            if (to - from > 0.2) SoftBeam.draw(buffer, pose, cam, b.from.add(way.scale(from)), b.from.add(way.scale(to)), b.width(partialTick) * 1.15f, b.argb, 0.75f * b.strength(partialTick), 1.1, 1.1, 16);
        }
    }

    private static final class Beam {
        final Vec3 from, to;
        final int argb, life;
        final float width;
        int age;

        Beam(Vec3 from, Vec3 to, int argb, float width, int life) {
            this.from = from;
            this.to = to;
            this.argb = argb;
            this.width = width;
            this.life = life;
        }

        float width(float partialTick) {
            float t = Mth.clamp((age + partialTick) / life, 0, 1);
            return width * (t < 0.1f ? 1.4f - t * 4 : 1.0f - 0.75f * (t - 0.1f) / 0.9f); // flash, then narrows
        }

        float strength(float partialTick) {
            float t = Mth.clamp((age + partialTick) / life, 0, 1);
            return t < 0.4f ? 1 : 1 - (t - 0.4f) / 0.6f;
        }
    }
}
