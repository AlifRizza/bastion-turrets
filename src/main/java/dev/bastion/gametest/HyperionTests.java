package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.network.MeltdownBurst;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.BaseKind;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.Superheat;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.turret.TurretState;
import dev.bastion.weapon.Meltdown;
import dev.bastion.weapon.WeaponDataLoader;
import dev.bastion.weapon.types.HyperionArrayWeapon;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** The Hyperion Plasma Array and its Plasma Meltdown (spec 2026-12-23 "jalur Plasma Repeater", 6.3). */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class HyperionTests {
    private static final String ARENA = "arena", RANGE = "range";
    private static final BlockPos BASE = new BlockPos(2, 2, 4);
    private static final Predicate<Entity> HUSKS = e -> e instanceof Husk && e.isAlive();
    private static final Meltdown.Rule RULE = new Meltdown.Rule(8, 2.5, 4, 3, 2, 3, 40, 8, 0x3DFF6E);

    private static void check(GameTestHelper helper, LivingEntity mob, Meltdown.Rule rule) {
        Meltdown.check(mob, rule, HUSKS, BastionDamageTypes.of(helper.getLevel(), BastionDamageTypes.TURRET_PLASMA));
    }

    private static LivingEntity tank(GameTestHelper helper, double x, double z) {
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(x, 2, z));
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        husk.getAttribute(Attributes.ARMOR).setBaseValue(0);
        husk.setHealth(1000);
        return husk;
    }

    private static TurretBaseBlockEntity hyperion(GameTestHelper helper) {
        LargeTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(BASE), BastionBlocks.LARGE_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(BASE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.HYPERION_ARRAY_TURRET.get()));
        turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.CREATIVE_AMMO.get()));
        return turret;
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 0.01;
    }

    @GameTest(template = ARENA, batch = "hyperionNeedsTheLargeBase")
    public static void hyperionNeedsTheLargeBase(GameTestHelper helper) {
        UpgradeTests.needsTheLargeBase(helper, BastionItems.HYPERION_ARRAY_TURRET.get(), BastionItems.PLASMA_REPEATER_TURRET_MK2.get());
        helper.assertTrue(BastionItems.upgrades(BastionItems.PLASMA_REPEATER_TURRET.get()).equals(
                List.of(BastionItems.PLASMA_REPEATER_TURRET_MK2.get(), BastionItems.HYPERION_ARRAY_TURRET.get())), "the Repeater's upgrades");
        helper.assertTrue(BastionItems.HYPERION_ARRAY_TURRET.get().kind() == BaseKind.LARGE, "kind");
        helper.succeed();
    }

    /** One burst, 4 ticks after the eighth stack, for 8 (and the 40 % of being molten) on the mob itself; however often it is checked. */
    @GameTest(template = RANGE, timeoutTicks = 80, batch = "eightStacksMeltDownOnce")
    public static void eightStacksMeltDownOnce(GameTestHelper helper) {
        LivingEntity husk = tank(helper, 6.5, 5.5);
        List<Float> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = GunUpgradeTests.listen(husk, hurts);
        long[] at = {0, -1};
        helper.runAtTickTime(2, () -> {
            Superheat.add(husk, 7, 8, true);
            check(helper, husk, RULE);
            helper.assertTrue(Meltdown.pending(helper.getLevel(), husk) == 0, "7 stacks set it off");
            Superheat.add(husk, 1, 8, true);
            check(helper, husk, RULE);
            check(helper, husk, RULE);
            at[0] = helper.getTick();
        });
        helper.onEachTick(() -> {
            if (at[1] < 0 && Superheat.molten(husk)) at[1] = helper.getTick();
        });
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(at[1] > 0 && Math.abs(at[1] - at[0] - 4) <= 1, "stacked at " + at[0] + ", molten at " + at[1]);
            helper.assertTrue(hurts.size() == 1 && near(hurts.get(0), 11.2), "hurt for " + hurts);
            helper.assertTrue(Superheat.stacks(husk) == 0, "kept " + Superheat.stacks(husk) + " stacks");
            MinecraftForge.EVENT_BUS.unregister(listener);
            helper.succeed();
        });
    }

    /** Everyone in 2.5 blocks takes 8; the two nearest get 3 stacks; not the cow, not the husk 4 blocks off. */
    @GameTest(template = RANGE, timeoutTicks = 80, batch = "meltdownHurtsAllAndInfectsTheTwoNearest")
    public static void meltdownHurtsAllAndInfectsTheTwoNearest(GameTestHelper helper) {
        LivingEntity mid = tank(helper, 6.5, 5.5), first = tank(helper, 7.7, 5.5), second = tank(helper, 6.5, 7.1), third = tank(helper, 4.5, 5.5), far = tank(helper, 10.5, 5.5);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(6.5, 2, 4));
        List<String> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = event -> {
            if (event.getEntity() == first || event.getEntity() == second || event.getEntity() == third) hurts.add(event.getSource().getMsgId() + " " + event.getAmount() + " @" + helper.getTick());
        };
        MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, false, LivingHurtEvent.class, listener);
        helper.runAtTickTime(5, () -> { // not at once: mobs can be out of sight for their first ticks in a fresh chunk
            Superheat.add(mid, 8, 8, true);
            check(helper, mid, RULE);
        });
        helper.runAtTickTime(17, () -> {
            MinecraftForge.EVENT_BUS.unregister(listener);
            for (LivingEntity e : List.of(first, second, third)) helper.assertTrue(near(e.getMaxHealth() - e.getHealth(), 8), "a neighbour lost " + (e.getMaxHealth() - e.getHealth()) + ": " + hurts);
            helper.assertTrue(Superheat.stacks(first) == 3 && Superheat.stacks(second) == 3 && Superheat.stacks(third) == 0,
                    "stacks " + Superheat.stacks(first) + ", " + Superheat.stacks(second) + ", " + Superheat.stacks(third));
            helper.assertTrue(far.getHealth() == 1000 && Superheat.stacks(far) == 0, "it reached 4 blocks");
            helper.assertTrue(cow.getHealth() == cow.getMaxHealth() && Superheat.stacks(cow) == 0, "the cow was hurt or heated");
            helper.succeed();
        });
    }

    /** A mob that dies with 3 stacks bursts where it stood; with 2 it does not. */
    @GameTest(template = RANGE, timeoutTicks = 80, batch = "dyingWithThreeStacksBursts")
    public static void dyingWithThreeStacksBursts(GameTestHelper helper) {
        LivingEntity two = tank(helper, 3.5, 3.5), byTwo = tank(helper, 5.2, 3.5), three = tank(helper, 10.5, 3.5), byThree = tank(helper, 12.2, 3.5);
        Superheat.add(two, 2, 8, true);
        Superheat.add(three, 3, 8, true);
        helper.runAtTickTime(5, () -> {
            for (LivingEntity e : List.of(two, three)) {
                e.setHealth(1);
                e.hurt(helper.getLevel().damageSources().generic(), 100);
                check(helper, e, RULE);
            }
        });
        helper.runAtTickTime(17, () -> {
            helper.assertTrue(byTwo.getHealth() == 1000, "a mob dying with 2 stacks burst");
            helper.assertTrue(near(byThree.getHealth(), 992) && Superheat.stacks(byThree) == 3, "a mob dying with 3 stacks did not: neighbour at " + byThree.getHealth());
            helper.succeed();
        });
    }

    /** The third ball kills an ordinary husk: its stack counts, so it bursts and heats the one beside it by 3 at once. */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "hyperionBurstsOrdinaryMobs")
    public static void hyperionBurstsOrdinaryMobs(GameTestHelper helper) {
        TurretBaseBlockEntity turret = hyperion(helper);
        LivingEntity plain = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(9, 2, 5)), beside = tank(helper, 11.5, 5.5);
        int[] last = {0}, jump = {0};
        helper.onEachTick(() -> {
            int now = Superheat.stacks(beside);
            jump[0] = Math.max(jump[0], now - last[0]);
            last[0] = now;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(jump[0] >= 3, "no burst reached the neighbour, plain at " + plain.getHealth() + ", state " + turret.state());
            GunUpgradeTests.disarm(turret);
        });
    }

    /** Killed by the Mk2 with 3 stacks and more: no burst, only the Hyperion's hits set one off. */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "mk2KillsDoNotBurst")
    public static void mk2KillsDoNotBurst(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 2, 5);
        helper.setBlock(at, BastionBlocks.TURRET_BASE.get());
        TurretBaseBlockEntity mk2 = (TurretBaseBlockEntity) helper.getBlockEntity(at);
        mk2.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.PLASMA_REPEATER_TURRET_MK2.get()));
        mk2.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.CREATIVE_AMMO.get()));
        LivingEntity husk = tank(helper, 8.5, 5.5);
        husk.setHealth(30);
        long[] died = {-1};
        helper.onEachTick(() -> {
            helper.assertTrue(Meltdown.pending(helper.getLevel(), husk) == 0, "a Mk2 kill set off a Meltdown");
            if (died[0] < 0 && husk.isDeadOrDying()) died[0] = helper.getTick();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(died[0] >= 0 && helper.getTick() > died[0] + 8, "waiting for it to die, health " + husk.getHealth());
            GunUpgradeTests.disarm(mk2);
        });
    }

    /** A player's blow lands in full, with the stacks' bonus, while the Hyperion hits ten times a second. */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "blowsLandUnderHyperionFire")
    public static void blowsLandUnderHyperionFire(GameTestHelper helper) {
        TurretBaseBlockEntity turret = hyperion(helper);
        LivingEntity husk = tank(helper, 9.5, 5.5);
        helper.succeedWhen(() -> {
            int stacks = Superheat.stacks(husk);
            helper.assertTrue(stacks >= 4, "waiting for stacks, " + stacks);
            float got = SuperheatTests.hurtFor(husk, helper.getLevel().damageSources().generic(), 7);
            helper.assertTrue(near(got, 7 * (1 + 0.05 * stacks)), "7 at " + stacks + " stacks came to " + got);
            GunUpgradeTests.disarm(turret);
        });
    }

    /** What refuses the damage (a claim mod's cancelled attack) refuses the heat, from the balls and from a Meltdown. */
    @GameTest(template = RANGE, timeoutTicks = 120, batch = "refusedHitsDoNotHeat")
    public static void refusedHitsDoNotHeat(GameTestHelper helper) {
        TurretBaseBlockEntity turret = hyperion(helper);
        LivingEntity guarded = tank(helper, 9.5, 5.5), bomb = tank(helper, 11.2, 5.5);
        Consumer<LivingAttackEvent> guard = event -> {
            if (event.getEntity() == guarded) event.setCanceled(true);
        };
        MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.NORMAL, false, LivingAttackEvent.class, guard);
        Superheat.add(bomb, 8, 8, true);
        check(helper, bomb, RULE);
        helper.runAtTickTime(60, () -> {
            MinecraftForge.EVENT_BUS.unregister(guard);
            helper.assertTrue(Superheat.stacks(guarded) == 0 && guarded.getHealth() == 1000, "a refused target has " + Superheat.stacks(guarded) + " stacks");
            helper.assertTrue(turret.heat() > 0, "the Hyperion never fired");
            GunUpgradeTests.disarm(turret);
            helper.succeed();
        });
    }

    /** Stacks from other turrets count, but only a Hyperion hit sets a mob off. */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "mk2StacksCountForHyperion")
    public static void mk2StacksCountForHyperion(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 2, 5);
        helper.setBlock(at, BastionBlocks.TURRET_BASE.get());
        TurretBaseBlockEntity mk2 = (TurretBaseBlockEntity) helper.getBlockEntity(at);
        mk2.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.PLASMA_REPEATER_TURRET_MK2.get()));
        mk2.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.CREATIVE_AMMO.get()));
        LivingEntity husk = tank(helper, 8.5, 5.5);
        long[] full = {-1, -1};
        helper.onEachTick(() -> {
            if (full[0] < 0 && Superheat.stacks(husk) == 8) full[0] = helper.getTick();
            if (full[0] >= 0 && full[1] < 0) helper.assertTrue(!Superheat.molten(husk), "the Mk2 set off a Meltdown");
            if (full[0] >= 0 && full[1] < 0 && helper.getTick() >= full[0] + 20) {
                GunUpgradeTests.disarm(mk2);
                check(helper, husk, RULE);
                full[1] = helper.getTick();
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(full[1] >= 0 && Superheat.molten(husk), "waiting for 8 stacks, then the Meltdown; stacks " + Superheat.stacks(husk)));
    }

    /** A row with 5 stacks each: they go off one after another, each once, and it ends. */
    @GameTest(template = RANGE, timeoutTicks = 160, batch = "chainRunsDownARowAndStops")
    public static void chainRunsDownARowAndStops(GameTestHelper helper) {
        List<LivingEntity> row = new ArrayList<>();
        for (int i = 0; i < 6; i++) row.add(tank(helper, 1.5 + 2 * i, 5.5));
        LivingEntity villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(6.5, 2, 6.8));
        helper.runAtTickTime(5, () -> {
            for (LivingEntity e : row) Superheat.add(e, 5, 8, true);
            Superheat.add(row.get(0), 3, 8, true);
            check(helper, row.get(0), RULE);
        });
        int[] starts = new int[row.size()];
        long[] when = new long[row.size()];
        boolean[] was = new boolean[row.size()];
        helper.onEachTick(() -> {
            for (int i = 0; i < row.size(); i++) {
                boolean now = Superheat.molten(row.get(i));
                if (now && !was[i]) {
                    starts[i]++;
                    when[i] = helper.getTick();
                }
                was[i] = now;
            }
        });
        helper.runAtTickTime(110, () -> {
            for (int i = 0; i < row.size(); i++) helper.assertTrue(starts[i] == 1 && (i == 0 || when[i] > when[i - 1]), "bursts " + Arrays.toString(starts) + " at " + Arrays.toString(when));
            for (LivingEntity e : row) helper.assertTrue(Meltdown.pending(helper.getLevel(), e) == 0, "the chain is not over");
            helper.assertTrue(villager.getHealth() == villager.getMaxHealth() && Superheat.stacks(villager) == 0, "the villager was hurt or heated");
            helper.succeed();
        });
    }

    @GameTest(template = RANGE, timeoutTicks = 80, batch = "atMostEightMeltdownsATick")
    public static void atMostEightMeltdownsATick(GameTestHelper helper) {
        Meltdown.Rule small = new Meltdown.Rule(1, 0.1, 4, 0, 0, 3, 40, 8, 0x3DFF6E);
        List<LivingEntity> mobs = new ArrayList<>();
        for (int i = 0; i < 30; i++) mobs.add(tank(helper, 2.5 + i % 10 * 1.2, 2.5 + i / 10 * 1.5));
        int[] last = {0}, most = {0};
        helper.runAtTickTime(2, () -> mobs.forEach(m -> {
            Superheat.add(m, 8, 8, true);
            check(helper, m, small);
        }));
        helper.onEachTick(() -> {
            int now = (int) mobs.stream().filter(Superheat::molten).count();
            most[0] = Math.max(most[0], now - last[0]);
            last[0] = now;
        });
        helper.runAtTickTime(14, () -> {
            helper.assertTrue(last[0] == 30, "only " + last[0] + " of 30 burst");
            helper.assertTrue(most[0] <= 8, most[0] + " in one tick");
            helper.succeed();
        });
    }

    /** Taken out of the world while its burst waits: it goes off where it last stood, once, and nothing is left waiting. */
    @GameTest(template = RANGE, timeoutTicks = 80, batch = "meltdownSurvivesItsMobVanishing")
    public static void meltdownSurvivesItsMobVanishing(GameTestHelper helper) {
        LivingEntity husk = tank(helper, 6.5, 5.5), beside = tank(helper, 8.2, 5.5);
        helper.runAtTickTime(3, () -> {
            Superheat.add(husk, 8, 8, true);
            check(helper, husk, RULE);
        });
        helper.runAtTickTime(5, husk::discard);
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(near(beside.getHealth(), 992), "the neighbour is at " + beside.getHealth());
            helper.assertTrue(Meltdown.pending(helper.getLevel(), husk) == 0, "still waiting");
            helper.succeed();
        });
    }

    @GameTest(template = RANGE, timeoutTicks = 300, batch = "hyperionLeavesAMoltenTarget")
    public static void hyperionLeavesAMoltenTarget(GameTestHelper helper) {
        TurretBaseBlockEntity turret = hyperion(helper);
        LivingEntity a = tank(helper, 9.5, 3), b = tank(helper, 9.5, 8.5);
        long[] melted = {-1, -1};
        LivingEntity[] first = {null};
        helper.onEachTick(() -> {
            LivingEntity target = turret.target();
            if (melted[0] < 0 && target != null && Superheat.molten(target)) {
                first[0] = target;
                melted[0] = helper.getTick();
            }
            if (melted[0] >= 0 && melted[1] < 0 && target != null && target != first[0]) melted[1] = helper.getTick();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(melted[1] >= 0, "still on the molten one, state " + turret.state() + ", stacks " + Superheat.stacks(a) + ", " + Superheat.stacks(b));
            helper.assertTrue(melted[1] - melted[0] <= 10, "took " + (melted[1] - melted[0]) + " ticks to turn away");
            GunUpgradeTests.disarm(turret);
        });
    }

    /** With no one else to shoot it stays on the molten one, at its full rate (a shot every 2 ticks). */
    @GameTest(template = RANGE, timeoutTicks = 300, batch = "hyperionKeepsFiringAtALoneTarget")
    public static void hyperionKeepsFiringAtALoneTarget(GameTestHelper helper) {
        TurretBaseBlockEntity turret = hyperion(helper);
        LivingEntity husk = tank(helper, 9.5, 5.5);
        List<Float> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = GunUpgradeTests.listen(husk, hurts);
        long[] molten = {-1};
        int[] before = {0};
        helper.onEachTick(() -> {
            if (molten[0] < 0 && Superheat.molten(husk)) {
                molten[0] = helper.getTick();
                before[0] = hurts.size();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(molten[0] >= 0 && helper.getTick() >= molten[0] + 30, "waiting, state " + turret.state());
            helper.assertTrue(hurts.size() - before[0] >= 13, "only " + (hurts.size() - before[0]) + " hits in 30 ticks");
            helper.assertTrue(hurts.get(0) == 7, "the first ball hit for " + hurts.get(0));
            MinecraftForge.EVENT_BUS.unregister(listener);
            GunUpgradeTests.disarm(turret);
        });
    }

    /** About eight seconds of fire, then 80 ticks of venting. */
    @GameTest(template = RANGE, timeoutTicks = 500, batch = "hyperionVentsAfterEightSeconds")
    public static void hyperionVentsAfterEightSeconds(GameTestHelper helper) {
        TurretBaseBlockEntity turret = hyperion(helper);
        tank(helper, 9.5, 5.5);
        long[] at = {-1, -1, -1};
        helper.onEachTick(() -> {
            long now = helper.getTick();
            if (at[0] < 0 && turret.heat() > 0) at[0] = now;
            if (at[1] < 0 && turret.state() == TurretState.OVERHEAT) at[1] = now;
            if (at[1] >= 0 && at[2] < 0 && turret.state() != TurretState.OVERHEAT) at[2] = now;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(at[2] >= 0, "waiting, heat " + turret.heat() + ", state " + turret.state());
            helper.assertTrue(at[1] - at[0] >= 140 && at[1] - at[0] <= 190, "overheated after " + (at[1] - at[0]) + " ticks");
            helper.assertTrue(Math.abs(at[2] - at[1] - 80) <= 2, "vented for " + (at[2] - at[1]) + " ticks");
            GunUpgradeTests.disarm(turret);
        });
    }

    @GameTest(template = RANGE, timeoutTicks = 200, batch = "meltdownFinishesAfterItsTurretIsGone")
    public static void meltdownFinishesAfterItsTurretIsGone(GameTestHelper helper) {
        hyperion(helper);
        LivingEntity husk = tank(helper, 9.5, 5.5), beside = tank(helper, 11.5, 5.5);
        boolean[] gone = {false};
        helper.onEachTick(() -> {
            if (gone[0] || Meltdown.pending(helper.getLevel(), husk) == 0) return;
            helper.setBlock(BASE, Blocks.AIR);
            gone[0] = true;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(gone[0] && Superheat.molten(husk), "waiting for the Meltdown, stacks " + Superheat.stacks(husk));
            helper.assertTrue(beside.getHealth() < 1000, "the burst hurt no one");
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 400, batch = "assemblerMakesTheHyperion")
    public static void assemblerMakesTheHyperion(GameTestHelper helper) {
        UpgradeTests.stationMakes(helper, BastionBlocks.PART_ASSEMBLER, "hyperion_array_turret",
                List.of(new ItemStack(BastionItems.PLASMA_REPEATER_TURRET_MK2.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK3.get()),
                        new ItemStack(BuiltInRegistries.ITEM.get(Bastion.id("hyperion_barrels"))), new ItemStack(BuiltInRegistries.ITEM.get(Bastion.id("hyperion_core")))),
                BastionItems.HYPERION_ARRAY_TURRET.get());
    }

    @GameTest(template = ARENA, batch = "hyperionAbilityNamesItsNumbers")
    public static void hyperionAbilityNamesItsNumbers(GameTestHelper helper) {
        Object[] args = new HyperionArrayWeapon().abilityArgs(WeaponDataLoader.get(Bastion.id("hyperion_array")));
        helper.assertTrue(Arrays.equals(args, new Object[]{"4", "1.2", "8", "8", "5", "5", 3, 6, "60", "8", "2.5", "3", "2", "3", "2"}), "ability args " + Arrays.toString(args));
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = "meltdownBurstSurvivesTheWire")
    public static void meltdownBurstSurvivesTheWire(GameTestHelper helper) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        new MeltdownBurst(new Vec3(100.5, 80, -30), 2.5f, 0x3DFF6E, new int[]{7, 900}).encode(buf);
        MeltdownBurst back = MeltdownBurst.decode(buf);
        helper.assertTrue(back.at().equals(new Vec3(100.5, 80, -30)) && back.radius() == 2.5f && back.color() == 0x3DFF6E
                && Arrays.equals(back.infected(), new int[]{7, 900}), "decoded " + back);
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = "hyperionSoundsAreRegistered")
    public static void hyperionSoundsAreRegistered(GameTestHelper helper) {
        for (String id : List.of("hyperion.fire", "hyperion.vent", "meltdown.burst")) helper.assertTrue(BuiltInRegistries.SOUND_EVENT.containsKey(Bastion.id(id)), "no sound event " + id);
        helper.succeed();
    }
}
