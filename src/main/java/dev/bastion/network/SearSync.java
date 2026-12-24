package dev.bastion.network;

import dev.bastion.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** S->C an entity suffers Ionized Searing for {@code ticks} more ticks (clients count it down themselves; 0 = over), its armor {@code stripped} or not, in {@code color} (RGB) (turret.Searing). */
public record SearSync(int entityId, int ticks, boolean stripped, int color) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeVarInt(ticks);
        buf.writeBoolean(stripped);
        buf.writeInt(color);
    }

    public static SearSync decode(FriendlyByteBuf buf) {
        return new SearSync(buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readInt());
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.sear(this));
        context.get().setPacketHandled(true);
    }
}
