package dev.bastion.client;

import dev.bastion.client.anim.WeaponAnimatable;
import dev.bastion.client.render.RailRenderer;
import dev.bastion.client.vfx.VfxManager;
import dev.bastion.client.vfx.VfxParams;
import dev.bastion.client.vfx.VfxPreset;
import dev.bastion.client.vfx.VfxPresets;
import dev.bastion.registry.BastionSounds;
import dev.bastion.registry.BastionWeaponTypes;
import dev.bastion.weapon.StatSheet;
import dev.bastion.turret.BaseKind;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.turret.TurretState;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponModuleItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Client-only state of one turret (PLAN 6.1): its WeaponAnimatable, where the muzzle/eject/sensor bones were
 * last drawn, Precision Lock progress, barrel spin, shot streak, loop sounds and delayed effects. Keyed by
 * block position and dropped once the turret is gone.
 */
public final class ClientTurret {
    /** Barrel cluster speed at full spin: 4 barrels x 3 turns/s = 12 shots/s, in radians per tick. */
    /** Blocks within which a Hive Carrier's docked and half-built drones are drawn (they show through its doorways only). */
    private static final double INSIDE_VIEW = 24;
    /** How far the Javelin blast doors swing per tick (fully in ~8 ticks). */
    private static final float DOOR_SPEED = 0.125f;
    private static final float MAX_SPIN_SPEED = (float) (Math.PI * 2 * 3 / 20);
    private static final Map<Long, ClientTurret> ALL = new HashMap<>();

    public final BlockPos pos;
    @Nullable
    private WeaponAnimatable weapon;
    private boolean seen;
    boolean removed;
    /** World positions captured during the last weapon render; null until first drawn. */
    /** World positions of muzzle_0..15 (Missile Launcher tubes; other weapons use up to four). */
    public final Vec3[] muzzles = new Vec3[16];
    @Nullable
    public Vec3 eject, sensor;
    /** World positions of eject_0..2 (the Skyguard's three pods' casing ports; eject is eject_0). */
    public final Vec3[] ejects = new Vec3[3];
    /** Skyguard: where the server's pods point (PodSync), null until the first sync of this weapon. */
    @Nullable
    public float[] podYawTarget, podPitchTarget;
    /** Ticks aimed at the same target (drives the lock-on reticle). */
    public int lockTicks;
    private int lockTarget = -1;
    /** Machine Gun spin 0..1 from SpinSync. */
    public float spinTarget;
    public int streak;
    public long lastShotTick = -100;
    /** The muzzle the last shot left (the smoke after a burst rises from it: the Skyguard's pods fire on their own). */
    public int lastMuzzle;
    /** Game tick the current CHARGING started (Sniper laser sight), -1 when not charging. */
    public long chargeStart = -1;
    /** When the deflector (Repulsor Mk2) last spent its charge, and the ticks until it is back: its horn is dark until then. */
    private long deflectedAt = -1000;
    private int deflectRecharge;
    private TurretState lastState = TurretState.DISABLED;
    @Nullable
    private TurretLoopSound hum, flameLoop, spinLoop;
    /** Machine Gun: the spin fraction last tick, and whether its spin-down already played for this slowdown. */
    private float lastSpin;
    private boolean spinningDown;
    private final List<Delayed> delayed = new ArrayList<>();

    /** Skyguard: each pod halfway to the server's aim every tick (PodSync comes at most every 2 ticks while they turn). */
    private void easePods(WeaponAnimatable weapon) {
        if (weapon.podYaw == null) {
            weapon.podYaw = podYawTarget.clone();
            weapon.prevPodYaw = podYawTarget.clone();
            weapon.podPitch = podPitchTarget.clone();
            weapon.prevPodPitch = podPitchTarget.clone();
            return;
        }
        for (int i = 0; i < weapon.podYaw.length; i++) {
            weapon.prevPodYaw[i] = weapon.podYaw[i];
            weapon.prevPodPitch[i] = weapon.podPitch[i];
            weapon.podYaw[i] = Mth.wrapDegrees(weapon.podYaw[i] + Mth.wrapDegrees(podYawTarget[i] - weapon.podYaw[i]) * 0.5f);
            weapon.podPitch[i] += (podPitchTarget[i] - weapon.podPitch[i]) * 0.5f;
        }
    }

    private ClientTurret(BlockPos pos) {
        this.pos = pos;
    }

    public static ClientTurret of(BlockPos pos) {
        return ALL.computeIfAbsent(pos.asLong(), k -> new ClientTurret(pos.immutable()));
    }

    public static Iterable<ClientTurret> all() {
        return ALL.values();
    }

    @Nullable
    public WeaponAnimatable weapon() {
        return weapon;
    }

