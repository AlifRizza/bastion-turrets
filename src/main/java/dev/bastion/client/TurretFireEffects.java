package dev.bastion.client;

import dev.bastion.client.anim.WeaponAnimatable;
import dev.bastion.client.overwatch.OverwatchClient;
import dev.bastion.client.render.CasingRenderer;
import dev.bastion.client.render.TracerRenderer;
import dev.bastion.client.vfx.VfxManager;
import dev.bastion.client.vfx.VfxParams;
import dev.bastion.client.vfx.VfxPresets;
import dev.bastion.client.vfx.WeaponFx;
import dev.bastion.network.TurretFireEvent;
import dev.bastion.registry.BastionSounds;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.targeting.TargetSelector;
import dev.bastion.unit.HiveDroneEntity;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Plays one turret discharge on the client (PLAN 5.3, 7): muzzle flash at the muzzle bone, recoil, tracer
 * per shot, impact when each tracer lands, casing, sound (distant tail past 32 blocks), heat haze on streaks.
 */
public final class TurretFireEffects {
    private static final double FAR_SOUND_DISTANCE = 32;
    /**
     * Shot sounds started per tick, near ones first: with hundreds of turrets firing, every shot would take one of the
     * sound engine's few hundred channels and clip the rest. Far shots stop at half the budget.
     */
    private static final int SHOT_SOUNDS_PER_TICK = 8;
    private static long soundTick;
    private static int soundsThisTick;

    private TurretFireEffects() {
    }

    public static void onFire(TurretFireEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !(level.getBlockEntity(event.pos()) instanceof TurretBaseBlockEntity turret)) return;
        WeaponData data = turret.inventory().weaponData();
        int color = event.execute() ? VfxPresets.EXECUTE_RED : 0xFF000000 | (data == null ? 0xFFFFFF : data.shotColor());
        WeaponFx fx = WeaponFx.of(event.weaponType());
        ClientTurret client = ClientTurret.of(event.pos());
        RandomSource random = RandomSource.create(event.seed());

        Vec3 muzzle = client.muzzles[Math.floorMod(event.muzzle(), client.muzzles.length)];
        Vec3 firstEnd = event.shots().isEmpty() ? null : event.shots().get(0).end();
        double reach = switch (turret.kind()) { // squared; the Railgun's muzzle is ~5 blocks out
            case STANDARD, MAKESHIFT -> 9;
            case LARGE -> 49;
            case FORTRESS -> 100;
        };
        if (muzzle == null || muzzle.distanceToSqr(Vec3.atCenterOf(event.pos())) > reach) {
            muzzle = turret.alongMount(1.45); // not drawn yet: near the pivot, whichever way the turret is mounted
        }
        // No shot to follow (rockets fly as entities): the barrel's own direction.
        Vec3 direction = firstEnd == null ? turret.toWorld(Vec3.directionFromRotation(turret.renderPitch(1), turret.renderYaw(1)))
                : firstEnd.subtract(muzzle).normalize();

