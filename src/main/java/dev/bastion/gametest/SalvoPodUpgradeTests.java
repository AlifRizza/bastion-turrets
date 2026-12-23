package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.damage.BastionExplosion;
import dev.bastion.network.TurretImpactEvent;
import dev.bastion.projectile.TurretRocketEntity;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.research.ResearchTree;
import dev.bastion.turret.BaseKind;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.weapon.StaticFields;
import dev.bastion.weapon.WeaponDataLoader;
import dev.bastion.weapon.types.RocketLauncherWeapon;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * Turret upgrades, sixth batch (0.6.2, spec 2026-12-22 "jalur Salvo Pod"): the Salvo Pod Mk2 (12 + 16 damage, radius 4.5,
 * a salvo every 108 ticks) and the shrapnel its rockets leave on the ground (StaticFields, Kind.SHRAPNEL).
 */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class SalvoPodUpgradeTests {
    private static final String ARENA = "arena", RANGE = "range";
    private static final BlockPos BASE = new BlockPos(2, 2, 6), TARGET = new BlockPos(10, 2, 6);
    private static final StaticFields.Field SHRAPNEL = new StaticFields.Field(3, 30, 10, 2f, 0, 0xFF7A2E, StaticFields.Kind.SHRAPNEL);

    private static TurretBaseBlockEntity pod(GameTestHelper helper, Item weapon, int rockets) {
        helper.setBlock(BASE, BastionBlocks.TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(BASE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
        turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.ROCKETS.get(), rockets));
        return turret;
    }

    private static LivingEntity husk(GameTestHelper helper, Vec3 at) {
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, at);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        husk.setHealth(1000);
        return husk;
    }

    /** What hurt an entity: blast damage apart from the rest (direct hits, shrapnel), and when. */
    private static final class Hits {
        final List<Float> blast = new ArrayList<>(), shot = new ArrayList<>();
        final List<Long> times = new ArrayList<>();
        private final Consumer<LivingHurtEvent> listener;

        Hits(GameTestHelper helper, LivingEntity target) {
            listener = event -> {
                if (event.getEntity() != target) return;
                (event.getSource().is(BastionExplosion.TURRET_BLAST) ? blast : shot).add(event.getAmount());
                times.add(helper.getTick());
            };
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingHurtEvent.class, listener);
        }

        void stop() {
            MinecraftForge.EVENT_BUS.unregister(listener);
        }
    }

    /** 12 on contact, up to 16 of blast; a husk 3.9 blocks from the blast is in reach (it is not for the Mk1: mk1BlastStopsShort). */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "mk2RocketHitsHarderAndWider")
    public static void mk2RocketHitsHarderAndWider(GameTestHelper helper) {
        TurretBaseBlockEntity turret = pod(helper, BastionItems.ROCKET_LAUNCHER_TURRET_MK2.get(), 1);
        Hits front = new Hits(helper, husk(helper, new Vec3(10.5, 2, 6.5))), behind = new Hits(helper, husk(helper, new Vec3(14.1, 2, 6.5)));
        helper.succeedWhen(() -> {
            helper.assertTrue(!front.blast.isEmpty(), "no blast yet, state " + turret.state());
            helper.assertTrue(front.shot.contains(12f), "expected a direct hit of 12, got " + front.shot);
            helper.assertTrue(front.blast.get(0) > 12 && front.blast.get(0) <= 16, "blast on the target " + front.blast);
            helper.assertTrue(!behind.blast.isEmpty(), "the blast did not reach a husk 3.9 blocks away");
            front.stop();
            behind.stop();
            GunUpgradeTests.disarm(turret);
        });
    }

    @GameTest(template = RANGE, timeoutTicks = 200, batch = "mk1BlastStopsShortAndLeavesNoShrapnel")
    public static void mk1BlastStopsShortAndLeavesNoShrapnel(GameTestHelper helper) {
        TurretBaseBlockEntity turret = pod(helper, BastionItems.ROCKET_LAUNCHER_TURRET.get(), 1);
        Hits front = new Hits(helper, husk(helper, new Vec3(10.5, 2, 6.5))), behind = new Hits(helper, husk(helper, new Vec3(14.1, 2, 6.5)));
        Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(TARGET));
        boolean[] shrapnel = {false};
        helper.onEachTick(() -> shrapnel[0] |= StaticFields.near(helper.getLevel(), at, 6) > 0);
        helper.succeedWhen(() -> {
            helper.assertTrue(!front.times.isEmpty() && helper.getTick() > front.times.get(0) + 15, "waiting for the blast and 15 ticks after it");
            helper.assertTrue(front.shot.equals(List.of(8f)), "the Mk1 hit for " + front.shot);
            helper.assertTrue(behind.times.isEmpty(), "the Mk1 blast reached 3.9 blocks");
            helper.assertTrue(!shrapnel[0], "a Mk1 rocket left shrapnel");
            front.stop();
            behind.stop();
            GunUpgradeTests.disarm(turret);
        });
    }

    /** Salvo mode reloads a tube every salvo_reload_interval (27): 108 ticks a salvo, where the Mk1 takes 144 (rocketSalvo...). */
    @GameTest(template = RANGE, timeoutTicks = 300, batch = "mk2SalvoCyclesFaster")
    public static void mk2SalvoCyclesFaster(GameTestHelper helper) {
        TurretBaseBlockEntity turret = pod(helper, BastionItems.ROCKET_LAUNCHER_TURRET_MK2.get(), 16);
        turret.setSalvo(true);
        husk(helper, Vec3.atBottomCenterOf(TARGET));
        List<Long> shots = TurretSystemsTests.shots(helper, turret, 16);
        helper.succeedWhen(() -> {
            helper.assertTrue(shots.size() >= 8, "waiting for a second salvo, shots at " + shots);
            helper.assertTrue(shots.get(3).equals(shots.get(0)) && shots.get(7).equals(shots.get(4)), "each four should leave together: " + shots);
            helper.assertTrue(Math.abs(shots.get(4) - shots.get(0) - 108) <= 2, "salvos " + (shots.get(4) - shots.get(0)) + " ticks apart, expected 108");
            GunUpgradeTests.disarm(turret);
        });
    }

    @GameTest(template = RANGE, timeoutTicks = 200, batch = "mk2SingleKeepsTheMk1Rate")
    public static void mk2SingleKeepsTheMk1Rate(GameTestHelper helper) {
        TurretBaseBlockEntity turret = pod(helper, BastionItems.ROCKET_LAUNCHER_TURRET_MK2.get(), 16);
        husk(helper, Vec3.atBottomCenterOf(TARGET));
        List<Long> shots = TurretSystemsTests.shots(helper, turret, 16);
        helper.succeedWhen(() -> {
            helper.assertTrue(shots.size() >= 3, "waiting for three rockets, shots at " + shots);
            for (int i = 1; i < 3; i++) helper.assertTrue(Math.abs(shots.get(i) - shots.get(i - 1) - 36) <= 1, "single mode should fire every 36 ticks: " + shots);
            GunUpgradeTests.disarm(turret);
        });
    }

    /** The Autoloader (+40% reload) fits the Mk2 as it does the Mk1 and speeds its salvo: 27 ticks a tube become 19. */
    @GameTest(template = RANGE, timeoutTicks = 300, batch = "mk2TakesTheAutoloader")
    public static void mk2TakesTheAutoloader(GameTestHelper helper) {
        TurretBaseBlockEntity turret = pod(helper, BastionItems.ROCKET_LAUNCHER_TURRET_MK2.get(), 16);
        ItemStack autoloader = new ItemStack(BastionItems.AUTOLOADER.get());
        helper.assertTrue(turret.inventory().isItemValid(TurretInventory.MODIFIER_START, autoloader), "the Mk2 refuses the Autoloader");
        turret.inventory().setStackInSlot(TurretInventory.MODIFIER_START, autoloader);
        turret.setSalvo(true);
        husk(helper, Vec3.atBottomCenterOf(TARGET));
        List<Long> shots = TurretSystemsTests.shots(helper, turret, 16);
        helper.succeedWhen(() -> {
            helper.assertTrue(shots.size() >= 8, "waiting for a second salvo, shots at " + shots);
            long gap = shots.get(4) - shots.get(0);
            helper.assertTrue(gap >= 70 && gap <= 86, "salvos " + gap + " ticks apart with an Autoloader, expected about 78 (108 without)");
            GunUpgradeTests.disarm(turret);
        });
    }

    // --- shrapnel ---------------------------------------------------------------------------------

    /** Stepping in 5 ticks after the blast: the two pulses left (2 each), nothing once 30 ticks are over. */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "shrapnelHurtsForAMomentThenStops")
    public static void shrapnelHurtsForAMomentThenStops(GameTestHelper helper) {
        Vec3 at = helper.absoluteVec(new Vec3(5.5, 2, 5.5));
        StaticFields.start(helper.getLevel(), at, SHRAPNEL, e -> e instanceof Enemy);
        long start = helper.getTick();
        Hits[] hits = new Hits[1];
        helper.runAfterDelay(5, () -> hits[0] = new Hits(helper, husk(helper, new Vec3(6.5, 2, 5.5))));
        helper.runAfterDelay(60, () -> {
            hits[0].stop();
            helper.assertTrue(hits[0].shot.equals(List.of(2f, 2f)), "expected two pulses of 2, got " + hits[0].shot);
            helper.assertTrue(hits[0].times.get(1) <= start + 31, "a pulse " + (hits[0].times.get(1) - start) + " ticks after the blast");
            helper.assertTrue(StaticFields.near(helper.getLevel(), at, 1) == 0, "the shrapnel outlived its 30 ticks");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 100, batch = "shrapnelStacksInFull")
    public static void shrapnelStacksInFull(GameTestHelper helper) {
        Hits hits = new Hits(helper, husk(helper, new Vec3(5.5, 2, 5.5)));
        Vec3 at = helper.absoluteVec(new Vec3(5.5, 2, 5.5));
        for (int i = 0; i < 2; i++) StaticFields.start(helper.getLevel(), at, SHRAPNEL, e -> e instanceof Enemy);
        helper.runAfterDelay(50, () -> {
            hits.stop();
            helper.assertTrue(hits.shot.equals(List.of(2f, 2f, 2f, 2f, 2f, 2f)), "two areas of three pulses should give six hits of 2, got " + hits.shot);
            helper.succeed();
        });
    }

    /** Through the real rocket: what the turret may not target stands in the blast and the shrapnel unhurt. */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "shrapnelSparesNonTargets")
    public static void shrapnelSparesNonTargets(GameTestHelper helper) {
        TurretBaseBlockEntity turret = pod(helper, BastionItems.ROCKET_LAUNCHER_TURRET_MK2.get(), 1);
        Hits hits = new Hits(helper, husk(helper, Vec3.atBottomCenterOf(TARGET)));
        LivingEntity villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, TARGET.south()), cow = helper.spawnWithNoFreeWill(EntityType.COW, TARGET.north(2));
        helper.succeedWhen(() -> {
            helper.assertTrue(hits.shot.stream().filter(a -> a == 2f).count() >= 3, "waiting for three shrapnel pulses on the husk: " + hits.shot);
            helper.assertTrue(villager.getHealth() == villager.getMaxHealth() && cow.getHealth() == cow.getMaxHealth(),
                    "hurt a non-target: villager " + villager.getHealth() + ", cow " + cow.getHealth());
            hits.stop();
            GunUpgradeTests.disarm(turret);
        });
    }

    /** Metal, not napalm: a Blaze bleeds too, nothing burns. */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "shrapnelHurtsFireImmuneMobs")
    public static void shrapnelHurtsFireImmuneMobs(GameTestHelper helper) {
        LivingEntity blaze = helper.spawnWithNoFreeWill(EntityType.BLAZE, new Vec3(5.5, 2, 5.5));
        LivingEntity husk = husk(helper, new Vec3(6.5, 2, 5.5));
        StaticFields.start(helper.getLevel(), helper.absoluteVec(new Vec3(5.5, 2, 5.5)), SHRAPNEL, e -> e instanceof Enemy);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(blaze.getHealth() < blaze.getMaxHealth(), "a Blaze ignored the shrapnel");
            helper.assertTrue(!husk.isOnFire(), "shrapnel set a husk on fire");
            for (BlockPos pos : BlockPos.betweenClosed(2, 1, 2, 9, 4, 9)) {
                helper.assertTrue(!(helper.getBlockState(pos).getBlock() instanceof BaseFireBlock), "shrapnel lit a fire at " + pos);
            }
            helper.succeed();
        });
    }

    /** A rocket bursting 4.5 blocks up leaves nothing hanging in the air; 2 blocks up, its shrapnel lies on the ground. */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "shrapnelNeedsGroundBelow")
    public static void shrapnelNeedsGroundBelow(GameTestHelper helper) {
        for (double[] at : new double[][]{{3.5, 6.5}, {9.5, 4}}) {
            Vec3 burst = helper.absoluteVec(new Vec3(at[0], at[1], 5.5));
            TurretRocketEntity rocket = new TurretRocketEntity(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), 0, 0, 1, 0, 1).shrapnel(SHRAPNEL);
            rocket.setPos(burst);
            rocket.launch(Vec3.ZERO);
            helper.getLevel().addFreshEntity(rocket);
        }
        helper.runAfterDelay(8, () -> {
            Vec3 high = helper.absoluteVec(new Vec3(3.5, 2, 5.5)), low = helper.absoluteVec(new Vec3(9.5, 2, 5.5));
            helper.assertTrue(StaticFields.near(helper.getLevel(), high, 1) == 0 && StaticFields.near(helper.getLevel(), high.add(0, 4.5, 0), 1) == 0,
                    "shrapnel from a burst 4.5 blocks up");
            helper.assertTrue(StaticFields.near(helper.getLevel(), low, 1) == 1, "no shrapnel on the ground 2 blocks under a burst");
            helper.succeed();
        });
    }

    // --- item -------------------------------------------------------------------------------------

    @GameTest(template = ARENA, timeoutTicks = 300, batch = "moduleWorkstationMakesSalvoPodMk2")
    public static void moduleWorkstationMakesSalvoPodMk2(GameTestHelper helper) {
        UpgradeTests.stationMakes(helper, BastionBlocks.MODULE_WORKSTATION, "rocket_launcher_turret_mk2",
                List.of(new ItemStack(BastionItems.ROCKET_LAUNCHER_TURRET.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK2.get())),
                BastionItems.ROCKET_LAUNCHER_TURRET_MK2.get());
    }

    @GameTest(template = ARENA, batch = "salvoPodMk2NeedsTheCoreResearchAndSharesTheMk1Model")
    public static void salvoPodMk2NeedsTheCoreResearchAndSharesTheMk1Model(GameTestHelper helper) {
        var mk1 = BastionItems.ROCKET_LAUNCHER_TURRET.get();
        var mk2 = BastionItems.ROCKET_LAUNCHER_TURRET_MK2.get();
        helper.assertTrue(ResearchTree.unlocking(mk2).stream().anyMatch(n -> n.id().equals("augment_core_mk2")), "Salvo Pod Mk2 is not opened by the Mk2 core");
        helper.assertTrue(mk2.modelName().equals("rocket_launcher_turret") && mk2.mk2() && mk2.kind() == BaseKind.STANDARD,
                "Salvo Pod Mk2 model " + mk2.modelName() + ", kind " + mk2.kind());
        helper.assertTrue(BastionItems.upgrades(mk1).get(0) == mk2, "Salvo Pod upgrades: " + BastionItems.upgrades(mk1));
        helper.succeed();
    }

    /** Shrapnel seconds, damage and pulse: the Mk2's ability line follows the config. */
    @GameTest(template = ARENA, batch = "salvoPodAbilityNamesItsNumbers")
    public static void salvoPodAbilityNamesItsNumbers(GameTestHelper helper) {
        Object[] args = new RocketLauncherWeapon().abilityArgs(WeaponDataLoader.get(Bastion.id("rocket_launcher_mk2")));
        helper.assertTrue(Arrays.equals(args, new Object[]{"1.5", "2", "0.5"}), "ability args " + Arrays.toString(args));
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = "shrapnelKindSurvivesTheWire")
    public static void shrapnelKindSurvivesTheWire(GameTestHelper helper) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        new TurretImpactEvent(new Vec3(1, 2, 3), TurretImpactEvent.SHRAPNEL, 1.5f, new Vec3(4.5, 0, 0), 0xFF7A2E).encode(buf);
        TurretImpactEvent back = TurretImpactEvent.decode(buf);
        helper.assertTrue(back.kind() == TurretImpactEvent.SHRAPNEL && back.scale() == 1.5f && back.normal().x == 4.5 && back.source() == 0xFF7A2E, "decoded " + back);
        helper.succeed();
    }
}
