package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.network.StunSync;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.research.ResearchTree;
import dev.bastion.turret.BaseKind;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.turret.TurretStun;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Turret upgrades, fifth batch (0.6.1, spec 2026-12-13 "jalur Tesla Coil"): the shared stun (Static Shock; bosses never,
 * no stacking, a second of immunity after) and the Tesla Coil Mk2 (20 blocks, 8 bolts, at most 3 a target, stuns).
 */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class TeslaUpgradeTests {
    private static final String ARENA = "arena", RANGE = "range";
    private static final BlockPos LARGE = new BlockPos(2, 2, 5);
    private static final int CAPACITY = 60000, MK2_PER_SHOT = 4800;

    static TurretBaseBlockEntity coil(GameTestHelper helper, Item weapon) {
        LargeTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(LARGE), BastionBlocks.LARGE_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(LARGE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
        IEnergyStorage energy = helper.getBlockEntity(LARGE.east()).getCapability(ForgeCapabilities.ENERGY, Direction.UP).orElseThrow(IllegalStateException::new);
        while (energy.receiveEnergy(Integer.MAX_VALUE, false) > 0) ;
        return turret;
    }

    static LivingEntity husk(GameTestHelper helper, BlockPos pos) {
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, pos);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        husk.setHealth(1000);
        return husk;
    }

    private static double moved(Vec3 from, LivingEntity entity) {
        return Math.hypot(entity.getX() - from.x, entity.getZ() - from.z);
    }

    // --- Mk2 ------------------------------------------------------------------------------------

    /** 17.5 blocks from the coil: inside the Mk2's 20, outside the Mk1's 16 (teslaMk1StopsAtSixteen). */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "teslaMk2ReachesTwentyBlocks")
    public static void teslaMk2ReachesTwentyBlocks(GameTestHelper helper) {
        TurretBaseBlockEntity turret = coil(helper, BastionItems.TESLA_TURRET_MK2.get());
        LivingEntity target = husk(helper, new BlockPos(20, 2, 6));
        List<Float> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = GunUpgradeTests.listen(target, hurts);
        helper.succeedWhen(() -> {
            helper.assertTrue(!hurts.isEmpty(), "the Mk2 never struck a husk 17.5 blocks away, state " + turret.state());
            for (float amount : hurts) helper.assertTrue(Math.abs(amount - 10f) < 1e-4, "a bolt of " + amount + ", expected 10");
            MinecraftForge.EVENT_BUS.unregister(listener);
            GunUpgradeTests.disarm(turret);
        });
    }

    @GameTest(template = RANGE, timeoutTicks = 120, batch = "teslaMk1StopsAtSixteen")
    public static void teslaMk1StopsAtSixteen(GameTestHelper helper) {
        TurretBaseBlockEntity turret = coil(helper, BastionItems.TESLA_TURRET.get());
        LivingEntity target = husk(helper, new BlockPos(20, 2, 6));
        helper.runAtTickTime(100, () -> {
            GunUpgradeTests.disarm(turret);
            helper.assertTrue(target.getHealth() == target.getMaxHealth(), "the Mk1 struck a husk 17.5 blocks away");
            helper.succeed();
        });
    }

    /** One discharge over four husks: all 8 bolts, none takes more than 3. */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "teslaMk2ThrowsEightBolts")
    public static void teslaMk2ThrowsEightBolts(GameTestHelper helper) {
        TurretBaseBlockEntity turret = coil(helper, BastionItems.TESLA_TURRET_MK2.get());
        List<List<Float>> hurts = new ArrayList<>();
        List<Consumer<LivingHurtEvent>> listeners = new ArrayList<>();
        for (BlockPos pos : List.of(new BlockPos(10, 2, 2), new BlockPos(11, 2, 6), new BlockPos(10, 2, 10), new BlockPos(14, 2, 6))) {
            List<Float> list = new ArrayList<>();
            hurts.add(list);
            listeners.add(GunUpgradeTests.listen(husk(helper, pos), list));
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(turret.energy() == CAPACITY - MK2_PER_SHOT, "expected one discharge of 4800, energy " + turret.energy());
            int total = hurts.stream().mapToInt(List::size).sum();
            helper.assertTrue(total == 8, "expected 8 bolts in one discharge, got " + total + " " + hurts.stream().map(List::size).toList());
            helper.assertTrue(hurts.stream().allMatch(h -> h.size() <= 3), "a husk took more than 3 bolts: " + hurts.stream().map(List::size).toList());
            listeners.forEach(MinecraftForge.EVENT_BUS::unregister);
            GunUpgradeTests.disarm(turret);
        });
    }

    /** A lone target takes bolts_per_target (3), not all eight. */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "teslaMk2LoneTargetTakesThree")
    public static void teslaMk2LoneTargetTakesThree(GameTestHelper helper) {
        TurretBaseBlockEntity turret = coil(helper, BastionItems.TESLA_TURRET_MK2.get());
        List<Float> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = GunUpgradeTests.listen(husk(helper, new BlockPos(11, 2, 6)), hurts);
        helper.succeedWhen(() -> {
            helper.assertTrue(turret.energy() == CAPACITY - MK2_PER_SHOT, "expected one discharge, energy " + turret.energy());
            helper.assertTrue(hurts.size() == 3, "expected 3 bolts on a lone husk, got " + hurts.size());
            MinecraftForge.EVENT_BUS.unregister(listener);
            GunUpgradeTests.disarm(turret);
        });
    }

    @GameTest(template = RANGE, timeoutTicks = 200, batch = "teslaMk2StunsWhatItHits")
    public static void teslaMk2StunsWhatItHits(GameTestHelper helper) {
        TurretBaseBlockEntity turret = coil(helper, BastionItems.TESLA_TURRET_MK2.get());
        LivingEntity target = husk(helper, new BlockPos(11, 2, 6));
        helper.succeedWhen(() -> {
            helper.assertTrue(target.getHealth() < target.getMaxHealth(), "not struck yet");
            helper.assertTrue(TurretStun.isStunned(target) || TurretStun.immune(target), "a struck husk was never stunned");
            GunUpgradeTests.disarm(turret);
        });
    }

    @GameTest(template = RANGE, timeoutTicks = 200, batch = "teslaMk1DoesNotStun")
    public static void teslaMk1DoesNotStun(GameTestHelper helper) {
        TurretBaseBlockEntity turret = coil(helper, BastionItems.TESLA_TURRET.get());
        LivingEntity target = husk(helper, new BlockPos(11, 2, 6));
        helper.succeedWhen(() -> {
            helper.assertTrue(target.getHealth() < target.getMaxHealth(), "not struck yet");
            helper.assertTrue(!TurretStun.isStunned(target) && !TurretStun.immune(target), "the Mk1 stunned the husk");
            GunUpgradeTests.disarm(turret);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 300, batch = "moduleWorkstationMakesTeslaMk2")
    public static void moduleWorkstationMakesTeslaMk2(GameTestHelper helper) {
        UpgradeTests.stationMakes(helper, BastionBlocks.MODULE_WORKSTATION, "tesla_turret_mk2",
                List.of(new ItemStack(BastionItems.TESLA_TURRET.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK2.get())),
                BastionItems.TESLA_TURRET_MK2.get());
    }

    @GameTest(template = ARENA, batch = "teslaMk2NeedsTheCoreResearchAndSharesTheMk1Model")
    public static void teslaMk2NeedsTheCoreResearchAndSharesTheMk1Model(GameTestHelper helper) {
        var mk1 = BastionItems.TESLA_TURRET.get();
        var mk2 = BastionItems.TESLA_TURRET_MK2.get();
        helper.assertTrue(ResearchTree.unlocking(mk2).stream().anyMatch(n -> n.id().equals("augment_core_mk2")), "Tesla Mk2 is not opened by the Mk2 core");
        helper.assertTrue(mk2.modelName().equals("tesla_turret") && mk2.mk2() && mk2.kind() == BaseKind.LARGE && mk2.floorOnly(),
                "Tesla Mk2 model " + mk2.modelName() + ", kind " + mk2.kind());
        helper.assertTrue(!mk1.mk2() && mk1.modelName().equals("tesla_turret"), "Tesla Mk1 model " + mk1.modelName());
        helper.assertTrue(BastionItems.upgrades(mk1).get(0) == mk2, "Tesla upgrades: " + BastionItems.upgrades(mk1));
        helper.succeed();
    }

    /** Bolts, most a target, stun seconds: the ability line's numbers follow the config. */
    @GameTest(template = ARENA, batch = "teslaAbilityNamesItsNumbers")
    public static void teslaAbilityNamesItsNumbers(GameTestHelper helper) {
        var type = new dev.bastion.weapon.types.TeslaWeapon();
        Object[] mk1 = type.abilityArgs(dev.bastion.weapon.WeaponDataLoader.get(Bastion.id("tesla")));
        Object[] mk2 = type.abilityArgs(dev.bastion.weapon.WeaponDataLoader.get(Bastion.id("tesla_mk2")));
        helper.assertTrue(java.util.Arrays.equals(mk1, new Object[]{"5", "2", "0"}) && java.util.Arrays.equals(mk2, new Object[]{"8", "3", "0.3"}),
                "ability args " + java.util.Arrays.toString(mk1) + " / " + java.util.Arrays.toString(mk2));
        helper.succeed();
    }

    // --- the stun -------------------------------------------------------------------------------

    /** A stunned zombie stays put although something keeps sending it somewhere, and has no target. */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "stunHoldsAZombieInPlace")
    public static void stunHoldsAZombieInPlace(GameTestHelper helper) {
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(3, 2, 3));
        Vec3[] at = new Vec3[1];
        Vec3 far = helper.absoluteVec(new Vec3(12, 2, 12));
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(TurretStun.stun(zombie, 40), "the stun did not take");
            at[0] = zombie.position();
        });
        helper.onEachTick(() -> {
            if (at[0] != null && TurretStun.isStunned(zombie)) zombie.getNavigation().moveTo(far.x, far.y, far.z, 1.0);
        });
        helper.runAtTickTime(56, () -> {
            helper.assertTrue(TurretStun.isStunned(zombie), "the stun ran out early");
            helper.assertTrue(moved(at[0], zombie) < 0.15, "a stunned zombie walked " + moved(at[0], zombie) + " blocks");
            helper.assertTrue(zombie.getTarget() == null, "a stunned zombie holds a target");
            zombie.discard();
            helper.succeed();
        });
    }

    /** A stunned mob's own blows land nowhere. */
    @GameTest(template = ARENA, batch = "stunnedMobsDoNotAttack")
    public static void stunnedMobsDoNotAttack(GameTestHelper helper) {
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 2, 3));
        LivingEntity villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(4, 2, 3));
        TurretStun.stun(zombie, 40);
        zombie.doHurtTarget(villager);
        helper.assertTrue(villager.getHealth() == villager.getMaxHealth(), "a stunned zombie hurt the villager");
        helper.succeed();
    }

    /** A creeper about to blow at its target lets its fuse fall back while stunned. */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "stunnedCreeperDoesNotBlow")
    public static void stunnedCreeperDoesNotBlow(GameTestHelper helper) {
        Creeper creeper = helper.spawn(EntityType.CREEPER, new BlockPos(3, 2, 3));
        LivingEntity villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(4, 2, 3));
        creeper.setTarget(villager);
        helper.runAtTickTime(2, () -> TurretStun.stun(creeper, 60));
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(creeper.isAlive() && villager.isAlive(), "the stunned creeper blew up");
            helper.assertTrue(creeper.getSwelling(1) < 0.5f, "the fuse kept burning: " + creeper.getSwelling(1));
            creeper.discard();
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = "bossesAreNeverStunned")
    public static void bossesAreNeverStunned(GameTestHelper helper) {
        LivingEntity wither = helper.spawnWithNoFreeWill(EntityType.WITHER, new BlockPos(4, 2, 4));
        helper.assertTrue(!TurretStun.stun(wither, 6) && !TurretStun.isStunned(wither), "the Wither was stunned");
        wither.discard();
        helper.succeed();
    }

    /** No stacking while stunned, then immune for stunImmunityTicks (20): a stun from anything is ignored. */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "stunImmunityCoversEverySource")
    public static void stunImmunityCoversEverySource(GameTestHelper helper) {
        LivingEntity zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 2, 3));
        helper.assertTrue(TurretStun.stun(zombie, 6), "the first stun did not take");
        helper.assertTrue(!TurretStun.stun(zombie, 40), "a stun on a stunned mob took");
        long start = helper.getTick();
        long[] freed = {-1}, unlocked = {-1};
        helper.onEachTick(() -> {
            long t = helper.getTick() - start;
            if (freed[0] < 0 && !TurretStun.isStunned(zombie)) {
                freed[0] = t;
                helper.assertTrue(TurretStun.immune(zombie) && !TurretStun.stun(zombie, 6), "no immunity right after the stun");
            } else if (freed[0] >= 0 && unlocked[0] < 0 && !TurretStun.immune(zombie)) {
                unlocked[0] = t;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(unlocked[0] >= 0, "still immune");
            helper.assertTrue(freed[0] >= 5 && freed[0] <= 8, "stunned for " + freed[0] + " ticks, expected about 6 (a 40-tick stun stacked?)");
            long immune = unlocked[0] - freed[0];
            helper.assertTrue(immune >= 18 && immune <= 22, "immune for " + immune + " ticks, expected about 20");
            helper.assertTrue(TurretStun.stun(zombie, 6), "a stun after the immunity did not take");
        });
    }

    @GameTest(template = ARENA, batch = "stunSyncSurvivesTheWire")
    public static void stunSyncSurvivesTheWire(GameTestHelper helper) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        new StunSync(1234, 6, 0x86A8FF).encode(buf);
        StunSync back = StunSync.decode(buf);
        helper.assertTrue(back.entityId() == 1234 && back.ticks() == 6 && back.color() == 0x86A8FF, "decoded " + back);
        helper.succeed();
    }
}