        long now = level.getGameTime();
        // A Rocket Launcher salvo is four events in one tick (one per tube): each flashes at its own tube, but the
        // turret kicks and sounds once.
        boolean salvoMate = client.lastShotTick == now;
        WeaponAnimatable weapon = client.weapon();
        int rockets = data == null ? 1 : Math.round(data.params().getOrDefault("rockets", 1f)); // Cluster Battery: tubes this volley left from
        if (weapon != null) {
            if (fx == WeaponFx.CLUSTER_BATTERY) weapon.emptyTubes(rockets, data == null ? 25
                    : Math.round(StatSheet.of(data, turret.tier(), turret.inventory().modifierEffect()).fireInterval() / 6)); // full again well before the next volley
            else weapon.emptyTube(event.muzzle()); // Rocket Launcher: the rocket left this tube
            weapon.trigger("fire");
            if (fx == WeaponFx.SKYGUARD) weapon.trigger("fire_" + Math.floorMod(event.muzzle(), 6) / 2); // that pod recoils
            if (!salvoMate) weapon.recoil.impulse(fx.recoilKick());
        }
        long previousShot = client.lastShotTick;
        client.streak = now - client.lastShotTick <= 20 ? client.streak + 1 : 1;
        client.lastShotTick = now;
        client.lastMuzzle = event.muzzle();
        if (fx.early()) { // rustic: lit sprites or real arrows, no glow, light, casing or heat haze
            EarlyEffects.fire(level, event, fx, client, muzzle, direction, color);
            return;
        }
        // Weapons with their own delivery: lightning bolts and a flame stream instead of tracers.
        if (fx == WeaponFx.TESLA) {
            TeslaEffects.discharge(level, event, muzzle, color);
            return;
        }
        if (fx == WeaponFx.THUNDERHEAD) {
            ThunderEffects.signal(level, event, muzzle, color);
            return;
        }
        if (fx == WeaponFx.JAVELIN) { // cold launch straight up; the missile itself flies as an entity (JavelinEffects)
            if (weapon != null) weapon.doors = 1; // a launch the doors were not yet open for kicks them open
            VfxManager.play(fx.muzzle(), muzzle, new Vec3(0, 1, 0), VfxParams.of().color(color).seed(event.seed()));
            playShot(level, event, muzzle, fx, random);
            return;
        }
        if (fx == WeaponFx.HIVE_CARRIER) { // a puff out of each clear doorway (muzzle_0..2, as a wave takes them); drones: HiveEffects
            Vec3 middle = turret.alongMount(TurretBaseBlockEntity.BASE_HEIGHT);
            List<Vec3> doors = new ArrayList<>(), clear = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                Vec3 door = client.muzzles[i];
                if (door == null || door.distanceToSqr(Vec3.atCenterOf(event.pos())) > reach) continue;
                doors.add(door);
                Vec3 pad = new Vec3(middle.x + (door.x - middle.x) * HiveEffects.PAD, door.y - 0.25, middle.z + (door.z - middle.z) * HiveEffects.PAD);
                if (HiveDroneEntity.doorwayClear(level, pad, event.pos())) clear.add(door);
            }
            List<Vec3> puffs = clear.isEmpty() ? doors : clear; // all walled off: the wave leaves by them all anyway
            for (int i = 0; i < puffs.size(); i++) {
                VfxManager.play(fx.muzzle(), puffs.get(i), new Vec3(0, 1, 0), VfxParams.of().color(color).seed(event.seed() + i));
            }
            playShot(level, event, muzzle, fx, random);
            return;
        }
        if (fx == WeaponFx.CLUSTER_BATTERY) { // one event for the volley: every tube flashes, one sound
            for (int i = 0; i < Math.min(rockets, 4); i++) {
                Vec3 mouth = client.muzzles[i];
                if (mouth == null || mouth.distanceToSqr(Vec3.atCenterOf(event.pos())) > reach) continue;
                VfxManager.play(fx.muzzle(), mouth, direction, VfxParams.of().color(color).seed(event.seed() + i));
            }
            playShot(level, event, muzzle, fx, random);
            return;
        }
        if (fx == WeaponFx.RAILGUN) {
            RailgunEffects.fire(level, event, client, muzzle, color);
            return;
        }
        if (fx == WeaponFx.LASER_RIFLE) {
            LaserEffects.fire(level, event, muzzle, color);
            return;
        }
        if (fx == WeaponFx.LASER_SCYTHE) { // one event a tick while it sweeps: the first (none the tick before) flashes and sounds
            if (data != null && !event.shots().isEmpty()) { // the barrel on this beam: pivot, server muzzle and end are one line
                Vec3 local = turret.toLocal(event.shots().get(0).end().subtract(turret.pivot(data)));
                turret.holdSweepAim(TargetSelector.yaw(local), -TargetSelector.elevation(local), now + 2);
            }
            LaserEffects.sweep(level, event, muzzle, color, now - previousShot > 1);
            return;
        }
        if (fx == WeaponFx.FLAMETHROWER || fx == WeaponFx.BLUE_INFERNO) {
            FlameEffects.pulse(level, event, client, muzzle, direction, data == null ? 8 : data.range(),
                    data == null ? 16 : data.params().getOrDefault("cone_angle", 16f), color, fx.fire().get());
            return;
        }
        if (fx == WeaponFx.REPULSOR) { // the wave follows the barrel, not the first pushed mob
            Vec3 aim = turret.toWorld(Vec3.directionFromRotation(turret.renderPitch(1), turret.renderYaw(1)));
            RepulsorEffects.wave(level, event, client, muzzle, aim, data == null ? 3 : data.range(), data == null ? 35 : data.params().getOrDefault("cone_angle", 35f), color);
            return;
        }
        if (fx == WeaponFx.REPULSOR_DOME) {
            RepulsorEffects.dome(level, event, muzzle, data == null ? 6 : (float) data.range(), color);
            return;
        }
        if (fx == WeaponFx.ION_RESONATOR) { // from the sphere, wherever the target stands (IonWebEffects)
            for (TurretFireEvent.Shot shot : event.shots()) IonWebEffects.shot(muzzle, shot.end(), color);
            TurretFireEffects.playShot(level, event, muzzle, fx, RandomSource.create(event.seed()));
            return;
        }
        if (fx == WeaponFx.ION_RIFLE) { // a streak, then the core's beams (IonEffects, IonField)
            IonEffects.fire(level, event, fx, muzzle, direction, color);
            return;
        }
        if (fx == WeaponFx.PLASMA_REPEATER || fx == WeaponFx.HYPERION_ARRAY || fx == WeaponFx.PLASMA_CANNON || fx == WeaponFx.SUPERNOVA_CANNON) { // glowing balls, splashes, the Cannon's burst (PlasmaEffects)
            boolean cannon = fx != WeaponFx.PLASMA_REPEATER && fx != WeaponFx.HYPERION_ARRAY;
            float normal = cannon ? 4 : 1.2f;
            PlasmaEffects.fire(level, event, fx, muzzle, direction, color, data == null ? normal : data.params().getOrDefault(cannon ? "blast_radius" : "splash_radius", normal));
            return;
        }
        VfxManager.play(fx.muzzle(), muzzle, direction, VfxParams.of().color(color).seed(event.seed()));
        if (fx == WeaponFx.REAPER) RicochetEffects.flash(muzzle, direction);
        // The first-person Overwatch sight sits just over this muzzle: the shimmer would blur the whole view.
        if (!OverwatchClient.hidesWeapon(event.pos()) && client.streak >= 3) {
            VfxManager.play(VfxPresets.HEAT_HAZE, muzzle, direction, VfxParams.of().seed(event.seed() + 1));
        }

        Vec3 port = fx == WeaponFx.SKYGUARD ? client.ejects[Math.floorMod(event.muzzle(), 6) / 2] : client.eject; // a pod's own drum
        if (fx.casing() && port != null) {
            Vec3 right = direction.cross(new Vec3(0, 1, 0));
            right = right.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : right.normalize(); // barrel straight up or down
            Vec3 velocity = right.scale(0.11 + random.nextFloat() * 0.05).add(0, 0.12 + random.nextFloat() * 0.06, 0)
                    .add(direction.scale(-0.03));
            CasingRenderer.eject(event.pos(), port, velocity, color, false, event.seed());
        }

        if (fx.pump()) pump(level, event, client, color, random);

        for (TurretFireEvent.Shot shot : event.shots()) {
            if (event.speed() > 0 && (fx == WeaponFx.ANTI_AIR || fx == WeaponFx.SKYGUARD)) { // a heavy glowing round with a ribbon behind it, not a thin tracer
                // Trail 6: one tick of travel at its 6 blocks a tick, the shortest ribbon a bolt keeps (TracerRenderer.points).
                TracerRenderer.spawnBolt(shot.blockState(), muzzle, shot.end(), event.speed(), color, fx.tracerWidth(), 0.11f, 6f,
                        (end, normal, hit, blockState) -> impact(level, fx, event.precisionLock(),
                                new TurretFireEvent.Shot(end, normal, hit, blockState), color, event.seed()));
                continue;
            }
            if (event.speed() > 0 && fx == WeaponFx.REAPER) { // cuts through what it meets; from there RicochetEffects draws it
                Vec3 way = shot.end().subtract(muzzle).normalize();
                TracerRenderer.spawnBolt(shot.blockState(), muzzle, shot.end(), event.speed(), color, fx.tracerWidth(), 0.16f, 60f, (end, normal, hit, blockState) -> {
                    if (hit == TurretFireEvent.ENTITY) RicochetEffects.slash(end, way, 0);
                    VfxManager.play(fx.impact(), end, hit == TurretFireEvent.ENTITY ? way : normal, VfxParams.of().color(color).normal(normal).seed(event.seed()));
                });
                continue;
            }
            if (event.speed() > 0) { // a bullet: flies its path until the server says where it ended (BulletImpact)
                TracerRenderer.spawnBullet(shot.blockState(), muzzle, shot.end(), event.speed(), color, fx.tracerWidth(),
                        (end, normal, hit, blockState) -> impact(level, fx, event.precisionLock(),
                                new TurretFireEvent.Shot(end, normal, hit, blockState), color, event.seed()));
                continue;
            }
            double distance = shot.end().distanceTo(muzzle);
            int ticks = Mth.clamp((int) Math.ceil(distance / fx.tracerSpeed()), 2, 4);
            TracerRenderer.spawn(muzzle, shot.end(), color, fx.tracerWidth(), ticks, shot.hit() == TurretFireEvent.MISS ? null
                    : () -> impact(level, fx, event.precisionLock(), shot, color, event.seed()));
        }
        if (!salvoMate) playShot(level, event, muzzle, fx, random);
    }

    /** Shotgun: the pump racks after the recoil settles and throws the spent shell mid-stroke (PLAN 7.3). */
    private static void pump(ClientLevel level, TurretFireEvent event, ClientTurret client, int color, RandomSource random) {
        long seed = event.seed();
        client.after(7, () -> {
            if (client.weapon() != null) client.weapon().trigger("pump");
            level.playLocalSound(event.pos().getX() + 0.5, event.pos().getY() + 0.8, event.pos().getZ() + 0.5,
                    BastionSounds.SHOTGUN_PUMP.get(), SoundSource.HOSTILE, 0.8f, 0.96f + random.nextFloat() * 0.08f, false);
        });
        client.after(13, () -> {
            if (client.eject == null) return;
            Vec3 velocity = new Vec3(random.nextGaussian() * 0.03, 0.16, random.nextGaussian() * 0.03);
            CasingRenderer.eject(event.pos(), client.eject, velocity.add(client.eject.subtract(Vec3.atCenterOf(event.pos())).normalize().scale(0.1)),
                    color, true, seed);
        });
        client.after(20, () -> level.playLocalSound(event.pos().getX() + 0.5, event.pos().getY(), event.pos().getZ() + 0.5,
                BastionSounds.SHOTGUN_SHELL.get(), SoundSource.HOSTILE, 0.5f, 1f, false));
    }

    static void impact(ClientLevel level, WeaponFx fx, boolean lock, TurretFireEvent.Shot shot, int color, long seed) {
        int blockColor = 0xFF888888;
        if (shot.hit() == TurretFireEvent.BLOCK) {
            var state = Block.stateById(shot.blockState());
            blockColor = 0xFF000000 | state.getMapColor(level, net.minecraft.core.BlockPos.containing(shot.end())).col;
        }
        VfxParams params = VfxParams.of().color(color).normal(shot.normal()).seed(seed).blockColor(blockColor);
        VfxManager.play(lock ? fx.lockImpact() : fx.impact(), shot.end(), shot.normal().reverse(), params);
    }

    /** Near players hear the shot; past 32 blocks they hear the muffled tail instead (PLAN 5.7). */
    static void playShot(ClientLevel level, TurretFireEvent event, Vec3 muzzle, WeaponFx fx, RandomSource random) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        boolean far = player.position().distanceTo(muzzle) > FAR_SOUND_DISTANCE;
        if (level.getGameTime() != soundTick) {
            soundTick = level.getGameTime();
            soundsThisTick = 0;
        }
        if (soundsThisTick >= (far ? SHOT_SOUNDS_PER_TICK / 2 : SHOT_SOUNDS_PER_TICK)) return;
        soundsThisTick++;
        SoundEvent sound = (far ? fx.fireTail() : fx.fire()).get();
        float pitch = 0.92f + random.nextFloat() * 0.16f; // +-8%
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.HOSTILE,
                far ? 1.6f : 1.0f, pitch, random, muzzle.x, muzzle.y, muzzle.z));
    }
}