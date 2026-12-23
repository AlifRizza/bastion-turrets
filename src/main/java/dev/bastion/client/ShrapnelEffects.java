package dev.bastion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bastion.Bastion;
import dev.bastion.client.render.ArcRenderer;
import dev.bastion.client.render.BastionRenderTypes;
import dev.bastion.network.TurretImpactEvent;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * The shrapnel a Salvo Pod Mk2 rocket leaves (TurretImpactEvent.SHRAPNEL, spec 2026-12-22): glowing splinters fly out of
 * the blast, stick in the ground all over the area and on its edge, flare with every pulse and cool from white-orange to
 * dull red until it is over; an orange ring marks the edge (the area must read at a glance). Drawn once per frame from
 * the list below, so it spends none of the particle budget.
 */
public final class ShrapnelEffects {
    private static final int MAX_AREAS = 32, SHARDS = 20;
    /** The ring spreads over GROW ticks and fades over the last FADE. */
    private static final int GROW = 4, FADE = 10;
    private static final int HOT = 0xFFE2B0, DULL = 0x8C2410;
    private static final ResourceLocation ORB = Bastion.id("textures/vfx/orb.png"), STREAK = Bastion.id("textures/vfx/arc.png");
    private static final List<Area> AREAS = new ArrayList<>();

    /** One splinter: where it sticks, how high it flies and for how long (ticks), which way it leans, its length. */
    private record Shard(Vec3 at, double apex, int flight, Vec3 lean, double length) {
    }

    private static final class Area {
        final Vec3 centre;
        final double radius;
        final int life, pulse, color;
        final List<Shard> shards = new ArrayList<>();
        int ticks;

        Area(Vec3 centre, double radius, int ticks, int pulse, int color) {
            this.centre = centre;
            this.radius = radius;
            this.ticks = this.life = ticks;
            this.pulse = Math.max(1, pulse);
            this.color = color;
        }
    }

    private ShrapnelEffects() {
    }

    public static void start(ClientLevel level, TurretImpactEvent event) {
        if (AREAS.size() >= MAX_AREAS) AREAS.remove(0);
        Area area = new Area(event.pos(), event.normal().x, Math.round(event.scale() * 20), (int) Math.round(event.normal().y), event.source());
        RandomSource random = level.random;
        for (int i = 0; i < SHARDS; i++) {
            // Evenly round the circle, every third one on the edge itself, the rest spread over the disc.
            double angle = (i + random.nextDouble()) * 2 * Math.PI / SHARDS;
            double r = i % 3 == 0 ? area.radius : area.radius * Math.sqrt(0.04 + 0.9 * random.nextDouble());
            Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle)), at = area.centre.add(out.scale(r));
            BlockHitResult down = level.clip(new ClipContext(at.add(0, 1.2, 0), at.add(0, -2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
            if (down.getType() == HitResult.Type.BLOCK) at = down.getLocation();
            area.shards.add(new Shard(at, 0.5 + random.nextDouble() * 1.1, 3 + random.nextInt(4),
                    out.scale(-0.7).add((random.nextDouble() - 0.5) * 0.6, 1, (random.nextDouble() - 0.5) * 0.6).normalize(), 0.22 + random.nextDouble() * 0.2));
        }
        AREAS.add(area);
    }

    public static void tick() {
        AREAS.removeIf(area -> --area.ticks <= 0);
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick) {
        if (AREAS.isEmpty()) return;
        Matrix4f pose = poseStack.last().pose();
        Vec3 cam = camera.getPosition();
        // A deeper shade alpha-blended under the additive glow, so ring and splinters read on a bright floor by day.
        VertexConsumer soft = buffers.getBuffer(BastionRenderTypes.translucentGlow(ORB));
        for (Area a : AREAS) {
            float fade = fade(a, partialTick);
            double r = rim(a, partialTick);
            Vec3 c = a.centre.add(0, 0.04, 0).subtract(cam);
            JavelinEffects.ring(soft, pose, c, 0, r, 0, 0.5f, DULL, 0.22f * fade);
            JavelinEffects.ring(soft, pose, c, Math.max(0, r - 0.35), r + 0.35, 0, 1, DULL, 0.75f * fade);
        }
        VertexConsumer glow = buffers.getBuffer(BastionRenderTypes.additiveGlow(ORB));
        for (Area a : AREAS) {
            float fade = fade(a, partialTick);
            double r = rim(a, partialTick);
            Vec3 c = a.centre.add(0, 0.05, 0).subtract(cam);
            JavelinEffects.ring(glow, pose, c, Math.max(0, r - 0.13), r + 0.13, 0, 1, a.color, fade * (0.6f + 0.4f * flare(a, partialTick)));
        }
        VertexConsumer body = buffers.getBuffer(BastionRenderTypes.translucentGlow(STREAK));
        for (Area a : AREAS) for (Shard s : a.shards) shard(body, pose, cam, a, s, partialTick, 0.16f, DULL, 0.9f);
        VertexConsumer core = buffers.getBuffer(BastionRenderTypes.additiveGlow(STREAK));
        for (Area a : AREAS) {
            float heat = Math.max(1 - (a.life - a.ticks + partialTick) / a.life, 0.6f * flare(a, partialTick));
            for (Shard s : a.shards) shard(core, pose, cam, a, s, partialTick, 0.09f, mix(a.color, HOT, heat), 0.45f + 0.55f * heat);
        }
    }

    /** A splinter as one short streak: along its flight until it lands, then stuck in the ground at a slant. */
    private static void shard(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Area a, Shard s, float partialTick, float width, int color, float alpha) {
        float t = (a.life - a.ticks + partialTick) / s.flight;
        Vec3 tail, tip;
        if (t < 1) {
            tip = flight(a, s, t);
            tail = flight(a, s, Math.max(0, t - 0.25f));
        } else {
            tail = s.at;
            tip = s.at.add(s.lean.scale(s.length));
        }
        if (tip.distanceToSqr(tail) > 1e-6) ArcRenderer.strip(buffer, pose, cam, List.of(tail, tail.add(tip).scale(0.5), tip), width, color, alpha * fade(a, partialTick));
    }

    private static Vec3 flight(Area a, Shard s, float t) {
        return a.centre.lerp(s.at, t).add(0, s.apex * 4 * t * (1 - t) + 0.3 * (1 - t), 0);
    }

    private static double rim(Area a, float partialTick) {
        float g = Mth.clamp((a.life - a.ticks + partialTick) / GROW, 0, 1);
        return a.radius * (1 - (1 - g) * (1 - g));
    }

    private static float fade(Area a, float partialTick) {
        return Mth.clamp((a.ticks - partialTick) / FADE, 0, 1);
    }

    /** 1 on each pulse, gone 5 ticks later. */
    private static float flare(Area a, float partialTick) {
        return Math.max(0, 1 - (a.life - a.ticks + partialTick) % a.pulse / 5);
    }

    private static int mix(int from, int to, float t) {
        int r = Math.round(Mth.lerp(t, from >> 16 & 255, to >> 16 & 255)), g = Math.round(Mth.lerp(t, from >> 8 & 255, to >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(t, from & 255, to & 255));
    }

    public static void clear() {
        AREAS.clear();
    }
}
