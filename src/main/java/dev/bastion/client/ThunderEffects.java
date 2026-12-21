package dev.bastion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bastion.Bastion;
import dev.bastion.client.render.ArcRenderer;
import dev.bastion.client.render.BastionRenderTypes;
import dev.bastion.client.render.BeamRenderer;
import dev.bastion.client.vfx.DynamicLightManager;
import dev.bastion.client.vfx.VfxManager;
import dev.bastion.client.vfx.VfxParams;
import dev.bastion.client.vfx.VfxPresets;
import dev.bastion.network.TurretFireEvent;
import dev.bastion.network.TurretImpactEvent;
import dev.bastion.registry.BastionSounds;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Thunderhead Obelisk on the client (spec 2026-12-13), Bastion's own lightning, never vanilla's. While it charges, arcs
 * leap from the four pylons (muzzle_1..4) to the spire tip (muzzle_0) and a thin ion signal climbs from the tip into the
 * sky, taller as the charge fills; on the shot a wide signal flashes up. Each strike (THUNDER_STRIKE): a thick jagged
 * bolt from high above down to where it ended, forked and re-struck, a ground flash with a ring and a burst of light,
 * thunder (near) or a far rumble. A Static Field (STATIC_FIELD): a ring of light on the ground marks its edge (user
 * 2026-12-13: the area must read at a glance) over a soft tinted disc, a ripple runs out to the rim each pulse, sparks
 * and small arcs crawl over the disc and along the rim, with a low crackle and a faint light, until it runs out.
 */
public final class ThunderEffects {
    private static final double FAR_SOUND_DISTANCE = 48;
    private static final int MAX_FIELDS = 32;
    private static final List<Field> FIELDS = new ArrayList<>();
    private static final ResourceLocation ORB = Bastion.id("textures/vfx/orb.png");
    /** A field's ring spreads from the strike over GROW ticks, fades over its last FADE; a ripple every RIPPLE (= static_pulse_ticks). */
    private static final int GROW = 4, FADE = 10, RIPPLE = 10;

    private static final class Field {
        final Vec3 centre;
        final double radius;
        int ticks;
        final int life, color;

        Field(Vec3 centre, double radius, int ticks, int color) {
            this.centre = centre;
            this.radius = radius;
            this.ticks = this.life = ticks;
            this.color = color;
        }
    }

    private ThunderEffects() {
    }

    /** Each tick while charging: pylon arcs to the spire, the signal climbing. */
    public static void charging(ClientLevel level, ClientTurret client, float progress, int color) {
        Vec3 tip = client.muzzles[0];
        if (tip == null) return;
        RandomSource random = level.random;
        if (level.getGameTime() % 2 == 0) BeamRenderer.spawn(tip, tip.add(0, 4 + 36 * progress * progress, 0), color, 0.05f + 0.1f * progress, 3);
        if (random.nextFloat() < 0.25f + 0.6f * progress) {
            Vec3 pylon = client.muzzles[1 + random.nextInt(4)];
            if (pylon != null) ArcRenderer.spawn(() -> pylon, () -> tip.add(0, -1.2 - random.nextFloat() * 1.5, 0), color, 0.05f, 2, 1, 1, 0.25f, random.nextLong());
        }
    }

    /** Each tick while idle and armed: now and then a spark between a pylon and the obelisk. */
    public static void idle(ClientLevel level, ClientTurret client, int color) {
        RandomSource random = level.random;
        Vec3 pylon = client.muzzles[1 + random.nextInt(4)], tip = client.muzzles[0];
        if (pylon == null || tip == null || random.nextInt(60) != 0) return;
        Vec3 to = new Vec3(tip.x, pylon.y + 0.6 + random.nextFloat(), tip.z);
        ArcRenderer.spawn(() -> pylon, () -> to, color, 0.03f, 2, 1, 0, 0.3f, random.nextLong());
        level.playLocalSound(pylon.x, pylon.y, pylon.z, BastionSounds.TESLA_CRACKLE.get(), SoundSource.HOSTILE, 0.3f, 0.75f + random.nextFloat() * 0.1f, false);
    }

