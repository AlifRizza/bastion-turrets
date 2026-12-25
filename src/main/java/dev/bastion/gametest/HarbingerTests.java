package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.projectile.TurretRocketEntity;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionEntities;
import dev.bastion.registry.BastionItems;
import dev.bastion.registry.BastionWeaponTypes;
import dev.bastion.turret.FortressTurretBaseBlock;
import dev.bastion.turret.ManualControl;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponState;
import dev.bastion.weapon.types.HarbingerWeapon;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Harbinger Swarm Array (0.6.7, spec 2026-12-24 railgun-hydra): whom its forty-eight missiles go for, and what becomes of them. */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class HarbingerTests {
    private static final String PIT = "pit", RANGE = "range";
    private static final BlockPos CORE = new BlockPos(3, 2, 6);

    private static TurretBaseBlockEntity swarm(GameTestHelper helper, int missiles) {
        FortressTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(CORE), BastionBlocks.FORTRESS_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(CORE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.HARBINGER_TURRET.get()));
        if (missiles > 0) turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.MISSILES.get(), missiles));
        return turret;
    }

    private static List<TurretRocketEntity> flying(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(TurretRocketEntity.class, new AABB(helper.absolutePos(CORE)).inflate(60), m -> m.getType() == BastionEntities.TURRET_MICRO_MISSILE.get());
    }

    private static Map<Integer, Integer> counts(int[] ids) {
        Map<Integer, Integer> counts = new TreeMap<>();
        for (int id : ids) counts.merge(id, 1, Integer::sum);
        return counts;
    }

    private static List<LivingEntity> husks(GameTestHelper helper, int count) {
        List<LivingEntity> husks = new ArrayList<>();
        for (int i = 0; i < count; i++) husks.add(helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(8 + i % 8, 2, 2 + i / 8)));
        return husks;
    }

    @GameTest(template = RANGE, batch = "swarmSpreads")
    public static void swarmSpreads(GameTestHelper helper) {
        List<LivingEntity> husks = husks(helper, 24);
        Map<Integer, Integer> many = counts(HarbingerWeapon.assign(husks, 48, null, 1)), few = counts(HarbingerWeapon.assign(husks.subList(0, 5), 48, null, 1));
        helper.assertTrue(many.size() == 24 && many.values().stream().allMatch(n -> n == 2), "24 targets: " + many);
        helper.assertTrue(few.size() == 5 && few.values().stream().allMatch(n -> n == 9 || n == 10), "5 targets: " + few);
        LivingEntity giant = husks.get(0);
        helper.assertTrue(counts(HarbingerWeapon.assign(List.of(giant), 48, giant, 1)).equals(Map.of(giant.getId(), 48)), "a lone giant");
        Map<Integer, Integer> crowd = counts(HarbingerWeapon.assign(husks.subList(0, 11), 48, giant, 1)), full = counts(HarbingerWeapon.assign(husks, 48, giant, 1));
        helper.assertTrue(crowd.size() == 11 && crowd.get(giant.getId()) == 28, "a giant among ten: " + crowd);
        helper.assertTrue(full.size() == 24 && full.get(giant.getId()) == 24, "a giant among 23: " + full);
        helper.succeed();
    }

    /** Fifteen missiles are not enough; one more and all forty-eight leave, at a husk no giant hides behind. */
    @GameTest(template = PIT, timeoutTicks = 260, batch = "swarmLaunchesFortyEight")
    public static void swarmLaunchesFortyEight(GameTestHelper helper) {
        TurretBaseBlockEntity turret = swarm(helper, 15);
        LivingEntity husk = LongshotUpgradeTests.husk(helper, 20, 6.5);
        Set<Integer> seen = new HashSet<>();
        double[] top = {0};
        helper.onEachTick(() -> flying(helper).forEach(m -> {
            seen.add(m.getId());
            top[0] = Math.max(top[0], m.getY() - helper.absoluteVec(Vec3.ZERO).y);
        }));
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(seen.isEmpty(), "it fired with 15 missiles");
            turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.MISSILES.get(), 17));
        });
        helper.runAtTickTime(230, () -> {
            helper.assertTrue(seen.size() == 48, seen.size() + " missiles");
            helper.assertTrue(turret.inventory().getStackInSlot(TurretInventory.AMMO_START).getCount() == 1, "missiles left " + turret.inventory().getStackInSlot(TurretInventory.AMMO_START));
            helper.assertTrue(top[0] > 17, "they climbed only to " + top[0]);
            helper.assertTrue(1000 - husk.getHealth() > 350 && flying(helper).isEmpty(), "the husk lost " + (1000 - husk.getHealth()) + " (the pit is narrow), still flying " + flying(helper).size());
            helper.succeed();
        });
    }

    /** Their target goes when all are in the air: the late husk gets them. With nobody left they soon burst. */
    @GameTest(template = PIT, timeoutTicks = 300, batch = "swarmTurnsToTheLiving")
    public static void swarmTurnsToTheLiving(GameTestHelper helper) {
        TurretBaseBlockEntity turret = swarm(helper, 16);
        LivingEntity first = LongshotUpgradeTests.husk(helper, 22, 3);
        LivingEntity[] late = {null};
        long[] gone = {-1};
        helper.onEachTick(() -> {
            if (gone[0] < 0 && turret.weaponState().reloadTimer > 0 && turret.weaponState().swarm == null) {
                first.discard();
                late[0] = LongshotUpgradeTests.husk(helper, 14, 10);
                gone[0] = helper.getTick();
            }
            if (gone[0] >= 0 && helper.getTick() == gone[0] + 100) {
                helper.assertTrue(1000 - late[0].getHealth() > 300, "the late husk lost " + (1000 - late[0].getHealth()));
                helper.assertTrue(flying(helper).isEmpty(), flying(helper).size() + " still flying");
                helper.succeed();
            }
        });
    }

    /** It stands square on its base and never turns, whatever stood there before; its volley leaves all the same. */
    @GameTest(template = PIT, timeoutTicks = 200, batch = "swarmTurretStandsStill")
    public static void swarmTurretStandsStill(GameTestHelper helper) {
        TurretBaseBlockEntity turret = swarm(helper, 16);
        turret.holdAim(37, 0);
        LongshotUpgradeTests.husk(helper, 20, 11);
        boolean[] fired = {false};
        helper.onEachTick(() -> {
            if (helper.getTick() > 2) helper.assertTrue(turret.yaw() == 0, "it turned to " + turret.yaw());
            fired[0] |= turret.weaponState().swarm != null;
        });
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(fired[0], "it never fired");
            helper.succeed();
        });
    }

    /** A missile with nobody to hunt for fifteen ticks, then a husk: it still has the fuel to get there. */
    @GameTest(template = PIT, timeoutTicks = 200, batch = "swarmKeepsItsFuel")
    public static void swarmKeepsItsFuel(GameTestHelper helper) {
        LivingEntity[] late = {null};
        helper.runAtTickTime(5, () -> {
            Vec3 at = helper.absoluteVec(new Vec3(4, 10, 6.5));
            TurretRocketEntity missile = new TurretRocketEntity(BastionEntities.TURRET_MICRO_MISSILE.get(), helper.getLevel(), helper.absolutePos(CORE), 8, 6, 2, 0, 120) // no turret there: it hunts hostiles
                    .homing(null, 17, 0.5f, 0.05f, 0).retargetRange(24).swarm(at.y, 0.1f, 0);
            missile.setPos(at);
            missile.launch(new Vec3(0.4, 0, 0));
            helper.getLevel().addFreshEntity(missile);
        });
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(flying(helper).size() == 1, "it is gone already");
            late[0] = LongshotUpgradeTests.husk(helper, 20, 6.5);
        });
        helper.runAtTickTime(90, () -> {
            helper.assertTrue(late[0].getHealth() < 1000, "it never got to the husk, still flying " + flying(helper).size());
            helper.succeed();
        });
    }

    /** Someone takes control in the middle of a volley: the rest would hunt by the controller's rule, villagers too. It ends there. */
    @GameTest(template = PIT, timeoutTicks = 300, batch = "swarmEndsWhenSomeoneTakesOver")
    public static void swarmEndsWhenSomeoneTakesOver(GameTestHelper helper) {
        TurretBaseBlockEntity turret = swarm(helper, 16);
        LongshotUpgradeTests.husk(helper, 22, 6);
        helper.onEachTick(() -> {
            if (turret.weaponState().swarm == null || turret.weaponState().swarmFired < 8) return;
            turret.setManual(new ManualControl(UUID.randomUUID(), "Tester"));
            boolean ended = turret.weaponState().swarm == null;
            turret.setManual(null);
            helper.assertTrue(ended, "the volley goes on under the controller");
            helper.succeed();
        });
    }

    /** Any climb and min_room the config allows leave it able to fire under the open sky. */
    @GameTest(template = PIT, batch = "swarmFiresWithAnyRoomSettings")
    public static void swarmFiresWithAnyRoomSettings(GameTestHelper helper) {
        helper.runAtTickTime(10, () -> {
            TurretBaseBlockEntity turret = swarm(helper, 0);
            LivingEntity husk = LongshotUpgradeTests.husk(helper, 16, 6.5);
            for (Map<String, Double> set : List.of(Map.of("climb", 14.0), Map.of("climb", 1.0), Map.of("climb", 0.0), Map.of("min_room", 0.0))) {
                StatSheet stats = StatSheet.of(turret.inventory().weaponData().withOverrides(set), turret.tier(), turret.inventory().modifierEffect());
                helper.assertTrue(BastionWeaponTypes.HARBINGER.get().sight(turret, husk, stats) != null, "it sees nothing with " + set);
            }
            helper.succeed();
        });
    }

    @GameTest(template = PIT, timeoutTicks = 300, batch = "swarmEndsWithoutTargets")
    public static void swarmEndsWithoutTargets(GameTestHelper helper) {
        TurretBaseBlockEntity turret = swarm(helper, 16);
        LivingEntity only = LongshotUpgradeTests.husk(helper, 22, 6);
        long[] gone = {-1};
        helper.onEachTick(() -> {
            if (gone[0] < 0 && turret.weaponState().reloadTimer > 0 && turret.weaponState().swarm == null) {
                only.discard();
                gone[0] = helper.getTick();
            }
            if (gone[0] >= 0 && helper.getTick() == gone[0] + 70) {
                helper.assertTrue(flying(helper).isEmpty(), flying(helper).size() + " still flying");
                helper.succeed();
            }
        });
    }

    /** The tower ends 3.3 blocks over the floor of its block: a ceiling 4.7 above it is too low, one 5.7 above it lets them climb 3.7. */
    @GameTest(template = PIT, timeoutTicks = 400, batch = "swarmNeedsRoom")
    public static void swarmNeedsRoom(GameTestHelper helper) {
        for (int x = 0; x < 26; x++) for (int z = 0; z < 13; z++) helper.setBlock(new BlockPos(x, 10, z), Blocks.STONE);
        swarm(helper, 32);
        LivingEntity husk = LongshotUpgradeTests.husk(helper, 20, 6.5);
        double[] top = {0};
        helper.onEachTick(() -> flying(helper).forEach(m -> top[0] = Math.max(top[0], m.getY() - helper.absoluteVec(Vec3.ZERO).y)));
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(top[0] == 0, "it fired under a ceiling too low");
            for (int x = 0; x < 26; x++) for (int z = 0; z < 13; z++) {
                helper.setBlock(new BlockPos(x, 11, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 10, z), Blocks.AIR);
            }
        });
        helper.runAtTickTime(220, () -> {
            helper.assertTrue(1000 - husk.getHealth() > 400, "under the higher ceiling the husk lost " + (1000 - husk.getHealth()) + ", top " + top[0]);
            helper.succeed();
        });
    }

    /** A wall taller than the tower, a flyer over it: both the husk behind the wall (a giant: it gets 46 of them) and the phantom are hit, the villager beside the husk is not. */
    @GameTest(template = PIT, timeoutTicks = 300, batch = "swarmGoesOverWalls")
    public static void swarmGoesOverWalls(GameTestHelper helper) {
        for (int y = 2; y <= 8; y++) for (int z = 0; z < 13; z++) helper.setBlock(new BlockPos(12, y, z), Blocks.STONE);
        swarm(helper, 16);
        LivingEntity husk = LongshotUpgradeTests.husk(helper, 21, 4), phantom = helper.spawnWithNoFreeWill(EntityType.PHANTOM, new Vec3(18, 14, 9));
        ((net.minecraft.world.entity.Mob) phantom).setNoAi(true); // without goals it still flies off to the world's middle
        Loaded.await(helper, phantom.position()); // else the only volley may leave before the turret can see it
        LivingEntity villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(21, 2, 5.2));
        helper.runAtTickTime(200, () -> {
            helper.assertTrue(husk.getHealth() < 1000 && phantom.getHealth() < phantom.getMaxHealth(), "husk " + husk.getHealth() + ", phantom " + phantom.getHealth());
            helper.assertTrue(villager.isAlive() && villager.getHealth() == villager.getMaxHealth(), "the villager was hurt");
            helper.succeed();
        });
    }

    @GameTest(template = PIT, timeoutTicks = 300, batch = "swarmOutlivesItsTurret")
    public static void swarmOutlivesItsTurret(GameTestHelper helper) {
        TurretBaseBlockEntity turret = swarm(helper, 16);
        LivingEntity husk = LongshotUpgradeTests.husk(helper, 22, 6);
        boolean[] gone = {false};
        helper.onEachTick(() -> {
            if (!gone[0] && turret.weaponState().swarmFired >= 24) {
                helper.setBlock(CORE, Blocks.AIR);
                gone[0] = true;
            }
        });
        helper.runAtTickTime(200, () -> {
            helper.assertTrue(gone[0] && 1000 - husk.getHealth() > 150 && flying(helper).isEmpty(), "gone " + gone[0] + ", husk " + husk.getHealth() + ", flying " + flying(helper).size());
            helper.succeed();
        });
    }

    /** Under open sky, no walls beside them: hardly one of the forty-eight misses a lone husk 20 blocks off. */
    @GameTest(template = PIT, timeoutTicks = 300, batch = "swarmHitsInTheOpen")
    public static void swarmHitsInTheOpen(GameTestHelper helper) {
        int floor = 230 - helper.absolutePos(BlockPos.ZERO).getY();
        BlockPos core = new BlockPos(4, floor + 1, 13);
        AABB area = new AABB(helper.absolutePos(core)).inflate(60);
        helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, area).forEach(net.minecraft.world.entity.Entity::discard);
        for (int x = 0; x < 26; x++) for (int z = 0; z < 26; z++) {
            for (int y = 1; y < 12; y++) helper.setBlock(new BlockPos(x, floor + y, z), Blocks.AIR);
            helper.setBlock(new BlockPos(x, floor, z), Blocks.STONE);
        }
        FortressTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(core), BastionBlocks.FORTRESS_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(core);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.HARBINGER_TURRET.get()));
        turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.MISSILES.get(), 16));
        LivingEntity husk = LongshotUpgradeTests.husk(helper, 24, 13.5);
        husk.moveTo(helper.absoluteVec(new Vec3(24, floor + 1, 13.5)));
        helper.runAtTickTime(220, () -> {
            float lost = 1000 - husk.getHealth();
            husk.discard();
            helper.getLevel().destroyBlock(helper.absolutePos(core), false);
            helper.assertTrue(lost > 500, "the husk lost " + lost);
            helper.succeed();
        });
    }

    @GameTest(template = PIT, batch = "sixteenLocksThreeEach")
    public static void sixteenLocksThreeEach(GameTestHelper helper) {
        TurretBaseBlockEntity turret = swarm(helper, 0);
        HarbingerWeapon type = (HarbingerWeapon) BastionWeaponTypes.HARBINGER.get();
        StatSheet stats = StatSheet.of(turret.inventory().weaponData(), turret.tier(), turret.inventory().modifierEffect());
        WeaponState state = new WeaponState();
        helper.assertTrue(type.manualLocks(stats, state) == 16 && type.manualSalvoReady(stats, state), "locks " + type.manualLocks(stats, state));
        ManualControl control = new ManualControl(UUID.randomUUID(), "Tester");
        turret.setManual(control);
        for (int i = 0; i < 16; i++) control.addLock(100 + i);
        type.onFire(new FireContext(helper.getLevel(), turret, Vec3.ZERO, new Vec3(0, 1, 0), null, stats, state, 1, false, Vec3.ZERO));
        Map<Integer, Integer> counts = counts(state.swarm);
        helper.assertTrue(counts.size() == 16 && counts.values().stream().allMatch(n -> n == 3), "locks got " + counts);
        helper.assertTrue(!type.manualSalvoReady(stats, state), "ready again in the middle of the volley");
        turret.setManual(null);
        helper.succeed();
    }

    /** Forty-eight different cells, none inside another. */
    @GameTest(template = RANGE, batch = "swarmCellsDoNotOverlap")
    public static void swarmCellsDoNotOverlap(GameTestHelper helper) {
        for (int a = 0; a < HarbingerWeapon.CELLS; a++) for (int b = 0; b < a; b++) {
            helper.assertTrue(HarbingerWeapon.cellPx(a).distanceTo(HarbingerWeapon.cellPx(b)) > 4, "cells " + a + " and " + b + " overlap");
        }
        helper.succeed();
    }
}
