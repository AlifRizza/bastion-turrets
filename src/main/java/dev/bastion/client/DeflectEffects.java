package dev.bastion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bastion.Bastion;
import dev.bastion.client.render.BastionRenderTypes;
import dev.bastion.client.render.SoftBeam;
import dev.bastion.client.vfx.VfxManager;
import dev.bastion.client.vfx.VfxParams;
import dev.bastion.client.vfx.VfxPresets;
import dev.bastion.network.DeflectEvent;
import dev.bastion.registry.BastionSounds;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.weapon.WeaponData;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * The Repulsors' deflector (spec 2026-12-24, 4). Where an enemy projectile meets the field a patch of its skin lights up, curved
 * as the field is: a honeycomb that a ripple runs out over from the point it was hit, gone in half a second. A thread of
 * light joins the turret to it for a moment, and the projectile drags a bright line all the way home. Only ever that patch:
 * the whole bubble is the Dome's burst (RepulsorEffects). Drawn from the lists below, no particle budget spent.
 */
public final class DeflectEffects {
    private static final ResourceLocation CELLS = Bastion.id("textures/vfx/deflect_cells.png"), GLOW = Bastion.id("textures/vfx/blast_glow.png");
    private static final int LIFE = 11, LINK = 4, MAX_PATCHES = 32, MAX_TRAILS = 48, TAIL = 9, TRAIL_LIFE = 60, FADE = 6;
    /** The patch: rings of quads out from the point hit, that many sides, blocks from its middle to its rim, blocks per picture. */
    private static final int RINGS = 9, SIDES = 36;
    private static final float REACH = 2.1f, PICTURE = 2.6f;
    private static final int WHITE = 0xF4FBFF, DEEP = 0x2E8FE8;
    private static final double SEEN = 112;
    private static final List<Patch> PATCHES = new ArrayList<>();
    private static final List<Trail> TRAILS = new ArrayList<>();
    private static long soundTick;
    private static int sounds;

    private static final class Patch {
        final Vec3 at, middle, out, u, v, from;
        final double radius;
        final float turn;
        int age;

        /** @param from where the thread of light starts: the turret's emitter */
        Patch(Vec3 at, Vec3 middle, Vec3 from, float turn) {
            this.at = at;
            this.middle = middle;
            this.from = from;
            this.radius = Math.max(0.5, at.distanceTo(middle));
            this.out = at.subtract(middle).normalize();
            Vec3 side = out.cross(new Vec3(0, 1, 0));
            this.u = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
            this.v = out.cross(u).normalize();
            this.turn = turn;
        }

        /** The point {@code along} blocks over the field's skin from where it was hit, at {@code angle} round it. */
        Vec3 skin(double along, double angle) {
            double bend = along / radius;
            Vec3 side = u.scale(Math.cos(angle)).add(v.scale(Math.sin(angle)));
            return middle.add(out.scale(Math.cos(bend) * radius)).add(side.scale(Math.sin(bend) * radius));
        }
    }

    private static final class Trail {
        final int entity;
        /** Newest first. */
        final List<Vec3> points = new ArrayList<>();
        int age, gone;

        Trail(int entity, Vec3 at) {
            this.entity = entity;
            points.add(at);
        }
    }

    private DeflectEffects() {
    }

    public static void show(ClientLevel level, DeflectEvent event) {
        ClientTurret client = ClientTurret.of(event.turret());
        Vec3 middle = Vec3.atCenterOf(event.turret());
        int color = 0xCFEFFF;
        if (level.getBlockEntity(event.turret()) instanceof TurretBaseBlockEntity turret && turret.inventory().weaponData() != null) {
            WeaponData data = turret.inventory().weaponData();
            middle = turret.pivot(data);
            color = data.energyColor() & 0xFFFFFF;
            client.deflected(level.getGameTime(), event.empty() ? Math.max(2, Math.round(data.params().getOrDefault("deflect_recharge", 0f))) : 0);
        }
        Vec3 from = client.muzzles[0] != null && client.muzzles[0].distanceToSqr(middle) < 9 ? client.muzzles[0] : middle;
        if (PATCHES.size() >= MAX_PATCHES) PATCHES.remove(0);
        Patch patch = new Patch(event.at(), middle, from, level.random.nextFloat() * Mth.TWO_PI);
        PATCHES.add(patch);
        boolean destroyed = event.velocity().lengthSqr() == 0;
        VfxManager.play(VfxPresets.DEFLECT, event.at(), destroyed ? patch.out : event.velocity().normalize(),
                VfxParams.of().color(0xFF000000 | color).normal(patch.out).seed(event.projectile()));
        if (!destroyed) {
            if (TRAILS.size() >= MAX_TRAILS) TRAILS.remove(0);
            TRAILS.add(new Trail(event.projectile(), event.at()));
        }
        sound(level, event.at());
    }

