package dev.bastion.network;

import dev.bastion.client.ClientPacketHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * S->C a Repulsor's deflector turned an enemy projectile back. Travels in TurretEvents.
 *
 * @param turret     the turret's block entity
 * @param at         where the projectile met the field
 * @param projectile its entity id
 * @param velocity   its new motion, blocks per tick (ZERO: destroyed there)
 * @param empty      that was the turret's last charge: its emitter is dark until the next
 */
public record DeflectEvent(BlockPos turret, Vec3 at, int projectile, Vec3 velocity, boolean empty) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(turret);
        buf.writeDouble(at.x).writeDouble(at.y).writeDouble(at.z);
        buf.writeVarInt(projectile);
        buf.writeFloat((float) velocity.x).writeFloat((float) velocity.y).writeFloat((float) velocity.z);
        buf.writeBoolean(empty);
    }

    public static DeflectEvent decode(FriendlyByteBuf buf) {
        return new DeflectEvent(buf.readBlockPos(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readVarInt(),
                new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat()), buf.readBoolean());
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.deflected(this));
        context.get().setPacketHandled(true);
    }
}
