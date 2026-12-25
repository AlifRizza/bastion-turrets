package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.network.BastionNetwork;
import dev.bastion.network.RailBeamEvent;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.registry.BastionWeaponTypes;
import dev.bastion.turret.FortressTurretBaseBlock;
import dev.bastion.turret.Fracture;
import dev.bastion.turret.ManualControl;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.turret.TurretStun;
import dev.bastion.turret.targeting.TargetFilter;
import dev.bastion.turret.targeting.TargetSelector;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.ThroughWalls;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponDataLoader;
import dev.bastion.weapon.WeaponState;
import dev.bastion.weapon.types.RailgunWeapon;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Oblivion Rail-Cannon (0.6.7, spec 2026-12-24 railgun-hydra): through walls, harder on the bigger, and what it does to a giant. Most shots are fired by hand. */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class OblivionTests {
    private static final String RANGE = "range";
    private static final int READY = 10;
    private static final BlockPos CORE = new BlockPos(3, 2, 6);
    private static final Vec3 EAST = new Vec3(1, 0, 0);

    private static WeaponData data() {
        return WeaponDataLoader.get(Bastion.id("oblivion"));
    }

    /** Full of energy, with {@code slugs}. */
    private static TurretBaseBlockEntity cannon(GameTestHelper helper, int slugs) {
        FortressTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(CORE), BastionBlocks.FORTRESS_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(CORE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.OBLIVION_TURRET.get()));
        if (slugs > 0) turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.RAIL_SLUGS.get(), slugs));
        RailgunUpgradeTests.charge(turret);
        return turret;
    }

    private static StatSheet stats(TurretBaseBlockEntity turret) {
        return StatSheet.of(turret.inventory().weaponData(), turret.tier(), turret.inventory().modifierEffect());
    }

    /** Eastward from {@code x}, at the height and depth of {@code target}'s middle. */
    private static void shoot(GameTestHelper helper, TurretBaseBlockEntity turret, LivingEntity target, double x) {
        shoot(helper, turret, target, x, stats(turret));
    }

    private static void shoot(GameTestHelper helper, TurretBaseBlockEntity turret, LivingEntity target, double x, StatSheet stats) {
        RailgunUpgradeTests.charge(turret);
        Vec3 middle = target.getBoundingBox().getCenter(), muzzle = new Vec3(helper.absoluteVec(new Vec3(x, 0, 0)).x, middle.y, middle.z);
        BastionWeaponTypes.OBLIVION.get().onFire(new FireContext(helper.getLevel(), turret, muzzle, EAST, target, stats, new WeaponState(), 1, false, null));
    }

    /** Stone from x = {@code from}, {@code thick} blocks deep, right across the room. */
    private static void wall(GameTestHelper helper, int from, int thick) {
        for (int x = from; x < from + thick; x++) for (int y = 2; y <= 10; y++) for (int z = 1; z <= 11; z++) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
    }

    private static float hurtBy(LivingEntity target, Runnable shot) {
        List<Float> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = GunUpgradeTests.listen(target, hurts);
        shot.run();
        MinecraftForge.EVENT_BUS.unregister(listener);
        return hurts.isEmpty() ? 0 : hurts.get(0);
    }

    private static boolean near(double a, double b) {
        return RailgunUpgradeTests.near(a, b);
    }

    @GameTest(template = RANGE, batch = "multiplierGrowsWithHealth")
    public static void multiplierGrowsWithHealth(GameTestHelper helper) {
        double[][] table = {{151, 2.5}, {550, 2.6}, {950, 2.7}, {5000, 3.7125}, {30150, 10}, {100000, 10}};
        for (double[] row : table) {
            double got = RailgunWeapon.multiplier((float) row[0], data());
            helper.assertTrue(near(got, row[1]), row[0] + " max health: x" + got);
        }
        helper.succeed();
    }

    @GameTest(template = RANGE, batch = "railExecutesBelowAQuarter")
    public static void railExecutesBelowAQuarter(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = cannon(helper, 0);
            LivingEntity low = RailgunUpgradeTests.husk(helper, 12, 3, 1000), high = RailgunUpgradeTests.husk(helper, 12, 9, 1000), small = RailgunUpgradeTests.husk(helper, 16, 6, 140);
            low.setHealth(249);
            high.setHealth(251);
            float twice = hurtBy(low, () -> shoot(helper, turret, low, 9));
            high.setHealth(251); // the wave round the first one reached it
            float once = hurtBy(high, () -> shoot(helper, turret, high, 9));
            small.setHealth(140);
            float plain = hurtBy(small, () -> shoot(helper, turret, small, 13));
            helper.assertTrue(near(once, 325.5) && near(twice, 651) && near(plain, 120), "hurt " + once + " at 25.1 %, " + twice + " at 24.9 %, a husk " + plain);
            helper.succeed();
        });
    }

    /** Resistance IV would leave a fifth of it; slowness is no buff and stays. */
    @GameTest(template = RANGE, batch = "railStripsBuffs")
    public static void railStripsBuffs(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = cannon(helper, 0);
            LivingEntity husk = RailgunUpgradeTests.husk(helper, 12, 6, 1000);
            for (var effect : List.of(MobEffects.DAMAGE_RESISTANCE, MobEffects.DAMAGE_BOOST, MobEffects.REGENERATION, MobEffects.ABSORPTION, MobEffects.MOVEMENT_SLOWDOWN)) husk.addEffect(new MobEffectInstance(effect, 600, 3));
            husk.setAbsorptionAmount(200);
            shoot(helper, turret, husk, 9);
            helper.assertTrue(near(husk.getHealth(), 1000 - 325.5) && husk.getAbsorptionAmount() == 0, "health " + husk.getHealth() + ", absorption " + husk.getAbsorptionAmount());
            helper.assertTrue(husk.getActiveEffects().size() == 1 && husk.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "effects left: " + husk.getActiveEffects());
            helper.assertTrue(Fracture.view(husk) != null && Fracture.view(husk).ticks() == 240, "fracture " + Fracture.view(husk));
            helper.succeed();
        });
    }

    /** Hanging in the air it does not even fall for 50 ticks; then nothing staggers it again for 160. */
    @GameTest(template = RANGE, timeoutTicks = 400, batch = "railStaggersOnce")
    public static void railStaggersOnce(GameTestHelper helper) {
        LivingEntity husk = helper.spawn(EntityType.HUSK, new Vec3(14, 8, 6));
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        husk.setHealth(1000);
        double y = husk.getY();
        helper.assertTrue(TurretStun.stagger(husk, 50, 160, 0xFFFFFF), "not staggered");
        helper.runAtTickTime(40, () -> helper.assertTrue(TurretStun.isStunned(husk) && husk.getY() == y, "stunned " + TurretStun.isStunned(husk) + ", fell " + (y - husk.getY())));
        helper.runAtTickTime(70, () -> helper.assertTrue(!TurretStun.isStunned(husk) && husk.getY() < y - 1, "stunned " + TurretStun.isStunned(husk) + ", fell " + (y - husk.getY())));
        helper.runAtTickTime(195, () -> helper.assertTrue(!TurretStun.stagger(husk, 50, 160, 0xFFFFFF) && !TurretStun.isStunned(husk), "staggered again after 195 ticks"));
        helper.runAtTickTime(225, () -> {
            helper.assertTrue(TurretStun.stagger(husk, 50, 160, 0xFFFFFF), "still immune after 225 ticks");
            helper.succeed();
        });
    }

    @GameTest(template = RANGE, batch = "onlyTheRailStaggersABoss")
    public static void onlyTheRailStaggersABoss(GameTestHelper helper) {
        LivingEntity wither = helper.spawnWithNoFreeWill(EntityType.WITHER, new Vec3(14, 3, 6));
        helper.assertTrue(!TurretStun.stun(wither, 6), "a Tesla bolt stunned a Wither");
        helper.assertTrue(TurretStun.stagger(wither, 50, 160, 0xFFFFFF) && TurretStun.isStunned(wither), "the Rail-Cannon did not stagger it");
        wither.discard();
        LivingEntity player = helper.makeMockPlayer();
        helper.assertTrue(!TurretStun.stagger(player, 50, 160, 0xFFFFFF), "a player was staggered");
        helper.succeed();
    }

    /** A small husk before a wall, one behind it, and a villager and a cow in the line too: only the husks bleed, and the wall stands. */
    @GameTest(template = RANGE, batch = "railGoesThroughTheLine")
    public static void railGoesThroughTheLine(GameTestHelper helper) {
        wall(helper, 11, 2);
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = cannon(helper, 0);
            LivingEntity front = RailgunUpgradeTests.husk(helper, 9, 6.5, 140), back = RailgunUpgradeTests.husk(helper, 15, 6.5, 140);
            LivingEntity villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(14, 2, 6.5)), cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(17, 2, 6.5));
            shoot(helper, turret, front, 7.5);
            helper.assertTrue(near(front.getHealth(), 20) && near(back.getHealth(), 20), "front " + front.getHealth() + ", behind the wall " + back.getHealth());
            helper.assertTrue(villager.getHealth() == villager.getMaxHealth() && cow.getHealth() == cow.getMaxHealth(), "a friend was hurt");
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(11, 3, 6));
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(12, 3, 6));
            helper.succeed();
        });
    }

    /** Under Overwatch the controller sees whom they shoot, but not past the first wall: there the turret's own filter decides. */
    @GameTest(template = RANGE, batch = "railSparesFriendsBehindWalls")
    public static void railSparesFriendsBehindWalls(GameTestHelper helper) {
        wall(helper, 11, 2);
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = cannon(helper, 0);
            LivingEntity seen = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(9, 2, 6.5)), hidden = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(14, 2, 6.5));
            LivingEntity husk = RailgunUpgradeTests.husk(helper, 16, 6.5, 140);
            turret.setManual(new ManualControl(UUID.randomUUID(), "Tester"));
            shoot(helper, turret, seen, 7.5);
            turret.setManual(null);
            helper.assertTrue(!seen.isAlive(), "the villager in sight has " + seen.getHealth());
            helper.assertTrue(hidden.getHealth() == hidden.getMaxHealth() && hidden.getDeltaMovement().horizontalDistance() < 1e-3, "the villager behind the wall was hit: " + hidden.getHealth() + ", " + hidden.getDeltaMovement());
            helper.assertTrue(near(husk.getHealth(), 20), "the husk behind the wall has " + husk.getHealth());
            helper.succeed();
        });
    }

    /** A Wither charging up takes no damage: no fracture and no stagger either. */
    @GameTest(template = RANGE, batch = "railNeedsToHurt")
    public static void railNeedsToHurt(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = cannon(helper, 0);
            WitherBoss wither = helper.spawnWithNoFreeWill(EntityType.WITHER, new Vec3(14, 3, 6));
            wither.setInvulnerableTicks(100);
            shoot(helper, turret, wither, 9);
            boolean cracked = Fracture.view(wither) != null, stunned = TurretStun.isStunned(wither);
            wither.discard();
            helper.assertTrue(!cracked && !stunned, "fractured " + cracked + ", staggered " + stunned);
            helper.succeed();
        });
    }

    /** max_solid 0 forbids shooting through walls: an open trapdoor, a fifth of a block thick, stops it. */
    @GameTest(template = RANGE, batch = "railWithoutMaxSolidStopsAtAnything")
    public static void railWithoutMaxSolidStopsAtAnything(GameTestHelper helper) {
        for (int y = 2; y <= 4; y++) helper.setBlock(new BlockPos(11, y, 6), Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.EAST).setValue(TrapDoorBlock.OPEN, true));
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = cannon(helper, 0);
            LivingEntity husk = RailgunUpgradeTests.husk(helper, 14, 6.5, 1000);
            shoot(helper, turret, husk, 9, StatSheet.of(data().withOverrides(Map.of("max_solid", 0.0)), turret.tier(), turret.inventory().modifierEffect()));
            helper.assertTrue(husk.getHealth() == 1000, "it went through the trapdoor");
            shoot(helper, turret, husk, 9);
            helper.assertTrue(husk.getHealth() < 1000, "the trapdoor stopped the usual shot");
            helper.succeed();
        });
    }

    /** One dies and one is taken away in the middle of a stagger: the dead one falls and goes as ever, and neither stays stunned. */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "staggerEndsWithItsMob")
    public static void staggerEndsWithItsMob(GameTestHelper helper) {
        LivingEntity dying = RailgunUpgradeTests.husk(helper, 12, 4, 100), leaving = RailgunUpgradeTests.husk(helper, 12, 8, 100);
        helper.assertTrue(TurretStun.stagger(dying, 100, 160, 0xFFFFFF) && TurretStun.stagger(leaving, 100, 160, 0xFFFFFF), "not staggered");
        helper.runAtTickTime(10, () -> {
            dying.kill();
            leaving.discard();
        });
        helper.runAtTickTime(50, () -> {
            helper.assertTrue(dying.isRemoved() && !TurretStun.isStunned(dying) && !TurretStun.isStunned(leaving), "removed " + dying.isRemoved() + ", stunned " + TurretStun.isStunned(dying) + " " + TurretStun.isStunned(leaving));
            helper.succeed();
        });
    }

    /** A full shot under Overwatch is 180 blocks long: whoever stands by the gun, by the target or beside the line sees it, nobody else. */
    @GameTest(template = RANGE, batch = "railBeamReachesAllAlongIt")
    public static void railBeamReachesAllAlongIt(GameTestHelper helper) {
        Vec3 from = new Vec3(6, 70, 0), end = new Vec3(186, 70, 0);
        for (Vec3 at : List.of(new Vec3(0, 65, 0), new Vec3(-48, 65, 0), new Vec3(96, 65, 60), new Vec3(190, 65, 0), new Vec3(250, 65, 0))) {
            helper.assertTrue(BastionNetwork.inReach(at, from, end), at + " does not see it");
        }
        for (Vec3 at : List.of(new Vec3(-100, 65, 0), new Vec3(96, 65, 100), new Vec3(290, 65, 0))) helper.assertTrue(!BastionNetwork.inReach(at, from, end), at + " sees it");
        helper.assertTrue(BastionNetwork.inReach(from.add(0, 95, 0), from, from) && !BastionNetwork.inReach(from.add(0, 97, 0), from, from), "a message from one point");
        helper.succeed();
    }

    /** Whoever stands near a target takes half the base damage, once however many waves reach them; those on the line take only their full hit, friends nothing. */
    @GameTest(template = RANGE, batch = "railWaveHurtsTheCrowd")
    public static void railWaveHurtsTheCrowd(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = cannon(helper, 0);
            LivingEntity first = RailgunUpgradeTests.husk(helper, 12, 6.5, 140), second = RailgunUpgradeTests.husk(helper, 14, 6.5, 140);
            LivingEntity near = RailgunUpgradeTests.husk(helper, 13, 10, 140), far = RailgunUpgradeTests.husk(helper, 22, 11, 140);
            LivingEntity villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(13, 2, 3));
            shoot(helper, turret, first, 9);
            helper.assertTrue(near(first.getHealth(), 20) && near(second.getHealth(), 20), "on the line: " + first.getHealth() + ", " + second.getHealth());
            helper.assertTrue(near(near.getHealth(), 80), "beside them: " + near.getHealth());
            helper.assertTrue(far.getHealth() == 140 && villager.getHealth() == villager.getMaxHealth(), "far off " + far.getHealth() + ", villager " + villager.getHealth());
            helper.assertTrue(Fracture.view(near) == null, "the wave fractured it");
            helper.succeed();
        });
    }

    /** The least max health set in the GUI: below it nothing is a target; 0 = everyone. It is saved, and nonsense reads as 0. */
    @GameTest(template = RANGE, batch = "railWaitsForMaxHealth")
    public static void railWaitsForMaxHealth(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = cannon(helper, 0);
            LivingEntity small = RailgunUpgradeTests.husk(helper, 14, 4, 299), big = RailgunUpgradeTests.husk(helper, 14, 9, 300);
            var type = BastionWeaponTypes.OBLIVION.get();
            helper.assertTrue(TargetSelector.isCandidate(turret, small, stats(turret), type), "by default it passes a mob by");
            TargetFilter filter = turret.filter().copy();
            filter.minHealth = 300;
            turret.setFilter(TargetFilter.load(filter.save()));
            helper.assertTrue(!TargetSelector.isCandidate(turret, small, stats(turret), type) && TargetSelector.isCandidate(turret, big, stats(turret), type), "at 300 it takes 299 or leaves 300");
            CompoundTag wrong = new CompoundTag();
            wrong.putInt("MinHealth", -5);
            helper.assertTrue(TargetFilter.load(wrong).minHealth == 0, "a negative value was kept");
            helper.succeed();
        });
    }

    /** Behind eight blocks a giant is a target and a small husk is not; behind nine neither is, and the shot does not get there. */
    @GameTest(template = RANGE, batch = "railFindsGiantsBehindWalls")
    public static void railFindsGiantsBehindWalls(GameTestHelper helper) {
        wall(helper, 11, 8);
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = cannon(helper, 0);
            LivingEntity giant = RailgunUpgradeTests.husk(helper, 21, 6.5, 1000), small = RailgunUpgradeTests.husk(helper, 21, 8.5, 140);
            var type = BastionWeaponTypes.OBLIVION.get();
            helper.assertTrue(type.sight(turret, giant, stats(turret)) != null, "a giant behind eight blocks is hidden");
            helper.assertTrue(type.sight(turret, small, stats(turret)) == null, "it sees a small husk through the wall");
            shoot(helper, turret, giant, 10);
            helper.assertTrue(giant.getHealth() < 1000, "eight blocks stopped it");
            wall(helper, 11, 9);
            giant.setHealth(1000);
            helper.assertTrue(type.sight(turret, giant, stats(turret)) == null, "it sees through nine blocks");
            shoot(helper, turret, giant, 10);
            helper.assertTrue(giant.getHealth() == 1000, "it got through nine blocks");
            helper.succeed();
        });
    }

    /** Slabs count for half, and the holes are where it went in and came out. */
    @GameTest(template = RANGE, batch = "throughWallsCountsMatter")
    public static void throughWallsCountsMatter(GameTestHelper helper) {
        for (int x = 8; x < 12; x++) helper.setBlock(new BlockPos(x, 3, 6), Blocks.STONE_SLAB);
        helper.setBlock(new BlockPos(15, 3, 6), Blocks.STONE);
        Vec3 low = helper.absoluteVec(new Vec3(5, 3.25, 6.5)), high = low.add(0, 0.5, 0);
        ThroughWalls.Result through = ThroughWalls.trace(helper.getLevel(), low, EAST, 14, 5, e -> false), over = ThroughWalls.trace(helper.getLevel(), high, EAST, 14, 1, e -> false),
                stopped = ThroughWalls.trace(helper.getLevel(), low, EAST, 14, 4.5, e -> false);
        helper.assertTrue(through.holes().size() == 4 && near(through.end().distanceTo(low), 14), "through: " + through);
        helper.assertTrue(near(through.holes().get(0).distanceTo(low), 3) && near(through.holes().get(1).distanceTo(low), 7), "holes " + through.holes());
        helper.assertTrue(over.holes().size() == 2 && near(over.end().distanceTo(high), 14), "over the slabs: " + over);
        helper.assertTrue(stopped.holes().size() == 3 && near(stopped.end().distanceTo(low), 10.5), "stopped: " + stopped);
        helper.succeed();
    }

    /** Thousands of blocks out: it ends where the loaded world does and loads nothing. */
    @GameTest(template = RANGE, batch = "throughWallsStopsAtUnloaded")
    public static void throughWallsStopsAtUnloaded(GameTestHelper helper) {
        int loaded = helper.getLevel().getChunkSource().getLoadedChunksCount();
        Vec3 from = helper.absoluteVec(new Vec3(5, 3.5, 6.5));
        ThroughWalls.Result far = ThroughWalls.trace(helper.getLevel(), from, new Vec3(0, 0, -1), 20000, 1e9, e -> false);
        helper.assertTrue(far.end().distanceTo(from) < 19000, "it flew " + far.end().distanceTo(from));
        helper.assertTrue(helper.getLevel().getChunkSource().getLoadedChunksCount() == loaded, "it loaded chunks");
        helper.succeed();
    }

    /** By itself: four slugs and 30,000 FE a shot, 130 ticks apart. */
    @GameTest(template = RANGE, timeoutTicks = 600, batch = "railCycleAndCost")
    public static void railCycleAndCost(GameTestHelper helper) {
        LivingEntity husk = RailgunUpgradeTests.husk(helper, 20, 6.5, 1000);
        // It looks 120 blocks far, through walls, for whoever has the most health: giants left over from the tests before would draw its fire.
        helper.getLevel().getEntitiesOfClass(LivingEntity.class, husk.getBoundingBox().inflate(150), e -> e != husk).forEach(Entity::discard);
        TurretBaseBlockEntity turret = cannon(helper, 9);
        List<Float> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = GunUpgradeTests.listen(husk, hurts);
        List<Long> at = new ArrayList<>();
        helper.onEachTick(() -> {
            while (at.size() < hurts.size()) at.add(helper.getTick());
        });
        helper.runAtTickTime(480, () -> {
            MinecraftForge.EVENT_BUS.unregister(listener);
            helper.assertTrue(at.size() == 2 && Math.abs(at.get(1) - at.get(0) - 130) <= 3, "hits at " + at + ", state " + turret.state());
            helper.assertTrue(turret.inventory().getStackInSlot(TurretInventory.AMMO_START).getCount() == 1, "slugs left " + turret.inventory().getStackInSlot(TurretInventory.AMMO_START));
            helper.assertTrue(near(hurts.get(0), 325.5) && near(hurts.get(1), 390.6), "hurt for " + hurts);
            helper.succeed();
        });
    }

    @GameTest(template = RANGE, batch = "railBeamRoundTrips")
    public static void railBeamRoundTrips(GameTestHelper helper) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        RailBeamEvent sent = new RailBeamEvent(new Vec3(1, 2, 3), new Vec3(121, 2.5, -3), List.of(new Vec3(4, 5, 6), new Vec3(7, 8, 9)), List.of(new Vec3(10, 11, 12)));
        sent.encode(buf);
        helper.assertTrue(sent.equals(RailBeamEvent.decode(buf)) && !buf.isReadable(), "RailBeamEvent changed on the way");
        helper.succeed();
    }

    /**
     * A body-part library takes the damage of a hit on a limb or a shell off the mob (Anatomy, user 2026-12-25: a Rail-Cannon only
     * broke parts): a slug's reaches the body whole all the same, debuffs included; a bullet's does not, nor a slug's on a mob in one piece.
     */
    @GameTest(template = RANGE, timeoutTicks = 60, batch = "railReachesTheBodyThroughAPart")
    public static void railReachesTheBodyThroughAPart(GameTestHelper helper) {
        PartedZombie parted = PartedZombie.spawn(helper, new BlockPos(12, 2, 6), new Vec3(-1.5, 0, 0));
        LivingEntity whole = LongshotUpgradeTests.husk(helper, 16, 9);
        parted.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        parted.setHealth(1000);
        helper.runAtTickTime(READY, () -> {
            Consumer<LivingHurtEvent> library = event -> {
                // a mod that passes some of a hit on: another hurt inside this one
                if (event.getEntity() == parted && event.getSource().is(dev.bastion.damage.BastionDamageTypes.TURRET_RAIL))
                    dev.bastion.weapon.Hitscan.damage(whole, dev.bastion.damage.BastionDamageTypes.turretShot(helper.getLevel()), 1);
                if (event.getEntity() == parted || event.getEntity() == whole) event.setAmount(0);
            };
            MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.NORMAL, false, LivingHurtEvent.class, library);
            try {
                var rail = dev.bastion.damage.BastionDamageTypes.of(helper.getLevel(), dev.bastion.damage.BastionDamageTypes.TURRET_RAIL);
                var bullet = dev.bastion.damage.BastionDamageTypes.turretShot(helper.getLevel());
                dev.bastion.weapon.Hitscan.damage(parted, bullet, 100);
                helper.assertTrue(near(parted.getHealth(), 1000), "a bullet took " + (1000 - parted.getHealth()));
                dev.bastion.weapon.Hitscan.damage(whole, rail, 100);
                helper.assertTrue(near(whole.getHealth(), 1000), "a slug took " + (1000 - whole.getHealth()) + " off a mob in one piece");
                dev.bastion.weapon.Hitscan.damage(parted, rail, 100);
                helper.assertTrue(near(parted.getHealth(), 900), "a slug took " + (1000 - parted.getHealth()) + ", expected 100");
                Fracture.apply(parted, 0.2f, 100);
                dev.bastion.weapon.Hitscan.damage(parted, rail, 100);
                helper.assertTrue(near(parted.getHealth(), 780), "fractured: " + (900 - parted.getHealth()) + ", expected 120");
            } finally {
                MinecraftForge.EVENT_BUS.unregister(library);
            }
            helper.succeed();
        });
    }
}
