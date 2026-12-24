package dev.bastion.network;

import dev.bastion.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** S->C a Plasma Meltdown at {@code at} (weapon.Meltdown), out to {@code radius}; {@code infected}: the entities it passed stacks on to. Travels in TurretEvents. */
public record MeltdownBurst(Vec3 at, float radius, int color, int[] infected) {
    private static final int MAX = 64;

    public void encode(FriendlyByteBuf buf) {
        buf.writeDouble(at.x).writeDouble(at.y).writeDouble(at.z);
        buf.writeFloat(radius);
        buf.writeInt(color);
        int count = Math.min(infected.length, MAX); // no more than decode reads: the rest of the tick's messages follow
        buf.writeVarInt(count);
        for (int i = 0; i < count; i++) buf.writeVarInt(infected[i]);
    }

    public static MeltdownBurst decode(FriendlyByteBuf buf) {
        Vec3 at = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        float radius = buf.readFloat();
        int color = buf.readInt();
        int[] infected = new int[Mth.clamp(buf.readVarInt(), 0, MAX)];
        for (int i = 0; i < infected.length; i++) infected[i] = buf.readVarInt();
        return new MeltdownBurst(at, radius, color, infected);
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.meltdown(this));
        context.get().setPacketHandled(true);
    }
}
