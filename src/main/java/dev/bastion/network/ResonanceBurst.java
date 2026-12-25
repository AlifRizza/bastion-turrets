package dev.bastion.network;

import dev.bastion.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** S->C {@code entity} of ion web {@code web} blew up at {@code at} (weapon.IonWebs), or with radius 0 got away from there: it is off the web. Travels in TurretEvents. */
public record ResonanceBurst(int web, int entity, Vec3 at, float radius, int color) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(web);
        buf.writeVarInt(entity);
        buf.writeDouble(at.x).writeDouble(at.y).writeDouble(at.z);
        buf.writeFloat(radius);
        buf.writeInt(color);
    }

    public static ResonanceBurst decode(FriendlyByteBuf buf) {
        return new ResonanceBurst(buf.readVarInt(), buf.readVarInt(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readFloat(), buf.readInt());
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.resonance(this));
        context.get().setPacketHandled(true);
    }
}
