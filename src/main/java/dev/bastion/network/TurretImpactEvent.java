package dev.bastion.network;

import dev.bastion.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * S->C one-off events with their own VFX (PLAN 4.8): turret destruction, tier upgrade, rocket explosions.
 *
 * @param normal the face a rocket hit (zero when it burst in the air or hit a mob), for the scorch mark
 * @param source the rocket or missile that exploded (entity id, -1 for other events), whose smoke trail ends here
 */
public record TurretImpactEvent(Vec3 pos, int kind, float scale, Vec3 normal, int source) {
    public TurretImpactEvent(Vec3 pos, int kind, float scale) {
        this(pos, kind, scale, Vec3.ZERO, -1);
    }

    /**
     * FIRE_PATCH: a round fire on the ground centred on pos (Mortar, Firestorm trail): scale = seconds it burns, normal.x = its radius,
     * normal.y = 1 for a trail. FIRESTORM_BLAST: a Cataclysm Firestorm's shell landing, scale = blast radius / 3.5, source = the shell.
     * MICRO_BLAST: one of a Harbinger's small missiles, scale as for rockets.
     * JAVELIN_BLAST: a Javelin missile landing; scale = blast radius / 3.5 as for rockets. BROOD_LAND / BROOD_OPEN: a
     * Brood capsule coming to rest / opening (source = the capsule); SPIDER_BURST: a Brood spider's death burst, scale = its radius.
     * DRONE_SHOT: a Hive drone's bullet ending at pos (source = the drone, scale 1 on a hit else 0, normal = the face hit);
     * DRONE_KAMIKAZE: a drone's dive bursting at pos, scale = its radius. EXECUTE: an Executioner hit under its threshold
     * landing at pos (source = the target), the x3 flash and thud. THUNDER_STRIKE: a Thunderhead bolt from the sky ending at
     * pos (on the ground, or on the flyer that took it), normal.y = how far above pos it starts, scale = its blast radius, source = its colour (RGB).
     * STATIC_FIELD: a Thunderhead field on the ground centred on pos, scale = seconds it lasts, normal.x = its radius, normal.y = ticks between its pulses,
     * source = its colour (RGB). SHRAPNEL: the same, for the shrapnel of a Salvo Pod Mk2 rocket. BOMBLET_BLAST: a Cluster Battery bomblet, scale = blast radius / 3.5.
     * IMPLOSION: a Plasma Cannon's ball collapsing at pos, scale = ticks it pulls, normal.x = its reach, normal.y = 1 when it holds
     * them (Supernova Cannon), source = its colour (RGB). PLASMA_BLAST / SUPERNOVA: the blast that ends it, scale = its radius,
     * normal = the face it ended on, source = its colour. PLASMA_POOL: like STATIC_FIELD, for the plasma a Supernova's fragment leaves.
     */
    public static final int DESTROYED = 0, TIER_UP = 1, ROCKET_BLAST = 2, MISSILE_BLAST = 3, MORTAR_BLAST = 4, FIRE_PATCH = 5, JAVELIN_BLAST = 6,
            BROOD_LAND = 7, BROOD_OPEN = 8, SPIDER_BURST = 9, DRONE_SHOT = 10, DRONE_KAMIKAZE = 11, EXECUTE = 12,
            THUNDER_STRIKE = 13, STATIC_FIELD = 14, SHRAPNEL = 15, BOMBLET_BLAST = 16, IMPLOSION = 17, PLASMA_BLAST = 18, SUPERNOVA = 19, PLASMA_POOL = 20, FIRESTORM_BLAST = 21, MICRO_BLAST = 22;

    public void encode(FriendlyByteBuf buf) {
        buf.writeDouble(pos.x);
        buf.writeDouble(pos.y);
        buf.writeDouble(pos.z);
        buf.writeByte(kind);
        buf.writeFloat(scale);
        buf.writeFloat((float) normal.x).writeFloat((float) normal.y).writeFloat((float) normal.z); // floats since 0.6.0 (protocol 15)
        buf.writeVarInt(source + 1);
    }

    public static TurretImpactEvent decode(FriendlyByteBuf buf) {
        return new TurretImpactEvent(new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readByte(), buf.readFloat(),
                new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat()), buf.readVarInt() - 1);
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.turretImpact(this));
        context.get().setPacketHandled(true);
    }
}