    /** The shot: the charge released, a wide ion signal into the sky. */
    public static void signal(ClientLevel level, TurretFireEvent event, Vec3 tip, int color) {
        BeamRenderer.spawn(tip, tip.add(0, 80, 0), color, 0.45f, 14);
        VfxManager.play(VfxPresets.TESLA_DISCHARGE, tip, new Vec3(0, 1, 0), VfxParams.of().color(color).seed(event.seed()));
        DynamicLightManager.add(tip, 14, 6);
    }

    public static void impact(ClientLevel level, TurretImpactEvent event) {
        Vec3 at = event.pos();
        int color = 0xFF000000 | event.source(); // the weapon's energy_color
        if (event.kind() == TurretImpactEvent.STATIC_FIELD) {
            if (FIELDS.size() >= MAX_FIELDS) FIELDS.remove(0);
            FIELDS.add(new Field(at, event.normal().x, Math.round(event.scale() * 20), color));
            DynamicLightManager.add(at.add(0, 0.5, 0), 9, Math.round(event.scale() * 20));
            return;
        }
        Vec3 top = at.add(0, event.normal().y, 0);
        long seed = Double.doubleToLongBits(at.x * 31 + at.z) ^ level.getGameTime();
        ArcRenderer.spawn(() -> top, () -> at, color, 0.34f, 7, 2, 4, 0.08f, seed);
        ArcRenderer.spawn(() -> top, () -> at, color, 0.12f, 5, 1, 2, 0.12f, seed + 1);
        VfxManager.play(VfxPresets.TESLA_DISCHARGE, at, new Vec3(0, 1, 0), VfxParams.of().color(color).scale(1.6f).seed(seed));
        VfxManager.play(VfxPresets.SHOCKWAVE_RING, at.add(0, 0.05, 0), new Vec3(0, 1, 0), VfxParams.of().color(color).scale(event.scale() / 2f).seed(seed + 2));
        DynamicLightManager.add(at.add(0, 1, 0), 15, 8);
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        boolean far = player.position().distanceTo(at) > FAR_SOUND_DISTANCE;
        RandomSource random = RandomSource.create(seed);
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance((far ? BastionSounds.THUNDERHEAD_STRIKE_TAIL : BastionSounds.THUNDERHEAD_STRIKE).get(),
                SoundSource.HOSTILE, far ? 2.5f : 1.6f, 0.94f + random.nextFloat() * 0.12f, random, at.x, at.y, at.z));
    }

    /**
     * The fields crackle: a sparkle (two sparks) every other tick over the disc, 20 particles a second a field, so a cycle's
     * five fields stay inside the 120 a second a turret may spend (PLAN); a small arc every third tick, a low crackle twice a second.
     */
    public static void tick(ClientLevel level) {
        RandomSource random = level.random;
        for (Iterator<Field> it = FIELDS.iterator(); it.hasNext(); ) {
            Field field = it.next();
            if (--field.ticks <= 0) {
                it.remove();
                continue;
            }
            if (field.ticks % 2 == 0) {
                VfxManager.play(VfxPresets.TESLA_SPARKLE, onDisc(field, random), new Vec3(0, 1, 0), VfxParams.of().color(field.color).seed(random.nextLong()));
            }
            if (field.ticks % 3 == 0) { // every other arc crawls along the rim
                double angle = random.nextDouble() * Math.PI * 2;
                boolean rim = field.ticks % 6 == 0;
                Vec3 a = rim ? onRim(field, angle) : onDisc(field, random);
                Vec3 b = rim ? onRim(field, angle + (0.5 + random.nextDouble() * 0.5) * 2.5 / field.radius) // ~1.2-2.5 blocks of rim
                        : a.add((random.nextDouble() - 0.5) * 3, 0, (random.nextDouble() - 0.5) * 3); // short, not across a wide disc
                ArcRenderer.spawn(() -> a, () -> b, field.color, 0.04f, 2, 1, 1, 0.3f, random.nextLong());
            }
            if (field.ticks % 10 == 0) {
                level.playLocalSound(field.centre.x, field.centre.y, field.centre.z, BastionSounds.TESLA_CRACKLE.get(), SoundSource.HOSTILE, 0.35f,
                        0.65f + random.nextFloat() * 0.1f, false);
            }
        }
    }

    /**
     * The fields on the ground, once per frame (VfxManager, after particles): a soft disc in a deeper shade and a wide halo
     * round the rim, alpha-blended so they read on a bright floor by day; then, additive, the rim's bright core with a
     * white line, flickering like the stun, and a ripple running out from the centre to the rim.
     */
    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick) {
        if (FIELDS.isEmpty()) return;
        Matrix4f pose = poseStack.last().pose();
        Vec3 cam = camera.getPosition();
        VertexConsumer soft = buffers.getBuffer(BastionRenderTypes.translucentGlow(ORB));
        for (Field f : FIELDS) {
            float fade = fade(f, partialTick);
            double r = rim(f, partialTick);
            Vec3 c = f.centre.add(0, 0.04, 0).subtract(cam);
            int deep = ArcRenderer.deepen(f.color);
            JavelinEffects.ring(soft, pose, c, 0, r, 0, 0.5f, deep, 0.28f * fade);
            JavelinEffects.ring(soft, pose, c, Math.max(0, r - 0.45), r + 0.45, 0, 1, deep, 0.7f * fade * flicker(f, partialTick));
        }
        VertexConsumer glow = buffers.getBuffer(BastionRenderTypes.additiveGlow(ORB));
        for (Field f : FIELDS) {
            float fade = fade(f, partialTick), lit = fade * flicker(f, partialTick);
            double r = rim(f, partialTick);
            Vec3 c = f.centre.add(0, 0.05, 0).subtract(cam);
            JavelinEffects.ring(glow, pose, c, Math.max(0, r - 0.16), r + 0.16, 0, 1, f.color, lit);
            JavelinEffects.ring(glow, pose, c, Math.max(0, r - 0.05), r + 0.05, 0, 1, 0xFFFFFF, 0.7f * lit);
            float age = f.life - f.ticks + partialTick;
            if (age < GROW) continue;
            float p = (age - GROW) % RIPPLE / RIPPLE;
            JavelinEffects.ring(glow, pose, c, Math.max(0, r * p - 0.12), r * p + 0.12, 0, 1, f.color, 0.65f * (1 - p) * fade);
        }
    }

    /** The rim's radius now: spreading out from the strike over GROW ticks, easing in. */
    private static double rim(Field f, float partialTick) {
        float g = Mth.clamp((f.life - f.ticks + partialTick) / GROW, 0, 1);
        return f.radius * (1 - (1 - g) * (1 - g));
    }

    private static float fade(Field f, float partialTick) {
        return Mth.clamp((f.ticks - partialTick) / FADE, 0, 1);
    }

    /** 0.7..1, uneven, so the rim crackles rather than pulses. */
    private static float flicker(Field f, float partialTick) {
        float t = f.life - f.ticks + partialTick;
        return 0.85f + 0.15f * Mth.sin(t * 1.9f) * Mth.sin(t * 0.7f + f.color);
    }

    public static void clear() {
        FIELDS.clear();
    }

    private static Vec3 onRim(Field field, double angle) {
        return field.centre.add(Math.cos(angle) * field.radius, 0.1, Math.sin(angle) * field.radius);
    }

    private static Vec3 onDisc(Field field, RandomSource random) {
        double r = field.radius * Math.sqrt(random.nextDouble()), a = random.nextDouble() * Math.PI * 2;
        return field.centre.add(Math.cos(a) * r, 0.05 + random.nextDouble() * 0.15, Math.sin(a) * r);
    }
}
