package dev.bastion.network;

import dev.bastion.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** S->C an entity carries {@code stacks} of Superheated, or is molten, for {@code ticks} more ticks (clients count it down themselves); clients draw it glowing (turret.Superheat). */
public record SuperheatSync(int entityId, int stacks, int ticks, boolean molten) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeVarInt(stacks);
        buf.writeVarInt(ticks);
        buf.writeBoolean(molten);
    }

    public static SuperheatSync decode(FriendlyByteBuf buf) {
        return new SuperheatSync(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean());
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.superheat(this));
        context.get().setPacketHandled(true);
    }
}
