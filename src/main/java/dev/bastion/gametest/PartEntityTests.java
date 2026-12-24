package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.api.TurretHitEvent;
import dev.bastion.damage.BastionExplosion;
import dev.bastion.projectile.BroodCapsuleEntity;
import dev.bastion.projectile.JavelinMissileEntity;
import dev.bastion.projectile.TurretArrowEntity;
import dev.bastion.projectile.TurretRocketEntity;
import dev.bastion.turret.targeting.TargetFilter;
import dev.bastion.turret.targeting.TargetSelector;
import net.minecraft.world.item.Items;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.registry.BastionWeaponTypes;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.weapon.Bullets;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.ManualAim;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponState;
import dev.bastion.weapon.WeaponType;
import dev.bastion.weapon.types.IonRifleWeapon;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Turret shots against Forge multipart mobs (PartEntity, e.g. a body-part library's head or tail, 2026-11-10): a part counts
 * as its parent when the parent is a valid target, one hit per parent per shot, damage to the parent, the part in
 * TurretHitEvent. {@link PartedZombie} is a zombie with one 1x1x1 part outside its own box.
 */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class PartEntityTests {
    private static final String ARENA = "arena";
    private static final BlockPos BASE = new BlockPos(2, 2, 3);
    /** Turret side: a zombie here with its part 1.5 blocks toward the turret, so a level shot meets the part first. */
    private static final BlockPos NEAR = new BlockPos(6, 2, 3);
    private static final BlockPos FAR = new BlockPos(9, 2, 3);
    private static final Vec3 IN_FRONT = new Vec3(-1.5, 0, 0);
    private static final Vec3 BESIDE = new Vec3(0, 0, 1.5);

    /** Records the TurretHitEvents and LivingHurtEvents of the given entities until {@link #close()}. */
    private static final class Recorder implements AutoCloseable {
        final List<TurretHitEvent> hits = new ArrayList<>();
        final List<LivingHurtEvent> hurts = new ArrayList<>();
        private final Consumer<TurretHitEvent> onHit;
        private final Consumer<LivingHurtEvent> onHurt;

        Recorder(Entity... watched) {
            List<Entity> list = List.of(watched);
            onHit = event -> {
                if (list.contains(event.getTarget()) || event.getHitPart() != null && list.contains(event.getHitPart())) hits.add(event);
            };
            onHurt = event -> {
                if (list.contains(event.getEntity())) hurts.add(event);
            };
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, TurretHitEvent.class, onHit);
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingHurtEvent.class, onHurt);
        }

        long hurtsOf(Entity entity) {
            return hurts.stream().filter(e -> e.getEntity() == entity).count();
        }

        List<TurretHitEvent> hitsOf(Entity entity) {
            return hits.stream().filter(e -> e.getTarget() == entity).toList();
        }

        @Override
        public void close() {
            MinecraftForge.EVENT_BUS.unregister(onHit);
            MinecraftForge.EVENT_BUS.unregister(onHurt);
        }
    }

    private static TurretBaseBlockEntity turret(GameTestHelper helper, ItemStack weapon, ItemStack ammo) {
        helper.setBlock(BASE, BastionBlocks.TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(BASE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, weapon);
        turret.inventory().setStackInSlot(TurretInventory.AMMO_START, ammo);
        return turret;
    }

    /** An unarmed-by-ammo Gun turret: it never fires by itself, the test fires for it. */
    private static TurretBaseBlockEntity idleGun(GameTestHelper helper) {
        return turret(helper, new ItemStack(BastionItems.GUN_TURRET.get()), ItemStack.EMPTY);
    }

    private static void disarm(TurretBaseBlockEntity turret) {
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, ItemStack.EMPTY);
    }

    private static FireContext context(GameTestHelper helper, TurretBaseBlockEntity turret, Vec3 muzzle, Vec3 direction, Entity target) {
        StatSheet stats = StatSheet.of(turret.inventory().weaponData(), turret.tier(), turret.inventory().modifierEffect());
        return new FireContext(helper.getLevel(), turret, muzzle, direction, target, stats, new WeaponState(), 1, false, null);
    }

    /** A level shot through the middle of a NEAR zombie's IN_FRONT part, then its body, then whatever stands at FAR. */
    private static Vec3 levelMuzzle(GameTestHelper helper) {
        return helper.absoluteVec(new Vec3(3.5, 2.5, 3.5));
    }

    private static Vec3 centre(Entity entity) {
        return entity.getBoundingBox().getCenter();
    }

    // --- bullets ---------------------------------------------------------------------------------

    /** A bullet that meets only the part hurts the parent, and TurretHitEvent names the parent and the part. */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "partBulletThroughPartHitsTheParent")
    public static void bulletThroughPartHitsTheParent(GameTestHelper helper) {
        TurretBaseBlockEntity turret = idleGun(helper);
        PartedZombie zombie = PartedZombie.spawn(helper, FAR, BESIDE);
        Recorder rec = new Recorder(zombie);
        helper.runAtTickTime(5, () -> {
            Vec3 muzzle = helper.absoluteVec(Vec3.atCenterOf(BASE).add(1, 0.5, 0));
            Vec3 direction = centre(zombie.piece).subtract(muzzle).normalize();
            FireContext context = context(helper, turret, muzzle, direction, zombie);
            WeaponType gun = BastionWeaponTypes.GUN.get();
            Bullets.fire(context, gun, 0, List.of(direction), 4, 0, Bullets.validTargets(context, gun),
                    (bullet, hit) -> Hitscan.damage(bullet, hit, BastionDamageTypes.turretShot(helper.getLevel()), 5));
        });
        helper.runAtTickTime(25, () -> {
            rec.close();
            disarm(turret);
            helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "the bullet went through the part");
            helper.assertTrue(rec.hits.size() == 1, "expected one TurretHitEvent, got " + rec.hits.size());
            TurretHitEvent hit = rec.hits.get(0);
            helper.assertTrue(hit.getTarget() == zombie, "target " + hit.getTarget() + " is not the parent");
            helper.assertTrue(hit.getHitPart() == zombie.piece, "hit part " + hit.getHitPart());
            helper.assertTrue(zombie.piece.getBoundingBox().inflate(0.2).contains(hit.getHitPos()), "hit point " + hit.getHitPos() + " is off the part");
            helper.succeed();
        });
    }

    /**
     * A pierce-1 bullet through the part and then the body of zombie A, at 1 block a tick (part and body met on different
     * ticks): A is hit once, through its part; the pierce is not spent on A's second box, so the husk behind is hit too.
     */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "partPierceCountsEachParentOnce")
    public static void pierceCountsEachParentOnce(GameTestHelper helper) {
        pierceOnce(helper, 1);
    }

    /** The same at 8 blocks a tick: part, body and husk all met in one step, the per-step dedupe holds. */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "partPierceCountsEachParentOnceInOneStep")
    public static void pierceCountsEachParentOnceInOneStep(GameTestHelper helper) {
        pierceOnce(helper, 8);
    }

    private static void pierceOnce(GameTestHelper helper, double speed) {
        TurretBaseBlockEntity turret = idleGun(helper);
        PartedZombie zombie = PartedZombie.spawn(helper, NEAR, IN_FRONT);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, FAR);
        Recorder rec = new Recorder(zombie, husk);
        helper.runAtTickTime(5, () -> {
            Vec3 direction = new Vec3(1, 0, 0);
            FireContext context = context(helper, turret, levelMuzzle(helper), direction, zombie);
            WeaponType gun = BastionWeaponTypes.GUN.get();
            Bullets.fire(context, gun, 0, List.of(direction), speed, 1, Bullets.validTargets(context, gun),
                    (bullet, hit) -> Hitscan.damage(bullet, hit, BastionDamageTypes.turretShot(helper.getLevel()), 2));
        });
        helper.runAtTickTime(30, () -> {
            rec.close();
            disarm(turret);
            helper.assertTrue(rec.hurtsOf(zombie) == 1, "zombie hurt " + rec.hurtsOf(zombie) + " times by one bullet");
            List<TurretHitEvent> zombieHits = rec.hitsOf(zombie);
            helper.assertTrue(zombieHits.size() == 1 && zombieHits.get(0).getHitPart() == zombie.piece,
                    "zombie events " + zombieHits.size() + ", part " + (zombieHits.isEmpty() ? null : zombieHits.get(0).getHitPart()));
            helper.assertTrue(rec.hurtsOf(husk) == 1, "the husk behind was not hit: the pierce went on the zombie's second box");
            helper.succeed();
        });
    }

    /** A part that is not pickable (a severed limb) is flown through: the body behind it is hit, the event names no part. */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "partUnpickablePartIsPassedThrough")
    public static void unpickablePartIsPassedThrough(GameTestHelper helper) {
        TurretBaseBlockEntity turret = idleGun(helper);
        PartedZombie zombie = PartedZombie.spawn(helper, NEAR, IN_FRONT);
        zombie.piece.pickable = false;
        Recorder rec = new Recorder(zombie);
        helper.runAtTickTime(5, () -> {
            Vec3 direction = new Vec3(1, 0, 0);
            FireContext context = context(helper, turret, levelMuzzle(helper), direction, zombie);
            WeaponType gun = BastionWeaponTypes.GUN.get();
            Bullets.fire(context, gun, 0, List.of(direction), 4, 0, Bullets.validTargets(context, gun),
                    (bullet, hit) -> Hitscan.damage(bullet, hit, BastionDamageTypes.turretShot(helper.getLevel()), 2));
        });
        helper.runAtTickTime(25, () -> {
            rec.close();
            disarm(turret);
            helper.assertTrue(rec.hits.size() == 1, "expected one TurretHitEvent, got " + rec.hits.size());
            TurretHitEvent hit = rec.hits.get(0);
            helper.assertTrue(hit.getTarget() == zombie && hit.getHitPart() == null, "target " + hit.getTarget() + ", part " + hit.getHitPart());
            helper.assertTrue(zombie.getBoundingBox().inflate(0.2).contains(hit.getHitPos()), "hit point " + hit.getHitPos() + " is off the body");
            helper.succeed();
        });
    }

    /** An Ion bolt that strikes the part hurts the parent with the bolt alone: the field around it spares the mob struck. */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "partIonBoltOnPartSparesTheParentFromItsField")
    public static void ionBoltOnPartSparesTheParentFromItsField(GameTestHelper helper) {
        TurretBaseBlockEntity turret = idleGun(helper);
        PartedZombie zombie = PartedZombie.spawn(helper, FAR, BESIDE);
        Recorder rec = new Recorder(zombie);
        helper.runAtTickTime(5, () -> {
            Vec3 muzzle = helper.absoluteVec(Vec3.atCenterOf(BASE).add(1, 0.5, 0));
            Vec3 direction = centre(zombie.piece).subtract(muzzle).normalize();
            FireContext context = context(helper, turret, muzzle, direction, zombie);
            WeaponType gun = BastionWeaponTypes.GUN.get();
            IonRifleWeapon.Field field = new IonRifleWeapon.Field(3, 4, 0x55CCFF, 10);
            Bullets.fire(context, gun, 0, List.of(direction), 4, 0, Bullets.validTargets(context, gun),
                    IonRifleWeapon.bolt(helper.getLevel(), 5, field, Bullets.filtered(context, gun), BastionDamageTypes.turretShot(helper.getLevel())));
        });
        helper.runAtTickTime(25, () -> {
            rec.close();
            disarm(turret);
            List<Float> amounts = rec.hurts.stream().map(LivingHurtEvent::getAmount).toList();
            helper.assertTrue(amounts.equals(List.of(5f)), "expected the bolt's 5 alone, the zombie took " + amounts);
            helper.succeed();
        });
    }

    /** Every pellet of a Shotgun blast that lands on the part or the body is a hit on the parent (knockback summed per parent). */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "partShotgunPelletsOnPartsHitTheParent")
    public static void shotgunPelletsOnPartsHitTheParent(GameTestHelper helper) {
        TurretBaseBlockEntity turret = turret(helper, new ItemStack(BastionItems.SHOTGUN_TURRET.get()), new ItemStack(BastionItems.SCATTER_SHELLS.get(), 4));
        PartedZombie zombie = PartedZombie.spawn(helper, NEAR, new Vec3(-1.5, 0.5, 0));
        Recorder rec = new Recorder(zombie);
        helper.onEachTick(() -> {
            if (rec.hits.isEmpty()) return;
            rec.close();
            disarm(turret);
            helper.assertTrue(rec.hits.stream().allMatch(e -> e.getTarget() == zombie), "a pellet event named the part as its target");
            helper.assertTrue(rec.hits.stream().anyMatch(e -> e.getHitPart() == zombie.piece), "no pellet hit the part");
            helper.succeed();
        });
    }

    // --- laser, manual aim -------------------------------------------------------------------------

    /** One beam through the part, the body and a husk behind: the zombie gets one hit (at its part), the husk one too. */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "partLaserThroughPartHitsTheParent")
    public static void laserThroughPartHitsTheParent(GameTestHelper helper) {
        TurretBaseBlockEntity turret = turret(helper, new ItemStack(BastionItems.LASER_RIFLE_TURRET.get()), ItemStack.EMPTY);
        PartedZombie zombie = PartedZombie.spawn(helper, NEAR, IN_FRONT);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, FAR);
        Recorder rec = new Recorder(zombie, husk);
        helper.runAtTickTime(5, () -> {
            Vec3 direction = new Vec3(1, 0, 0);
            BastionWeaponTypes.LASER_RIFLE.get().onFire(context(helper, turret, levelMuzzle(helper), direction, zombie));
            rec.close();
            disarm(turret);
            List<TurretHitEvent> zombieHits = rec.hitsOf(zombie);
            helper.assertTrue(zombieHits.size() == 1, "the beam hit the zombie " + zombieHits.size() + " times");
            helper.assertTrue(zombieHits.get(0).getHitPart() == zombie.piece, "the beam's hit names part " + zombieHits.get(0).getHitPart());
            helper.assertTrue(zombie.piece.getBoundingBox().inflate(0.2).contains(zombieHits.get(0).getHitPos()), "hit point off the part");
            helper.assertTrue(rec.hurtsOf(zombie) == 1 && rec.hurtsOf(husk) == 1, "hurts: zombie " + rec.hurtsOf(zombie) + ", husk " + rec.hurtsOf(husk));
            helper.succeed();
        });
    }

    /** Overwatch's crosshair on the part picks the parent (a missile lock holds), at the point on the part; ballistic: its feet. */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "partManualPickOnPartReturnsTheParent")
    public static void manualPickOnPartReturnsTheParent(GameTestHelper helper) {
        PartedZombie zombie = PartedZombie.spawn(helper, FAR, BESIDE);
        LivingEntity viewer = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(2, 2, 1));
        helper.runAtTickTime(10, () -> {
            Vec3 from = helper.absoluteVec(Vec3.atCenterOf(BASE).add(1, 0.5, 0));
            Vec3 to = from.add(centre(zombie.piece).subtract(from).scale(1.5));
            ManualAim.Pick pick = ManualAim.pick(viewer, from, to, false);
            helper.assertTrue(pick.entity() == zombie, "picked " + pick.entity());
            helper.assertTrue(zombie.piece.getBoundingBox().inflate(0.2).contains(pick.point()), "pick point " + pick.point() + " is off the part");
            ManualAim.Pick lob = ManualAim.pick(viewer, from, to, true);
            helper.assertTrue(lob.entity() == zombie && lob.point().equals(zombie.position()), "ballistic pick " + lob.entity() + " at " + lob.point());
            helper.succeed();
        });
    }

    // --- projectiles, blasts -----------------------------------------------------------------------

    /** A rocket that meets only the part: a direct hit on the parent, TurretHitEvent at the part. */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "partRocketOnPartHitsTheParent")
    public static void rocketOnPartHitsTheParent(GameTestHelper helper) {
        PartedZombie zombie = PartedZombie.spawn(helper, NEAR, BESIDE);
        Recorder rec = new Recorder(zombie);
        helper.runAtTickTime(5, () -> {
            TurretRocketEntity rocket = new TurretRocketEntity(helper.getLevel(), helper.absolutePos(BASE), 4, 2, 2, 0, 60); // no turret there: hits hostiles
            rocket.setPos(centre(zombie.piece).add(-3, 0, 0));
            rocket.launch(new Vec3(0.4, 0, 0));
            helper.getLevel().addFreshEntity(rocket);
        });
        helper.runAtTickTime(40, () -> {
            rec.close();
            List<TurretHitEvent> hits = rec.hitsOf(zombie);
            helper.assertTrue(hits.size() == 1, "expected one direct hit on the zombie, got " + hits.size());
            helper.assertTrue(hits.get(0).getHitPart() == zombie.piece, "hit part " + hits.get(0).getHitPart());
            helper.assertTrue(zombie.piece.getBoundingBox().inflate(0.35).contains(hits.get(0).getHitPos()), "hit point " + hits.get(0).getHitPos() + " is off the part");
            helper.succeed();
        });
    }

    /**
     * A mob whose own body is not pickable (the ender dragon: user 2026-11-10, turrets keep off it) is not hit through its
     * pickable parts either: a rocket that meets only the part flies on.
     */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "partRocketIgnoresPartsOfAnUnpickableMob")
    public static void rocketIgnoresPartsOfAnUnpickableMob(GameTestHelper helper) {
        PartedZombie zombie = PartedZombie.spawn(helper, NEAR, BESIDE);
        zombie.bodyPickable = false;
        Recorder rec = new Recorder(zombie);
        helper.runAtTickTime(5, () -> {
            TurretRocketEntity rocket = new TurretRocketEntity(helper.getLevel(), helper.absolutePos(BASE), 4, 2, 2, 0, 60);
            rocket.setPos(centre(zombie.piece).add(-3, 0, 0));
            rocket.launch(new Vec3(0.4, 0, 0));
            helper.getLevel().addFreshEntity(rocket);
        });
        helper.runAtTickTime(40, () -> {
            rec.close();
            helper.assertTrue(rec.hits.isEmpty(), "the rocket hit an unpickable mob through its part: " + rec.hits.size() + " events");
            helper.succeed();
        });
    }

    /** Nor do turrets aim at it: every shot at it would be wasted. */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "partUnpickableMobIsNoTarget")
    public static void unpickableMobIsNoTarget(GameTestHelper helper) {
        helper.setBlock(BASE, BastionBlocks.MAKESHIFT_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(BASE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.ARROW_LAUNCHER.get()));
        PartedZombie zombie = PartedZombie.spawn(helper, FAR, BESIDE);
        helper.runAtTickTime(5, () -> {
            StatSheet stats = StatSheet.of(turret.inventory().weaponData(), turret.tier(), turret.inventory().modifierEffect());
            WeaponType type = BastionWeaponTypes.REGISTRY.get().getValue(turret.inventory().weaponData().type());
            helper.assertTrue(TargetSelector.isCandidate(turret, zombie, stats, type), "a common parted zombie is no target");
            zombie.bodyPickable = false;
            helper.assertTrue(!TargetSelector.isCandidate(turret, zombie, stats, type), "it aims at a mob it cannot hit");
            helper.succeed();
        });
    }

    /** Nor do missiles that lost their target turn to it, nor drones shoot at it. */
    @GameTest(template = ARENA, timeoutTicks = 80, batch = "partMissilesLeaveAnUnpickableMob")
    public static void missilesLeaveAnUnpickableMob(GameTestHelper helper) {
        PartedZombie zombie = PartedZombie.spawn(helper, FAR, BESIDE);
        var drone = HiveTests.drone(helper, new BlockPos(2, 4, 2), BASE, new dev.bastion.turret.targeting.TargetFilter(), 10);
        TurretRocketEntity missile = new TurretRocketEntity(dev.bastion.registry.BastionEntities.TURRET_MISSILE.get(), helper.getLevel(), helper.absolutePos(BASE), 1, 0, 0.5f, 0, 90)
                .homing(null, 11, 0.12f, 0.01f, 0).retargetRange(16);
        helper.runAtTickTime(5, () -> {
            boolean before = drone.canShoot(zombie);
            zombie.bodyPickable = false;
            boolean after = drone.canShoot(zombie);
            drone.discard();
            helper.assertTrue(before && !after, "a drone shoots at a common parted zombie: " + before + ", at one nothing hits: " + after);
            missile.setPos(zombie.position().add(-3, 1, 0));
            missile.launch(new Vec3(-0.05, 0.02, 0));
            helper.getLevel().addFreshEntity(missile);
        });
        helper.runAtTickTime(35, () -> {
            double east = missile.getDeltaMovement().x;
            missile.discard();
            helper.assertTrue(east <= 0, "the missile turned to it: " + east);
            helper.succeed();
        });
    }

    /** A Javelin diving onto the part bursts there and gives the mob it touched the full blast (as if at its feet). */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "partJavelinOnPartGivesTheParentTheFullBlast")
    public static void javelinOnPartGivesTheParentTheFullBlast(GameTestHelper helper) {
        PartedZombie zombie = PartedZombie.spawn(helper, NEAR, BESIDE);
        Recorder rec = new Recorder(zombie);
        helper.runAtTickTime(5, () -> {
            Vec3 drop = zombie.piece.position(); // the part's feet, on the floor beside the zombie
            JavelinMissileEntity missile = new JavelinMissileEntity(helper.getLevel(), helper.absolutePos(BASE), 40, 15, 6)
                    .fly(drop.add(0, 1.5, 0), null, drop, 0, 0, 1, 0, 3);
            helper.getLevel().addFreshEntity(missile);
        });
        helper.runAtTickTime(40, () -> {
            rec.close();
            List<Float> amounts = rec.hurts.stream().map(LivingHurtEvent::getAmount).toList();
            helper.assertTrue(amounts.equals(List.of(40f)), "expected the full 40 once, the zombie took " + amounts);
            helper.succeed();
        });
    }

    /** A Brood capsule coming down on the part hurts the parent once, TurretHitEvent at the part. */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "partCapsuleOnPartHitsTheParent")
    public static void capsuleOnPartHitsTheParent(GameTestHelper helper) {
        PartedZombie zombie = PartedZombie.spawn(helper, NEAR, BESIDE);
        Recorder rec = new Recorder(zombie);
        BroodCapsuleEntity[] capsule = new BroodCapsuleEntity[1];
        helper.runAtTickTime(5, () -> {
            capsule[0] = new BroodCapsuleEntity(helper.getLevel(), helper.absolutePos(BASE), new TargetFilter(), null, BroodTests.STATS, 3, 12, 400, 0.05f)
                    .aim(zombie, 10); // opens long after the test: no spiders
            capsule[0].setPos(centre(zombie.piece).add(0, 2, 0));
            capsule[0].launch(new Vec3(0, -0.3, 0));
            helper.getLevel().addFreshEntity(capsule[0]);
        });
        helper.runAtTickTime(40, () -> {
            rec.close();
            capsule[0].discard();
            List<TurretHitEvent> hits = rec.hitsOf(zombie);
            helper.assertTrue(hits.size() == 1 && rec.hurtsOf(zombie) == 1, "events " + hits.size() + ", hurts " + rec.hurtsOf(zombie));
            helper.assertTrue(hits.get(0).getHitPart() == zombie.piece, "hit part " + hits.get(0).getHitPart());
            helper.succeed();
        });
    }

    /** A turret arrow that meets only the part hurts the parent (vanilla arrow damage, knockback and kill credit on it). */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "partArrowOnPartHitsTheParent")
    public static void arrowOnPartHitsTheParent(GameTestHelper helper) {
        helper.setBlock(BASE, BastionBlocks.MAKESHIFT_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(BASE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.ARROW_LAUNCHER.get()));
        PartedZombie zombie = PartedZombie.spawn(helper, FAR, BESIDE); // past the launcher's min_range 6;
        Recorder rec = new Recorder(zombie);
        helper.runAtTickTime(5, () -> {
            TurretArrowEntity arrow = new TurretArrowEntity(helper.getLevel(), turret.getBlockPos(), new ItemStack(Items.ARROW), 3);
            Vec3 at = centre(zombie.piece);
            arrow.setPos(at.add(-2.5, 0, 0));
            arrow.launch(new Vec3(1.5, 0, 0), 0.05f, 0.99f, 1200, 0);
            helper.getLevel().addFreshEntity(arrow);
        });
        helper.runAtTickTime(30, () -> {
            rec.close();
            disarm(turret);
            helper.assertTrue(rec.hurtsOf(zombie) == 1, "zombie hurt " + rec.hurtsOf(zombie) + " times by one arrow");
            helper.succeed();
        });
    }

    /** A blast with no filter (a turret blowing up) hurts a multipart mob once, not once more per part in reach. */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "partBlastHurtsAMultipartMobOnce")
    public static void blastHurtsAMultipartMobOnce(GameTestHelper helper) {
        PartedZombie zombie = PartedZombie.spawn(helper, NEAR, new Vec3(1, 0, 0));
        Recorder rec = new Recorder(zombie);
        helper.runAtTickTime(5, () -> {
            BastionExplosion.detonate(helper.getLevel(), zombie.position().add(1, 0.5, 0), 3, 5, 0);
            rec.close();
            helper.assertTrue(rec.hurtsOf(zombie) == 1, "zombie hurt " + rec.hurtsOf(zombie) + " times by one blast");
            helper.succeed();
        });
    }

    // --- aim ------------------------------------------------------------------------------------

    /** The turret picks the parent, never the part, and its shots stop in the part standing in front of the body. */
    @GameTest(template = ARENA, timeoutTicks = 120, batch = "partTurretAimsAtTheParentAndHitsThePart")
    public static void turretAimsAtTheParentAndHitsThePart(GameTestHelper helper) {
        TurretBaseBlockEntity turret = turret(helper, new ItemStack(BastionItems.GUN_TURRET.get()), new ItemStack(BastionItems.KINETIC_ROUNDS.get(), 10));
        PartedZombie zombie = PartedZombie.spawn(helper, NEAR, new Vec3(-1.5, 0.5, 0));
        Recorder rec = new Recorder(zombie);
        Set<Entity> targets = new HashSet<>(); // every tick: the zombie may die before the end
        helper.onEachTick(() -> {
            if (turret.target() != null) targets.add(turret.target());
        });
        helper.runAtTickTime(80, () -> {
            rec.close();
            disarm(turret);
            helper.assertTrue(targets.equals(Set.of(zombie)), "turret targets " + targets);
            helper.assertTrue(rec.hits.stream().anyMatch(e -> e.getTarget() == zombie && e.getHitPart() == zombie.piece),
                    "no shot stopped in the part: " + rec.hits.size() + " events");
            helper.succeed();
        });
    }
}