    /** A Dome can turn eight in one tick: four of them sound. */
    private static void sound(ClientLevel level, Vec3 at) {
        if (soundTick != level.getGameTime()) sounds = 0;
        soundTick = level.getGameTime();
        var player = Minecraft.getInstance().player;
        if (++sounds > 4 || player == null) return;
        boolean far = player.position().distanceTo(at) > 32;
        level.playLocalSound(at.x, at.y, at.z, (far ? BastionSounds.REPULSOR_DEFLECT_TAIL : BastionSounds.REPULSOR_DEFLECT).get(), SoundSource.HOSTILE,
                far ? 1.6f : 1.2f, 0.93f + level.random.nextFloat() * 0.14f, false);
    }

    public static void tick(ClientLevel level) {
        PATCHES.removeIf(p -> ++p.age >= LIFE);
        TRAILS.removeIf(t -> {
            Entity projectile = level.getEntity(t.entity);
            // Hit something, or stuck in a block: the line runs out where it ended.
            boolean flying = projectile != null && !projectile.isRemoved() && t.gone == 0 && ++t.age < TRAIL_LIFE
                    && projectile.position().distanceToSqr(t.points.get(0)) > 1e-4;
            if (flying) t.points.add(0, projectile.position());
            else if (t.age > 2) t.gone++; // its new motion may take a tick or two to show
            if (t.points.size() > TAIL || t.gone > 0 && t.points.size() > 1) t.points.remove(t.points.size() - 1);
            return t.gone >= FADE || t.age >= TRAIL_LIFE + FADE;
        });
    }

    public static void clear() {
        PATCHES.clear();
        TRAILS.clear();
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick, ClientLevel level) {
        if (PATCHES.isEmpty() && TRAILS.isEmpty()) return;
        Matrix4f pose = poseStack.last().pose();
        Vec3 cam = camera.getPosition();
        List<Patch> patches = PATCHES.stream().filter(p -> p.at.distanceToSqr(cam) < SEEN * SEEN).toList();
        if (!patches.isEmpty()) {
            // A deep blue under the light: against a bright sky added light alone would hardly show.
            VertexConsumer under = buffers.getBuffer(BastionRenderTypes.smoothLit(CELLS));
            for (Patch p : patches) skin(under, pose, cam, p, partialTick, DEEP, 0.75f);
            VertexConsumer light = buffers.getBuffer(BastionRenderTypes.smoothGlow(CELLS));
            for (Patch p : patches) skin(light, pose, cam, p, partialTick, 0x9ADCFF, 1f);
            VertexConsumer glow = buffers.getBuffer(BastionRenderTypes.smoothGlow(GLOW));
            for (Patch p : patches) {
                float t = p.age + partialTick, flash = Mth.clamp(1 - t / 5, 0, 1);
                if (flash <= 0) continue;
                lying(glow, pose, cam, p, 0.55f + 0.16f * t, 0x9ADCFF, flash);
                lying(glow, pose, cam, p, 0.3f, WHITE, flash * flash);
            }
        }
        for (int pass = 0; pass < 3; pass++) { // dark under the light, the light, its white middle
            VertexConsumer buffer = buffers.getBuffer(pass == 0 ? BastionRenderTypes.smoothLit(SoftBeam.GLOW) : BastionRenderTypes.smoothGlow(SoftBeam.GLOW));
            int rgb = pass == 0 ? 0x12406E : pass == 1 ? 0x7CCBFF : WHITE;
            float wide = pass == 0 ? 0.34f : pass == 1 ? 0.22f : 0.08f, strong = pass == 0 ? 0.55f : 0.95f;
            for (Trail trail : TRAILS) {
                List<Vec3> line = new ArrayList<>(trail.points);
                Entity projectile = trail.gone > 0 ? null : level.getEntity(trail.entity);
                if (projectile != null) line.set(0, projectile.getPosition(partialTick));
                if (line.size() < 2) continue;
                double length = line.get(0).distanceTo(line.get(line.size() - 1));
                SoftBeam.line(buffer, pose, cam, line, wide * 0.6f, rgb, strong * Mth.clamp(1 - (trail.gone + (trail.gone > 0 ? partialTick : 0)) / FADE, 0, 1), Math.min(0.4, 0.2 * length), 0.7 * length, 16);
            }
            for (Patch p : patches) {
                float t = p.age + partialTick;
                if (t < LINK) SoftBeam.draw(buffer, pose, cam, p.from, p.at, wide * 0.45f, rgb, strong * (1 - t / LINK), 1, 0.6, 16);
            }
        }
    }

