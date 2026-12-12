package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.api.TurretHitEvent;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.research.ResearchTree;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretBurn;
import dev.bastion.turret.TurretInventory;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponDataLoader;
import dev.bastion.weapon.types.FlamethrowerWeapon;
import dev.bastion.weapon.types.LaserScytheWeapon;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Turret upgrades, second batch (0.6.0, spec 2026-11-22 "Flamethrower dan Laser Rifle"): Flamethrower Mk2 reaches farther
 * and wider, Laser Rifle Mk2 hits harder, both made at the Module Workstation behind the Augment Core Mk2 research.
 */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class FlameLaserUpgradeTests {
    private static final String ARENA = "arena", RANGE = "range";
    private static final BlockPos BASE = new BlockPos(2, 2, 3);

    static TurretBaseBlockEntity small(GameTestHelper helper, Item weapon, Item ammo, int count) {
        helper.setBlock(BASE, BastionBlocks.TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(BASE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
        turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(ammo, count));
        return turret;
    }

    /** GameTest leaves finished arenas in the world, so an armed turret would keep shooting later batches' mobs. */
    static void disarm(TurretBaseBlockEntity turret) {
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, ItemStack.EMPTY);
    }

    /** A husk that takes many hits, standing still at {@code at}. */
    static LivingEntity sturdyHusk(GameTestHelper helper, Vec3 at) {
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, at);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        husk.setHealth(1000);
        return husk;
    }

    /** One hurt: the damage type's id ("bastion:turret_flame") and the amount. */
    record Hurt(String type, float amount) {
    }

    /** Records every hurt {@code target} takes; unregister the returned listener before succeeding. */
    static Consumer<LivingHurtEvent> listen(LivingEntity target, List<Hurt> hurts) {
        Consumer<LivingHurtEvent> listener = event -> {
            if (event.getEntity() == target) {
                hurts.add(new Hurt(event.getSource().typeHolder().unwrapKey().map(k -> k.location().toString()).orElse("?"), event.getAmount()));
            }
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingHurtEvent.class, listener);
        return listener;
    }

    static WeaponData data(String weapon) {
        return WeaponDataLoader.get(Bastion.id(weapon));
    }

    // --- Flamethrower Mk2 --------------------------------------------------------------------------

    /** A husk 10 blocks out: inside the Mk2's 11, outside the Mk1's 8. */
    private static void flameAtTen(GameTestHelper helper, Item weapon, boolean reaches) {
        TurretBaseBlockEntity turret = small(helper, weapon, BastionItems.FUEL_CANISTER.get(), 16);
        LivingEntity husk = sturdyHusk(helper, new Vec3(12.5, 2, 3.5));
        List<Hurt> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = listen(husk, hurts);
        helper.runAtTickTime(100, () -> {
            MinecraftForge.EVENT_BUS.unregister(listener);
            disarm(turret);
            List<Float> flames = hurts.stream().filter(h -> h.type().equals("bastion:turret_flame")).map(Hurt::amount).toList();
            if (reaches) {
                helper.assertTrue(!flames.isEmpty(), "no flame reached the husk at 10 blocks, state " + turret.state());
                for (float amount : flames) helper.assertTrue(Math.abs(amount - 1.2f) < 1e-4, "a flame hit of " + amount + ", expected 1.2");
            } else {
                helper.assertTrue(hurts.isEmpty(), "the Mk1 reached 10 blocks: " + hurts);
            }
            helper.succeed();
        });
    }

    @GameTest(template = RANGE, timeoutTicks = 120, batch = "flameMk2ReachesFarther")
    public static void flameMk2ReachesFarther(GameTestHelper helper) {
        flameAtTen(helper, BastionItems.FLAMETHROWER_TURRET_MK2.get(), true);
    }

    @GameTest(template = RANGE, timeoutTicks = 120, batch = "flameMk1StopsAtEight")
    public static void flameMk1StopsAtEight(GameTestHelper helper) {
        flameAtTen(helper, BastionItems.FLAMETHROWER_TURRET.get(), false);
    }

    /** A husk 21 degrees off the nozzle's line, 5 blocks out: inside the Mk2's 22-degree cone, outside the Mk1's 16. */
    @GameTest(template = ARENA, batch = "flameMk2ConeIsWider")
    public static void flameMk2ConeIsWider(GameTestHelper helper) {
        WeaponData mk1 = data("flamethrower"), mk2 = data("flamethrower_mk2");
        helper.assertTrue(mk2.param("cone_angle") == 22 && mk2.range() == 11, "Mk2 cone " + mk2.param("cone_angle") + ", range " + mk2.range());
        helper.assertTrue(mk2.damage() == mk1.damage() && mk2.param("burn_damage") == mk1.param("burn_damage"), "Mk2 damage changed");
        Vec3 from = new Vec3(2.5, 2.9, 3.5), direction = new Vec3(1, 0, 0);
        double angle = Math.toRadians(21);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, from.add(5 * Math.cos(angle), -0.9, 5 * Math.sin(angle)));
        Vec3 nozzle = helper.absoluteVec(from);
        helper.assertTrue(FlamethrowerWeapon.inCone(nozzle, direction, mk2.range(), Math.toRadians(mk2.param("cone_angle")), husk),
                "the Mk2 cone misses a husk at 21 degrees");
        helper.assertTrue(!FlamethrowerWeapon.inCone(nozzle, direction, mk1.range(), Math.toRadians(mk1.param("cone_angle")), husk),
                "the Mk1 cone reaches a husk at 21 degrees");
        helper.succeed();
    }

    // --- Laser Rifle Mk2 ---------------------------------------------------------------------------

    /** Two husks in a line take the Mk2's 39 each (Mk1: 28), the beam still going through both. */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "laserMk2HitsHarder")
    public static void laserMk2HitsHarder(GameTestHelper helper) {
        TurretBaseBlockEntity turret = small(helper, BastionItems.LASER_RIFLE_TURRET_MK2.get(), BastionItems.LASER_CELL.get(), 16);
        LivingEntity near = sturdyHusk(helper, new Vec3(12.5, 2, 3.5)), far = sturdyHusk(helper, new Vec3(16.5, 2, 3.5));
        List<Hurt> nearHurts = new ArrayList<>(), farHurts = new ArrayList<>();
        Consumer<LivingHurtEvent> a = listen(near, nearHurts), b = listen(far, farHurts);
        helper.succeedWhen(() -> {
            helper.assertTrue(!nearHurts.isEmpty() && !farHurts.isEmpty(), "hits: near " + nearHurts + ", far " + farHurts + ", state " + turret.state());
            for (Hurt hurt : nearHurts) helper.assertTrue(Math.abs(hurt.amount() - 39f) < 1e-4, "near took " + hurt);
            for (Hurt hurt : farHurts) helper.assertTrue(Math.abs(hurt.amount() - 39f) < 1e-4, "far took " + hurt);
            MinecraftForge.EVENT_BUS.unregister(a);
            MinecraftForge.EVENT_BUS.unregister(b);
            disarm(turret);
        });
    }

    // --- burn colour --------------------------------------------------------------------------------

    /** The strongest burn wins, with its colour: a weaker orange burn keeps neither the blue nor the higher damage away. */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "strongestBurnKeepsItsColour")
    public static void strongestBurnKeepsItsColour(GameTestHelper helper) {
        LivingEntity husk = sturdyHusk(helper, new Vec3(5.5, 2, 5.5));
        List<Hurt> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = listen(husk, hurts);
        TurretBurn.ignite(husk, 80, 3, TurretBurn.FIRE);
        TurretBurn.ignite(husk, 80, 5, 0x4FA8FF);
        helper.assertTrue(TurretBurn.color(husk) == 0x4FA8FF, "colour " + Integer.toHexString(TurretBurn.color(husk)) + " after the blue burn");
        TurretBurn.ignite(husk, 80, 3, TurretBurn.FIRE);
        helper.assertTrue(TurretBurn.color(husk) == 0x4FA8FF, "a weaker orange burn turned it " + Integer.toHexString(TurretBurn.color(husk)));
        helper.runAtTickTime(25, () -> {
            MinecraftForge.EVENT_BUS.unregister(listener);
            List<Float> burns = hurts.stream().filter(h -> h.type().equals("bastion:turret_burn")).map(Hurt::amount).toList();
            helper.assertTrue(!burns.isEmpty(), "no burn damage in 25 ticks");
            for (float amount : burns) helper.assertTrue(Math.abs(amount - 5f) < 1e-4, "a burn of " + amount + ", expected the stronger 5");
            helper.succeed();
        });
    }

    /** The Mk1 Flamethrower's burn stays Bastion fire orange. */
    @GameTest(template = ARENA, timeoutTicks = 120, batch = "mk1FlameStillBurnsOrange")
    public static void mk1FlameStillBurnsOrange(GameTestHelper helper) {
        TurretBaseBlockEntity turret = small(helper, BastionItems.FLAMETHROWER_TURRET.get(), BastionItems.FUEL_CANISTER.get(), 16);
        LivingEntity husk = sturdyHusk(helper, new Vec3(6.5, 2, 3.5));
        helper.succeedWhen(() -> {
            helper.assertTrue(TurretBurn.isBurning(husk), "the husk is not burning, state " + turret.state());
            helper.assertTrue(TurretBurn.color(husk) == TurretBurn.FIRE, "Mk1 burn colour " + Integer.toHexString(TurretBurn.color(husk)));
            disarm(turret);
        });
    }

    // --- Blue Inferno (Mk3 Flamethrower, Large Turret Base) ---------------------------------------

    private static final BlockPos LARGE = new BlockPos(2, 2, 5);
    /** The middle of the large base above (it covers 2x2 from its core), at floor height. */
    private static final Vec3 LARGE_CENTRE = new Vec3(3, 2, 6);

    static TurretBaseBlockEntity large(GameTestHelper helper, Item weapon, Item ammo, int count) {
        LargeTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(LARGE), BastionBlocks.LARGE_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(LARGE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
        if (count > 0) turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(ammo, count));
        return turret;
    }

    @GameTest(template = RANGE, batch = "blueInfernoNeedsTheLargeBase")
    public static void blueInfernoNeedsTheLargeBase(GameTestHelper helper) {
        UpgradeTests.needsTheLargeBase(helper, BastionItems.BLUE_INFERNO_TURRET.get(), BastionItems.FLAMETHROWER_TURRET_MK2.get());
    }

    /** 13 blocks out (past the Mk2's 11): 2 a pulse and a blue burn of 5 a second. */
    @GameTest(template = RANGE, timeoutTicks = 160, batch = "blueInfernoReachesAndBurnsHarder")
    public static void blueInfernoReachesAndBurnsHarder(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.BLUE_INFERNO_TURRET.get(), BastionItems.FUEL_CANISTER.get(), 16);
        LivingEntity husk = sturdyHusk(helper, LARGE_CENTRE.add(13, 0, 0));
        List<Hurt> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = listen(husk, hurts);
        helper.succeedWhen(() -> {
            List<Float> flames = hurts.stream().filter(h -> h.type().equals("bastion:turret_flame")).map(Hurt::amount).toList();
            List<Float> burns = hurts.stream().filter(h -> h.type().equals("bastion:turret_burn")).map(Hurt::amount).toList();
            helper.assertTrue(!flames.isEmpty() && !burns.isEmpty(), "flames " + flames + ", burns " + burns + ", state " + turret.state());
            for (float amount : flames) helper.assertTrue(Math.abs(amount - 2f) < 1e-4, "a flame hit of " + amount + ", expected 2");
            for (float amount : burns) helper.assertTrue(Math.abs(amount - 5f) < 1e-4, "a burn of " + amount + ", expected 5");
            helper.assertTrue(TurretBurn.color(husk) == 0x4FA8FF, "burn colour " + Integer.toHexString(TurretBurn.color(husk)));
            MinecraftForge.EVENT_BUS.unregister(listener);
            disarm(turret);
        });
    }

    /** A villager standing in the cone beside a husk is never hurt nor set burning. */
    @GameTest(template = RANGE, timeoutTicks = 160, batch = "blueInfernoSparesVillagers")
    public static void blueInfernoSparesVillagers(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.BLUE_INFERNO_TURRET.get(), BastionItems.FUEL_CANISTER.get(), 16);
        LivingEntity husk = sturdyHusk(helper, LARGE_CENTRE.add(8, 0, 0));
        LivingEntity villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, LARGE_CENTRE.add(8, 0, 1));
        List<Hurt> huskHurts = new ArrayList<>(), villagerHurts = new ArrayList<>();
        Consumer<LivingHurtEvent> a = listen(husk, huskHurts), b = listen(villager, villagerHurts);
        helper.runAtTickTime(120, () -> {
            MinecraftForge.EVENT_BUS.unregister(a);
            MinecraftForge.EVENT_BUS.unregister(b);
            disarm(turret);
            helper.assertTrue(!huskHurts.isEmpty(), "the husk was never burnt, state " + turret.state());
            helper.assertTrue(villagerHurts.isEmpty() && !TurretBurn.isBurning(villager), "the villager was hurt: " + villagerHurts);
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 400, batch = "assemblerMakesTheBlueInferno")
    public static void assemblerMakesTheBlueInferno(GameTestHelper helper) {
        UpgradeTests.stationMakes(helper, BastionBlocks.PART_ASSEMBLER, "blue_inferno_turret",
                List.of(new ItemStack(BastionItems.FLAMETHROWER_TURRET_MK2.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK3.get()),
                        new ItemStack(UpgradeTests.part("blue_inferno_tanks")), new ItemStack(UpgradeTests.part("blue_inferno_nozzle"))),
                BastionItems.BLUE_INFERNO_TURRET.get());
    }

    // --- Laser Scythe (Mk3 Laser Rifle, Large Turret Base) -----------------------------------------

    /** Centre, out to one side, across to the other at an even pace; the next sweep goes the other way. */
    @GameTest(template = ARENA, batch = "sweepPathGoesCentreSideOtherSide")
    public static void sweepPathGoesCentreSideOtherSide(GameTestHelper helper) {
        helper.assertTrue(Math.abs(LaserScytheWeapon.offset(0, 20, 80, 1)) < 1e-3, "starts off the target: " + LaserScytheWeapon.offset(0, 20, 80, 1));
        helper.assertTrue(Math.abs(LaserScytheWeapon.offset(19, 20, 80, 1) - 40) < 1e-3, "ends at " + LaserScytheWeapon.offset(19, 20, 80, 1));
        float min = 0;
        for (int t = 0; t < 20; t++) {
            min = Math.min(min, LaserScytheWeapon.offset(t, 20, 80, 1));
            helper.assertTrue(Math.abs(LaserScytheWeapon.offset(t, 20, 80, -1) + LaserScytheWeapon.offset(t, 20, 80, 1)) < 1e-3, "sign does not mirror at " + t);
        }
        helper.assertTrue(Math.abs(min + 40) < 1e-3, "the far side is " + min);
        helper.succeed();
    }

    @GameTest(template = RANGE, batch = "scytheNeedsTheLargeBase")
    public static void scytheNeedsTheLargeBase(GameTestHelper helper) {
        UpgradeTests.needsTheLargeBase(helper, BastionItems.LASER_SCYTHE_TURRET.get(), BastionItems.LASER_RIFLE_TURRET_MK2.get());
    }

    private static Vec3 bearing(double degrees, double distance) {
        double a = Math.toRadians(degrees);
        return LARGE_CENTRE.add(distance * Math.cos(a), 0, distance * Math.sin(a));
    }

    /**
     * Three husks, straight (9 blocks, the nearest: the sweep centres on it) and 18 degrees either side 15 blocks out (as
     * wide as the range template allows; about 2 degrees across there, narrower than the beam's step a tick): one sweep,
     * one Laser Cell, 20 a tick the beam touches one (user 2026-11-22: a wide mob takes more), so each at least once and
     * the straight one, which the beam leaves and crosses again, more than once; never past sweep_max_hits (6).
     */
    @GameTest(template = RANGE, timeoutTicks = 240, batch = "scytheSweepsAFront")
    public static void scytheSweepsAFront(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.LASER_SCYTHE_TURRET.get(), BastionItems.LASER_CELL.get(), 1);
        List<LivingEntity> husks = List.of(sturdyHusk(helper, bearing(0, 9)), sturdyHusk(helper, bearing(18, 15)), sturdyHusk(helper, bearing(-18, 15)));
        List<List<Hurt>> hurts = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        List<Consumer<LivingHurtEvent>> listeners = new ArrayList<>();
        for (int i = 0; i < 3; i++) listeners.add(listen(husks.get(i), hurts.get(i)));
        long[] first = {-1};
        helper.onEachTick(() -> {
            if (first[0] < 0 && hurts.stream().anyMatch(h -> !h.isEmpty())) first[0] = helper.getTick();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(first[0] >= 0 && helper.getTick() >= first[0] + 60, "waiting for a sweep, state " + turret.state());
            for (int i = 0; i < 3; i++) {
                List<Hurt> took = hurts.get(i);
                helper.assertTrue(!took.isEmpty() && took.size() <= 6 && took.stream().allMatch(h -> Math.abs(h.amount() - 20f) < 1e-4), "husk " + i + " took " + took);
            }
            helper.assertTrue(hurts.get(0).size() >= 2, "the straight husk, passed out and back, took " + hurts.get(0));
            helper.assertTrue(turret.state() == dev.bastion.turret.TurretState.NO_AMMO, "one sweep should spend the one cell, state " + turret.state());
            listeners.forEach(MinecraftForge.EVENT_BUS::unregister);
            disarm(turret);
        });
    }

    /**
     * A wide mob close by (a ravager, about 2 blocks across, 5 blocks off: some 25 degrees of the sweep) is touched by the
     * beam many ticks, out and back: 20 each, and no more than sweep_max_hits (6) a sweep (user 2026-11-22, option B).
     */
    @GameTest(template = RANGE, timeoutTicks = 240, batch = "scytheHitsAWideMobEachTickUpToTheCap")
    public static void scytheHitsAWideMobEachTickUpToTheCap(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.LASER_SCYTHE_TURRET.get(), BastionItems.LASER_CELL.get(), 1);
        LivingEntity ravager = helper.spawnWithNoFreeWill(EntityType.RAVAGER, bearing(0, 5));
        ravager.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        ravager.setHealth(1000);
        List<Hurt> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = listen(ravager, hurts);
        helper.succeedWhen(() -> {
            helper.assertTrue(turret.state() == dev.bastion.turret.TurretState.NO_AMMO && turret.weaponState().sweepTick == -1,
                    "waiting for the sweep, state " + turret.state());
            helper.assertTrue(hurts.size() == 6 && hurts.stream().allMatch(h -> Math.abs(h.amount() - 20f) < 1e-4), "the ravager took " + hurts);
            MinecraftForge.EVENT_BUS.unregister(listener);
            disarm(turret);
        });
    }

    /** The beam stops at a wall: the husk behind it and a villager on the sweep's path are never touched. */
    @GameTest(template = RANGE, timeoutTicks = 240, batch = "scytheStopsAtWallsAndSparesVillagers")
    public static void scytheStopsAtWallsAndSparesVillagers(GameTestHelper helper) {
        for (int x = 11; x <= 13; x++) for (int z = 8; z <= 10; z++) for (int y = 2; y <= 4; y++) {
            helper.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.STONE);
        }
        TurretBaseBlockEntity turret = large(helper, BastionItems.LASER_SCYTHE_TURRET.get(), BastionItems.LASER_CELL.get(), 1);
        LivingEntity front = sturdyHusk(helper, bearing(0, 8)), walled = sturdyHusk(helper, bearing(20, 12));
        LivingEntity villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, bearing(-20, 8));
        List<Hurt> frontHurts = new ArrayList<>(), walledHurts = new ArrayList<>(), villagerHurts = new ArrayList<>();
        Consumer<LivingHurtEvent> a = listen(front, frontHurts), b = listen(walled, walledHurts), c = listen(villager, villagerHurts);
        helper.succeedWhen(() -> {
            helper.assertTrue(!frontHurts.isEmpty() && turret.state() == dev.bastion.turret.TurretState.NO_AMMO,
                    "front " + frontHurts + ", state " + turret.state());
            helper.assertTrue(walledHurts.isEmpty(), "the beam went through the wall: " + walledHurts);
            helper.assertTrue(villagerHurts.isEmpty(), "the villager was hurt: " + villagerHurts);
            MinecraftForge.EVENT_BUS.unregister(a);
            MinecraftForge.EVENT_BUS.unregister(b);
            MinecraftForge.EVENT_BUS.unregister(c);
            disarm(turret);
        });
    }

    /** The target dies on the first beam: the sweep goes on to its end, hits the next husk, then lets the turret go. */
    @GameTest(template = RANGE, timeoutTicks = 240, batch = "scytheFinishesItsSweepWithoutTarget")
    public static void scytheFinishesItsSweepWithoutTarget(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.LASER_SCYTHE_TURRET.get(), BastionItems.LASER_CELL.get(), 1);
        LivingEntity frail = helper.spawnWithNoFreeWill(EntityType.HUSK, bearing(0, 8));
        frail.setHealth(1);
        LivingEntity next = sturdyHusk(helper, bearing(25, 10));
        List<Hurt> nextHurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = listen(next, nextHurts);
        long[] died = {-1};
        helper.onEachTick(() -> {
            if (died[0] < 0 && !frail.isAlive()) died[0] = helper.getTick();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(died[0] >= 0 && helper.getTick() >= died[0] + 30, "waiting, state " + turret.state());
            helper.assertTrue(!nextHurts.isEmpty() && nextHurts.size() <= 6, "the next husk took " + nextHurts + " in that sweep");
            helper.assertTrue(turret.weaponState().sweepTick == -1 && turret.state() != dev.bastion.turret.TurretState.FIRING,
                    "sweep " + turret.weaponState().sweepTick + ", state " + turret.state());
            MinecraftForge.EVENT_BUS.unregister(listener);
            disarm(turret);
        });
    }

    /**
     * The beam runs from the pivot along the barrel, so each tick's slice is the wedge it swept round the pivot. Measured
     * round the muzzle (2.56 blocks out on the barrel, at the tick's end) the slices shift by the barrel's own swing and
     * leave gaps a thin mob slips through when the beam moves fast (review 2026-11-22: sweep_ticks 10, a baby zombie's
     * 0.3-wide box 6 blocks out missed over 8 degrees). Replays a whole sweep of 10 ticks over 80 degrees in open sky
     * through hitPoint: such a box at every half degree of the arc is hit at least once.
     */
    @GameTest(template = ARENA, batch = "scytheSlicesLeaveNoGapsRoundThePivot")
    public static void scytheSlicesLeaveNoGapsRoundThePivot(GameTestHelper helper) {
        BlockPos base = helper.absolutePos(BlockPos.ZERO);
        Vec3 pivot = new Vec3(base.getX() + 0.5, 280.5, base.getZ() + 0.5); // open sky above the y-230 platforms of other tests
        float muzzleLength = 2.5625f, arc = 80;
        int ticks = 10;
        List<String> missed = new ArrayList<>();
        for (float bearing = -40; bearing <= 40; bearing += 0.5f) {
            Vec3 at = pivot.add(along(bearing).scale(6));
            AABB box = new AABB(at.x - 0.15, pivot.y - 0.4, at.z - 0.15, at.x + 0.15, pivot.y + 0.4, at.z + 0.15);
            boolean hit = false;
            for (int t = 0; t < ticks && !hit; t++) {
                float from = t == 0 ? 0 : LaserScytheWeapon.offset(t - 1, ticks, arc, 1), now = LaserScytheWeapon.offset(t, ticks, arc, 1);
                Vec3 muzzle = pivot.add(along(now).scale(muzzleLength));
                hit = LaserScytheWeapon.hitPoint(helper.getLevel(), pivot, muzzle, box, 0.3f, 0, 40, from, now - from) != null;
            }
            if (!hit) missed.add(String.valueOf(bearing));
        }
        helper.assertTrue(missed.isEmpty(), "a 0.3-wide mob 6 blocks out slips through the sweep at bearings " + missed);
        helper.succeed();
    }

    /** The horizontal direction a turret faces at yaw {@code degrees} (TargetSelector.yaw: 0 is +Z, 90 is -X). */
    private static Vec3 along(float degrees) {
        double a = Math.toRadians(degrees);
        return new Vec3(-Math.sin(a), 0, Math.cos(a));
    }

    /** A datapack's laser_scythe.json without sweep_max_hits: no cap but the sweep's own ticks (no crash mid-sweep). */
    @GameTest(template = ARENA, batch = "scytheWithoutAHitCapStopsAtItsTicks")
    public static void scytheWithoutAHitCapStopsAtItsTicks(GameTestHelper helper) {
        dev.bastion.weapon.WeaponData data = BastionItems.LASER_SCYTHE_TURRET.get().data();
        helper.assertTrue(LaserScytheWeapon.maxHits(data) == 6, "the built-in cap reads " + LaserScytheWeapon.maxHits(data));
        java.util.Map<String, Float> params = new java.util.HashMap<>(data.params());
        params.remove("sweep_max_hits");
        dev.bastion.weapon.WeaponData bare = new dev.bastion.weapon.WeaponData(data.type(), data.ammo(), data.energyColor(), data.bulletColor(), data.range(),
                data.fireInterval(), data.damage(), data.spread(), data.ammoPerShot(), data.aim(), data.heat(), java.util.Map.copyOf(params));
        helper.assertTrue(LaserScytheWeapon.maxHits(bare) == 20, "without sweep_max_hits the cap reads " + LaserScytheWeapon.maxHits(bare));
        helper.succeed();
    }

    /** Its ability line names the hit cap and the most a sweep does to one target, from its numbers (config changes them). */
    @GameTest(template = ARENA, batch = "scytheAbilityNamesItsCap")
    public static void scytheAbilityNamesItsCap(GameTestHelper helper) {
        net.minecraft.network.chat.Component line = BastionItems.LASER_SCYTHE_TURRET.get().ability();
        helper.assertTrue(line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text
                && java.util.Arrays.asList(text.getArgs()).equals(List.of("6", "120")), "ability line " + line);
        helper.succeed();
    }

    /** A slice a tick of half a circle (a config with few sweep ticks and a wide arc) covers that half only, not what is behind. */
    @GameTest(template = ARENA, batch = "sliceOfHalfACircleSparesWhatIsBehind")
    public static void sliceOfHalfACircleSparesWhatIsBehind(GameTestHelper helper) {
        helper.assertTrue(LaserScytheWeapon.inSlice(90, 0, 180, 1) && LaserScytheWeapon.inSlice(170, 0, 180, 1), "the half swept is missed");
        helper.assertTrue(!LaserScytheWeapon.inSlice(-90, 0, 180, 1), "a turn of +180 hit what is at -90");
        helper.assertTrue(LaserScytheWeapon.inSlice(-90, 0, -180, 1) && !LaserScytheWeapon.inSlice(90, 0, -180, 1), "a turn of -180");
        helper.assertTrue(LaserScytheWeapon.inSlice(0.5f, 0, 0, 1) && !LaserScytheWeapon.inSlice(3, 0, 0, 1), "a still beam");
        helper.assertTrue(LaserScytheWeapon.inSlice(-179, 175, 10, 1), "across the -180/180 seam");
        helper.succeed();
    }

    /** A mob pressed against the muzzle (its box holds it, its middle is behind it) is burnt like the Laser Rifle's. */
    @GameTest(template = RANGE, timeoutTicks = 240, batch = "scytheHitsAMobAtItsMuzzle")
    public static void scytheHitsAMobAtItsMuzzle(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.LASER_SCYTHE_TURRET.get(), BastionItems.LASER_CELL.get(), 1);
        LivingEntity husk = sturdyHusk(helper, bearing(0, 2.4));
        List<Hurt> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = listen(husk, hurts);
        helper.succeedWhen(() -> {
            helper.assertTrue(turret.state() == dev.bastion.turret.TurretState.NO_AMMO && turret.weaponState().sweepTick == -1,
                    "waiting for the sweep, state " + turret.state());
            // the muzzle sits in it whenever the barrel points near it (how many ticks hangs on hundredths of a block)
            helper.assertTrue(!hurts.isEmpty() && hurts.size() <= 6 && hurts.stream().allMatch(h -> Math.abs(h.amount() - 20f) < 1e-4), "the husk at the muzzle took " + hurts);
            MinecraftForge.EVENT_BUS.unregister(listener);
            disarm(turret);
        });
    }

    /** A multipart mob (its Forge part in front of it): the sweep's first hit names the part and lands on it; every hit hurts the mob. */
    @GameTest(template = RANGE, timeoutTicks = 240, batch = "scytheThroughPartHitsTheParent")
    public static void scytheThroughPartHitsTheParent(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.LASER_SCYTHE_TURRET.get(), BastionItems.LASER_CELL.get(), 1);
        // The part half a block up (a chest plate, not a knee): the beam aims at the body's middle and passes over a part at the feet.
        PartedZombie zombie = PartedZombie.spawn(helper, BlockPos.containing(bearing(0, 9)), new Vec3(-1.5, 0.5, 0));
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        zombie.setHealth(1000);
        List<TurretHitEvent> hits = new ArrayList<>();
        Consumer<TurretHitEvent> onHit = event -> {
            if (event.getTarget() == zombie) hits.add(event);
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, TurretHitEvent.class, onHit);
        helper.succeedWhen(() -> {
            helper.assertTrue(turret.state() == dev.bastion.turret.TurretState.NO_AMMO && turret.weaponState().sweepTick == -1,
                    "waiting for the sweep, state " + turret.state());
            helper.assertTrue(!hits.isEmpty() && hits.size() <= 6, "the zombie was hit " + hits.size() + " times");
            helper.assertTrue(hits.get(0).getHitPart() == zombie.piece, "the hit names part " + hits.get(0).getHitPart());
            helper.assertTrue(zombie.piece.getBoundingBox().inflate(0.2).contains(hits.get(0).getHitPos()), "hit point off the part: " + hits.get(0).getHitPos());
            MinecraftForge.EVENT_BUS.unregister(onHit);
            disarm(turret);
        });
    }

    /** Switched off mid-sweep: the sweep ends there and the barrel stops turning. */
    @GameTest(template = RANGE, timeoutTicks = 240, batch = "switchingOffEndsTheSweep")
    public static void switchingOffEndsTheSweep(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.LASER_SCYTHE_TURRET.get(), BastionItems.LASER_CELL.get(), 4);
        LivingEntity husk = sturdyHusk(helper, bearing(0, 10));
        List<Hurt> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = listen(husk, hurts);
        long[] off = {-1};
        float[] yaw = {0};
        helper.onEachTick(() -> {
            if (off[0] < 0 && !hurts.isEmpty()) {
                turret.setEnabled(false);
                off[0] = helper.getTick();
            }
            if (off[0] >= 0 && helper.getTick() == off[0] + 5) yaw[0] = turret.yaw();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(off[0] >= 0 && helper.getTick() >= off[0] + 6, "waiting for the first beam, state " + turret.state());
            helper.assertTrue(turret.weaponState().sweepTick == -1, "still sweeping: " + turret.weaponState().sweepTick);
            helper.assertTrue(Math.abs(turret.yaw() - yaw[0]) < 1e-3, "the barrel kept turning: " + yaw[0] + " -> " + turret.yaw());
            MinecraftForge.EVENT_BUS.unregister(listener);
            disarm(turret);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 400, batch = "assemblerMakesTheLaserScythe")
    public static void assemblerMakesTheLaserScythe(GameTestHelper helper) {
        UpgradeTests.stationMakes(helper, BastionBlocks.PART_ASSEMBLER, "laser_scythe_turret",
                List.of(new ItemStack(BastionItems.LASER_RIFLE_TURRET_MK2.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK3.get()),
                        new ItemStack(UpgradeTests.part("laser_scythe_emitter")), new ItemStack(UpgradeTests.part("laser_scythe_gimbal"))),
                BastionItems.LASER_SCYTHE_TURRET.get());
    }

    // --- making them ---------------------------------------------------------------------------------

    @GameTest(template = ARENA, timeoutTicks = 300, batch = "moduleWorkstationMakesFlameMk2")
    public static void moduleWorkstationMakesFlameMk2(GameTestHelper helper) {
        UpgradeTests.stationMakes(helper, BastionBlocks.MODULE_WORKSTATION, "flamethrower_turret_mk2",
                List.of(new ItemStack(BastionItems.FLAMETHROWER_TURRET.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK2.get())),
                BastionItems.FLAMETHROWER_TURRET_MK2.get());
    }

    @GameTest(template = ARENA, timeoutTicks = 300, batch = "moduleWorkstationMakesLaserMk2")
    public static void moduleWorkstationMakesLaserMk2(GameTestHelper helper) {
        UpgradeTests.stationMakes(helper, BastionBlocks.MODULE_WORKSTATION, "laser_rifle_turret_mk2",
                List.of(new ItemStack(BastionItems.LASER_RIFLE_TURRET.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK2.get())),
                BastionItems.LASER_RIFLE_TURRET_MK2.get());
    }

    @GameTest(template = ARENA, batch = "mk2ModulesNeedTheCoreResearch")
    public static void mk2ModulesNeedTheCoreResearch(GameTestHelper helper) {
        for (Item mk2 : List.of(BastionItems.FLAMETHROWER_TURRET_MK2.get(), BastionItems.LASER_RIFLE_TURRET_MK2.get())) {
            helper.assertTrue(ResearchTree.unlocking(mk2).stream().anyMatch(n -> n.id().equals("augment_core_mk2")), mk2 + " is not opened by the Mk2 core");
        }
        helper.assertTrue(BastionItems.FLAMETHROWER_TURRET_MK2.get().modelName().equals("flamethrower_turret"), "Flamethrower Mk2 model");
        helper.assertTrue(BastionItems.LASER_RIFLE_TURRET_MK2.get().modelName().equals("laser_rifle_turret"), "Laser Mk2 model");
        helper.succeed();
    }
}
