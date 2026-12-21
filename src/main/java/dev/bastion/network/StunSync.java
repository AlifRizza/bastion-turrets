package dev.bastion.network;

import dev.bastion.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** S->C an entity is stunned for {@code ticks} more ticks (clients count it down themselves; 0 = free again), sparks in {@code color} (RGB); clients draw them (TurretStun). */
public record StunSync(int entityId, int ticks, int color) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeVarInt(ticks);
        buf.writeInt(color);
    }

    public static StunSync decode(FriendlyByteBuf buf) {
        return new StunSync(buf.readVarInt(), buf.readVarInt(), buf.readInt());
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.stun(this));
        context.get().setPacketHandled(true);
    }
}
