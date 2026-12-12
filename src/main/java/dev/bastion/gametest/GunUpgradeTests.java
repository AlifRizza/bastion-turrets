package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.registry.BastionWeaponTypes;
import dev.bastion.research.ResearchTree;
import dev.bastion.turret.BaseKind;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.network.TurretFireEvent;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponDataLoader;
import dev.bastion.weapon.WeaponState;
import dev.bastion.weapon.types.ExecutionerWeapon;
import dev.bastion.weapon.types.GunWeapon;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Turret upgrades, third batch (0.6.0, spec 2026-11-22 "jalur Gun Turret"): Gun Turret Mk2 hits harder on the same base,
 * the Executioner (Mk3, Large Turret Base) triples each hit on a target under 30% health.
 */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class GunUpgradeTests {
    private static final String ARENA = "arena", RANGE = "range";
    private static final BlockPos BASE = new BlockPos(2, 2, 3);
    private static final BlockPos FAR = new BlockPos(9, 2, 3);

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

    /** Records every hurt {@code target} takes into {@code hurts}; unregister the returned listener before succeeding. */
    static Consumer<LivingHurtEvent> listen(LivingEntity target, List<Float> hurts) {
        Consumer<LivingHurtEvent> listener = event -> {
            if (event.getEntity() == target) hurts.add(event.getAmount());
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingHurtEvent.class, listener);
        return listener;
    }

    static boolean near(float a, float b) {
        return Math.abs(a - b) < 1e-3;
    }

    /** Each hit is the plain damage or a Precision Lock hit on it (x1.5, x1.5 more on the head); at least two plain ones. */
    static void assertGunHits(GameTestHelper helper, List<Float> hurts, float plain, String who) {
        helper.assertTrue(hurts.stream().filter(a -> near(a, plain)).count() >= 2, who + ": fewer than two hits of " + plain + ": " + hurts);
        for (float a : hurts) {
            helper.assertTrue(near(a, plain) || near(a, plain * 1.5f) || near(a, plain * 2.25f), who + ": a hit of " + a + " (plain " + plain + ")");
        }
    }

    // --- Gun Turret Mk2 ------------------------------------------------------------------------------

    @GameTest(template = ARENA, timeoutTicks = 120, batch = "gunMk2HitsHarder")
    public static void gunMk2HitsHarder(GameTestHelper helper) {
        TurretBaseBlockEntity turret = small(helper, BastionItems.GUN_TURRET_MK2.get(), BastionItems.KINETIC_ROUNDS.get(), 64);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, FAR);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); // a 20-health husk died after a hit and a lock hit
        husk.setHealth(1000);
        List<Float> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = listen(husk, hurts);
        helper.runAtTickTime(100, () -> {
            MinecraftForge.EVENT_BUS.unregister(listener);
            disarm(turret);
            assertGunHits(helper, hurts, 10f, "Gun Mk2");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 300, batch = "moduleWorkstationMakesGunMk2")
    public static void moduleWorkstationMakesGunMk2(GameTestHelper helper) {
        UpgradeTests.stationMakes(helper, BastionBlocks.MODULE_WORKSTATION, "gun_turret_mk2",
                List.of(new ItemStack(BastionItems.GUN_TURRET.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK2.get())),
                BastionItems.GUN_TURRET_MK2.get());
    }

    @GameTest(template = ARENA, batch = "gunMk2NeedsTheCoreResearchAndSharesTheMk1Model")
    public static void gunMk2NeedsTheCoreResearchAndSharesTheMk1Model(GameTestHelper helper) {
        var mk1 = BastionItems.GUN_TURRET.get();
        var mk2 = BastionItems.GUN_TURRET_MK2.get();
        helper.assertTrue(ResearchTree.unlocking(mk2).stream().anyMatch(n -> n.id().equals("augment_core_mk2")), "Gun Mk2 is not opened by the Mk2 core");
        helper.assertTrue(mk2.modelName().equals("gun_turret") && mk2.mk2() && mk2.kind() == BaseKind.STANDARD, "Gun Mk2 model " + mk2.modelName() + ", kind " + mk2.kind());
        helper.assertTrue(!mk1.mk2() && mk1.modelName().equals("gun_turret"), "Gun Mk1 model " + mk1.modelName());
        helper.assertTrue(BastionItems.upgrades(mk1).get(0) == mk2, "Gun upgrades: " + BastionItems.upgrades(mk1));
        helper.succeed();
    }

    // --- Executioner (Mk3) ---------------------------------------------------------------------------

    private static final BlockPos LARGE = new BlockPos(2, 2, 5);

    private static TurretBaseBlockEntity large(GameTestHelper helper, Item weapon, int ammo) {
        LargeTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(LARGE), BastionBlocks.LARGE_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(LARGE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
        if (ammo > 0) turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.KINETIC_ROUNDS.get(), ammo));
        return turret;
    }

    /** A husk {@code dx} blocks in front of the large base (z +1: in line with its barrel), max health 1000, at {@code health}. */
    private static LivingEntity husk(GameTestHelper helper, int dx, float health) {
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, LARGE.offset(dx, 0, 1));
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        husk.setHealth(health);
        return husk;
    }

    /** A standing husk of max health {@code max} at {@code health}, not in any turret's way (for the pure numbers). */
    private static LivingEntity stillHusk(GameTestHelper helper, float max, float health) {
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(1, 2, 1));
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(max);
        husk.setHealth(health);
        return husk;
    }

    private static WeaponData data(String weapon) {
        return WeaponDataLoader.get(Bastion.id(weapon));
    }

    private static ExecutionerWeapon executioner() {
        return (ExecutionerWeapon) BastionWeaponTypes.EXECUTIONER.get();
    }

    /** A hit on {@code target}'s body (its box's middle; the top quarter is the head). */
    private static EntityHitResult body(Entity target) {
        return new EntityHitResult(target, target.getBoundingBox().getCenter());
    }

    private static EntityHitResult head(Entity target) {
        AABB box = target.getBoundingBox();
        return new EntityHitResult(target, new Vec3(box.getCenter().x, box.maxY - 0.05, box.getCenter().z));
    }

    @GameTest(template = RANGE, batch = "executionerNeedsTheLargeBase")
    public static void executionerNeedsTheLargeBase(GameTestHelper helper) {
        UpgradeTests.needsTheLargeBase(helper, BastionItems.EXECUTIONER_TURRET.get(), BastionItems.GUN_TURRET_MK2.get());
    }

    @GameTest(template = ARENA, batch = "executeStacksWithLockAndHeadshot")
    public static void executeStacksWithLockAndHeadshot(GameTestHelper helper) {
        WeaponData data = data("executioner");
        LivingEntity wounded = stillHusk(helper, 100, 20), healthy = stillHusk(helper, 100, 50);
        float plain = executioner().amount(data, 14, false, body(wounded));
        helper.assertTrue(near(plain, 42), "a wounded husk took " + plain + ", expected 42");
        helper.assertTrue(near(executioner().amount(data, 14, true, body(wounded)), 63), "lock: " + executioner().amount(data, 14, true, body(wounded)));
        helper.assertTrue(near(executioner().amount(data, 14, true, head(wounded)), 94.5f), "lock + head: " + executioner().amount(data, 14, true, head(wounded)));
        helper.assertTrue(near(executioner().amount(data, 14, false, body(healthy)), 14), "a healthy husk: " + executioner().amount(data, 14, false, body(healthy)));
        GunWeapon gun = (GunWeapon) BastionWeaponTypes.GUN.get();
        helper.assertTrue(near(gun.amount(data("gun"), 7, false, body(wounded)), 7), "the Gun executes: " + gun.amount(data("gun"), 7, false, body(wounded)));
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = "executeStartsBelowTheThreshold")
    public static void executeStartsBelowTheThreshold(GameTestHelper helper) {
        WeaponData data = data("executioner");
        float at = executioner().amount(data, 14, false, body(stillHusk(helper, 100, 30)));
        float under = executioner().amount(data, 14, false, body(stillHusk(helper, 100, 29.9f)));
        helper.assertTrue(near(at, 14), "exactly 30% executed: " + at);
        helper.assertTrue(near(under, 42), "29.9% did not execute: " + under);
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = "executeReadsItsData")
    public static void executeReadsItsData(GameTestHelper helper) {
        WeaponData data = data("executioner").withOverrides(Map.of("execute_threshold", 0.5, "execute_multiplier", 2.0));
        float hit = executioner().amount(data, 14, false, body(stillHusk(helper, 100, 40)));
        helper.assertTrue(near(hit, 28), "threshold 0.5 x2 on a husk at 40%: " + hit);
        LivingEntity dead = stillHusk(helper, 100, 20);
        dead.setHealth(0); // a husk that just died this tick: health 0 is 0%, under the threshold (max health is at least 1)
        float zero = executioner().amount(data, 14, false, body(dead));
        helper.assertTrue(near(zero, 28), "threshold 0.5 x2 on a husk at 0%: " + zero);
        helper.succeed();
    }

    /**
     * User 2026-11-29: the Executioner's bullets are amber (the Gun's), red when fired at a target under the threshold;
     * the flag rides the fire packet.
     */
    @GameTest(template = ARENA, batch = "executionerShotTurnsRedOnAnExecute")
    public static void executionerShotTurnsRedOnAnExecute(GameTestHelper helper) {
        helper.assertTrue(data("executioner").shotColor() == data("gun").shotColor(), "Executioner bullets "
                + Integer.toHexString(data("executioner").shotColor()) + ", the Gun's " + Integer.toHexString(data("gun").shotColor()));
        TurretBaseBlockEntity turret = large(helper, BastionItems.EXECUTIONER_TURRET.get(), 0);
        StatSheet stats = StatSheet.of(turret.inventory().weaponData(), turret.tier(), turret.inventory().modifierEffect());
        LivingEntity wounded = stillHusk(helper, 100, 20), healthy = stillHusk(helper, 100, 100);
        java.util.function.Function<LivingEntity, FireContext> at = target -> new FireContext(helper.getLevel(), turret,
                Vec3.ZERO, new Vec3(1, 0, 0), target, stats, new WeaponState(), 1, false, null);
        helper.assertTrue(executioner().executeShot(at.apply(wounded)), "a shot at a husk at 20% is not red");
        helper.assertTrue(!executioner().executeShot(at.apply(healthy)), "a shot at a healthy husk is red");
        helper.assertTrue(!executioner().executeShot(at.apply(null)), "a shot at nothing is red");
        helper.assertTrue(!BastionWeaponTypes.GUN.get().executeShot(at.apply(wounded)), "a Gun shot is red");
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        new TurretFireEvent(BlockPos.ZERO, Bastion.id("executioner"), 0, 1, false, true, 8, List.of()).encode(buf);
        helper.assertTrue(TurretFireEvent.decode(buf).execute(), "the execute flag was lost on the wire");
        disarm(turret);
        helper.succeed();
    }

    /** The red burst and thud show only for a x3 that added damage (review 2026-11-28: a config x1 flashed for nothing). */
    @GameTest(template = ARENA, batch = "executeSignalsOnlyARaisedHit")
    public static void executeSignalsOnlyARaisedHit(GameTestHelper helper) {
        WeaponData data = data("executioner");
        LivingEntity wounded = stillHusk(helper, 100, 20), healthy = stillHusk(helper, 100, 100);
        helper.assertTrue(ExecutionerWeapon.signals(wounded, data, 42), "no signal for a x3 on a husk at 20%");
        helper.assertTrue(!ExecutionerWeapon.signals(healthy, data, 14), "a signal on a healthy husk");
        helper.assertTrue(!ExecutionerWeapon.signals(wounded, data, 0), "a signal for a hit of 0");
        helper.assertTrue(!ExecutionerWeapon.signals(wounded, data.withOverrides(Map.of("execute_multiplier", 1.0)), 14), "a signal for a x1 execute");
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = "executeWorksOnBosses")
    public static void executeWorksOnBosses(GameTestHelper helper) {
        WitherBoss wither = EntityType.WITHER.create(helper.getLevel());
        wither.setHealth(wither.getMaxHealth() * 0.2f);
        float hit = executioner().amount(data("executioner"), 14, false, body(wither));
        helper.assertTrue(near(hit, 42), "a Wither at 20% took " + hit + ", expected 42");
        helper.succeed();
    }

    /** A shot that met a multipart mob's part is listed as its parent (Hitscan.Hit): the parent's health decides. */
    @GameTest(template = ARENA, batch = "executeReadsTheParentsHealth")
    public static void executeReadsTheParentsHealth(GameTestHelper helper) {
        PartedZombie zombie = PartedZombie.spawn(helper, new BlockPos(2, 2, 2), new Vec3(0, 2.5, 0));
        zombie.setHealth(zombie.getMaxHealth() * 0.2f);
        float hit = executioner().amount(data("executioner"), 14, false, new Hitscan.Hit(zombie, zombie.piece.position(), zombie.piece));
        helper.assertTrue(near(hit, 42), "a parted zombie at 20% hit through its part took " + hit);
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = RANGE, timeoutTicks = 200, batch = "executionerTriplesOnAWoundedHusk")
    public static void executionerTriplesOnAWoundedHusk(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.EXECUTIONER_TURRET.get(), 64);
        LivingEntity husk = husk(helper, 12, 200);
        List<Float> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = listen(husk, hurts);
        helper.runAtTickTime(160, () -> {
            MinecraftForge.EVENT_BUS.unregister(listener);
            disarm(turret);
            // 42 a hit; 200 health takes about four, so a fifth would find it at 32 (still under 30%, still x3)
            assertGunHits(helper, hurts, 42f, "Executioner on a wounded husk");
            helper.succeed();
        });
    }

    @GameTest(template = RANGE, timeoutTicks = 200, batch = "executionerHitsAHealthyHuskNormally")
    public static void executionerHitsAHealthyHuskNormally(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.EXECUTIONER_TURRET.get(), 64);
        LivingEntity husk = husk(helper, 12, 1000);
        List<Float> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = listen(husk, hurts);
        helper.runAtTickTime(160, () -> {
            MinecraftForge.EVENT_BUS.unregister(listener);
            disarm(turret);
            assertGunHits(helper, hurts, 14f, "Executioner on a healthy husk");
            helper.succeed();
        });
    }

    @GameTest(template = RANGE, timeoutTicks = 200, batch = "executionerSparesAWoundedVillager")
    public static void executionerSparesAWoundedVillager(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.EXECUTIONER_TURRET.get(), 64);
        LivingEntity villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, LARGE.offset(6, 0, 1));
        villager.setHealth(villager.getMaxHealth() * 0.2f);
        LivingEntity husk = husk(helper, 12, 200);
        List<Float> spared = new ArrayList<>(), hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> onVillager = listen(villager, spared), onHusk = listen(husk, hurts);
        helper.runAtTickTime(160, () -> {
            MinecraftForge.EVENT_BUS.unregister(onVillager);
            MinecraftForge.EVENT_BUS.unregister(onHusk);
            disarm(turret);
            helper.assertTrue(spared.isEmpty(), "the wounded villager in the line was hit: " + spared);
            helper.assertTrue(hurts.stream().anyMatch(a -> near(a, 42)), "the husk behind it took no 42: " + hurts);
            helper.succeed();
        });
    }

    /** A Penetrator round through a healthy husk into a wounded one: each target is judged on its own health. */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "pierceJudgesEachTarget")
    public static void pierceJudgesEachTarget(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.EXECUTIONER_TURRET.get(), 64);
        turret.inventory().setStackInSlot(TurretInventory.MODIFIER_START, new ItemStack(BastionItems.PENETRATOR.get()));
        LivingEntity front = husk(helper, 8, 1000), back = husk(helper, 14, 1000);
        back.setHealth(200);
        List<Float> frontHurts = new ArrayList<>(), backHurts = new ArrayList<>();
        Consumer<LivingHurtEvent> onFront = listen(front, frontHurts), onBack = listen(back, backHurts);
        helper.runAtTickTime(160, () -> {
            MinecraftForge.EVENT_BUS.unregister(onFront);
            MinecraftForge.EVENT_BUS.unregister(onBack);
            disarm(turret);
            assertGunHits(helper, frontHurts, 14f, "the healthy husk in front");
            helper.assertTrue(!backHurts.isEmpty(), "nothing went through to the wounded husk behind");
            for (float a : backHurts) helper.assertTrue(near(a, 42), "the wounded husk behind took " + a + " (the lock bonus is the first target's)");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 400, batch = "assemblerMakesTheExecutioner")
    public static void assemblerMakesTheExecutioner(GameTestHelper helper) {
        UpgradeTests.stationMakes(helper, BastionBlocks.PART_ASSEMBLER, "executioner_turret",
                List.of(new ItemStack(BastionItems.GUN_TURRET_MK2.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK3.get()),
                        new ItemStack(UpgradeTests.part("executioner_barrel")), new ItemStack(UpgradeTests.part("executioner_scope"))),
                BastionItems.EXECUTIONER_TURRET.get());
    }

    @GameTest(template = ARENA, batch = "executionerAbilityNamesItsNumbers")
    public static void executionerAbilityNamesItsNumbers(GameTestHelper helper) {
        Object[] args = executioner().abilityArgs(data("executioner"));
        helper.assertTrue(Arrays.equals(args, new Object[]{"30", "3"}), "ability args " + Arrays.toString(args));
        helper.assertTrue(BastionItems.upgrades(BastionItems.GUN_TURRET.get()).equals(List.of(BastionItems.GUN_TURRET_MK2.get(), BastionItems.EXECUTIONER_TURRET.get())),
                "Gun upgrades: " + BastionItems.upgrades(BastionItems.GUN_TURRET.get()));
        helper.assertTrue(ResearchTree.unlocking(BastionItems.EXECUTIONER_TURRET.get()).stream().anyMatch(n -> n.id().equals("augment_core_mk3")),
                "the Executioner is not opened by the Mk3 core");
        helper.succeed();
    }
}
