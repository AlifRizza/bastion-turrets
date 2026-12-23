package dev.bastion.weapon.types;

import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.TurretImpactEvent;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretStun;
import dev.bastion.turret.targeting.TargetSelector;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.FireProfile;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.ShotReport;
import dev.bastion.weapon.Splash;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.StaticFields;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.weapon.WeaponState;
import dev.bastion.weapon.WeaponType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Thunderhead Obelisk (Fortress Turret Base, Mk3 of the Tesla Coil, spec 2026-12-13): charges, sends an ion signal into
 * the sky (the client draws it), then calls {@code strikes} custom lightning bolts straight down, strike_interval apart.
 * Each picks a random valid ground target under open sky as it falls, so a bunched crowd takes them on one spot and a
 * scattered one all over. A bolt comes down from strike_height above its target: the first of the turret's valid targets
 * flying in that column takes it instead (and no field is left); creatures it does not target do not stop it. The one
 * struck takes {@code damage} and a stun (bosses never), the turret's other targets within blast_radius take from
 * damage at the centre down to blast_edge_damage at the edge, and a ground strike leaves a Static Field (StaticFields).
 * No fire, no blocks broken, nothing turned into anything (not a vanilla LightningBolt). Runs on FE; the obelisk never
 * turns and needs open sky over its crown; no line of sight needed. Under Overwatch a cycle falls on the crosshair spot,
 * scattered up to manual_scatter.
 */
public class ThunderheadWeapon extends WeaponType {
    /** The spire tip, where the ion signal leaves, in blocks above the turntable (design_weapons.py THUNDERHEAD_TIP). */
    public static final double CROWN = 70 / 16.0;
    /** Most targets a strike picks from. */
    private static final int CANDIDATES = 64;
    private static final Vec3 DOWN = new Vec3(0, -1, 0);

    @Override
    public FireProfile fireProfile() {
        return FireProfile.ARC;
    }

    @Override
    public int chargeTicks(StatSheet stats) {
        return Math.round(stats.data().param("charge_ticks"));
    }

    @Override
    public boolean canTarget(Entity entity, TurretBaseBlockEntity turret) {
        return MortarWeapon.grounded(entity) && JavelinWeapon.openSky(entity);
    }

    /** Nothing over the spire: the signal reaches the sky. */
    public static boolean crownSeesSky(TurretBaseBlockEntity turret) {
        return JavelinWeapon.openSky(turret.getLevel(), BlockPos.containing(turret.alongMount(TurretBaseBlockEntity.BASE_HEIGHT + CROWN)).above());
    }

    /** The target's feet; none while the crown is roofed. No line of sight needed: the bolt comes from the sky. */
    @Override
    @Nullable
    public Vec3 sight(TurretBaseBlockEntity turret, LivingEntity target, StatSheet stats) {
        return crownSeesSky(turret) ? target.position() : null;
    }

    /** Overwatch: the spot under the crosshair, if in reach and under open sky, from a crown that sees the sky. */
    @Override
    @Nullable
    public Vec3 manualAim(TurretBaseBlockEntity turret, Vec3 point, StatSheet stats) {
        boolean reach = point.subtract(turret.pivot(stats.data())).horizontalDistance() <= stats.range();
        return reach && crownSeesSky(turret) && JavelinWeapon.openSky(turret.getLevel(), BlockPos.containing(point).above()) ? point : null;
    }

    @Override
    public boolean picksFeet() {
        return true;
    }

    /** It never turns, but a controller still picks the spot its cycle comes down on. */
    @Override
    public boolean steerable(WeaponData data) {
        return true;
    }

    @Override
    public boolean outOfAmmo(TurretBaseBlockEntity turret, WeaponState state) {
        return !turret.hasEnergy(cost(turret));
    }

    /** Strikes a cycle, damage a strike, seconds a field lasts, seconds a hit stuns for. */
    @Override
    public Object[] abilityArgs(WeaponData data) {
        return new Object[]{WeaponModuleItem.fmt(data.param("strikes")), WeaponModuleItem.fmt(data.damage()), WeaponModuleItem.fmt(data.param("static_ticks") / 20f),
                WeaponModuleItem.fmt(data.param("stun_ticks") / 20f)};
    }

    /** Pays the cycle's FE once; the strikes follow from tick(). */
    @Override
    public void onFire(FireContext context) {
        if (!context.turret().useEnergy(cost(context.turret()))) return;
        WeaponState state = context.state();
        state.strikesLeft = Math.round(context.stats().data().param("strikes"));
        state.strikeTimer = 0;
        state.manualStrike = context.manualPoint();
        ShotReport.send(context, this, 0, List.of());
    }

    @Override
    public boolean busy(WeaponState state) {
        return state.strikesLeft > 0;
    }

    @Override
    public void switchedOff(TurretBaseBlockEntity turret, WeaponState state, StatSheet stats) {
        state.strikesLeft = 0;
    }

