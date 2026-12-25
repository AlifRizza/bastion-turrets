package dev.bastion.weapon.types;

import dev.bastion.Bastion;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.IonField;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.weapon.Bullets;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.FireProfile;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.LeadSolver;
import dev.bastion.weapon.Splash;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.weapon.WeaponState;
import dev.bastion.weapon.WeaponType;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Ion Rifle (PLAN "Ion Rifle, Plasma Repeater & Plasma Cannon", after Crimsonland's Ion Rifle): a fast ion bolt
 * (bolt_speed, led onto moving targets) that stops at the first valid target or block. Where it stops an ion core forms:
 * the target struck takes damage, every other valid target whose box is within field_radius takes field_damage once,
 * through walls, and clients draw a straight beam from the core to each (IonField). Runs on FE (energy_per_shot).
 * The Mk2's field (0.6.8, spec 2026-12-25) jumps on once, jump_delay ticks later, to the one it zapped that has the most
 * targets about it that are still unhurt; nobody is hit twice.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID)
public class IonRifleWeapon extends WeaponType {
    /** In an IonField's place for the bullet: no bolt brought this one, the field jumped here. */
    public static final int JUMPED = -1;
    /** Most of those zapped that a jump is weighed from (nearest first). */
    private static final int JUMP_CHOICES = 24;
    private static final Map<ResourceKey<Level>, List<Jump>> JUMPS = new HashMap<>();

    /** The core: reach, damage to each zapped target, colour, how long clients show the beams, how often it jumps on and after how many ticks. */
    public record Field(double radius, float damage, int color, int ticks, int jumps, int jumpDelay) {
        public Field(double radius, float damage, int color, int ticks) {
            this(radius, damage, color, ticks, 0, 0);
        }
    }

    /** The next field, on its way to {@code from}. */
    private static final class Jump {
        final LivingEntity from;
        final Field field;
        final Predicate<Entity> canHit;
        final DamageSource source;
        final Set<Integer> spared;
        Vec3 at;
        int left;

        Jump(LivingEntity from, Field field, Predicate<Entity> canHit, DamageSource source, Set<Integer> spared, boolean ofBolt) {
            this.from = from;
            this.field = field;
            this.canHit = canHit;
            this.source = source;
            this.spared = spared;
            this.at = from.getBoundingBox().getCenter();
            this.left = Math.max(1, field.jumpDelay) + (ofBolt ? 1 : 0); // the tick a bolt lands in still counts; a jump's own is over
        }
    }

    @Override
    public FireProfile fireProfile() {
        return FireProfile.PROJECTILE;
    }

    @Override
    public Vec3 aimPoint(TurretBaseBlockEntity turret, LivingEntity target, Vec3 point, StatSheet stats) {
        return LeadSolver.lead(turret, target, point, stats, stats.data().param("bolt_speed"));
    }

    @Override
    public boolean outOfAmmo(TurretBaseBlockEntity turret, WeaponState state) {
        return !turret.hasEnergy(cost(turret));
    }

    @Override
    public void onFire(FireContext context) {
        if (!context.turret().useEnergy(cost(context.turret()))) return;
        StatSheet stats = context.stats();
        WeaponData data = stats.data();
        Field field = field(data, stats.damageScale()); // damage modules scale the field like the bolt
        Bullets.fire(context, this, 0, List.of(context.direction()), data.param("bolt_speed"), 0, Bullets.validTargets(context, this),
                bolt(context.level(), stats.damage(), field, Bullets.filtered(context, this), e -> Hitscan.canHit(e) && e instanceof LivingEntity living && !living.isInvulnerable() && context.turret().hits(living, null),
                        BastionDamageTypes.of(context.level(), BastionDamageTypes.TURRET_SHOCK)));
    }

    public static Field field(WeaponData data, float damageScale) {
        return new Field(data.param("field_radius"), data.param("field_damage") * damageScale, data.energyColor(), Math.round(data.param("field_ticks")),
                Math.round(data.params().getOrDefault("field_jumps", 0f)), Math.round(data.params().getOrDefault("jump_delay", 0f)));
    }

