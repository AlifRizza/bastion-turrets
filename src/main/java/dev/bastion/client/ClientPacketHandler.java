package dev.bastion.client;

import dev.bastion.client.overwatch.OverwatchClient;
import dev.bastion.client.render.SmokeTrailRenderer;
import dev.bastion.client.render.TracerRenderer;
import dev.bastion.client.vfx.VfxManager;
import dev.bastion.client.vfx.VfxParams;
import dev.bastion.client.vfx.VfxPreset;
import dev.bastion.client.vfx.VfxPresets;
import dev.bastion.menu.ControlHubMenu;
import dev.bastion.network.BulletImpact;
import dev.bastion.network.BurnSync;
import dev.bastion.network.HubRoster;
import dev.bastion.network.IonField;
import dev.bastion.network.OverwatchLocks;
import dev.bastion.network.OverwatchStatus;
import dev.bastion.network.OverwatchView;
import dev.bastion.network.RackSync;
import dev.bastion.network.TurretImpactEvent;
import dev.bastion.network.TurretStateSync;
import dev.bastion.registry.BastionSounds;
import dev.bastion.turret.TurretBaseBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Client-side packet effects; only ever reached through DistExecutor from the packet classes. */
public final class ClientPacketHandler {
    private ClientPacketHandler() {
    }