    /** Tracks weapon changes: deploy (and its sound) plays only when a weapon is mounted while the turret is loaded. */
    @Nullable
    public WeaponAnimatable updateWeapon(TurretBaseBlockEntity turret) {
        WeaponModuleItem item = turret.inventory().getStackInSlot(TurretInventory.WEAPON).getItem() instanceof WeaponModuleItem w ? w : null;
        if (item == null) {
            weapon = null;
        } else if (weapon == null || weapon.item() != item) {
            if (weapon != null) podYawTarget = podPitchTarget = null; // replaced: the new one's pods start at rest (the server syncs them)
            weapon = new WeaponAnimatable(item, seen);
            weapon.setPose(() -> switch (turret.clientState()) {
                case ACQUIRING, AIMING, CHARGING, FIRING, COOLDOWN -> WeaponAnimatable.Pose.AIM;
                case NO_AMMO -> WeaponAnimatable.Pose.NO_AMMO;
                case OVERHEAT -> WeaponAnimatable.Pose.OVERHEAT;
                default -> WeaponAnimatable.Pose.IDLE;
            });
            if (seen && turret.getLevel() instanceof ClientLevel level) { // a makeshift base creaks instead of a servo's whir
                var deploy = turret.kind() == BaseKind.MAKESHIFT ? BastionSounds.MAKESHIFT_BASE_PLACE : BastionSounds.TURRET_DEPLOY;
                level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, deploy.get(), SoundSource.BLOCKS, 0.8f, 1f, false);
            }
        }
        seen = true;
        return weapon;
    }

    public void after(int ticks, Runnable task) {
        delayed.add(new Delayed(ticks, task));
    }

    /** Charge progress 0..1 of a charged weapon (Sniper). */
    public float chargeProgress(long gameTime, float partialTick, int chargeTicks) {
        return chargeStart < 0 ? 0 : Mth.clamp((gameTime - chargeStart + partialTick) / Math.max(1, chargeTicks), 0, 1);
    }

    /** Lock progress 0..1 toward Precision Lock ({@code lockTicksNeeded}). */
    public float lockProgress(int lockTicksNeeded) {
        return Math.min(1f, (float) lockTicks / Math.max(1, lockTicksNeeded));
    }

    @Nullable
    public Vec3 muzzleOrNull() {
        return muzzles[0];
    }

    /** Its deflector turned a projectile; when that was its last charge, the next is {@code recharge} ticks off (0: it has more). */
    void deflected(long gameTime, int recharge) {
        deflectedAt = gameTime;
        deflectRecharge = recharge;
    }

    public static void tickAll(ClientLevel level) {
        for (Iterator<ClientTurret> it = ALL.values().iterator(); it.hasNext(); ) {
            ClientTurret t = it.next();
            if (!(level.getBlockEntity(t.pos) instanceof TurretBaseBlockEntity turret)) {
                t.removed = true;
                it.remove();
                continue;
            }
            t.tick(level, turret);
        }
    }

    public static void clear() {
        ALL.values().forEach(t -> t.removed = true);
        ALL.clear();
    }

    private void tick(ClientLevel level, TurretBaseBlockEntity turret) {
        TurretState state = turret.clientState();
        boolean engaged = state == TurretState.AIMING || state == TurretState.COOLDOWN || state == TurretState.FIRING
                || state == TurretState.CHARGING;
        if (engaged && turret.clientTargetId() == lockTarget) lockTicks++;
        else lockTicks = 0;
        lockTarget = engaged ? turret.clientTargetId() : -1;

        WeaponData data = turret.inventory().weaponData();
        if (weapon != null) {
            if (podYawTarget != null) easePods(weapon);
            // The Hyperion's barrels turn only for the look of it (no spin-up on the server): with a target, and while it vents, slowly.
            if (data != null && data.type().equals(BastionWeaponTypes.HYPERION_ARRAY.getId())) spinTarget = state == TurretState.OVERHEAT ? 0.12f : engaged || state == TurretState.ACQUIRING ? 1 : 0;
            weapon.prevSpinAngle = weapon.spinAngle;
            weapon.spinSpeed += (spinTarget * MAX_SPIN_SPEED - weapon.spinSpeed) * 0.2f;
            weapon.spinAngle += weapon.spinSpeed;
            weapon.heat = data == null || data.heat().max() <= 0 ? 0 : turret.clientHeat() / data.heat().max();
        }
        onStateChange(level, state, data);
        if (weapon != null) {
            // Rocket Launcher: each rocket clanks as it seats in its tube (after every reload, and as it deploys). The
            // tubes tick for every weapon (a fresh mount empties them all), so only the launcher plays it. For it, the
            // synced tube mask is its spent tubes (the Missile Launcher's is its loaded ones).
            boolean rockets = data != null && data.type().equals(BastionWeaponTypes.ROCKET_LAUNCHER.getId());
            boolean cluster = data != null && data.type().equals(BastionWeaponTypes.CLUSTER_BATTERY.getId()); // the same clank, deeper: bigger rockets
            if (weapon.tickTubes(state != TurretState.NO_AMMO, rockets ? turret.clientTubes() : 0) && (rockets || cluster)) {
                level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, BastionSounds.ROCKET_RELOAD.get(),
                        SoundSource.HOSTILE, 0.5f, (cluster ? 0.65f : 0.9f) + level.random.nextFloat() * (cluster ? 0.1f : 0.2f), false);
            }
            weapon.missiles = turret.clientTubes();
        }
        if (turret.clientDamaged() && level.random.nextInt(turret.clientCritical() ? 8 : 40) == 0) {
            // Damaged: short-circuit sparks off a random side of the base, often once it is critical (PLAN 4.1); a
            // makeshift base sheds wood splinters instead. They leave the hull's rim around the mount centre: from the
            // core block alone they would start inside a multiblock's hull (and stop in the next cell's collision box).
            float angle = level.random.nextFloat() * Mth.TWO_PI;
            Vec3 side = new Vec3(Mth.cos(angle), 0.4, Mth.sin(angle));
            VfxPreset damage = turret.kind() == BaseKind.MAKESHIFT ? VfxPresets.WOOD_SPLINTERS : VfxPresets.DAMAGED_SPARK;
            double rim = switch (turret.kind()) {
                case STANDARD, MAKESHIFT -> 0.45;
                case LARGE -> 1.0;
                case FORTRESS -> 1.3; // the octagonal hull's flats are ~1.22 blocks out
            };
            double height = turret.kind() == BaseKind.FORTRESS ? 0.55 : 0.35; // over the corner buttress plates (~0.48)
            Vec3 centre = turret.mountCenter();
            VfxManager.play(damage, new Vec3(centre.x + side.x * rim, pos.getY() + height, centre.z + side.z * rim), side,
                    VfxParams.of().seed(level.random.nextLong()));
        }
        weaponTick(level, turret, state, data);
        // The early weapons on a makeshift base (wood and springs) neither hum nor smoke after a burst.
        boolean makeshift = turret.kind() == BaseKind.MAKESHIFT;
        loopSounds(level, data, !makeshift);
        if (!makeshift) smokeAfterBursts(level);

        for (Iterator<Delayed> it = delayed.iterator(); it.hasNext(); ) {
            Delayed d = it.next();
            if (--d.ticks <= 0) {
                it.remove();
                d.task.run();
            }
        }
    }

    /** Overheat vents steam and plays its alarm; leaving overheat plays the cooldown_vent clip (PLAN 4.4, 7.2). */
    private void onStateChange(ClientLevel level, TurretState state, @Nullable WeaponData data) {
        Vec3 at = muzzles[0] != null ? muzzles[0]
                : level.getBlockEntity(pos) instanceof TurretBaseBlockEntity turret ? turret.alongMount(1.45) : Vec3.atCenterOf(pos);
        if (state == TurretState.OVERHEAT && lastState != TurretState.OVERHEAT) {
            VfxManager.play(VfxPresets.OVERHEAT_STEAM, at, new Vec3(0, 1, 0), VfxParams.of().seed(level.getGameTime()));
            var vent = data != null && data.type().equals(BastionWeaponTypes.PLASMA_REPEATER.getId()) ? BastionSounds.PLASMA_VENT
                    : data != null && data.type().equals(BastionWeaponTypes.HYPERION_ARRAY.getId()) ? BastionSounds.HYPERION_VENT
                    : BastionSounds.MACHINE_GUN_OVERHEAT;
            level.playLocalSound(at.x, at.y, at.z, vent.get(), SoundSource.HOSTILE, 0.9f, 1f, false);
        } else if (state == TurretState.OVERHEAT && level.getGameTime() % 5 == 0) {
            VfxManager.play(VfxPresets.HEAT_HAZE, at, new Vec3(0, 1, 0), VfxParams.of().seed(level.getGameTime()));
        } else if (state != TurretState.OVERHEAT && lastState == TurretState.OVERHEAT && weapon != null) {
            weapon.trigger("cooldown_vent");
        }
        if (state == TurretState.CHARGING && lastState != TurretState.CHARGING) {
            chargeStart = level.getGameTime();
            ResourceLocation type = data == null ? null : data.type();
            var sound = BastionWeaponTypes.TESLA.getId().equals(type) ? BastionSounds.TESLA_CHARGE
                    : BastionWeaponTypes.THUNDERHEAD.getId().equals(type) ? BastionSounds.THUNDERHEAD_CHARGE
                    : BastionWeaponTypes.ION_RESONATOR.getId().equals(type) ? BastionSounds.ION_RESONATOR_CHARGE
                    : BastionWeaponTypes.LASER_SCYTHE.getId().equals(type) ? BastionSounds.LASER_SCYTHE_CHARGE
                    : BastionWeaponTypes.LASER_RIFLE.getId().equals(type) ? BastionSounds.LASER_CHARGE
                    : BastionWeaponTypes.RAILGUN.getId().equals(type) ? BastionSounds.RAILGUN_CHARGE
                    : BastionWeaponTypes.OBLIVION.getId().equals(type) ? BastionSounds.OBLIVION_CHARGE
                    : BastionWeaponTypes.HARBINGER.getId().equals(type) ? BastionSounds.HARBINGER_OPEN
                    : BastionWeaponTypes.REPULSOR.getId().equals(type) ? BastionSounds.REPULSOR_CHARGE
                    : BastionWeaponTypes.REPULSOR_DOME.getId().equals(type) ? BastionSounds.DOME_CHARGE
                    : BastionWeaponTypes.PLASMA_CANNON.getId().equals(type) ? BastionSounds.PLASMA_CANNON_CHARGE
                    : BastionWeaponTypes.FIRESTORM.getId().equals(type) ? BastionSounds.FIRESTORM_CHARGE
                    : BastionWeaponTypes.SUPERNOVA_CANNON.getId().equals(type) ? BastionSounds.SUPERNOVA_CHARGE : BastionSounds.SNIPER_CHARGE;
            boolean rail = sound == BastionSounds.OBLIVION_CHARGE || sound == BastionSounds.RAILGUN_CHARGE;
            // The Longshot's, the rails', the laser charges and the Supernova's are cut to a default charge (30, Ion Resonator 20, Rail-Cannon 120, Railgun 60, Laser Rifle 50, the others 40 ticks): another charge_ticks
            // (config) plays them faster or slower so they still end on the shot.
            float made = sound == BastionSounds.ION_RESONATOR_CHARGE ? 20 : sound == BastionSounds.OBLIVION_CHARGE ? 120 : sound == BastionSounds.RAILGUN_CHARGE ? 60 : sound == BastionSounds.LASER_CHARGE ? 50 : sound == BastionSounds.SNIPER_CHARGE ? 30 : sound == BastionSounds.LASER_SCYTHE_CHARGE || sound == BastionSounds.SUPERNOVA_CHARGE ? 40 : 0;
            float speed = made > 0 && data != null ? Mth.clamp(made / Math.max(1f, data.params().getOrDefault("charge_ticks", made)), 0.5f, 2f) : 1f;
            if (rail) Minecraft.getInstance().getSoundManager().play(new WindUp(level, at, sound.get(), sound == BastionSounds.OBLIVION_CHARGE ? 1.6f : 1f, speed));
            else level.playLocalSound(at.x, at.y, at.z, sound.get(), SoundSource.HOSTILE, sound == BastionSounds.SNIPER_CHARGE ? 0.8f : 1f, speed, false);
        } else if (state != TurretState.CHARGING) {
            chargeStart = -1;
        }
        lastState = state;
    }

    /** A rail gun's long wind-up: it dies away when the charge ends, with the shot or without one. */
    private final class WindUp extends AbstractTickableSoundInstance {
        private final ClientLevel level;
        private int fading;

        WindUp(ClientLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
            super(sound, SoundSource.HOSTILE, RandomSource.create());
            this.level = level;
            this.volume = volume;
            this.pitch = pitch;
            this.x = at.x;
            this.y = at.y;
            this.z = at.z;
        }

        @Override
        public void tick() {
            if (fading == 0 && lastState == TurretState.CHARGING && level.getBlockEntity(pos) instanceof TurretBaseBlockEntity) return;
            volume *= 0.55f;
            if (++fading > 6) stop();
        }
    }

    /** Per-tick looks of weapons that live between shots: Tesla and Railgun arcs while charging, the Flamethrower's pilot light. */
    private void weaponTick(ClientLevel level, TurretBaseBlockEntity turret, TurretState state, @Nullable WeaponData data) {
        if (data == null || weapon == null) return;
        int color = 0xFF000000 | data.energyColor();
        if (data.type().equals(BastionWeaponTypes.TESLA.getId())) {
            if (state == TurretState.CHARGING) {
                int charge = Math.round(data.params().getOrDefault("charge_ticks", 1f));
                TeslaEffects.charging(level, this, chargeProgress(level.getGameTime(), 0, charge), color);
            } else if (state == TurretState.IDLE) {
                TeslaEffects.idle(level, this, color);
            }
        } else if (data.type().equals(BastionWeaponTypes.THUNDERHEAD.getId())) {
            // The halos spin up and rise with the charge, keep turning through the strikes, then wind down.
            int charge = Math.round(data.params().getOrDefault("charge_ticks", 1f));
            float progress = state == TurretState.CHARGING ? chargeProgress(level.getGameTime(), 0, charge) : 0;
            weapon.focusSpeed = state == TurretState.CHARGING ? 0.04f + 0.4f * progress * progress
                    : state == TurretState.FIRING ? weapon.focusSpeed : weapon.focusSpeed * 0.94f;
            weapon.prevFocusAngle = weapon.focusAngle;
            weapon.focusAngle += weapon.focusSpeed;
            if (state == TurretState.CHARGING) ThunderEffects.charging(level, this, progress, color);
            else if (state == TurretState.IDLE) ThunderEffects.idle(level, this, color);
        } else if (data.type().equals(BastionWeaponTypes.ION_RESONATOR.getId())) {
            // The pillars turn round the sphere all the time, faster as it charges, and their heads open; the sphere's own light is IonWebEffects'.
            int charge = Math.round(data.params().getOrDefault("charge_ticks", 1f));
            float progress = state == TurretState.CHARGING ? chargeProgress(level.getGameTime(), 0, charge) : -1;
            boolean powered = state != TurretState.NO_AMMO && state != TurretState.DISABLED;
            weapon.focusSpeed += ((progress >= 0 ? 0.05f + 0.34f * progress * progress : powered ? 0.022f : 0) - weapon.focusSpeed) * (progress >= 0 ? 0.25f : 0.05f);
            weapon.prevFocusAngle = weapon.focusAngle;
            weapon.focusAngle += weapon.focusSpeed;
            weapon.prevVanes = weapon.vanes;
            weapon.vanes = progress < 0 ? Math.max(0, weapon.vanes - 0.05f) : Math.max(weapon.vanes, Math.min(1, progress * 1.4f));
            if (powered && muzzles[0] != null) {
                List<Vec3> tips = new ArrayList<>(4);
                for (int i = 1; i <= 4; i++) if (muzzles[i] != null) tips.add(muzzles[i]);
                IonWebEffects.sphere(pos, muzzles[0], tips, Math.max(0, progress), color);
            }
        } else if (BastionWeaponTypes.laser(data.type())) {
            // Focus rings spin up with the charge and wind down after the shot.
            int charge = Math.round(data.params().getOrDefault("charge_ticks", 1f));
            float progress = state == TurretState.CHARGING ? chargeProgress(level.getGameTime(), 0, charge) : 0;
            weapon.focusSpeed = state == TurretState.CHARGING ? 0.05f + 0.6f * progress * progress : weapon.focusSpeed * 0.9f;
            weapon.prevFocusAngle = weapon.focusAngle;
            weapon.focusAngle += weapon.focusSpeed;
            if (state == TurretState.CHARGING) LaserEffects.gathering(level, this, progress, color);
        } else if (data.type().equals(BastionWeaponTypes.REAPER.getId())) {
            // The vanes swing open and the glow turns amber as it charges; the shot lets them fall shut again.
            int charge = Math.round(data.params().getOrDefault("charge_ticks", 1f));
            float progress = state == TurretState.CHARGING ? chargeProgress(level.getGameTime(), 0, charge) : -1;
            weapon.chargeColor = data.shotColor() & 0xFFFFFF;
            weapon.chargeGlow = progress < 0 ? Math.max(0, weapon.chargeGlow - 0.07f) : Math.min(1, 0.25f + progress);
            weapon.prevVanes = weapon.vanes;
            weapon.vanes = progress < 0 ? Math.max(0, weapon.vanes - 0.09f) : Math.max(weapon.vanes, Math.min(1, progress * 1.25f));
        } else if (data.type().equals(BastionWeaponTypes.FIRESTORM.getId())) {
            // Its furnace always burns and flares up as it charges; the flaps on its smokestacks swing open and stay so a while after the shot.
            int charge = Math.round(data.params().getOrDefault("charge_ticks", 1f));
            float progress = state == TurretState.CHARGING ? chargeProgress(level.getGameTime(), 0, charge) : -1;
            weapon.chargeColor = color & 0xFFFFFF;
            weapon.chargeGlow = progress < 0 ? Math.max(0.8f, weapon.chargeGlow - 0.02f) : Math.max(weapon.chargeGlow, 0.8f + 0.2f * progress);
            weapon.prevVanes = weapon.vanes;
            weapon.vanes = progress < 0 ? Math.max(0, weapon.vanes - 0.025f) : Math.max(weapon.vanes, Math.min(1, progress * 1.6f));
            for (int i = 0; i < 2; i++) {
                if (ejects[i] == null || level.random.nextFloat() > (weapon.vanes > 0.3f ? 0.7f : 0)) continue;
                VfxManager.play(VfxPresets.FIRESTORM_STACK, ejects[i], new Vec3(0, 1, 0), VfxParams.of().color(color).seed(level.random.nextLong()));
            }
        } else if (data.type().equals(BastionWeaponTypes.OBLIVION.getId())) {
            // The capacitor drum winds up through the whole charge, the rings light up breech to muzzle, the claws open; then it all runs down.
            int charge = Math.round(data.params().getOrDefault("charge_ticks", 1f));
            float progress = state == TurretState.CHARGING ? chargeProgress(level.getGameTime(), 0, charge) : -1;
            weapon.chargeColor = color & 0xFFFFFF;
            weapon.coilFill = progress < 0 ? -1 : Math.min(1, progress / RailRenderer.FILL);
            weapon.chargeGlow = progress < 0 ? Math.max(0, weapon.chargeGlow - 0.05f) : Math.min(1, 0.3f + progress);
            weapon.prevVanes = weapon.vanes;
            weapon.vanes = progress < 0 ? Math.max(0, weapon.vanes - 0.05f) : Math.max(weapon.vanes, Math.min(1, progress * 1.5f));
            weapon.prevFocusAngle = weapon.focusAngle;
            weapon.focusSpeed += ((progress < 0 ? 0.015f : 0.06f + 0.8f * progress * progress) - weapon.focusSpeed) * (progress < 0 ? 0.05f : 0.2f);
            weapon.focusAngle += weapon.focusSpeed;
            if (progress >= 0) OblivionEffects.charging(level, this, turret, progress, color);
        } else if (data.type().equals(BastionWeaponTypes.HARBINGER.getId())) {
            // The lids swing open before a volley and stay so while it leaves; the cells empty tower first and are full again once the lids are shut.
            long since = level.getGameTime() - lastShotTick;
            int launch = Math.round(data.params().getOrDefault("launch_ticks", 24f));
            boolean leaving = lastShotTick > 0 && since >= 0 && since < launch + 12;
            weapon.prevVanes = weapon.vanes;
            weapon.vanes = state == TurretState.CHARGING ? Math.min(1, weapon.vanes + 0.085f) : leaving ? Math.min(1, weapon.vanes + 0.25f) : Math.max(0, weapon.vanes - 0.04f);
            if (leaving) weapon.cellsEmpty = (int) Math.min(5, 1 + 5 * since / launch);
            else if (weapon.vanes <= 0) weapon.cellsEmpty = 0;
        } else if (data.type().equals(BastionWeaponTypes.RAILGUN.getId())) {
            // The glow turns violet as it charges and the coil bands light up breech to muzzle; it fades after the shot.
            int charge = Math.round(data.params().getOrDefault("charge_ticks", 1f));
            float progress = state == TurretState.CHARGING ? chargeProgress(level.getGameTime(), 0, charge) : -1;
            weapon.chargeColor = color & 0xFFFFFF;
            weapon.coilFill = progress < 0 ? -1 : Math.min(1, progress / RailRenderer.FILL);
            weapon.chargeGlow = progress < 0 ? Math.max(0, weapon.chargeGlow - 0.07f) : Math.min(1, 0.4f + progress);
            if (progress >= 0) RailgunEffects.charging(level, this, progress, color);
        } else if (data.type().equals(BastionWeaponTypes.REPULSOR.getId()) || data.type().equals(BastionWeaponTypes.REPULSOR_DOME.getId())) {
            // Repulsor: the horn's three rings light back to front; Dome: its ring spins up; both glow brighter, then calm down.
            int charge = Math.round(data.params().getOrDefault("charge_ticks", 1f));
            float progress = state == TurretState.CHARGING ? chargeProgress(level.getGameTime(), 0, charge) : -1;
            weapon.chargeColor = 0xFFFFFF;
            weapon.chargeGlow = progress < 0 ? Math.max(0, weapon.chargeGlow - 0.08f) : Math.min(1, 0.3f + progress);
            weapon.coilFill = progress < 0 ? -1 : Math.min(1, progress * 0.5f); // ring thresholds 0.13/0.30/0.47: ~26/60/94 % of the charge
            long since = level.getGameTime() - deflectedAt;
            if (progress < 0 && since >= 0 && since < deflectRecharge) weapon.coilFill = 0.5f * since / deflectRecharge; // out, and lit again ring by ring
            weapon.spent = since >= 0 && since < deflectRecharge; // the Dome's orb goes out
            if (since >= 0 && since < 3) weapon.chargeGlow = 1;
            weapon.focusSpeed = progress >= 0 ? 0.05f + 0.7f * progress * progress : Math.max(0.02f, weapon.focusSpeed * 0.92f);
            weapon.prevFocusAngle = weapon.focusAngle;
            weapon.focusAngle += weapon.focusSpeed;
        } else if (BastionWeaponTypes.plasmaCannon(data.type())) {
            // The ball grows at the muzzle (LaserChargeRenderer) with light streaming in; the chamber glow turns teal, fades after the shot.
            int charge = Math.round(data.params().getOrDefault("charge_ticks", 1f));
            float progress = state == TurretState.CHARGING ? chargeProgress(level.getGameTime(), 0, charge) : -1;
            weapon.chargeColor = color & 0xFFFFFF;
            weapon.chargeGlow = progress < 0 ? Math.max(0, weapon.chargeGlow - 0.07f) : Math.min(1, 0.3f + progress);
            if (progress >= 0) LaserEffects.gathering(level, this, progress, color);
            if (data.type().equals(BastionWeaponTypes.SUPERNOVA_CANNON.getId())) {
                // Its sun always glows; the rings round it turn slowly, spin up with the charge and wind down after the shot.
                weapon.chargeGlow = Math.max(weapon.chargeGlow, 0.75f);
                weapon.focusSpeed = progress >= 0 ? 0.03f + 0.38f * progress * progress : Math.max(0.03f, weapon.focusSpeed * 0.95f);
                weapon.prevFocusAngle = weapon.focusAngle;
                weapon.focusAngle += weapon.focusSpeed;
            }
        } else if (data.type().equals(BastionWeaponTypes.PLASMA_REPEATER.getId()) || data.type().equals(BastionWeaponTypes.HYPERION_ARRAY.getId())) {
            // The glow turns teal as the barrel heats; above half heat the usual overheat red takes over (glowColor).
            weapon.chargeColor = color & 0xFFFFFF;
            // The Hyperion shows its plasma: green from the start, and hot only near the end.
            weapon.chargeGlow = data.type().equals(BastionWeaponTypes.HYPERION_ARRAY.getId()) ? 1 - 0.8f * Mth.clamp((weapon.heat - 0.65f) / 0.35f, 0, 1)
                    : Math.min(1, weapon.heat * 2) * (1 - Mth.clamp((weapon.heat - 0.5f) / 0.5f, 0, 1));
        } else if (data.type().equals(BastionWeaponTypes.JAVELIN.getId())) {
            // Blast doors: they swing open once it has a target and stay open between shots; idle, they shut.
            boolean open = state == TurretState.ACQUIRING || state == TurretState.AIMING || state == TurretState.CHARGING
                    || state == TurretState.FIRING || state == TurretState.COOLDOWN;
            // As they start to swing from fully shut or fully open: a hiss and a clunk, or a slam (user 2026-10-27).
            if (open ? weapon.doors == 0 : weapon.doors == 1) {
                Vec3 at = muzzles[0] != null ? muzzles[0] : Vec3.atCenterOf(pos);
                var sound = open ? BastionSounds.JAVELIN_DOORS_OPEN : BastionSounds.JAVELIN_DOORS_CLOSE;
                level.playLocalSound(at.x, at.y, at.z, sound.get(), SoundSource.BLOCKS, 1f, 1f, false);
            }
            weapon.prevDoors = weapon.doors;
            weapon.doors = Mth.approach(weapon.doors, open ? 1 : 0, DOOR_SPEED);
        } else if (data.type().equals(BastionWeaponTypes.HIVE_CARRIER.getId())) {
            // Docked drones stand on the racks; over the wait between waves a new drone takes shape on each empty pad and
            // stands there ready until a wave takes it, while there is a Hive Drone to build it from (server-synced
            // inventory). Only up close: the insides show through the doorways only (up to ~440 cubes otherwise).
            boolean near = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(Vec3.atCenterOf(pos)) < INSIDE_VIEW * INSIDE_VIEW;
            weapon.parked = near ? turret.weaponState().dockedDrones : 0;
            float interval = Math.max(1, StatSheet.of(data, turret.tier(), turret.inventory().modifierEffect()).fireInterval());
            float progress = lastShotTick < 0 ? 1 : (level.getGameTime() - lastShotTick) / interval;
            boolean working = near && state != TurretState.NO_AMMO && state != TurretState.DISABLED && turret.inventory().findAmmoSlot() >= 0;
            weapon.build = working && progress > 0 ? Math.min(progress, 1) : 0;
            if (weapon.build > 0 && weapon.build < 0.85f && level.getGameTime() % 4 == 0) HiveEffects.weld(level, this, turret, weapon.parked);
        } else if (BastionWeaponTypes.flame(data.type()) && !flaming(level)
                && state != TurretState.DISABLED && state != TurretState.NO_AMMO) {
            FlameEffects.pilot(level, this);
        }
    }

    /** Fired within the last few ticks (the Flamethrower pulses every 2). */
    private boolean flaming(ClientLevel level) {
        return level.getGameTime() - lastShotTick <= 4;
    }


    /** Idle hum while armed ({@code hums}); the Machine Gun's spin-up, fire roar and spin-down (PLAN 5.7, 7.2); the Flamethrower's roar. */
    private void loopSounds(ClientLevel level, @Nullable WeaponData data, boolean hums) {
        var sounds = Minecraft.getInstance().getSoundManager();
        if (hums && weapon != null && (hum == null || hum.finished())) {
            hum = new TurretLoopSound(BastionSounds.TURRET_IDLE_HUM.get(), this,
                    () -> weapon == null ? 0 : (lastState == TurretState.DISABLED ? 0 : 0.18), () -> 1.0);
            sounds.play(hum);
        }
        if (data != null && BastionWeaponTypes.flame(data.type()) && flaming(level)
                && (flameLoop == null || flameLoop.finished())) {
            boolean blue = BastionWeaponTypes.BLUE_INFERNO.getId().equals(data.type());
            flameLoop = new TurretLoopSound((blue ? BastionSounds.BLUE_INFERNO_LOOP : BastionSounds.FLAMETHROWER_LOOP).get(), this,
                    () -> flaming(level) ? 0.9 : 0, () -> 1.0);
            sounds.play(flameLoop);
        }
        // The Autocannon (0.6.0) is a Machine Gun with heavy barrels: the same whir, pitched down.
        boolean autocannon = data != null && data.type().equals(BastionWeaponTypes.AUTOCANNON.getId());
        boolean hyperion = data != null && data.type().equals(BastionWeaponTypes.HYPERION_ARRAY.getId());
        boolean machineGun = autocannon || hyperion || data != null && data.type().equals(BastionWeaponTypes.MACHINE_GUN.getId());
        float whir = autocannon ? 0.7f : hyperion ? 0.85f : 1f;
        // Machine Gun (user 10-11): the barrels' whir underneath, the shots (TurretFireEffects) on top. The whir: its
        // spin-up as the barrels start (the server's spin leaves 0), a loop that fades in over the last quarter of the
        // spin-up and out as they slow, its spin-down once they slow (once per slowdown, from a third of full spin).
        // The Hyperion's starts once it can be heard: the sound engine drops a sound that starts at volume 0.
        if (machineGun && spinTarget > 0.7f && (!hyperion || weapon != null && weapon.spinSpeed > 0.78f * MAX_SPIN_SPEED) && (spinLoop == null || spinLoop.finished())) {
            spinLoop = new TurretLoopSound(BastionSounds.MACHINE_GUN_SPIN_LOOP.get(), this,
                    () -> weapon == null ? 0 : Mth.clamp((weapon.spinSpeed / MAX_SPIN_SPEED - 0.75f) / 0.25f, 0f, 1f) * 0.9, () -> whir);
            sounds.play(spinLoop);
        }
        if (machineGun) {
            Vec3 at = muzzles[0] != null ? muzzles[0] : Vec3.atCenterOf(pos);
            if (spinTarget > 0.05f && lastSpin <= 0.05f) {
                level.playLocalSound(at.x, at.y, at.z, BastionSounds.MACHINE_GUN_SPIN_UP.get(), SoundSource.HOSTILE, 0.9f, whir, false);
            }
            if (spinTarget < lastSpin && lastSpin > 0.33f && !spinningDown) {
                level.playLocalSound(at.x, at.y, at.z, BastionSounds.MACHINE_GUN_SPIN_DOWN.get(), SoundSource.HOSTILE, 0.9f, whir, false);
                spinningDown = true;
            }
            if (spinTarget > lastSpin) spinningDown = false;
            lastSpin = spinTarget;
        }
    }

    /** A wisp of smoke rises from the barrel half a second after a burst ends (PLAN 7.2, 7.3). */
    private void smokeAfterBursts(ClientLevel level) {
        Vec3 barrel = muzzles[Math.floorMod(lastMuzzle, muzzles.length)] != null ? muzzles[Math.floorMod(lastMuzzle, muzzles.length)] : muzzles[0];
        if (streak >= 3 && level.getGameTime() - lastShotTick == 10 && barrel != null) {
            VfxManager.play(VfxPresets.SMOKE_WISP, barrel, new Vec3(0, 1, 0), VfxParams.of().seed(level.getGameTime()));
            streak = 0;
        }
    }

    private static final class Delayed {
        int ticks;
        final Runnable task;

        Delayed(int ticks, Runnable task) {
            this.ticks = ticks;
            this.task = task;
        }
    }
}