    @Override
    public void tick(TurretBaseBlockEntity turret, WeaponState state, StatSheet stats, boolean engaged) {
        if (state.strikesLeft <= 0 || --state.strikeTimer > 0 || !(turret.getLevel() instanceof ServerLevel level)) return;
        state.strikeTimer = Math.max(1, Math.round(stats.data().param("strike_interval")));
        state.strikesLeft--;
        if (!strike(level, turret, state, stats)) state.strikesLeft = 0; // nothing left to strike: the rest of the cycle is off
    }

    /** One bolt; false when there was nothing to strike. */
    private boolean strike(ServerLevel level, TurretBaseBlockEntity turret, WeaponState state, StatSheet stats) {
        WeaponData data = stats.data();
        RandomSource random = level.random;
        LivingEntity target = null;
        Vec3 ground;
        if (state.manualStrike != null) {
            ground = scatter(level, state.manualStrike, data.param("manual_scatter"), random);
        } else {
            List<LivingEntity> targets = TargetSelector.findAll(turret, stats, this, CANDIDATES);
            if (targets.isEmpty()) return false;
            target = targets.get(random.nextInt(targets.size()));
            ground = target.position();
        }
        UUID controller = turret.shooter();
        Predicate<Entity> foe = e -> Hitscan.canHit(e) && e instanceof LivingEntity living && !living.isInvulnerable() && turret.hits(living, controller);
        Vec3 top = ground.add(0, data.param("strike_height"), 0);
        double bottom = target != null ? target.getBoundingBox().maxY : ground.y;
        HitResult hit = Hitscan.trace(level, top, DOWN, Math.max(0, top.y - bottom), e -> foe.test(e) && !MortarWeapon.grounded(e));
        LivingEntity struck = target;
        Vec3 end = ground;
        boolean onGround = true;
        if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity flyer) {
            struck = flyer;
            end = entityHit.getLocation();
            onGround = false;
        }
        DamageSource shock = BastionDamageTypes.of(level, BastionDamageTypes.TURRET_SHOCK);
        int stun = Math.round(data.param("stun_ticks"));
        int color = data.energyColor();
        // Body-part mods read the hit where the bolt met it: a ground target's head, not its feet.
        Vec3 met = onGround && struck != null ? new Vec3(struck.getX(), struck.getBoundingBox().maxY, struck.getZ()) : end;
        if (struck != null && Hitscan.damage(struck, shock, stats.damage(), met, DOWN, data.type())) TurretStun.stun(struck, stun, color);
        double radius = data.param("blast_radius");
        float edge = data.param("blast_edge_damage") * stats.damageScale();
        for (LivingEntity near : Splash.around(level, end, radius, foe, struck)) {
            double t = Math.min(1, Splash.distance(end, near.getBoundingBox()) / radius);
            Hitscan.damage(near, shock, (float) (stats.damage() + (edge - stats.damage()) * t));
        }
        if (onGround) {
            StaticFields.start(level, end, new StaticFields.Field(data.param("static_radius"), Math.round(data.param("static_ticks")),
                    Math.max(1, Math.round(data.param("static_pulse_ticks"))), data.param("static_damage") * stats.damageScale(), stun, color,
                    StaticFields.Kind.STATIC), foe);
        }
        // source carries the colour (RGB) for these two kinds
        BastionNetwork.sendNear(level, end, new TurretImpactEvent(end, TurretImpactEvent.THUNDER_STRIKE, (float) radius, new Vec3(0, top.y - end.y, 0), color));
        return true;
    }

    /**
     * Overwatch: a point up to {@code scatter} from the crosshair spot, on the open-sky surface there (the motion-blocking
     * top), never on a roof or in a pit beside it (more than 3 blocks off the spot's height): tried 8 times, else the spot's
     * own surface. A spot in the air (on a flyer) comes down to the ground under it.
     */
    private static Vec3 scatter(ServerLevel level, Vec3 spot, double scatter, RandomSource random) {
        for (int i = 0; i < 8; i++) {
            double r = scatter * Math.sqrt(random.nextDouble()), a = random.nextDouble() * Math.PI * 2;
            double x = spot.x + Math.cos(a) * r, z = spot.z + Math.sin(a) * r;
            int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, net.minecraft.util.Mth.floor(x), net.minecraft.util.Mth.floor(z));
            if (Math.abs(top - spot.y) <= 3) return new Vec3(x, top, z);
        }
        int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, net.minecraft.util.Mth.floor(spot.x), net.minecraft.util.Mth.floor(spot.z));
        return new Vec3(spot.x, Math.min(spot.y, top), spot.z);
    }

    private static int cost(TurretBaseBlockEntity turret) {
        WeaponData data = turret.inventory().weaponData();
        return data == null ? Integer.MAX_VALUE : Math.round(data.param("energy_per_shot"));
    }
}
