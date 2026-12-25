package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.modifier.ModifierEffect;
import dev.bastion.modifier.ModifierItem;
import dev.bastion.network.RicochetLeg;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.registry.BastionWeaponTypes;
import dev.bastion.research.ResearchTree;
import dev.bastion.turret.HuntersMark;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.Ricochet;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponDataLoader;
import dev.bastion.weapon.WeaponState;
import dev.bastion.weapon.types.ReaperWeapon;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Reaper Marksman (0.6.5, spec 2026-12-24): the bullet that turns from target to target. Shots are fired by hand at a target
 * three blocks ahead (LongshotUpgradeTests), the turns are the server's own (Ricochet).
 */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class ReaperTests {
    private static final String ARENA = "arena", RANGE = "range";
    /** Shots fired by hand wait for this tick: in the first one the test area's chunks may not show their entities yet. */
    private static final int READY = 10;
    private static final BlockPos BASE = new BlockPos(3, 2, 6);
    /** Long enough for every turn of a bullet. */
    private static final int FLOWN = 40, ALL_FLOWN = 60;

    private static TurretBaseBlockEntity reaper(GameTestHelper helper) {
        Loaded.await(helper, helper.absoluteVec(new Vec3(2, 2, 2)));
        Loaded.await(helper, helper.absoluteVec(new Vec3(24, 2, 11)));
        LargeTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(BASE), BastionBlocks.LARGE_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(BASE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.REAPER_TURRET.get()));
        return turret;
    }

    private static void shoot(GameTestHelper helper, TurretBaseBlockEntity turret, LivingEntity target, WeaponData data, ModifierEffect modules) {
        Vec3 east = new Vec3(1, 0, 0), muzzle = target.getBoundingBox().getCenter().subtract(east.scale(3));
        BastionWeaponTypes.REAPER.get().onFire(new FireContext(helper.getLevel(), turret, muzzle, east, target,
                StatSheet.of(data, turret.tier(), modules), new WeaponState(), 1, false, null));
    }

    private static void shoot(GameTestHelper helper, TurretBaseBlockEntity turret, LivingEntity target) {
        shoot(helper, turret, target, turret.inventory().weaponData(), ModifierEffect.NONE);
    }

    private static LivingEntity husk(GameTestHelper helper, double x, double z, float health) {
        LivingEntity husk = LongshotUpgradeTests.husk(helper, x, z);
        husk.setHealth(health);
        return husk;
    }

    /** Checks what each of them has lost since it had {@code health}. */
    private static void assertLost(GameTestHelper helper, List<LivingEntity> who, List<Float> health, Integer... lost) {
        List<Integer> got = new ArrayList<>();
        for (int i = 0; i < who.size(); i++) got.add(Math.round(health.get(i) - who.get(i).getHealth()));
        helper.assertTrue(got.equals(Arrays.asList(lost)), "lost " + got + ", expected " + Arrays.toString(lost));
    }

    private static List<Float> health(List<LivingEntity> who) {
        return who.stream().map(LivingEntity::getHealth).toList();
    }

    /** 40 and 15 more each time: on the first, then from the healthiest down; the weakest of nine is left alone, the other eight are marked. */
    @GameTest(template = RANGE, timeoutTicks = 80, batch = "reaperHitsEightForMoreEachTime")
    public static void reaperHitsEightForMoreEachTime(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = reaper(helper);
            List<LivingEntity> who = List.of(husk(helper, 10, 6, 500), husk(helper, 11, 8, 300), husk(helper, 14, 10, 900), husk(helper, 18, 4, 800), husk(helper, 12, 4, 750),
                    husk(helper, 16, 7, 700), husk(helper, 13, 7, 650), husk(helper, 17, 10, 600), husk(helper, 15, 3, 550));
            List<Float> before = health(who);
            shoot(helper, turret, who.get(0));
            helper.runAtTickTime(ALL_FLOWN, () -> {
                assertLost(helper, who, before, 40, 0, 55, 70, 85, 100, 115, 130, 145);
                for (int i = 0; i < 9; i++) helper.assertTrue(HuntersMark.view(who.get(i)) != null == (i != 1), "husk " + i + " marked: " + HuntersMark.view(who.get(i)));
                helper.assertTrue(Ricochet.active(helper.getLevel()) == 0, "a bullet is still flying");
                helper.succeed();
            });
        });
    }

    @GameTest(template = RANGE, timeoutTicks = 60, batch = "reaperHitsALoneTargetOnce")
    public static void reaperHitsALoneTargetOnce(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = reaper(helper);
            List<LivingEntity> who = List.of(husk(helper, 10, 6, 1000));
            List<Float> before = health(who);
            shoot(helper, turret, who.get(0));
            helper.runAtTickTime(FLOWN, () -> {
                assertLost(helper, who, before, 40);
                helper.succeed();
            });
        });
    }

    /** The healthier one stands behind a wall: the bullet takes the other. */
    @GameTest(template = RANGE, timeoutTicks = 60, batch = "reaperNeedsAClearLine")
    public static void reaperNeedsAClearLine(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = reaper(helper);
            for (int x = 7; x <= 13; x++) for (int y = 2; y <= 6; y++) helper.setBlock(new BlockPos(x, y, 8), Blocks.STONE);
            List<LivingEntity> who = List.of(husk(helper, 10, 6, 500), husk(helper, 10, 10.5, 900), husk(helper, 13, 4, 600));
            List<Float> before = health(who);
            shoot(helper, turret, who.get(0));
            helper.runAtTickTime(FLOWN, () -> {
                assertLost(helper, who, before, 40, 0, 55);
                helper.succeed();
            });
        });
    }

    /** A villager and a tame wolf in the way are neither hit nor hit instead. */
    @GameTest(template = RANGE, timeoutTicks = 60, batch = "reaperSparesFriends")
    public static void reaperSparesFriends(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = reaper(helper);
            LivingEntity villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(13, 2, 6)), wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, new Vec3(12, 2, 7));
            ((TamableAnimal) wolf).tame(helper.makeMockPlayer());
            List<LivingEntity> who = List.of(husk(helper, 10, 6, 15 + 500), villager, wolf, husk(helper, 16, 6, 10 + 500));
            List<Float> before = health(who);
            shoot(helper, turret, who.get(0));
            helper.runAtTickTime(FLOWN, () -> {
                assertLost(helper, who, before, 40, 0, 0, 55);
                helper.succeed();
            });
        });
    }

    /** Its next target dies while the bullet is on the way: it takes another, as hard as that hit would have been. */
    @GameTest(template = RANGE, timeoutTicks = 60, batch = "reaperPicksAgainWhenTheNextDies")
    public static void reaperPicksAgainWhenTheNextDies(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = reaper(helper);
            LivingEntity doomed = husk(helper, 20, 6, 900);
            List<LivingEntity> who = List.of(husk(helper, 10, 6, 500), husk(helper, 15, 10, 600));
            List<Float> before = health(who);
            shoot(helper, turret, who.get(0));
            helper.runAtTickTime(READY + 2, doomed::discard);
            helper.runAtTickTime(FLOWN, () -> {
                assertLost(helper, who, before, 40, 55);
                helper.succeed();
            });
        });
    }

    /** Steered by a player it may shoot anything, but the turns it makes by itself keep to the turret's filter (review 2026-12-24). */
    @GameTest(template = RANGE, timeoutTicks = 60, batch = "steeredReaperTurnsByTheFilter")
    public static void steeredReaperTurnsByTheFilter(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = reaper(helper);
            turret.setManual(new dev.bastion.turret.ManualControl(UUID.randomUUID(), "Tester"));
            LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(10, 2, 6)), golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(13, 2, 9));
            LivingEntity villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(13, 2, 3));
            cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
            cow.setHealth(500);
            List<LivingEntity> who = List.of(cow, golem, villager, husk(helper, 16, 6, 60));
            List<Float> before = health(who);
            helper.assertTrue(turret.shooter() != null, "nobody steers it");
            shoot(helper, turret, cow);
            helper.runAtTickTime(FLOWN, () -> {
                turret.setManual(null);
                assertLost(helper, who, before, 40, 0, 0, 55);
                helper.succeed();
            });
        });
    }

    /** Its next target teleports out of reach: it takes another. */
    @GameTest(template = RANGE, timeoutTicks = 60, batch = "reaperPicksAgainWhenTheNextTeleports")
    public static void reaperPicksAgainWhenTheNextTeleports(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = reaper(helper);
            LivingEntity gone = husk(helper, 20, 6, 900);
            List<LivingEntity> who = List.of(husk(helper, 10, 6, 500), husk(helper, 15, 10, 600));
            List<Float> before = health(who);
            shoot(helper, turret, who.get(0));
            helper.runAtTickTime(READY + 2, () -> gone.setPos(gone.position().add(0, 40, 0)));
            helper.runAtTickTime(FLOWN, () -> {
                boolean spared = gone.getHealth() > 860; // up there it may be stuck in rock, which hurts a little
                gone.discard();
                helper.assertTrue(spared, "the bullet went after the one that teleported away");
                assertLost(helper, who, before, 40, 55);
                helper.succeed();
            });
        });
    }

    @GameTest(template = RANGE, timeoutTicks = 60, batch = "reaperFollowsAMovingTarget")
    public static void reaperFollowsAMovingTarget(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = reaper(helper);
            List<LivingEntity> who = List.of(husk(helper, 10, 6, 500), husk(helper, 19, 3, 900));
            List<Float> before = health(who);
            shoot(helper, turret, who.get(0));
            for (int tick = READY + 1; tick <= READY + 6; tick++) helper.runAtTickTime(tick, () -> who.get(1).setPos(who.get(1).position().add(0, 0, 1.2)));
            // Where the bullet met it, not only that it was hurt.
            List<Double> off = new ArrayList<>();
            java.util.function.Consumer<dev.bastion.api.TurretHitEvent> listener = event -> {
                if (event.getTarget() == who.get(1)) off.add(event.getHitPos().distanceTo(who.get(1).getBoundingBox().getCenter()));
            };
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.NORMAL, false, dev.bastion.api.TurretHitEvent.class, listener);
            helper.runAtTickTime(FLOWN, () -> {
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(listener);
                helper.assertTrue(off.size() == 1 && off.get(0) < 1.3, "met " + off + " blocks from its middle");
                assertLost(helper, who, before, 40, 55);
                helper.succeed();
            });
        });
    }

    /** One more target per pierce level, none for more than 150. */
    @GameTest(template = RANGE, timeoutTicks = 160, batch = "penetratorAddsTurns")
    public static void penetratorAddsTurns(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = reaper(helper);
            List<LivingEntity> who = new ArrayList<>();
            for (int i = 0; i < 12; i++) who.add(husk(helper, 9 + i, i % 2 == 0 ? 6 : 8, 900 - i * 20));
            List<Float> before = health(who);
            shoot(helper, turret, who.get(0), turret.inventory().weaponData(), ((ModifierItem) BuiltInRegistries.ITEM.get(Bastion.id("penetrator"))).effect());
            helper.runAtTickTime(ALL_FLOWN, () -> {
                assertLost(helper, who, before, 40, 55, 70, 85, 100, 115, 130, 145, 150, 0, 0, 0);
                List<Float> again = health(who);
                shoot(helper, turret, who.get(0), turret.inventory().weaponData(), ((ModifierItem) BuiltInRegistries.ITEM.get(Bastion.id("penetrator_mk3"))).effect());
                helper.runAtTickTime(ALL_FLOWN + 60, () -> {
                    long hit = 0;
                    for (int i = 0; i < who.size(); i++) if (who.get(i).getHealth() < again.get(i)) hit++;
                    helper.assertTrue(hit == 11, "a Penetrator Mk3 made it hit " + hit);
                    helper.succeed();
                });
            });
        });
    }

    /** The turret reaches 8 blocks here; the turn goes on past that. */
    @GameTest(template = RANGE, timeoutTicks = 60, batch = "reaperTurnsPastItsRange")
    public static void reaperTurnsPastItsRange(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = reaper(helper);
            List<LivingEntity> who = List.of(husk(helper, 10, 6, 500), husk(helper, 20, 6, 900));
            List<Float> before = health(who);
            shoot(helper, turret, who.get(0), turret.inventory().weaponData().withOverrides(Map.of("range", 8.0)), ModifierEffect.NONE);
            helper.runAtTickTime(FLOWN, () -> {
                assertLost(helper, who, before, 40, 55);
                helper.succeed();
            });
        });
    }

    @GameTest(template = RANGE, timeoutTicks = 60, batch = "reaperBulletOutlivesItsTurret")
    public static void reaperBulletOutlivesItsTurret(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = reaper(helper);
            List<LivingEntity> who = List.of(husk(helper, 10, 6, 500), husk(helper, 20, 6, 900));
            List<Float> before = health(who);
            shoot(helper, turret, who.get(0));
            helper.runAtTickTime(READY + 1, () -> helper.setBlock(BASE, Blocks.AIR));
            helper.runAtTickTime(FLOWN, () -> {
                assertLost(helper, who, before, 40, 55);
                helper.succeed();
            });
        });
    }

    /** Struck on a part first, the mob is not struck again by its body. */
    @GameTest(template = RANGE, timeoutTicks = 60, batch = "reaperHitsAMultipartMobOnce")
    public static void reaperHitsAMultipartMobOnce(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = reaper(helper);
            PartedZombie zombie = PartedZombie.spawn(helper, new BlockPos(10, 2, 6), new Vec3(-1.5, 0, 0));
            zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
            zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0);
            zombie.setHealth(1000);
            List<LivingEntity> who = List.of(zombie, husk(helper, 16, 6, 900));
            List<Float> before = health(who);
            shoot(helper, turret, zombie);
            helper.runAtTickTime(FLOWN, () -> {
                assertLost(helper, who, before, 40, 55);
                helper.succeed();
            });
        });
    }

    @GameTest(template = RANGE, timeoutTicks = 60, batch = "reaperStopsAtABlock")
    public static void reaperStopsAtABlock(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = reaper(helper);
            for (int y = 2; y <= 5; y++) helper.setBlock(new BlockPos(8, y, 6), Blocks.STONE);
            List<LivingEntity> who = List.of(husk(helper, 10.5, 6.5, 500), husk(helper, 14, 9, 900));
            List<Float> before = health(who);
            shoot(helper, turret, who.get(0));
            helper.runAtTickTime(FLOWN, () -> {
                assertLost(helper, who, before, 0, 0);
                helper.succeed();
            });
        });
    }

    /** The turret itself: its own aim, charge and ammo, one round a shot. */
    @GameTest(template = RANGE, timeoutTicks = 300, batch = "reaperFiresByItself")
    public static void reaperFiresByItself(GameTestHelper helper) {
        List<LivingEntity> who = List.of(husk(helper, 14, 6, 900), husk(helper, 17, 9, 900), husk(helper, 19, 4, 900));
        TurretBaseBlockEntity turret = reaper(helper);
        turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.SNIPER_ROUNDS.get(), 1));
        helper.runAtTickTime(150, () -> {
            GunUpgradeTests.disarm(turret);
            List<Integer> lost = who.stream().map(e -> Math.round(900 - e.getHealth())).sorted().toList();
            helper.assertTrue(lost.equals(List.of(40, 55, 70)), "one round took " + lost + ", state " + turret.state());
            helper.succeed();
        });
    }

    /** Its barrel is over three blocks long: a target inside that is still hit. */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "reaperHitsPointBlank")
    public static void reaperHitsPointBlank(GameTestHelper helper) {
        LivingEntity husk = husk(helper, 6.2, 7, 900);
        TurretBaseBlockEntity turret = reaper(helper);
        turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.SNIPER_ROUNDS.get(), 1));
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.getHealth() < 900, "never hit, state " + turret.state());
            GunUpgradeTests.disarm(turret);
        });
    }

    @GameTest(template = ARENA, batch = "ricochetLegRoundTrips")
    public static void ricochetLegRoundTrips(GameTestHelper helper) {
        for (RicochetLeg leg : List.of(new RicochetLeg(7, new Vec3(1.5, 2, -3), 42, new Vec3(9, 2.25, 4), 4, 2), new RicochetLeg(8, Vec3.ZERO, -1, new Vec3(0, 0, 10), 3, 1))) {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            leg.encode(buf);
            helper.assertTrue(RicochetLeg.decode(buf).equals(leg) && buf.readableBytes() == 0, leg + " changed on the wire");
        }
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = "reaperNeedsTheLargeBase")
    public static void reaperNeedsTheLargeBase(GameTestHelper helper) {
        UpgradeTests.needsTheLargeBase(helper, BastionItems.REAPER_TURRET.get(), BastionItems.SNIPER_TURRET_MK2.get());
    }

    @GameTest(template = ARENA, timeoutTicks = 400, batch = "assemblerMakesTheReaper")
    public static void assemblerMakesTheReaper(GameTestHelper helper) {
        UpgradeTests.stationMakes(helper, BastionBlocks.PART_ASSEMBLER, "reaper_turret",
                List.of(new ItemStack(BastionItems.SNIPER_TURRET_MK2.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK3.get()),
                        new ItemStack(BuiltInRegistries.ITEM.get(Bastion.id("reaper_barrel"))), new ItemStack(BuiltInRegistries.ITEM.get(Bastion.id("reaper_seeker_core")))),
                BastionItems.REAPER_TURRET.get());
    }

    @GameTest(template = ARENA, batch = "reaperAbilityNamesItsNumbers")
    public static void reaperAbilityNamesItsNumbers(GameTestHelper helper) {
        List<Object> args = List.of(new ReaperWeapon().abilityArgs(WeaponDataLoader.get(Bastion.id("reaper"))));
        helper.assertTrue(args.equals(List.of(8, "12", "40 / 55 / 70 … 145", "50", "25", "5")), "tooltip numbers " + args);
        helper.assertTrue(ResearchTree.unlocking(BastionItems.REAPER_TURRET.get()).stream().anyMatch(n -> n.id().equals("augment_core_mk3")), "not opened by the Mk3 core");
        helper.succeed();
    }
}
