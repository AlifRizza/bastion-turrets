package dev.bastion.weapon.types;

import dev.bastion.network.BastionNetwork;
import dev.bastion.network.ClusterSplit;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.weapon.Bullets;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.Implosion;
import dev.bastion.weapon.Splash;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.StaticFields;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Supernova Cannon (0.6.3, Mk3 of the Plasma Cannon, Fortress Turret Base; spec 2026-12-24, 3.4): its ball collapses into a
 * core that drags everyone within pull_radius in, lifts them and holds them for pull_ticks, then goes off; whoever lives
 * has no armor while the searing lasts. Eight fragments fly out over their heads, burst and leave plasma burning on the
 * ground in a ring (StaticFields). It aims at the densest crowd, one another Supernova is already pulling at last, in the
 * air as on the ground. Its ball goes off on the first of that crowd it touches (user 2026-12-25); a straggler far in front of
 * it takes the hit and the ball flies on.
 */
public class SupernovaCannonWeapon extends PlasmaCannonWeapon {
    /** Ticks before the next shot at which it picks its crowd anew: the one it just hit may be gone. */
    private static final int REPICK = 60;
    /** How much further than its mark a fragment falls when the ground is lower there, and how deep under the core the ground may be. */
    private static final double OVERSHOOT = 6, DEEPEST = 96;
    /** A fragment from high up falls faster: every one is down within about this many ticks. */
    private static final double FALL_TICKS = 24;

    @Override
    protected boolean holds() {
        return true;
    }

    @Override
    public List<LivingEntity> rank(TurretBaseBlockEntity turret, List<LivingEntity> candidates, StatSheet stats) {
        double reach = stats.data().param("pull_radius");
        return ClusterBatteryWeapon.densest(candidates, reach).stream()
                .sorted(Comparator.comparing(e -> Implosion.near(e.level(), e.position(), reach))).toList(); // stable: densest first otherwise
    }

    @Override
    public void tick(TurretBaseBlockEntity turret, WeaponState state, StatSheet stats, boolean engaged) {
        if (state.reloadTimer > 0 && --state.reloadTimer == 0 && !turret.steering()) turret.retarget();
    }

    @Override
    public void onFire(FireContext context) {
        StatSheet stats = context.stats();
        Vec3 aim = context.manualPoint() != null ? context.manualPoint() : !(context.target() instanceof LivingEntity target) ? null
                : aimPoint(context.turret(), target, target.getBoundingBox().getCenter(), stats);
        double crowd = stats.data().param("pull_radius") / 2;
        // Steered it goes off on anyone: its controller aims at whom they see.
        launch(context, aim == null ? stats.range() : Mth.clamp(aim.distanceTo(context.muzzle()), 1, stats.range()),
                e -> context.manualPoint() != null || aim == null || e == context.target() || e.getBoundingBox().getCenter().distanceTo(aim) <= crowd);
        context.state().reloadTimer = Math.max(1, Math.round(context.stats().fireInterval()) - REPICK);
    }

    @Override
    protected Consumer<Vec3> after(FireContext context, Predicate<Entity> canHit, DamageSource source) {
        ServerLevel level = context.level();
        WeaponData data = context.stats().data();
        float scale = context.stats().damageScale();
        RandomSource random = RandomSource.create(context.seed());
        return at -> scatter(level, at, data, scale, canHit, source, random);
    }

    /** The fragments: evenly round the core, each to a mark shard_spread blocks out on the ground, however far down that is (public for the GameTests). */
    public static void scatter(ServerLevel level, Vec3 at, WeaponData data, float scale, Predicate<Entity> canHit, DamageSource source, RandomSource random) {
        int count = Math.round(data.param("shards"));
        if (count <= 0) return;
        int color = data.energyColor() & 0xFFFFFF;
        double turn = random.nextDouble() * 2 * Math.PI;
        Fragment fragment = new Fragment(level, data.param("shard_damage") * scale, data.param("shard_radius"),
                new StaticFields.Field(data.param("pool_radius"), Math.round(data.param("pool_ticks")), Math.round(data.param("pool_pulse_ticks")),
                        data.param("pool_damage") * scale, 0, color, StaticFields.Kind.PLASMA), canHit, source);
        List<Bullets.Bullet> flying = new ArrayList<>(count);
        float[] speeds = new float[count];
        int[] ids = new int[count];
        Vec3[] ends = new Vec3[count];
        for (int i = 0; i < count; i++) {
            double angle = turn + i * 2 * Math.PI / count, out = data.param("shard_spread");
            Vec3 over = at.add(Math.cos(angle) * out, 0, Math.sin(angle) * out); // each to its own ground: the core may hang over a wall
            BlockHitResult down = level.clip(new ClipContext(over, over.add(0, -DEEPEST, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
            double drop = down.getType() == HitResult.Type.MISS ? 6 : at.y - down.getLocation().y;
            Vec3 way = over.add(0, -Math.max(drop, 0.5), 0).subtract(at);
            ends[i] = at.add(way);
            speeds[i] = (float) Math.max(0.4 + 0.15 * random.nextFloat(), way.length() / FALL_TICKS);
            // It meets no one on its way: it flies over the heads of the crowd it was in.
            Bullets.Bullet bullet = Bullets.create(level, List.of(at), List.of(way.normalize()), speeds[i], way.length() + OVERSHOOT, 0, e -> false, fragment).get(0);
            ids[i] = bullet.id;
            flying.add(bullet);
        }
        BastionNetwork.sendNear(level, at, new ClusterSplit(-1, at, speeds, ids, ends, color));
        Bullets.launch(flying);
    }

    private record Fragment(ServerLevel level, float damage, double radius, StaticFields.Field pool, Predicate<Entity> canHit, DamageSource source) implements Bullets.Hit {
        @Override
        public void hit(Bullets.Bullet bullet, EntityHitResult hit) {
        }

        @Override
        public void blocked(Bullets.Bullet bullet, Vec3 at) {
            for (LivingEntity target : Splash.around(level, at, radius, canHit, null)) Hitscan.damage(target, source, damage);
            StaticFields.start(level, at.subtract(bullet.direction.scale(0.2)), pool, canHit); // off a wall's face, down to its foot
        }
    }

    @Override
    public Object[] abilityArgs(WeaponData data) {
        Object[] common = super.abilityArgs(data);
        Object[] all = Arrays.copyOf(common, common.length + 4);
        String[] own = {number(data, "shards", 1), number(data, "shard_damage", 1), number(data, "pool_ticks", 20), number(data, "pool_damage", data.param("pool_pulse_ticks") / 20)};
        System.arraycopy(own, 0, all, common.length, own.length);
        return all;
    }

}
