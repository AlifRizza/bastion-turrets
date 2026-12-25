package dev.bastion.network;

import dev.bastion.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.Arrays;
import java.util.function.Supplier;

/** S->C a new ion web (weapon.IonWebs): the entities tied, the main target first, and how many ticks until they blow up. Travels in TurretEvents. */
public record IonWebEvent(int web, int[] members, int ticks, int color) {
    private static final int MAX = 64;

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(web);
        buf.writeVarIntArray(members.length > MAX ? Arrays.copyOf(members, MAX) : members);
        buf.writeVarInt(ticks);
        buf.writeInt(color);
    }

    public static IonWebEvent decode(FriendlyByteBuf buf) {
        return new IonWebEvent(buf.readVarInt(), buf.readVarIntArray(MAX), buf.readVarInt(), buf.readInt());
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.ionWeb(this));
        context.get().setPacketHandled(true);
    }
}
