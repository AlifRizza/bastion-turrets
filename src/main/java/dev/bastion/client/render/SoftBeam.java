package dev.bastion.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bastion.Bastion;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Light drawn out along a line without an edge anywhere (user 2026-12-24: beams looked like a long rectangle, a picture cut
 * off at the gun and at the target): the round glow's own profile across it, as wide as each point's distance asks for, and
 * both ends grow out of nothing and close to a rounded point. For BastionRenderTypes.smoothGlow and smoothLit with {@link #GLOW}.
 */
public final class SoftBeam {
    public static final ResourceLocation GLOW = Bastion.id("textures/vfx/blast_glow.png");
    /** Steps an end is drawn in, near and far off. */
    private static final int STEPS = 7, FAR_STEPS = 3;
    private static final double FAR = 40;

    private SoftBeam() {
    }

    /**
     * @param half  blocks from the middle to where the light is gone
     * @param in    blocks over which it grows out of {@code from}; {@code out}: over which it closes towards {@code to}
     * @param widen camera distance from which it is drawn ever wider, so it stays visible
     */
    public static void draw(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Vec3 from, Vec3 to, float half, int rgb, float alpha,
                            double in, double out, double widen) {
        Vec3 way = to.subtract(from);
        double length = way.length();
        if (length < 1e-4 || alpha <= 0) return;
        way = way.scale(1 / length);
        double both = in + out;
        if (both > length) { // short: the ends share what there is
            in *= length / both;
            out *= length / both;
        }
        double near = Math.sqrt(distanceToSegmentSqr(cam, from, way, length));
        int steps = near > FAR ? FAR_STEPS : STEPS;
        List<Vec3> points = new ArrayList<>();
        for (int i = 0; i <= steps; i++) points.add(from.add(way.scale(in * ease(i, steps))));
        double body = length - in - out;
        int pieces = Mth.clamp((int) (body / 5), 1, 26); // in pieces, so the width follows the distance along it
        for (int i = 1; i < pieces; i++) points.add(from.add(way.scale(in + body * i / pieces)));
        for (int i = steps; i >= 0; i--) points.add(to.subtract(way.scale(out * ease(i, steps))));
        line(buffer, pose, cam, points, half, rgb, alpha, in, out, widen);
    }

    /** Closer together towards the tip, where the outline bends most. */
    private static double ease(int i, int steps) {
        double t = (double) i / steps;
        return t * t;
    }

    /** The same along any run of points. */
    public static void line(VertexConsumer buffer, Matrix4f pose, Vec3 cam, List<Vec3> points, float half, int rgb, float alpha,
                            double in, double out, double widen) {
        int n = points.size();
        if (n < 2 || alpha <= 0) return;
        double length = 0;
        for (int i = 1; i < n; i++) length += points.get(i).distanceTo(points.get(i - 1));
        Vec3 lastMid = null, lastSide = null;
        float lastAlpha = 0;
        double along = 0;
        for (int i = 0; i < n; i++) {
            Vec3 point = points.get(i), mid = point.subtract(cam);
            if (i > 0) along += point.distanceTo(points.get(i - 1));
            Vec3 side = points.get(Math.min(i + 1, n - 1)).subtract(points.get(Math.max(i - 1, 0))).cross(mid);
            if (side.lengthSqr() < 1e-12) {
                if (lastSide == null) continue;
                side = lastSide;
            }
            double grown = Math.min(end(along, in), end(length - along, out));
            side = side.normalize().scale(half * Math.sqrt(grown * (2 - grown)) * Math.max(1, mid.length() / widen) + 1e-5);
            float a = alpha * (float) (grown * (2 - grown));
            if (lastMid != null) {
                half(buffer, pose, lastMid, lastSide, lastAlpha, mid, side, a, rgb, 0);
                half(buffer, pose, lastMid, lastSide.reverse(), lastAlpha, mid, side.reverse(), a, rgb, 1);
            }
            lastMid = mid;
            lastSide = side;
            lastAlpha = a;
        }
    }

    private static double end(double distance, double over) {
        return over <= 1e-6 ? 1 : Mth.clamp(distance / over, 0, 1);
    }

    /** From the middle line to one edge: split there, a piece that narrows does not kink the light across it. */
    private static void half(VertexConsumer buffer, Matrix4f pose, Vec3 a, Vec3 sideA, float alphaA, Vec3 b, Vec3 sideB, float alphaB, int rgb, float edge) {
        vertex(buffer, pose, a, rgb, alphaA, 0.5f);
        vertex(buffer, pose, a.add(sideA), rgb, alphaA, edge);
        vertex(buffer, pose, b.add(sideB), rgb, alphaB, edge);
        vertex(buffer, pose, b, rgb, alphaB, 0.5f);
    }

    private static void vertex(VertexConsumer buffer, Matrix4f pose, Vec3 p, int rgb, float alpha, float v) {
        buffer.vertex(pose, (float) p.x, (float) p.y, (float) p.z).color((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, Mth.clamp(alpha, 0, 1))
                .uv(0.5f, v).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
    }

    private static double distanceToSegmentSqr(Vec3 p, Vec3 from, Vec3 way, double length) {
        return from.add(way.scale(Mth.clamp(p.subtract(from).dot(way), 0, length))).distanceToSqr(p);
    }
}
