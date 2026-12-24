package dev.bastion.network;

import dev.bastion.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * S->C a Reaper bullet turned (weapon.Ricochet). Travels in TurretEvents.
 *
 * @param bullet the id its first, straight flight had (Bullets)
 * @param from   where it turns
 * @param target the entity it now hunts; -1: nobody is left and it flies off to {@code to}
 * @param to     where that target is now
 * @param ticks  until it gets there
 * @param step   which turn this is, from 1; a second leg with the same step means it lost its target on the way
 */
public record RicochetLeg(int bullet, Vec3 from, int target, Vec3 to, int ticks, int step) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(bullet);
        buf.writeDouble(from.x).writeDouble(from.y).writeDouble(from.z);
        buf.writeInt(target);
        buf.writeDouble(to.x).writeDouble(to.y).writeDouble(to.z);
        buf.writeVarInt(ticks);
        buf.writeVarInt(step);
    }

    public static RicochetLeg decode(FriendlyByteBuf buf) {
        return new RicochetLeg(buf.readVarInt(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readInt(),
                new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readVarInt(), buf.readVarInt());
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.ricochet(this));
        context.get().setPacketHandled(true);
    }
}