    /** The lit skin: a front of light running out over the cells, a sheen behind it that dies away, nothing at the rim. */
    private static void skin(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Patch p, float partialTick, int rgb, float strong) {
        float t = (p.age + partialTick) / LIFE, front = 1.15f * (1 - (1 - t) * (1 - t));
        for (int ring = 0; ring < RINGS; ring++) {
            float a = (float) ring / RINGS, b = (ring + 1f) / RINGS, near = lit(a, front, t) * strong, far = lit(b, front, t) * strong;
            if (near <= 0.004f && far <= 0.004f) continue;
            for (int side = 0; side < SIDES; side++) {
                double from = side * 2 * Math.PI / SIDES, to = (side + 1) * 2 * Math.PI / SIDES;
                point(buffer, pose, cam, p, a, from, rgb, near);
                point(buffer, pose, cam, p, b, from, rgb, far);
                point(buffer, pose, cam, p, b, to, rgb, far);
                point(buffer, pose, cam, p, a, to, rgb, near);
            }
        }
    }

    /** How bright the skin is {@code r} (0 the point hit, 1 the rim) out, with the ripple at {@code front}. */
    private static float lit(float r, float front, float t) {
        float ripple = (float) Math.exp(-Mth.square((r - front) / 0.13f)), second = 0.5f * (float) Math.exp(-Mth.square((r - front + 0.34f) / 0.10f));
        float sheen = r < front ? 0.55f * (1 - t) * (1 - t) : 0;
        float rim = Mth.clamp((1 - r) / 0.4f, 0, 1);
        return (ripple + second + sheen) * rim * rim * (3 - 2 * rim) * Mth.clamp((1 - t) / 0.45f, 0, 1);
    }

    private static void point(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Patch p, float r, double angle, int rgb, float alpha) {
        Vec3 at = p.skin(r * REACH, angle).subtract(cam);
        double turned = angle + p.turn;
        ImplosionEffects.vertex(buffer, pose, at.x, at.y, at.z, rgb, alpha, (float) (Math.cos(turned) * r * REACH / PICTURE), (float) (Math.sin(turned) * r * REACH / PICTURE * 1.1547));
    }

    /** A round glow flat on the skin, a hair outside it. */
    private static void lying(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Patch p, float size, int rgb, float alpha) {
        Vec3 at = p.at.add(p.out.scale(0.03)).subtract(cam);
        for (int i = 0; i < 4; i++) {
            float a = i == 0 || i == 3 ? -1 : 1, b = i < 2 ? -1 : 1;
            Vec3 corner = at.add(p.u.scale(a * size)).add(p.v.scale(b * size));
            ImplosionEffects.vertex(buffer, pose, corner.x, corner.y, corner.z, rgb, alpha, (a + 1) / 2, (b + 1) / 2);
        }
    }
}
