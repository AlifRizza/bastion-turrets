package dev.bastion.client;

import dev.bastion.Bastion;
import dev.bastion.client.render.SmokeTrailRenderer;
import dev.bastion.client.render.TracerRenderer;
import dev.bastion.client.vfx.VfxManager;
import dev.bastion.client.vfx.VfxParams;
import dev.bastion.client.vfx.VfxPresets;
import dev.bastion.network.ClusterSplit;
import dev.bastion.registry.BastionSounds;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponDataLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Devastator Cluster Battery on the client (spec 2026-12-22): a parent rocket's split (its smoke trail ends in a flash and a
 * puff) and the bomblets falling out of it as glowing balls with a short tail, until the server's BulletImpact for each.
 */
public final class ClusterEffects {
    private static final int FIRE = 0xFFFF7A2E;

    /** Ticks between two bomblets that are heard: a volley's 24 land within about 16 ticks, at most four sound. */
    private static final int SOUND_GAP = 5;
    /** A bomblet this long after the last is a new volley's first: it shakes the camera, the others do not. */
    private static final int NEW_VOLLEY = 20;
    /** Past this many blocks a bomblet is neither heard nor felt; one this much nearer than the last counts as a new volley's. */
    private static final double HEARD = 96, NEARER = 0.6;
    private static long lastBlast = -1000, lastSound = -1000, lastSplit = -1000;
    private static double lastDistance;
    /** Volleys whose rockets have split and whose bomblets have not landed yet: each gets one wide front over its whole area. */
    private static final List<Volley> VOLLEYS = new ArrayList<>();

    private static final class Volley {
        final long born;
        final List<Vec3> points = new ArrayList<>(); // where its bomblets fall

        Volley(long born) {
            this.born = born;
        }

        Vec3 middle() {
            Vec3 sum = Vec3.ZERO;
            for (Vec3 p : points) sum = sum.add(p);
            return sum.scale(1.0 / points.size());
        }
    }

    private ClusterEffects() {
    }

    public static void split(ClientLevel level, ClusterSplit message) {
        Vec3 at = message.at();
        SmokeTrailRenderer.end(message.rocket(), at, level.getGameTime());
        BlastWaves.split(level, at);
        VfxManager.play(VfxPresets.CLUSTER_SPLIT, at, new Vec3(0, 1, 0), VfxParams.of().color(FIRE).seed(at.hashCode()));
        if (level.getGameTime() != lastSplit) { // the four split in one tick: one sound
            lastSplit = level.getGameTime();
            level.playLocalSound(at.x, at.y, at.z, BastionSounds.CLUSTER_SPLIT.get(), SoundSource.HOSTILE, 1.2f, 0.95f + level.random.nextFloat() * 0.1f, false);
        }
        long now = level.getGameTime();
        VOLLEYS.removeIf(v -> now - v.born > 60 || now < v.born);
        Vec3 first = message.ends().length == 0 ? at : message.ends()[0];
        // Its four rockets split in one tick, their bomblets within 1.3 spreads of each other's; another battery's volley of the same tick comes down farther off.
        WeaponData data = WeaponDataLoader.get(Bastion.id("cluster_battery"));
        double near = 1.4 * (data == null ? 10 : data.param("spread_radius"));
        Volley volley = VOLLEYS.stream().filter(v -> v.born == now && v.middle().distanceTo(first) < near).findFirst().orElse(null);
        if (volley == null && message.ends().length > 0) VOLLEYS.add(volley = new Volley(now));
        if (volley != null) volley.points.addAll(List.of(message.ends()));
        for (int i = 0; i < message.bullets().length; i++) {
            Vec3 way = message.ends()[i].subtract(at);
            Vec3 end = message.ends()[i].add(way.normalize().scale(6)); // as far as the server lets it fall (ClusterBatteryWeapon.release)
            TracerRenderer.spawnOrb(message.bullets()[i], at, end, message.speeds()[i], FIRE, 0.16f, 2.5f, (e, normal, hit, state) -> {
            }); // the blast comes as its own BOMBLET_BLAST
        }
    }

    /** Beside a bomblet's own burst (BOMBLET_EXPLOSION): the sound of some of them and one shake a volley. */
    public static void blast(ClientLevel level, Vec3 at) {
        for (Volley v : VOLLEYS) {
            Vec3 middle = v.middle();
            double reach = v.points.stream().mapToDouble(p -> p.distanceTo(middle)).max().orElse(0) + 2;
            if (middle.distanceTo(at) > reach + 6) continue;
            BlastWaves.volley(level, middle.add(0, 0.3, 0), reach); // the first bomblet down sets it off
            VOLLEYS.remove(v);
            break;
        }
        var player = Minecraft.getInstance().player;
        double distance = player == null ? Double.MAX_VALUE : player.position().distanceTo(at);
        if (distance > HEARD) return;
        long now = level.getGameTime();
        boolean nearer = distance < lastDistance * NEARER; // a volley landing beside you is not silenced by one far off
        // now < last: another world, its clock behind the old one's
        boolean first = now - lastBlast > NEW_VOLLEY || now < lastBlast;
        if (first || nearer) lastDistance = distance;
        if (first || nearer) VfxManager.play(VfxPresets.CLUSTER_SHAKE, at, new Vec3(0, 1, 0), VfxParams.of().color(FIRE));
        lastBlast = now;
        if (now - lastSound < SOUND_GAP && now >= lastSound && !nearer) return;
        lastSound = now;
        level.playLocalSound(at.x, at.y, at.z, BastionSounds.CLUSTER_BOMBLET.get(), SoundSource.HOSTILE, 1.2f, 0.92f + level.random.nextFloat() * 0.16f, false);
    }

    public static void clear() {
        VOLLEYS.clear();
    }
}
