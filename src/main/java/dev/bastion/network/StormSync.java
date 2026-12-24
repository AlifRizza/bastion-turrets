package dev.bastion.network;

import dev.bastion.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** S->C: where a fire tornado stands (Firestorm), on the ground; its radius in blocks and the ticks it has left (0: it is over). */
public record StormSync(int id, Vec3 at, float radius, int ticksLeft) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(id);
        buf.writeDouble(at.x).writeDouble(at.y).writeDouble(at.z);
        buf.writeFloat(radius);
        buf.writeVarInt(ticksLeft);
    }

    public static StormSync decode(FriendlyByteBuf buf) {
        return new StormSync(buf.readVarInt(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readFloat(), buf.readVarInt());
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.storm(this));
        context.get().setPacketHandled(true);
    }
}
