package dev.bastion.weapon;

/**
 * Per-turret runtime state a weapon type keeps between ticks (server side; only the loaded tubes and docked drones are
 * saved): Machine Gun spin, Precision Lock progress, which barrel fires next, Missile Launcher tubes. Owned by the
 * turret, reset when the weapon changes.
 */
public final class WeaponState {
    /** Machine Gun barrel spin, 0 (still) .. 1 (full rate). */
    public float spin;
    /** Spin last sent to clients (SpinSync is only sent on a significant change). */
    public float syncedSpin;
    /** Ticks aimed at {@link #lockTarget}; Precision Lock fires once per target when it reaches the threshold. */
    public int lockTicks;
    public int lockTarget = -1;
    public boolean lockSpent;
    /** Rotating muzzle index (Machine Gun: muzzle_0..3 by barrel position). */
    public int muzzle;

    // Missile Launcher: tubes load one at a time ahead of firing; a salvo empties them all.
    /** Loaded tubes, bit i = tube i (saved with the turret). */
    public int tubes;
    /** Tubes last sent to clients (RackSync). */
    public int syncedTubes;
    /** Ticks until the next empty tube is loaded. */
    public int reloadTimer;
    /** Copy of the turret's fire mode, so ready() can see it. */
    public boolean salvoMode;
    /** A salvo is under way: keep firing until the tubes are empty. */
    public boolean salvoActive;
    /** Entity ids a running salvo spreads its missiles over, and how many it has fired. */
    public int[] salvoTargets = new int[0];
    public int salvoFired;
    /** Harbinger: the volley under way, whom each of its missiles hunts (entity ids; -1 = nobody yet), and how many have left; null between volleys. */
    @org.jetbrains.annotations.Nullable
    public int[] swarm;
    public int swarmFired;
    /** Whether the turret still holds ammo to load more tubes (a salvo fires a partial load once it runs out). */
    public boolean ammoLeft;

    // Rocket Launcher: its four tubes, spent ones tracked (not saved: a fresh or reloaded launcher starts full).
    /** Spent tubes, bit i = tube i; synced to clients through RackSync as they change. */
    public int spentTubes;
    /** Ticks each tube's reloaded rocket still slides in (0: seated; every tube's own, two can slide at once). */
    public final int[] slideTicks = new int[4];
    /** Ticks until the last reloaded rocket has slid home and clanked (a salvo waits for it). */
    public int seatTimer;

    // Brood Cannon: its spiders and capsules out fill its cap (it waits, spending nothing).
    public boolean unitsFull;
    // Hive Carrier: drones docked in it (saved with the turret; flying ones are not).
    public int dockedDrones;
    /** Whether it holds a Hive Drone (or Creative Ammo) to make a new drone from, as last sent to clients (they draw one being built). */
    public boolean droneItems;

    // Mortar: whether the shell's arc to a target is clear of blocks, re-checked every few ticks (it is ~30 ray casts).
    public int arcTarget = -1;
    public long arcCheckedAt;
    public boolean arcClear;
    /** Mortar Mk2: where the shells of the volley under way came down so far; empty between volleys. */
    public final java.util.List<net.minecraft.world.phys.Vec3> volleySpots = new java.util.ArrayList<>();
    /** Cluster Battery: the volley that reaches {@link #arcTarget}, null when none does; checked with arcCheckedAt. */
    public dev.bastion.weapon.types.ClusterBatteryWeapon.Volley volley;
    /** Cluster Battery: searches in a row that found no way to any crowd they tried (the next one tries the ones after). */
    public int missedSearches;

    // Laser Scythe: the sweep under way (tick, -1 = none), the bearing and elevation it is centred on, which way it goes
    // (flips every sweep), and how often it has hit each target this sweep (entity id -> hits; at most sweep_max_hits).
    public int sweepTick = -1;
    public float sweepCentre, sweepPitch;
    public int sweepSign = 1;
    public final java.util.Map<Integer, Integer> sweepHits = new java.util.HashMap<>();

    // Skyguard: each pod's aim (Minecraft yaw in the world, pitch < 0 = up), its target (entity id, -1 = none), ticks until
    // it may fire again, which of its two barrels fires next and when it last fired (game time). podsEngaged: the pods work
    // (WeaponType#busy); podsPlaced: they were put at rest when the weapon came in. The aim last sent to clients (PodSync).
    public final float[] podYaw = new float[3], podPitch = new float[3], podCooldown = new float[3];
    public final int[] podTarget = {-1, -1, -1}, podBarrel = new int[3];
    public final long[] podFiredAt = new long[3];
    public boolean podsEngaged, podsPlaced;
    public final float[] podSentYaw = new float[3], podSentPitch = new float[3];
    public int podsSyncTimer, podsRetarget;
    /** Ticks each pod has been on its aim (aim_lock_ticks before it fires). */
    public final int[] podLock = new int[3];

    /** Repulsor Mk2, Repulsor Dome: how many projectiles it can deflect right now, partly recharged ones too; -1 = not used yet, full. */
    public float deflectCharges = -1;

    // Thunderhead: strikes left in the cycle under way, ticks until the next, and the Overwatch spot they fall on (null:
    // each picks a valid target).
    public int strikesLeft, strikeTimer;
    public net.minecraft.world.phys.Vec3 manualStrike;
}