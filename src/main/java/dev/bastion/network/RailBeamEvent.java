package dev.bastion.network;

import dev.bastion.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

/** S->C an Oblivion Rail-Cannon's shot: its line, every wall face it went through (in, out, in, ...) and where it hit someone. Travels in TurretEvents. */
public record RailBeamEvent(Vec3 from, Vec3 end, List<Vec3> holes, List<Vec3> hits) {
    /** Most of each a client is told of. */
    private static final int MOST = 32;

    public void encode(FriendlyByteBuf buf) {
        write(buf, from);
        write(buf, end);
        buf.writeCollection(holes.subList(0, Math.min(MOST, holes.size())), RailBeamEvent::write);
        buf.writeCollection(hits.subList(0, Math.min(MOST, hits.size())), RailBeamEvent::write);
    }

    public static RailBeamEvent decode(FriendlyByteBuf buf) {
        return new RailBeamEvent(read(buf), read(buf), buf.readList(RailBeamEvent::read), buf.readList(RailBeamEvent::read));
    }

    private static void write(FriendlyByteBuf buf, Vec3 at) {
        buf.writeDouble(at.x).writeDouble(at.y).writeDouble(at.z);
    }

    private static Vec3 read(FriendlyByteBuf buf) {
        return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.railBeam(this));
        context.get().setPacketHandled(true);
    }
}
