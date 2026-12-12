package dev.bastion.network;

import dev.bastion.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * S->C an entity burns from turret flames for {@code ticks} more ticks (0 = put out), in {@code color} (RGB; the Blue
 * Inferno's blue, else Bastion fire orange); clients draw the fire (TurretBurn).
 */
public record BurnSync(int entityId, int ticks, int color) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeVarInt(ticks);
        buf.writeInt(color);
    }

    public static BurnSync decode(FriendlyByteBuf buf) {
        return new BurnSync(buf.readVarInt(), buf.readVarInt(), buf.readInt());
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.burn(this));
        context.get().setPacketHandled(true);
    }
}
