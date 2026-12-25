package dev.bastion.client.vfx;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bastion.Bastion;
import dev.bastion.client.BlastWaves;
import dev.bastion.client.BurnEffects;
import dev.bastion.client.ClusterEffects;
import dev.bastion.client.ShrapnelEffects;
import dev.bastion.client.ImplosionEffects;
import dev.bastion.client.MarkEffects;
import dev.bastion.client.RicochetEffects;
import dev.bastion.client.SearEffects;
import dev.bastion.client.StunEffects;
import dev.bastion.client.SuperheatEffects;
import dev.bastion.client.ThunderEffects;
import dev.bastion.client.ClientTurret;
import dev.bastion.client.ControlHubEffects;
import dev.bastion.client.HiveEffects;
import dev.bastion.client.IonWebEffects;
import dev.bastion.client.JavelinEffects;
import dev.bastion.client.FirestormEffects;
import dev.bastion.client.FractureEffects;
import dev.bastion.client.OblivionEffects;
import dev.bastion.client.SwarmEffects;
import dev.bastion.client.MortarEffects;
import dev.bastion.client.overwatch.OverwatchArc;
import dev.bastion.client.DeflectEffects;
import dev.bastion.client.RepulsorEffects;
import dev.bastion.client.TeslaEffects;
import dev.bastion.client.particle.VfxParticle;
import dev.bastion.client.render.ArcRenderer;
import dev.bastion.client.render.BeamRenderer;
import dev.bastion.client.render.CasingRenderer;
import dev.bastion.client.render.FlameJetRenderer;
import dev.bastion.client.render.LaserChargeRenderer;
import dev.bastion.client.render.RailRenderer;
import dev.bastion.client.render.ShellShards;
import dev.bastion.client.render.SmokeTrailRenderer;
import dev.bastion.client.render.TracerRenderer;
import dev.bastion.client.render.TurretHolograms;
import dev.bastion.config.BastionClientConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The single entry point for every Bastion effect (PLAN 5):
 * {@code VfxManager.play(VfxPresets.GUN_MUZZLE, origin, direction, VfxParams.of().color(0xFF4FD8FF))}.
 * Also owns the quality preset (PLAN 5.8) and drives every client-side effect system each tick and frame.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID, value = Dist.CLIENT)
public final class VfxManager {
    private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediate(new BufferBuilder(1 << 18));
    private static RenderType drawing;

    private VfxManager() {
    }

    public static void play(VfxPreset preset, Vec3 origin, Vec3 direction, VfxParams params) {
        if (Minecraft.getInstance().level == null) return;
        preset.play(new Vfx(origin, direction, params));
    }

    // --- quality preset, PLAN 5.8 --------------------------------------------------------------

    public static BastionClientConfig.VfxQuality quality() {
        return BastionClientConfig.VFX_QUALITY.get();
    }

    public static float particleMultiplier() {
        return switch (quality()) {
            case LOW -> 0.3f;
            case MEDIUM -> 0.6f;
            case HIGH -> 1f;
        };
    }

    /** At least one particle survives scaling, so no effect silently vanishes on LOW. */
    static int scaledCount(int count) {
        return count <= 0 ? 0 : Math.max(1, Math.round(count * particleMultiplier()));
    }

    public static int trailLength() {
        return switch (quality()) {
            case LOW -> 4;
            case MEDIUM -> 8;
            case HIGH -> 16;
        };
    }

    public static int maxDynamicLights() {
        if (!BastionClientConfig.DYNAMIC_LIGHTS.get()) return 0;
        int preset = switch (quality()) {
            case LOW -> 0;
            case MEDIUM -> 12;
            case HIGH -> 24;
        };
        return Math.min(preset, BastionClientConfig.MAX_DYNAMIC_LIGHTS.get());
    }

    // --- drivers ---------------------------------------------------------------------------------

