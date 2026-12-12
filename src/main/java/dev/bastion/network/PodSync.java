package dev.bastion.network;

import dev.bastion.client.ClientPacketHandler;
import dev.bastion.weapon.types.SkyguardWeapon;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** S->C where the Skyguard's three pods point (Minecraft yaw in the world, pitch < 0 = up), sent as they turn. */
public record PodSync(BlockPos pos, float[] yaw, float[] pitch) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        for (int i = 0; i < SkyguardWeapon.PODS; i++) {
            buf.writeFloat(yaw[i]);
            buf.writeFloat(pitch[i]);
        }
    }

    public static PodSync decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        float[] yaw = new float[SkyguardWeapon.PODS], pitch = new float[SkyguardWeapon.PODS];
        for (int i = 0; i < SkyguardWeapon.PODS; i++) {
            yaw[i] = buf.readFloat();
            pitch[i] = buf.readFloat();
        }
        return new PodSync(pos, yaw, pitch);
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.pods(this));
        context.get().setPacketHandled(true);
    }
}