    /** Ion Rifle: the core's beams appear when the bolt's tracer gets there (or at once if it has none). */
    public static void ionField(IonField field) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) TracerRenderer.onLanding(field.bullet(), () -> IonEffects.field(level, field));
    }

    public static void ionWeb(dev.bastion.network.IonWebEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) IonWebEffects.web(level, event);
    }

    public static void resonance(dev.bastion.network.ResonanceBurst event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) IonWebEffects.burst(level, event);
    }

    public static void turretState(TurretStateSync message) {
        if (Minecraft.getInstance().level != null
                && Minecraft.getInstance().level.getBlockEntity(message.pos()) instanceof TurretBaseBlockEntity turret) {
            turret.applySync(message);
        }
    }

    /**
     * The blast itself, then (when there is a surface: the face hit, else the ground just below) its scorch mark.
     */
    private static void rocketBlast(ClientLevel level, TurretImpactEvent event, VfxPreset blast) {
        Vec3 at = event.pos();
        Vec3 surface = null, normal = event.normal();
        if (normal.lengthSqr() > 0.5) {
            surface = at;
        } else {
            BlockHitResult down = level.clip(new ClipContext(at, at.add(0, -1.8, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
            if (down.getType() == HitResult.Type.BLOCK) {
                surface = down.getLocation();
                normal = new Vec3(0, 1, 0);
            }
        }
        VfxParams params = VfxParams.of().scale(event.scale()).color(0xFFFF7A2E).seed(at.hashCode());
        VfxManager.play(blast, at, new Vec3(0, 1, 0), params);
        // A Mortar's event comes scaled up for its fireball.
        BlastWaves.start(level, event.kind(), at, event.normal(), 3.5 * event.scale() / (event.kind() == TurretImpactEvent.MORTAR_BLAST ? 1.6 : 1),
                (event.kind() == TurretImpactEvent.BOMBLET_BLAST ? 2.6 : 3.5) * event.scale());
        if (surface != null) {
            VfxParams onSurface = VfxParams.of().scale(event.scale()).color(0xFFFF7A2E).normal(normal).seed(at.hashCode() + 1);
            VfxManager.play(VfxPresets.ROCKET_SCORCH, surface, normal, onSurface);
        }
    }

    public static void burn(BurnSync message) {
        BurnEffects.set(message.entityId(), message.ticks(), message.color());
    }

    public static void stun(dev.bastion.network.StunSync message) {
        StunEffects.set(message.entityId(), message.ticks(), message.color());
    }

    public static void superheat(dev.bastion.network.SuperheatSync message) {
        SuperheatEffects.set(message.entityId(), message.stacks(), message.ticks(), message.molten());
    }

    public static void sear(dev.bastion.network.SearSync message) {
        SearEffects.set(message.entityId(), message.ticks(), message.stripped(), message.color());
    }

    public static void storm(dev.bastion.network.StormSync message) {
        FirestormEffects.sync(message);
    }

    public static void railBeam(dev.bastion.network.RailBeamEvent message) {
        OblivionEffects.beam(message);
    }

    public static void fractured(dev.bastion.network.FractureSync message) {
        FractureEffects.fractured(message.entityId(), message.ticks());
    }

    public static void marked(dev.bastion.network.MarkSync message) {
        MarkEffects.set(message.entityId(), message.ticks());
    }

    public static void ricochet(dev.bastion.network.RicochetLeg message) {
        RicochetEffects.leg(message);
    }

    public static void meltdown(dev.bastion.network.MeltdownBurst message) {
        SuperheatEffects.meltdown(message);
    }

    /** Vanilla sends an arrow's motion only now and then: the turned one gets its new one at once. */
    public static void deflected(dev.bastion.network.DeflectEvent message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        DeflectEffects.show(level, message);
        net.minecraft.world.entity.Entity projectile = level.getEntity(message.projectile());
        if (projectile == null || message.velocity().lengthSqr() == 0) return;
        projectile.setPos(message.at());
        projectile.setDeltaMovement(message.velocity());
        if (projectile instanceof net.minecraft.world.entity.projectile.AbstractHurtingProjectile fireball) { // its thrust is sent only when it appears
            double thrust = Math.sqrt(fireball.xPower * fireball.xPower + fireball.yPower * fireball.yPower + fireball.zPower * fireball.zPower);
            net.minecraft.world.phys.Vec3 way = message.velocity().normalize().scale(thrust);
            fireball.xPower = way.x;
            fireball.yPower = way.y;
            fireball.zPower = way.z;
        }
        // Vanilla turns an arrow a fifth of the way each tick: it would fly home tail first.
        projectile.setYRot((float) (Math.atan2(message.velocity().x, message.velocity().z) * 180 / Math.PI));
        projectile.setXRot((float) (Math.atan2(message.velocity().y, message.velocity().horizontalDistance()) * 180 / Math.PI));
        projectile.yRotO = projectile.getYRot();
        projectile.xRotO = projectile.getXRot();
    }

    /** The Skyguard's pod aim: ClientTurret eases its pods to it, WeaponModel turns them. */
    public static void pods(dev.bastion.network.PodSync message) {
        ClientTurret client = ClientTurret.of(message.pos());
        client.podYawTarget = message.yaw();
        client.podPitchTarget = message.pitch();
    }

    public static void rack(RackSync message) {
        if (Minecraft.getInstance().level != null
                && Minecraft.getInstance().level.getBlockEntity(message.pos()) instanceof TurretBaseBlockEntity turret) {
            turret.setClientTubes(message.tubes());
        }
    }

    public static void bulletImpact(BulletImpact impact) {
        ImplosionEffects.landed(impact.bullet());
        TracerRenderer.land(impact.bullet(), impact.end(), impact.normal(), impact.hit(), impact.blockState());
    }

    public static void clusterSplit(dev.bastion.network.ClusterSplit message) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        if (message.color() >= 0) ImplosionEffects.scatter(message);
        else ClusterEffects.split(level, message);
    }

    public static void turretImpact(TurretImpactEvent event) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        Vec3 at = event.pos();
        if (event.kind() == TurretImpactEvent.FIRE_PATCH) {
            MortarEffects.firePatch(level, at, (float) event.normal().x, Math.round(event.scale() * 20), event.normal().y > 0);
            return;
        }
        if (event.kind() == TurretImpactEvent.EXECUTE) { // an Executioner hit at x3: red burst and a heavy thud on the target
            VfxManager.play(VfxPresets.EXECUTE_IMPACT, at, new Vec3(0, 1, 0), VfxParams.of().color(VfxPresets.EXECUTE_RED).seed(at.hashCode()));
            level.playLocalSound(at.x, at.y, at.z, BastionSounds.EXECUTIONER_EXECUTE.get(), SoundSource.HOSTILE, 1.2f,
                    0.95f + level.random.nextFloat() * 0.1f, false);
            return;
        }
        if (event.kind() == TurretImpactEvent.THUNDER_STRIKE || event.kind() == TurretImpactEvent.STATIC_FIELD) {
            ThunderEffects.impact(level, event);
            return;
        }
        if (event.kind() == TurretImpactEvent.BOMBLET_BLAST) { // up to 24 a volley: no light, no shake of their own
            rocketBlast(level, event, VfxPresets.BOMBLET_EXPLOSION);
            ClusterEffects.blast(level, at);
            return;
        }
        if (event.kind() == TurretImpactEvent.IMPLOSION || event.kind() == TurretImpactEvent.PLASMA_BLAST || event.kind() == TurretImpactEvent.SUPERNOVA
                || event.kind() == TurretImpactEvent.PLASMA_POOL) {
            ImplosionEffects.impact(level, event);
            return;
        }
        if (event.kind() == TurretImpactEvent.SHRAPNEL) { // comes with its rocket's own ROCKET_BLAST
            ShrapnelEffects.start(level, event);
            return;
        }
        if (event.kind() == TurretImpactEvent.DRONE_SHOT || event.kind() == TurretImpactEvent.DRONE_KAMIKAZE) {
            HiveEffects.impact(level, event);
            return;
        }
        if (event.kind() == TurretImpactEvent.BROOD_LAND || event.kind() == TurretImpactEvent.BROOD_OPEN || event.kind() == TurretImpactEvent.SPIDER_BURST) {
            BroodEffects.impact(level, event);
            return;
        }
        if (event.kind() == TurretImpactEvent.JAVELIN_BLAST) {
            SmokeTrailRenderer.end(JavelinEffects.diveTrail(event.source()), at, level.getGameTime());
            rocketBlast(level, event, VfxPresets.JAVELIN_EXPLOSION);
            level.playLocalSound(at.x, at.y, at.z, BastionSounds.JAVELIN_EXPLODE.get(), SoundSource.HOSTILE, 3f,
                    0.94f + level.random.nextFloat() * 0.12f, false);
            return;
        }
        if (event.kind() == TurretImpactEvent.MICRO_BLAST) {
            SwarmEffects.blast(level, event);
            return;
        }
        if (event.kind() == TurretImpactEvent.FIRESTORM_BLAST) {
            SmokeTrailRenderer.end(event.source(), at, level.getGameTime());
            FirestormEffects.blast(level, event);
            return;
        }
        if (event.kind() == TurretImpactEvent.MORTAR_BLAST) { // a small blast; the fire patch follows as its own event
            SmokeTrailRenderer.end(event.source(), at, level.getGameTime());
            rocketBlast(level, new TurretImpactEvent(at, event.kind(), event.scale() * 1.6f, event.normal(), event.source()),
                    VfxPresets.MISSILE_EXPLOSION);
            level.playLocalSound(at.x, at.y, at.z, BastionSounds.ROCKET_EXPLODE.get(), SoundSource.HOSTILE, 1.6f,
                    1.05f + level.random.nextFloat() * 0.12f, false);
            return;
        }
        if (event.kind() == TurretImpactEvent.ROCKET_BLAST || event.kind() == TurretImpactEvent.MISSILE_BLAST) {
            boolean missile = event.kind() == TurretImpactEvent.MISSILE_BLAST;
            SmokeTrailRenderer.end(event.source(), at, level.getGameTime());
            rocketBlast(level, event, missile ? VfxPresets.MISSILE_EXPLOSION : VfxPresets.ROCKET_EXPLOSION);
            level.playLocalSound(at.x, at.y, at.z, (missile ? BastionSounds.MISSILE_EXPLODE : BastionSounds.ROCKET_EXPLODE).get(),
                    SoundSource.HOSTILE, missile ? 1.4f : 2.2f, 0.94f + level.random.nextFloat() * 0.12f, false);
            return;
        }
        boolean destroyed = event.kind() == TurretImpactEvent.DESTROYED;
        boolean makeshift = destroyed && event.scale() < 0.9f; // a makeshift base (TurretBaseBlockEntity#destroy): wood falls apart, no glow
        VfxManager.play(makeshift ? VfxPresets.MAKESHIFT_DESTROYED : destroyed ? VfxPresets.TURRET_DESTROYED : VfxPresets.TIER_UP, at, new Vec3(0, 1, 0),
                VfxParams.of().scale(event.scale()).color(destroyed ? VfxPresets.AMBER : VfxPresets.CYAN).seed(at.hashCode()));
        var sound = !destroyed ? BastionSounds.TURRET_TIER_UP : makeshift ? BastionSounds.MAKESHIFT_BASE_DESTROYED
                : event.scale() > 1.2f ? BastionSounds.TURRET_DESTROYED_LARGE : BastionSounds.TURRET_DESTROYED;
        level.playLocalSound(at.x, at.y, at.z, sound.get(),
                SoundSource.BLOCKS, destroyed ? 1.6f : 1f, 1f, false);
    }

    /** The Control Hub screen's data, for the hub menu it was sent to. */
    public static void hubRoster(HubRoster roster) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.containerMenu instanceof ControlHubMenu menu && menu.containerId == roster.containerId()) menu.apply(roster);
    }

    public static void overwatchView(OverwatchView view) {
        if (view.turret() != null && view.hub() != null) OverwatchClient.begin(view.turret(), view.hub(), view.rangeScale());
        else OverwatchClient.end();
    }

    public static void overwatchStatus(OverwatchStatus message) {
        OverwatchClient.status(message.entry());
    }

    public static void overwatchLocks(OverwatchLocks message) {
        OverwatchClient.locks(message.ids());
    }
}