package dev.bastion.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.bastion.Bastion;
import dev.bastion.projectile.BroodCapsuleEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Brood capsule: it lies as its rolling left it (BroodCapsuleEntity.turn), its lowest corner on the ground; while it hatches it
 * rocks harder and harder and its petals crack open (GeckoLib clip); once open it is gone (ShellShards has the pieces).
 */
public class BroodCapsuleRenderer extends GeoEntityRenderer<BroodCapsuleEntity> {
    /** The model's outermost corners round its middle (px): the foot, the petals' ends, shoulders and tips (blockout brood_capsule). */
    private static final Vector3f[] CORNERS = corners();

    public BroodCapsuleRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(Bastion.id("turret_brood_capsule")));
        addRenderLayer(new EmissiveLayer<>(this, capsule -> EmissiveLayer.MODEL_GLOW));
    }

    @Override
    public void render(BroodCapsuleEntity capsule, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        shadowRadius = capsule.isOpen() ? 0 : 0.3f;
        if (!capsule.isOpen()) super.render(capsule, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    protected void applyRotations(BroodCapsuleEntity capsule, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick) {
        Quaternionf turn = lying(capsule, partialTick);
        poseStack.translate(0, height(turn), 0);
        poseStack.mulPose(turn);
        poseStack.translate(0, -ShellShards.MIDDLE, 0);
    }

    private static Quaternionf lying(BroodCapsuleEntity capsule, float partialTick) {
        Quaternionf turn = new Quaternionf(capsule.turnBefore).slerp(capsule.turn, partialTick);
        if (capsule.hatchingFor() <= 0) return turn;
        float t = Math.min(1, (capsule.hatchingFor() + partialTick) / BroodCapsuleEntity.HATCH_TICKS), way = capsule.getId() * 2.4f;
        float rock = Mth.sin(t * t * 26) * (0.05f + 0.2f * t); // each spider pushes in turn
        return new Quaternionf().fromAxisAngleRad(new Vector3f(Mth.cos(way), 0, Mth.sin(way)), rock).mul(turn);
    }

    /** Where the middle of the pod is as it is drawn. */
    public static Vec3 middle(BroodCapsuleEntity capsule) {
        return capsule.position().add(0, height(capsule.turn), 0);
    }

    /** How high its middle is over the ground its lowest corner touches. */
    private static float height(Quaternionf turn) {
        float low = 0;
        for (Vector3f corner : CORNERS) low = Math.min(low, turn.transform(new Vector3f(corner)).y);
        return -low / 16;
    }

    private static Vector3f[] corners() {
        float[][] petal = {{4, -3, -4.8f}, {4, 3, -4.8f}, {3, 5, -4}, {1.6f, 6.3f, -2.8f}};
        Vector3f[] all = new Vector3f[8 + 3 * 2 * petal.length];
        int n = 0;
        for (int i = 0; i < 8; i++) all[n++] = new Vector3f(5, -6, 0).rotateY((i + 0.5f) * Mth.PI / 4);
        for (int leaf = 0; leaf < 3; leaf++) {
            for (float[] p : petal) for (int side = -1; side <= 1; side += 2) all[n++] = new Vector3f(side * p[0], p[1], p[2]).rotateY(leaf * Mth.TWO_PI / 3);
        }
        return all;
    }
}
