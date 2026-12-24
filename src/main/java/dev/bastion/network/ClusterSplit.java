package dev.bastion.network;

import dev.bastion.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * S->C a Cluster Battery's parent rocket split at {@code at} into bomblets: each one's speed (blocks per tick), bullet id and
 * the point it falls towards. Clients draw them falling; the BulletImpact for its id stops one. Travels in TurretEvents.
 * A Supernova Cannon's fragments travel the same way.
 *
 * @param rocket the parent rocket (entity id), whose smoke trail ends here; -1 for the Supernova's
 * @param color  the fragments' plasma colour (RGB); -1 for bomblets
 */
public record ClusterSplit(int rocket, Vec3 at, float[] speeds, int[] bullets, Vec3[] ends, int color) {
    /** Most bomblets in a packet (the config allows 32 a rocket). */
    private static final int MAX = 256;

    public void encode(FriendlyByteBuf buf) {
        buf.writeInt(rocket);
        buf.writeInt(color);
        buf.writeDouble(at.x).writeDouble(at.y).writeDouble(at.z);
        int count = Math.min(bullets.length, MAX); // no more than decode reads: the rest of the tick's messages follow
        buf.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            buf.writeFloat(speeds[i]);
            buf.writeVarInt(bullets[i]);
            Vec3 way = ends[i].subtract(at); // short: floats are plenty
            buf.writeFloat((float) way.x).writeFloat((float) way.y).writeFloat((float) way.z);
        }
    }

    public static ClusterSplit decode(FriendlyByteBuf buf) {
        int rocket = buf.readInt(), color = buf.readInt();
        Vec3 at = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        int count = Mth.clamp(buf.readVarInt(), 0, MAX);
        float[] speeds = new float[count];
        int[] bullets = new int[count];
        Vec3[] ends = new Vec3[count];
        for (int i = 0; i < count; i++) {
            speeds[i] = buf.readFloat();
            bullets[i] = buf.readVarInt();
            ends[i] = at.add(buf.readFloat(), buf.readFloat(), buf.readFloat());
        }
        return new ClusterSplit(rocket, at, speeds, bullets, ends, color);
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.clusterSplit(this));
        context.get().setPacketHandled(true);
    }
}