    /** Reach and damage of the field, FE a shot, how often the field jumps on. */
    @Override
    public Object[] abilityArgs(WeaponData data) {
        return new Object[]{WeaponModuleItem.fmt(data.param("field_radius")), WeaponModuleItem.fmt(data.param("field_damage")),
                String.format(java.util.Locale.ROOT, "%,d", Math.round(data.param("energy_per_shot"))), WeaponModuleItem.fmt(data.params().getOrDefault("field_jumps", 0f))};
    }

    /** What a bolt does where it stops: {@code damage} to the target struck, then the core (public for the GameTests). */
    public static Bullets.Hit bolt(ServerLevel level, float damage, Field field, Predicate<Entity> canHit, DamageSource source) {
        return bolt(level, damage, field, canHit, canHit, source);
    }

    /** {@code jumpsTo}: whom the field may jump on to: the turret's filter even under Overwatch, a player aims only the bolt. */
    private static Bullets.Hit bolt(ServerLevel level, float damage, Field field, Predicate<Entity> canHit, Predicate<Entity> jumpsTo, DamageSource source) {
        return new Bullets.Hit() {
            @Override
            public void hit(Bullets.Bullet bullet, EntityHitResult hit) {
                Hitscan.damage(bullet, hit, source, damage);
                zap(level, bullet.id, hit.getLocation(), field, canHit, jumpsTo, hit.getEntity(), source, new HashSet<>());
            }

            @Override
            public void blocked(Bullets.Bullet bullet, Vec3 at) {
                zap(level, bullet.id, at, field, canHit, jumpsTo, null, source, new HashSet<>());
            }
        };
    }

    /** Field damage to every target in reach but the one struck and those {@code spared}; clients get the core and who to draw beams to. */
    private static void zap(ServerLevel level, int bullet, Vec3 core, Field field, Predicate<Entity> canHit, Predicate<Entity> jumpsTo, @Nullable Entity struck,
                            DamageSource source, Set<Integer> spared) {
        List<LivingEntity> zapped = Splash.around(level, core, field.radius(), canHit.and(e -> !spared.contains(e.getId())), struck);
        for (LivingEntity target : zapped) Hitscan.damage(target, source, field.damage());
        BastionNetwork.sendNear(level, core, new IonField(bullet, core, field.color(), field.ticks(),
                zapped.stream().mapToInt(Entity::getId).toArray()));
        if (field.jumps <= 0 || zapped.isEmpty()) return;
        if (struck != null) spared.add(struck.getId());
        zapped.forEach(e -> spared.add(e.getId()));
        List<LivingEntity> fresh = Splash.around(level, core, field.radius * 2 + 4, jumpsTo.and(e -> !spared.contains(e.getId())), null);
        LivingEntity best = null;
        long most = 0;
        for (LivingEntity from : zapped.subList(0, Math.min(JUMP_CHOICES, zapped.size()))) {
            Vec3 centre = from.getBoundingBox().getCenter();
            long near = fresh.stream().filter(e -> Splash.distance(centre, e.getBoundingBox()) <= field.radius).count();
            if (near <= most) continue;
            most = near;
            best = from;
        }
        if (best == null) return;
        Field next = new Field(field.radius, field.damage, field.color, field.ticks, field.jumps - 1, field.jumpDelay);
        JUMPS.computeIfAbsent(level.dimension(), k -> new ArrayList<>()).add(new Jump(best, next, jumpsTo, source, spared, bullet != JUMPED));
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || JUMPS.isEmpty() || !(event.level instanceof ServerLevel level)) return;
        List<Jump> jumps = JUMPS.remove(level.dimension());
        if (jumps == null) return;
        List<Jump> waiting = new ArrayList<>();
        List<Jump> due = new ArrayList<>();
        for (Jump jump : jumps) {
            if (!jump.from.isRemoved() && jump.from.level() == level) jump.at = jump.from.getBoundingBox().getCenter(); // else from where it was last
            (--jump.left > 0 ? waiting : due).add(jump);
        }
        if (!waiting.isEmpty()) JUMPS.put(level.dimension(), waiting);
        for (Jump jump : due) zap(level, JUMPED, jump.at, jump.field, jump.canHit, jump.canHit, null, jump.source, jump.spared);
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        JUMPS.clear();
    }

    private static int cost(TurretBaseBlockEntity turret) {
        WeaponData data = turret.inventory().weaponData();
        return data == null ? Integer.MAX_VALUE : Math.round(data.param("energy_per_shot"));
    }
}