    private static boolean preloaded;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        if (!preloaded) {
            preloaded = true;
            MortarEffects.preload();
            FirestormEffects.preload();
        }
        VfxParticle.pruneBudget();
        OblivionEffects.beforeTurrets();
        ClientTurret.tickAll(mc.level);
        TurretHolograms.tick(mc.level);
        TracerRenderer.tick();
        SmokeTrailRenderer.tick(mc.level.getGameTime());
        ArcRenderer.tick();
        BeamRenderer.tick();
        RailRenderer.tick();
        TeslaEffects.tick(mc.level);
        MortarEffects.tick(mc.level);
        FirestormEffects.tick(mc.level);
        RepulsorEffects.tick();
        DeflectEffects.tick(mc.level);
        BurnEffects.tick(mc.level);
        StunEffects.tick(mc.level);
        SuperheatEffects.tick(mc.level);
        SearEffects.tick(mc.level);
        MarkEffects.tick(mc.level);
        FractureEffects.tick(mc.level);
        OblivionEffects.tick();
        SwarmEffects.tick();
        IonWebEffects.tick(mc.level);
        RicochetEffects.tick(mc.level);
        ImplosionEffects.tick(mc.level);
        ThunderEffects.tick(mc.level);
        ShrapnelEffects.tick();
        BlastWaves.tick();
        DecalRenderer.tick(mc.level);
        CasingRenderer.tick(mc.level);
        ShellShards.tick(mc.level);
        DynamicLightManager.tick();
        CameraShake.tick();
        ScreenFlash.tick();
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        PoseStack poseStack = event.getPoseStack();
        Camera camera = event.getCamera();
        float partialTick = event.getPartialTick();
        MultiBufferSource buffers = VfxManager::inOrder;
        if (Minecraft.getInstance().level != null) SuperheatEffects.renderMobs(poseStack, buffers, camera, partialTick, Minecraft.getInstance().level); // on the bodies, under everything
        DecalRenderer.render(poseStack, buffers, camera, partialTick);
        CasingRenderer.render(poseStack, buffers, camera, partialTick);
        if (Minecraft.getInstance().level != null) ShellShards.render(poseStack, buffers, camera, partialTick, Minecraft.getInstance().level);
        if (Minecraft.getInstance().level != null) SmokeTrailRenderer.render(poseStack, buffers, camera, partialTick, Minecraft.getInstance().level);
        ImplosionEffects.renderGround(poseStack, buffers, camera, partialTick);
        BlastWaves.render(poseStack, buffers, camera, partialTick); // under the shots, arcs and beams that run through it
        SuperheatEffects.renderBursts(poseStack, buffers, camera, partialTick);
        if (Minecraft.getInstance().level != null) SearEffects.render(poseStack, buffers, camera, partialTick, Minecraft.getInstance().level);
        ImplosionEffects.render(poseStack, buffers, camera, partialTick);
        if (Minecraft.getInstance().level != null) SwarmEffects.render(poseStack, buffers, camera, partialTick, Minecraft.getInstance().level);
        if (Minecraft.getInstance().level != null) IonWebEffects.render(poseStack, buffers, camera, partialTick, Minecraft.getInstance().level);
        TracerRenderer.render(poseStack, buffers, camera, partialTick);
        RicochetEffects.render(poseStack, buffers, camera, partialTick);
        ArcRenderer.render(poseStack, buffers, camera, partialTick);
        BeamRenderer.render(poseStack, buffers, camera, partialTick);
        ThunderEffects.render(poseStack, buffers, camera, partialTick);
        ShrapnelEffects.render(poseStack, buffers, camera, partialTick);
        if (Minecraft.getInstance().level != null) LaserChargeRenderer.render(poseStack, buffers, camera, partialTick, Minecraft.getInstance().level);
        if (Minecraft.getInstance().level != null) RailRenderer.render(poseStack, buffers, camera, partialTick, Minecraft.getInstance().level);
        OblivionEffects.render(poseStack, buffers, camera, partialTick);
        if (Minecraft.getInstance().level != null) FractureEffects.render(poseStack, buffers, camera, partialTick, Minecraft.getInstance().level);
        if (Minecraft.getInstance().level != null) MortarEffects.render(poseStack, buffers, camera, partialTick, Minecraft.getInstance().level);
        if (Minecraft.getInstance().level != null) FirestormEffects.render(poseStack, buffers, camera, partialTick, Minecraft.getInstance().level); // over its trail
        if (Minecraft.getInstance().level != null) RepulsorEffects.render(poseStack, buffers, camera, partialTick, Minecraft.getInstance().level);
        if (Minecraft.getInstance().level != null) DeflectEffects.render(poseStack, buffers, camera, partialTick, Minecraft.getInstance().level);
        if (Minecraft.getInstance().level != null) FlameJetRenderer.render(poseStack, buffers, camera, partialTick, Minecraft.getInstance().level);
        if (Minecraft.getInstance().level != null) TurretHolograms.render(poseStack, buffers, camera, partialTick, Minecraft.getInstance().level);
        if (Minecraft.getInstance().level != null) MarkEffects.render(poseStack, buffers, camera, partialTick, Minecraft.getInstance().level); // over everything: it shows through walls
        if (Minecraft.getInstance().level != null) OverwatchArc.render(poseStack, buffers, camera, partialTick, Minecraft.getInstance().level);
        if (Minecraft.getInstance().level != null) JavelinEffects.render(poseStack, buffers, camera, partialTick, Minecraft.getInstance().level);
        BUFFERS.endBatch();
        drawing = null;
    }

    /**
     * The effects lie over each other in the order they are drawn (scorch, smoke, fire, shots). The game's shared buffers do
     * not keep it when Oculus or ImmediatelyFast is there: they collect every type and draw them in an order of their own
     * (smoke over the fire, scorch marks over both). So: a buffer of our own, emptied at every change of type.
     */
    private static VertexConsumer inOrder(RenderType type) {
        if (type != drawing) BUFFERS.endBatch();
        drawing = type;
        return BUFFERS.getBuffer(type);
    }

    /** Leaving a world drops every effect, so nothing orphaned survives into the next one. */
    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        ClientTurret.clear();
        JavelinEffects.clear();
        HiveEffects.clear();
        ControlHubEffects.clear();
        TracerRenderer.clear();
        SmokeTrailRenderer.clear();
        ArcRenderer.clear();
        BeamRenderer.clear();
        RailRenderer.clear();
        TeslaEffects.clear();
        MortarEffects.clear();
        FirestormEffects.clear();
        RepulsorEffects.clear();
        DeflectEffects.clear();
        BurnEffects.clear();
        StunEffects.clear();
        SuperheatEffects.clear();
        SearEffects.clear();
        MarkEffects.clear();
        IonWebEffects.clear();
        FractureEffects.clear();
        OblivionEffects.clear();
        SwarmEffects.clear();
        RicochetEffects.clear();
        ImplosionEffects.clear();
        ThunderEffects.clear();
        ShrapnelEffects.clear();
        BlastWaves.clear();
        ClusterEffects.clear();
        DecalRenderer.clear();
        CasingRenderer.clear();
        ShellShards.clear();
        DynamicLightManager.clear();
    }
}
