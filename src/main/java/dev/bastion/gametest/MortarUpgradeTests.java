package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.modifier.ModifierEffect;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.registry.BastionWeaponTypes;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretBurn;
import dev.bastion.turret.TurretInventory;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.FirePatches;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponDataLoader;
import dev.bastion.weapon.WeaponState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** The Mortar path (spec 2026-12-24 mortar-upgrades): round fires, and the Hellfire Mortar Mk2's volleys. The Mk3: FirestormTests. */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class MortarUpgradeTests {
    private static final String PIT = "pit";
    private static final BlockPos LARGE = new BlockPos(2, 2, 5);
    private static final FirePatches.Patch FIRE = new FirePatches.Patch(2, 100, 60, 3, true);

    private static WeaponData data(String weapon) {
        return WeaponDataLoader.get(Bastion.id(weapon));
    }

    private static TurretBaseBlockEntity mortar(GameTestHelper helper, Item module, int shells) {
        LargeTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(LARGE), BastionBlocks.LARGE_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(LARGE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(module));
        turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.MORTAR_SHELLS.get(), shells));
        return turret;
    }

    private static int shells(TurretBaseBlockEntity turret) {
        return turret.inventory().getStackInSlot(TurretInventory.AMMO_START).getCount();
    }

    private static LivingEntity sturdy(GameTestHelper helper, EntityType<? extends net.minecraft.world.entity.Mob> type, Vec3 at) {
        LivingEntity mob = helper.spawnWithNoFreeWill(type, at);
        Loaded.await(helper, mob.position());
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.setHealth(1000);
        return mob;
    }

    private static List<Vec3> fires(GameTestHelper helper, Vec3 at, double within) {
        return FirePatches.near(helper.getLevel(), helper.absoluteVec(at), within);
    }

    private static boolean realFire(GameTestHelper helper, int x0, int x1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            if (helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(x, 2, z))).getBlock() instanceof BaseFireBlock) return true;
        }
        return false;
    }

    /** A husk 1.8 blocks from the middle burns; one as far along both ways, in the corner the old square had, does not. */
    @GameTest(template = PIT, timeoutTicks = 60, batch = "patchIsRound")
    public static void patchIsRound(GameTestHelper helper) {
        Vec3 middle = new Vec3(12.5, 2, 6.5);
        LivingEntity in = sturdy(helper, EntityType.HUSK, middle.add(1.8, 0, 0)), corner = sturdy(helper, EntityType.HUSK, middle.add(1.8, 0, 1.8));
        helper.runAtTickTime(3, () -> FirePatches.start(helper.getLevel(), helper.absoluteVec(middle), FIRE, null));
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(TurretBurn.isBurning(in), "the husk inside the round does not burn");
            helper.assertTrue(!TurretBurn.isBurning(corner), "the husk outside the round burns");
            helper.succeed();
        });
    }

    /** Three fires on one spot hurt as much as one. */
    @GameTest(template = PIT, timeoutTicks = 140, batch = "overlappingFiresDoNotStack")
    public static void overlappingFiresDoNotStack(GameTestHelper helper) {
        Vec3 one = new Vec3(8.5, 2, 6.5), three = new Vec3(18.5, 2, 6.5);
        LivingEntity a = sturdy(helper, EntityType.HUSK, one), b = sturdy(helper, EntityType.HUSK, three);
        helper.runAtTickTime(3, () -> {
            FirePatches.start(helper.getLevel(), helper.absoluteVec(one), FIRE, null);
            for (int i = 0; i < 3; i++) FirePatches.start(helper.getLevel(), helper.absoluteVec(three), FIRE, null);
        });
        helper.runAtTickTime(90, () -> {
            float first = 1000 - a.getHealth(), second = 1000 - b.getHealth();
            helper.assertTrue(first > 5 && Math.abs(first - second) < 0.01, "one fire took " + first + ", three " + second);
            helper.succeed();
        });
    }

    /** A storm's trail: the husk burns, the cow beside it does not, and the planks under them stay whole. */
    @GameTest(template = PIT, timeoutTicks = 60, batch = "trailBurnsTargetsOnly")
    public static void trailBurnsTargetsOnly(GameTestHelper helper) {
        for (int x = 10; x <= 15; x++) for (int z = 4; z <= 9; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OAK_PLANKS);
        Vec3 middle = new Vec3(12.5, 2, 6.5);
        LivingEntity husk = sturdy(helper, EntityType.HUSK, middle), cow = sturdy(helper, EntityType.COW, middle.add(0.9, 0, 0));
        helper.runAtTickTime(3, () -> FirePatches.start(helper.getLevel(), helper.absoluteVec(middle), new FirePatches.Patch(1.5f, 100, 60, 4, false), e -> e instanceof Husk));
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(TurretBurn.isBurning(husk), "the target does not burn");
            helper.assertTrue(!TurretBurn.isBurning(cow), "the cow burns");
            helper.assertTrue(!realFire(helper, 10, 15, 4, 9), "the planks caught fire");
            helper.succeed();
        });
    }

    /** Three husks apart: one shell and one fire each. The next volley comes fire_interval after the first shell. */
    @GameTest(template = PIT, timeoutTicks = 400, batch = "mk2SpreadsOverTheCrowd")
    public static void mk2SpreadsOverTheCrowd(GameTestHelper helper) {
        TurretBaseBlockEntity turret = mortar(helper, BastionItems.MORTAR_TURRET_MK2.get(), 6);
        List<Vec3> spots = List.of(new Vec3(15.5, 2, 6.5), new Vec3(18.5, 2, 4.5), new Vec3(18.5, 2, 8.5));
        for (Vec3 spot : spots) sturdy(helper, EntityType.HUSK, spot);
        List<Long> shots = new ArrayList<>();
        int[] left = {6};
        helper.onEachTick(() -> {
            if (shells(turret) < left[0]) shots.add(helper.getTick());
            left[0] = shells(turret);
        });
        helper.succeedWhen(() -> {
            for (Vec3 spot : spots) helper.assertTrue(!fires(helper, spot, 1).isEmpty(), "no fire at " + spot + ", shots " + shots);
            helper.assertTrue(shots.size() >= 4, "shots at " + shots);
            helper.assertTrue(Math.abs(shots.get(1) - shots.get(0) - 5) <= 1 && Math.abs(shots.get(2) - shots.get(1) - 5) <= 1, "a volley's shells at " + shots);
            helper.assertTrue(Math.abs(shots.get(3) - shots.get(0) - 60) <= 2, "the next volley at " + shots);
            turret.inventory().setStackInSlot(TurretInventory.WEAPON, ItemStack.EMPTY);
        });
    }

    /** One husk on its own: one shell on it, the other two beside it. */
    @GameTest(template = PIT, timeoutTicks = 300, batch = "mk2AloneTargetGetsOneDirectHit")
    public static void mk2AloneTargetGetsOneDirectHit(GameTestHelper helper) {
        TurretBaseBlockEntity turret = mortar(helper, BastionItems.MORTAR_TURRET_MK2.get(), 3);
        Vec3 spot = new Vec3(16.5, 2, 6.5);
        sturdy(helper, EntityType.HUSK, spot);
        helper.succeedWhen(() -> {
            helper.assertTrue(fires(helper, spot, 5).size() == 3, "fires " + fires(helper, spot, 5).size() + ", shells left " + shells(turret));
            helper.assertTrue(fires(helper, spot, 1).size() == 1, "on the husk: " + fires(helper, spot, 1).size());
            helper.assertTrue(fires(helper, spot, 3.3).size() == 3, "too far off");
            turret.inventory().setStackInSlot(TurretInventory.WEAPON, ItemStack.EMPTY);
        });
    }

    /** A wall three high between them: the husk behind it, well inside the radius, does not burn, nor do the planks there. */
    @GameTest(template = PIT, timeoutTicks = 60, batch = "fireStopsAtAWall")
    public static void fireStopsAtAWall(GameTestHelper helper) {
        for (int z = 1; z <= 11; z++) for (int y = 2; y <= 4; y++) helper.setBlock(new BlockPos(14, y, z), Blocks.STONE_BRICKS);
        for (int x = 11; x <= 17; x++) if (x != 14) for (int z = 4; z <= 9; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OAK_PLANKS);
        Vec3 middle = new Vec3(12.5, 2, 6.5);
        LivingEntity before = sturdy(helper, EntityType.HUSK, middle.add(0.9, 0, 0)), behind = sturdy(helper, EntityType.HUSK, middle.add(2.9, 0, 0));
        helper.runAtTickTime(3, () -> FirePatches.start(helper.getLevel(), helper.absoluteVec(middle), new FirePatches.Patch(3, 100, 60, 3, true), null));
        helper.runAtTickTime(5, () -> helper.assertTrue(realFire(helper, 11, 13, 4, 9) && !realFire(helper, 15, 17, 4, 9), "planks: before the wall " + realFire(helper, 11, 13, 4, 9) + ", behind " + realFire(helper, 15, 17, 4, 9)));
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(TurretBurn.isBurning(before) && !TurretBurn.isBurning(behind), "before the wall " + TurretBurn.isBurning(before) + ", behind " + TurretBurn.isBurning(behind));
            helper.succeed();
        });
    }

    /** Fed one shell at a time it does not fire faster than a volley each fire_interval. */
    @GameTest(template = PIT, timeoutTicks = 200, batch = "cutVolleyStillReloads")
    public static void cutVolleyStillReloads(GameTestHelper helper) {
        TurretBaseBlockEntity turret = mortar(helper, BastionItems.MORTAR_TURRET_MK2.get(), 1);
        sturdy(helper, EntityType.HUSK, new Vec3(16.5, 2, 6.5));
        List<Long> shots = new ArrayList<>();
        helper.onEachTick(() -> {
            if (shells(turret) > 0) return;
            shots.add(helper.getTick());
            if (shots.size() % 15 == 0) turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.MORTAR_SHELLS.get(), 1)); // 15 ticks without, then one more
        });
        helper.runAtTickTime(150, () -> {
            List<Long> fired = new ArrayList<>();
            for (int i = 0; i < shots.size(); i++) if (i == 0 || shots.get(i) - shots.get(i - 1) > 1) fired.add(shots.get(i));
            helper.assertTrue(fired.size() >= 2 && fired.get(1) - fired.get(0) >= 55, "it fired at " + fired);
            turret.inventory().setStackInSlot(TurretInventory.WEAPON, ItemStack.EMPTY);
            helper.succeed();
        });
    }

    /** Under Overwatch the first shell goes where the player aims; the others look for the filter's targets, never a villager. */
    @GameTest(template = PIT, timeoutTicks = 60, batch = "steeredVolleySparesFriends")
    public static void steeredVolleySparesFriends(GameTestHelper helper) {
        TurretBaseBlockEntity turret = mortar(helper, BastionItems.MORTAR_TURRET_MK2.get(), 0);
        Vec3 aim = new Vec3(14.5, 2, 6.5), friend = new Vec3(18, 2, 6.5), foe = new Vec3(14.5, 2, 10.5);
        sturdy(helper, EntityType.VILLAGER, friend);
        sturdy(helper, EntityType.HUSK, foe);
        helper.runAtTickTime(3, () -> {
            turret.setManual(new dev.bastion.turret.ManualControl(java.util.UUID.randomUUID(), "Tester"));
            WeaponData data = data("mortar_mk2");
            WeaponState state = new WeaponState();
            FireContext shot = new FireContext(helper.getLevel(), turret, turret.pivot(data).add(0, 1.5, 0), new Vec3(0, 1, 0), null,
                    StatSheet.of(data, turret.tier(), ModifierEffect.NONE), state, 1, false, helper.absoluteVec(aim));
            BastionWeaponTypes.MORTAR.get().onFire(shot);
            BastionWeaponTypes.MORTAR.get().onFire(shot);
            List<Vec3> spots = List.copyOf(state.volleySpots);
            turret.setManual(null);
            helper.assertTrue(spots.size() == 2 && spots.get(0).distanceTo(helper.absoluteVec(aim)) < 0.1, "spots " + spots);
            helper.assertTrue(spots.get(1).distanceTo(helper.absoluteVec(foe)) < 0.5, "the second shell went to " + spots.get(1).subtract(helper.absoluteVec(Vec3.ZERO)) + ", not to the husk");
            helper.succeed();
        });
    }

    /** A datapack from before 0.6.6 gives the side of a square: the round is as wide. */
    @GameTest(template = PIT)
    public static void oldFireSizeStillWorks(GameTestHelper helper) {
        com.google.gson.JsonObject json;
        try (java.io.Reader in = new java.io.InputStreamReader(MortarUpgradeTests.class.getResourceAsStream("/data/bastion/turret_weapons/mortar.json"))) {
            json = com.google.gson.JsonParser.parseReader(in).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        json.getAsJsonObject("params").remove("patch_radius");
        json.getAsJsonObject("params").addProperty("patch_size", 3);
        WeaponData old = WeaponData.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json).result().orElseThrow();
        helper.assertTrue("1.5".equals(BastionWeaponTypes.MORTAR.get().abilityArgs(old)[0]), "radius " + BastionWeaponTypes.MORTAR.get().abilityArgs(old)[0]);
        helper.succeed();
    }

    /** The Mk1 only got a round fire; the numbers of the path are the spec's. */
    @GameTest(template = PIT)
    public static void mortarNumbers(GameTestHelper helper) {
        WeaponData one = data("mortar"), two = data("mortar_mk2"), three = data("firestorm");
        helper.assertTrue(one.damage() == 20 && one.param("blast_radius") == 1.5f && one.param("fire_ticks") == 100 && one.param("burn_damage") == 3 && one.param("patch_radius") == 2, "Mk1");
        helper.assertTrue(two.damage() == 28 && two.param("shells") == 3 && two.param("patch_radius") == 3 && two.param("fire_ticks") == 140 && two.param("burn_damage") == 4, "Mk2");
        helper.assertTrue(three.damage() == 50 && three.range() == 56 && three.param("storm_ticks") == 120 && three.param("storm_damage") == 8 && three.ammoPerShot() == 4, "Mk3");
        double reach = three.param("shell_speed") * three.param("shell_speed") / three.param("gravity");
        helper.assertTrue(reach >= 60, "its shell flies " + reach + " blocks, short of its range");
        helper.succeed();
    }
}
