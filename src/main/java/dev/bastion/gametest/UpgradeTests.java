package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.research.ResearchData;
import dev.bastion.research.ResearchNode;
import dev.bastion.research.ResearchTree;
import dev.bastion.turret.BaseKind;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.turret.TurretState;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.weapon.Bullets;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.types.AntiAirWeapon;
import dev.bastion.weapon.types.FlakCannonWeapon;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.workstation.WorkstationBlock;
import dev.bastion.workstation.WorkstationBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Turret upgrades (0.6.0, spec 2026-11-21 "Upgrade turret Mk2/Mk3"): Mk2 modules hit harder on the same base, the Mk3
 * ones need the Large Turret Base, Augment Cores make them at the stations and wait for research.
 */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class UpgradeTests {
    private static final String ARENA = "arena", RANGE = "range";
    private static final BlockPos LARGE = new BlockPos(2, 2, 5);
    private static final BlockPos BASE = new BlockPos(2, 2, 3);
    private static final BlockPos FAR = new BlockPos(9, 2, 3);
    private static final BlockPos STATION = new BlockPos(4, 2, 2);

    private static TurretBaseBlockEntity small(GameTestHelper helper, Item weapon, Item ammo, int count) {
        helper.setBlock(BASE, BastionBlocks.TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(BASE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
        turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(ammo, count));
        return turret;
    }

    /** GameTest leaves finished arenas in the world, so an armed turret would keep shooting later batches' mobs. */
    private static void disarm(TurretBaseBlockEntity turret) {
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, ItemStack.EMPTY);
    }

    /** Every hit the husk in front of a small base takes from {@code weapon} is {@code expected}, and there are a few. */
    private static void hitsFor(GameTestHelper helper, Item weapon, float expected) {
        TurretBaseBlockEntity turret = small(helper, weapon, BastionItems.KINETIC_ROUNDS.get(), 64);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, FAR);
        List<Float> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> onHurt = event -> {
            if (event.getEntity() == husk) hurts.add(event.getAmount());
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingHurtEvent.class, onHurt);
        helper.runAtTickTime(80, () -> {
            MinecraftForge.EVENT_BUS.unregister(onHurt);
            disarm(turret);
            helper.assertTrue(hurts.size() >= 3, "only " + hurts.size() + " hits on the husk, turret state " + turret.state());
            for (float amount : hurts) helper.assertTrue(Math.abs(amount - expected) < 1e-4, "a hit of " + amount + ", expected " + expected);
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 100, batch = "mk2ShootsHarder")
    public static void mk2ShootsHarder(GameTestHelper helper) {
        hitsFor(helper, BastionItems.MACHINE_GUN_TURRET_MK2.get(), 3.5f);
    }

    @GameTest(template = ARENA, timeoutTicks = 100, batch = "mk1ShootsAsBefore")
    public static void mk1ShootsAsBefore(GameTestHelper helper) {
        hitsFor(helper, BastionItems.MACHINE_GUN_TURRET.get(), 2.5f);
    }

    /** A Mk2 draws its Mk1's model; the Mk1 keeps its model, its tooltip key and its base (old worlds unchanged). */
    @GameTest(template = ARENA, batch = "mk1KeepsItsModelAndTooltip")
    public static void mk1KeepsItsModelAndTooltip(GameTestHelper helper) {
        WeaponModuleItem mk1 = BastionItems.MACHINE_GUN_TURRET.get(), mk2 = BastionItems.MACHINE_GUN_TURRET_MK2.get();
        helper.assertTrue(mk1.modelName().equals("machine_gun_turret") && !mk1.mk2(), "Mk1 model " + mk1.modelName());
        helper.assertTrue(mk2.modelName().equals("machine_gun_turret") && mk2.mk2(), "Mk2 model " + mk2.modelName());
        helper.assertTrue(mk1.abilityKey().equals("tooltip.bastion.weapon.machine_gun_turret.ability"), "Mk1 key " + mk1.abilityKey());
        helper.assertTrue(mk2.abilityKey().equals("tooltip.bastion.weapon.machine_gun_turret_mk2.ability"), "Mk2 key " + mk2.abilityKey());
        helper.assertTrue(BastionItems.SHOTGUN_TURRET_MK2.get().kind() == BaseKind.STANDARD, "Shotgun Mk2 left the small base");
        helper.assertTrue(BastionItems.SHOTGUN_TURRET_MK2.get().modelName().equals("shotgun_turret"), "Shotgun Mk2 model");
        helper.succeed();
    }

    private static WorkstationBlockEntity station(GameTestHelper helper, RegistryObject<WorkstationBlock> block) {
        block.get().placeAt(helper.getLevel(), helper.absolutePos(STATION), Direction.NORTH);
        helper.setBlock(STATION.east(), BastionBlocks.CREATIVE_POWER_SOURCE.get());
        return (WorkstationBlockEntity) helper.getBlockEntity(STATION);
    }

    /** The selected recipe at {@code station} turns the stacks fed in from above into {@code result}. */
    static void stationMakes(GameTestHelper helper, RegistryObject<WorkstationBlock> block, String recipe, List<ItemStack> inputs, Item result) {
        // The GameTest world met research before these nodes existed (it starts with every node there was then).
        for (String node : List.of("augment_core_mk2", "augment_core_mk3", "anti_air")) ResearchData.get(helper.getLevel().getServer()).add(node);
        WorkstationBlockEntity station = station(helper, block);
        station.selectRecipe(Bastion.id("workstation/" + block.getId().getPath() + "/" + recipe));
        IItemHandler belt = helper.getBlockEntity(STATION).getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP)
                .orElseThrow(IllegalStateException::new);
        for (ItemStack stack : inputs) helper.assertTrue(ItemHandlerHelper.insertItem(belt, stack.copy(), false).isEmpty(), "refused " + stack);
        helper.succeedWhen(() -> helper.assertTrue(station.items().getStackInSlot(WorkstationBlockEntity.OUTPUT).is(result),
                "no " + result + " yet, progress " + station.progress()));
    }

    @GameTest(template = ARENA, timeoutTicks = 300, batch = "moduleWorkstationMakesMk2")
    public static void moduleWorkstationMakesMk2(GameTestHelper helper) {
        stationMakes(helper, BastionBlocks.MODULE_WORKSTATION, "machine_gun_turret_mk2",
                List.of(new ItemStack(BastionItems.MACHINE_GUN_TURRET.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK2.get())),
                BastionItems.MACHINE_GUN_TURRET_MK2.get());
    }

    @GameTest(template = ARENA, batch = "augmentCoresNeedResearch")
    public static void augmentCoresNeedResearch(GameTestHelper helper) {
        helper.assertTrue(ResearchTree.unlocking(BastionItems.AUGMENT_CORE_MK2.get()).stream().map(ResearchNode::id).toList()
                .equals(List.of("augment_core_mk2")), "Augment Core Mk2 is not behind its node");
        helper.assertTrue(ResearchTree.unlocking(BastionItems.AUGMENT_CORE_MK3.get()).stream().map(ResearchNode::id).toList()
                .equals(List.of("augment_core_mk3")), "Augment Core Mk3 is not behind its node");
        helper.assertTrue(ResearchTree.get("augment_core_mk3").parents().equals(List.of("augment_core_mk2")), "Mk3 core does not follow Mk2");
        helper.assertTrue(ResearchTree.unlocking(BastionItems.MACHINE_GUN_TURRET_MK2.get()).stream().anyMatch(n -> n.id().equals("augment_core_mk2")),
                "Machine Gun Mk2 is not opened by the Mk2 core");
        helper.succeed();
    }

    // --- Mk3 on the Large Turret Base ---------------------------------------------------------------

    private static TurretBaseBlockEntity large(GameTestHelper helper, Item weapon, Item ammo, int count) {
        LargeTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(LARGE), BastionBlocks.LARGE_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(LARGE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
        if (count > 0) turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(ammo, count));
        return turret;
    }

    /** A husk that takes many hits (health {@code health}) {@code dx} blocks in front of the large base. */
    private static LivingEntity sturdyHusk(GameTestHelper helper, int dx, double health) {
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, LARGE.offset(dx, 0, 1));
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        husk.setHealth((float) health);
        return husk;
    }

    /** {@code mk3} mounts on the Large Turret Base only; its Mk2 stays a small-base module. */
    static void needsTheLargeBase(GameTestHelper helper, Item mk3, Item mk2) {
        LargeTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(LARGE), BastionBlocks.LARGE_TURRET_BASE.get());
        TurretBaseBlockEntity large = (TurretBaseBlockEntity) helper.getBlockEntity(LARGE);
        BlockPos smallPos = new BlockPos(10, 2, 5);
        helper.setBlock(smallPos, BastionBlocks.TURRET_BASE.get());
        TurretBaseBlockEntity small = (TurretBaseBlockEntity) helper.getBlockEntity(smallPos);
        helper.assertTrue(large.inventory().isItemValid(TurretInventory.WEAPON, new ItemStack(mk3)), "large base refuses " + mk3);
        helper.assertTrue(!small.inventory().isItemValid(TurretInventory.WEAPON, new ItemStack(mk3)), "small base takes " + mk3);
        helper.assertTrue(!large.inventory().isItemValid(TurretInventory.WEAPON, new ItemStack(mk2)), "large base takes " + mk2);
        helper.assertTrue(((WeaponModuleItem) mk3).kind() == BaseKind.LARGE && ((WeaponModuleItem) mk3).floorOnly(), mk3 + " is not a floor-only large module");
        helper.succeed();
    }

    @GameTest(template = RANGE, batch = "autocannonNeedsTheLargeBase")
    public static void autocannonNeedsTheLargeBase(GameTestHelper helper) {
        needsTheLargeBase(helper, BastionItems.AUTOCANNON_TURRET.get(), BastionItems.MACHINE_GUN_TURRET_MK2.get());
    }

    /** Heavy rounds of exactly the JSON damage, and a long burst overheats it. */
    @GameTest(template = RANGE, timeoutTicks = 440, batch = "autocannonHitsHard")
    public static void autocannonHitsHard(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.AUTOCANNON_TURRET.get(), BastionItems.CREATIVE_AMMO.get(), 1);
        LivingEntity husk = sturdyHusk(helper, 11, 1000);
        // ~68 damage a second: Resistance IV (after the hurt event, which still reads 8) keeps it alive until the overheat.
        husk.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 1000, 3));
        List<Float> hurts = new ArrayList<>();
        boolean[] overheated = {false};
        Consumer<LivingHurtEvent> onHurt = event -> {
            if (event.getEntity() != husk) return;
            hurts.add(event.getAmount());
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingHurtEvent.class, onHurt);
        helper.onEachTick(() -> {
            if (turret.state() == TurretState.OVERHEAT) overheated[0] = true;
        });
        helper.runAtTickTime(420, () -> {
            MinecraftForge.EVENT_BUS.unregister(onHurt);
            disarm(turret);
            helper.assertTrue(hurts.size() >= 5, "only " + hurts.size() + " hits, state " + turret.state());
            for (float amount : hurts) helper.assertTrue(Math.abs(amount - 8f) < 1e-4, "a hit of " + amount + ", expected 8");
            helper.assertTrue(overheated[0], "never overheated in 420 ticks of fire, heat " + turret.heat());
            helper.succeed();
        });
    }

    /** The barrels must spin to min_spin_to_fire (0.3) before the Autocannon may fire (review: the hit-time check could not tell). */
    @GameTest(template = RANGE, batch = "autocannonWaitsForItsBarrels")
    public static void autocannonWaitsForItsBarrels(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.AUTOCANNON_TURRET.get(), BastionItems.KINETIC_ROUNDS.get(), 0);
        dev.bastion.weapon.StatSheet stats = dev.bastion.weapon.StatSheet.of(turret.inventory().weaponData(), turret.tier(),
                turret.inventory().modifierEffect());
        dev.bastion.weapon.WeaponType type = dev.bastion.registry.BastionWeaponTypes.AUTOCANNON.get();
        dev.bastion.weapon.WeaponState state = turret.weaponState();
        disarm(turret);
        state.spin = 0.2f;
        helper.assertTrue(!type.ready(stats, state), "fires at spin 0.2");
        state.spin = 0.3f;
        helper.assertTrue(type.ready(stats, state), "holds fire at spin 0.3");
        helper.succeed();
    }

    /** Records every hurt {@code target} takes into {@code hurts}; unregister the returned listener before succeeding. */
    private static Consumer<LivingHurtEvent> listen(LivingEntity target, List<Float> hurts) {
        Consumer<LivingHurtEvent> listener = event -> {
            if (event.getEntity() == target) hurts.add(event.getAmount());
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingHurtEvent.class, listener);
        return listener;
    }

    @GameTest(template = ARENA, timeoutTicks = 400, batch = "assemblerMakesTheAutocannon")
    public static void assemblerMakesTheAutocannon(GameTestHelper helper) {
        stationMakes(helper, BastionBlocks.PART_ASSEMBLER, "autocannon_turret",
                List.of(new ItemStack(BastionItems.MACHINE_GUN_TURRET_MK2.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK3.get()),
                        new ItemStack(part("autocannon_barrels")), new ItemStack(part("autocannon_drum"))),
                BastionItems.AUTOCANNON_TURRET.get());
    }

    static Item part(String name) {
        return BastionItems.PARTS.stream().filter(p -> p.getId().getPath().equals(name)).findFirst().orElseThrow().get();
    }

    // --- Flak Cannon ---------------------------------------------------------------------------------

    @GameTest(template = RANGE, batch = "flakCannonNeedsTheLargeBase")
    public static void flakCannonNeedsTheLargeBase(GameTestHelper helper) {
        needsTheLargeBase(helper, BastionItems.FLAK_CANNON_TURRET.get(), BastionItems.SHOTGUN_TURRET_MK2.get());
    }

    /** A bullet that flies its whole range without meeting anything reports where it ran out, once (Bullets.Hit.expired). */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "bulletsReportRunningOut")
    public static void bulletsReportRunningOut(GameTestHelper helper) {
        Vec3 start = helper.absoluteVec(new Vec3(2.5, 3.5, 3.5)), dir = new Vec3(1, 0, 0);
        List<Vec3> expired = new ArrayList<>();
        Bullets.launch(Bullets.create(helper.getLevel(), List.of(start), List.of(dir), 3, 6, 0, e -> true, new Bullets.Hit() {
            @Override
            public void hit(Bullets.Bullet bullet, net.minecraft.world.phys.EntityHitResult hit) {
            }

            @Override
            public void expired(Bullets.Bullet bullet, Vec3 at) {
                expired.add(at);
            }
        }));
        helper.runAtTickTime(6, () -> {
            helper.assertTrue(expired.size() == 1, "expired " + expired.size() + " times");
            helper.assertTrue(expired.get(0).distanceTo(start.add(dir.scale(6))) < 0.01, "ran out at " + expired.get(0));
            helper.succeed();
        });
    }

    /** A real shot at a husk: the pellets hit it and blow up on it. */
    @GameTest(template = RANGE, timeoutTicks = 300, batch = "flakCannonShootsDownAMob")
    public static void flakCannonShootsDownAMob(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.FLAK_CANNON_TURRET.get(), BastionItems.SCATTER_SHELLS.get(), 16);
        LivingEntity husk = sturdyHusk(helper, 14, 200);
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "husk untouched, state " + turret.state());
            disarm(turret);
        });
    }

    /** The wire format of TurretImpactEvent changed in 0.6.0 (float normals), so a 0.5.x side must be refused at login; 0.6.1 adds StunSync (16). */
    @GameTest(template = ARENA, batch = "networkProtocolFollowsTheImpactPacket")
    public static void networkProtocolFollowsTheImpactPacket(GameTestHelper helper) throws ReflectiveOperationException {
        java.lang.reflect.Field protocol = dev.bastion.network.BastionNetwork.class.getDeclaredField("PROTOCOL");
        protocol.setAccessible(true);
        helper.assertTrue("16".equals(protocol.get(null)), "network protocol " + protocol.get(null) + ", expected 16");
        helper.succeed();
    }

    private static final FlakCannonWeapon.Blast BLAST = new FlakCannonWeapon.Blast(1.5, 6f);

    private static Bullets.Hit pellet(GameTestHelper helper) {
        return FlakCannonWeapon.pellet(helper.getLevel(), 5f, BLAST, e -> Hitscan.canHit(e) && e instanceof LivingEntity,
                BastionDamageTypes.turretShot(helper.getLevel()));
    }

    private static LivingEntity sturdyAt(GameTestHelper helper, BlockPos pos) {
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, pos);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        husk.setHealth(1000);
        return husk;
    }

    /** A pellet that meets a mob hurts it (5) and blows up there: the mob takes the blast too (6 at the centre, at least 3). */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "flakPelletHitsAndBlasts")
    public static void flakPelletHitsAndBlasts(GameTestHelper helper) {
        LivingEntity husk = sturdyAt(helper, new BlockPos(7, 2, 3));
        List<Float> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = listen(husk, hurts);
        helper.runAtTickTime(2, () -> Bullets.launch(Bullets.create(helper.getLevel(), List.of(helper.absoluteVec(new Vec3(2.5, 3.0, 3.5))),
                List.of(new Vec3(1, 0, 0)), 4, 20, 0, e -> e == husk, pellet(helper))));
        helper.runAtTickTime(8, () -> {
            MinecraftForge.EVENT_BUS.unregister(listener);
            helper.assertTrue(hurts.stream().anyMatch(a -> Math.abs(a - 5f) < 1e-4), "no direct pellet hit (5): " + hurts);
            helper.assertTrue(hurts.stream().anyMatch(a -> a >= 3f - 1e-4 && a <= 6f + 1e-4 && Math.abs(a - 5f) > 1e-4) || hurts.size() >= 2,
                    "no blast after the hit: " + hurts);
            helper.assertTrue(hurts.size() == 2, "one pellet, one hit and one blast: " + hurts);
            helper.succeed();
        });
    }

    /** A pellet stopped by a block blows up there: a mob beside the impact, off the pellet's path, takes the blast only. */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "flakPelletBlastsOnABlock")
    public static void flakPelletBlastsOnABlock(GameTestHelper helper) {
        helper.setBlock(new BlockPos(6, 3, 3), net.minecraft.world.level.block.Blocks.STONE);
        LivingEntity husk = sturdyAt(helper, new BlockPos(5, 2, 4));
        List<Float> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = listen(husk, hurts);
        helper.runAtTickTime(2, () -> Bullets.launch(Bullets.create(helper.getLevel(), List.of(helper.absoluteVec(new Vec3(2.5, 3.5, 3.5))),
                List.of(new Vec3(1, 0, 0)), 4, 20, 0, e -> false, pellet(helper))));
        helper.runAtTickTime(8, () -> {
            MinecraftForge.EVENT_BUS.unregister(listener);
            helper.assertTrue(hurts.size() == 1 && hurts.get(0) >= 3f - 1e-4 && hurts.get(0) <= 6f + 1e-4, "blast beside the block: " + hurts);
            helper.assertBlockPresent(net.minecraft.world.level.block.Blocks.STONE, new BlockPos(6, 3, 3));
            helper.succeed();
        });
    }

    /** A pellet that flies its whole range without meeting anything goes out: no blast where it ended. */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "flakPelletFizzlesAtRange")
    public static void flakPelletFizzlesAtRange(GameTestHelper helper) {
        LivingEntity husk = sturdyAt(helper, new BlockPos(6, 2, 3));
        List<Float> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = listen(husk, hurts);
        helper.runAtTickTime(2, () -> Bullets.launch(Bullets.create(helper.getLevel(), List.of(helper.absoluteVec(new Vec3(2.5, 3.5, 3.5))),
                List.of(new Vec3(1, 0, 0)), 4, 3, 0, e -> false, pellet(helper))));
        helper.runAtTickTime(8, () -> {
            MinecraftForge.EVENT_BUS.unregister(listener);
            helper.assertTrue(hurts.isEmpty(), "a spent pellet blew up: " + hurts);
            helper.succeed();
        });
    }

    /** One Flak shot puts twelve pellets in the air. */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "flakFiresTwelvePellets")
    public static void flakFiresTwelvePellets(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.FLAK_CANNON_TURRET.get(), BastionItems.SCATTER_SHELLS.get(), 16);
        sturdyHusk(helper, 10, 1000);
        int[] last = {-1};
        int[] launched = {-1};
        helper.onEachTick(() -> {
            int active = Bullets.active(helper.getLevel());
            if (launched[0] < 0 && turret.inventory().getStackInSlot(TurretInventory.AMMO_START).getCount() < 16) launched[0] = active - last[0];
            last[0] = active;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(launched[0] >= 0, "no shot yet, state " + turret.state());
            helper.assertTrue(launched[0] == 12, launched[0] + " pellets in the first shot");
            disarm(turret);
        });
    }

    /**
     * With the default filter a pellet's blast hurts the husk, never a villager or a tame wolf beside it, and breaks no
     * block (a glass block beside it stays).
     */
    @GameTest(template = RANGE, timeoutTicks = 300, batch = "flakBlastSparesFriends")
    public static void flakBlastSparesFriends(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.FLAK_CANNON_TURRET.get(), BastionItems.SCATTER_SHELLS.get(), 16);
        LivingEntity husk = sturdyHusk(helper, 10, 200);
        Villager villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, LARGE.offset(10, 0, 2));
        Wolf wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, LARGE.offset(10, 0, 0));
        wolf.setTame(true);
        wolf.setOwnerUUID(UUID.randomUUID());
        BlockPos glass = LARGE.offset(11, 0, 1);
        helper.setBlock(glass, net.minecraft.world.level.block.Blocks.GLASS);
        List<LivingEntity> wronged = new ArrayList<>();
        Consumer<LivingHurtEvent> onHurt = event -> {
            if (event.getEntity() == villager || event.getEntity() == wolf) wronged.add(event.getEntity());
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingHurtEvent.class, onHurt);
        helper.runAtTickTime(260, () -> {
            MinecraftForge.EVENT_BUS.unregister(onHurt);
            disarm(turret);
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "husk untouched, state " + turret.state());
            helper.assertTrue(wronged.isEmpty(), "blasts hurt " + wronged);
            helper.assertBlockPresent(net.minecraft.world.level.block.Blocks.GLASS, glass);
            helper.succeed();
        });
    }

    // --- Anti-Air Turret -----------------------------------------------------------------------------

    @GameTest(template = RANGE, batch = "antiAirNeedsTheLargeBase")
    public static void antiAirNeedsTheLargeBase(GameTestHelper helper) {
        needsTheLargeBase(helper, BastionItems.ANTI_AIR_TURRET.get(), BastionItems.GUN_TURRET.get());
    }

    /** A phantom in the air (no AI, fire-proof so daylight does not count) takes 12 a bullet. */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "antiAirShootsFlyers")
    public static void antiAirShootsFlyers(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.ANTI_AIR_TURRET.get(), BastionItems.CREATIVE_AMMO.get(), 1);
        LivingEntity phantom = helper.spawnWithNoFreeWill(EntityType.PHANTOM, LARGE.offset(10, 6, 1));
        phantom.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        phantom.setHealth(1000);
        phantom.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 1000));
        List<Float> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = listen(phantom, hurts);
        helper.succeedWhen(() -> {
            helper.assertTrue(hurts.size() >= 2, hurts.size() + " hits on the phantom, state " + turret.state());
            for (float amount : hurts) helper.assertTrue(Math.abs(amount - 12f) < 1e-4, "a hit of " + amount + ", expected 12");
            MinecraftForge.EVENT_BUS.unregister(listener);
            disarm(turret);
        });
    }

    /** With no target the Anti-Air rests 35 degrees up (rest_pitch, user 2026-11-21 23:00): switched off and out of ammo alike. */
    @GameTest(template = RANGE, timeoutTicks = 60, batch = "antiAirRestsTiltedUp")
    public static void antiAirRestsTiltedUp(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.ANTI_AIR_TURRET.get(), BastionItems.CREATIVE_AMMO.get(), 0);
        turret.setEnabled(false);
        helper.runAtTickTime(10, () -> {
            helper.assertTrue(Math.abs(turret.pitch() + 35f) < 1e-3, "switched off, pitch " + turret.pitch() + ", expected -35 (35 up)");
            // Somewhere else first (as a world saved mid-aim), so the out-of-ammo check below sees it come back to rest.
            net.minecraft.nbt.CompoundTag tag = turret.saveWithoutMetadata();
            tag.putFloat("Pitch", 10f);
            turret.load(tag);
            helper.assertTrue(Math.abs(turret.pitch() - 10f) < 1e-3, "the pitch did not load: " + turret.pitch());
            turret.setEnabled(true);
        });
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(turret.state() == TurretState.NO_AMMO, "state " + turret.state() + ", expected NO_AMMO");
            helper.assertTrue(Math.abs(turret.pitch() + 35f) < 1e-3, "out of ammo, pitch " + turret.pitch() + ", expected -35 (35 up)");
            helper.succeed();
        });
    }

    /** A husk on the ground in range is never a target. */
    @GameTest(template = RANGE, timeoutTicks = 160, batch = "antiAirIgnoresGroundMobs")
    public static void antiAirIgnoresGroundMobs(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.ANTI_AIR_TURRET.get(), BastionItems.CREATIVE_AMMO.get(), 1);
        LivingEntity husk = sturdyHusk(helper, 10, 200);
        helper.runAtTickTime(120, () -> {
            disarm(turret);
            helper.assertTrue(husk.getHealth() == husk.getMaxHealth(), "the Anti-Air shot a husk on the ground");
            helper.succeed();
        });
    }

    /**
     * A blaze standing on the floor is a flying kind but not flying: never hurt while it stands. Blaze physics can lift it
     * off the floor now and then (a blaze in the air is a fair target), so the test fails only on a hit taken standing.
     * The turret is armed once it has landed (polled each tick).
     */
    @GameTest(template = RANGE, timeoutTicks = 170, batch = "antiAirSkipsAFlyerOnTheGround")
    public static void antiAirSkipsAFlyerOnTheGround(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.ANTI_AIR_TURRET.get(), BastionItems.CREATIVE_AMMO.get(), 1);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, ItemStack.EMPTY);
        LivingEntity blaze = helper.spawnWithNoFreeWill(EntityType.BLAZE, LARGE.offset(10, 0, 1));
        List<String> standingHits = new ArrayList<>();
        Consumer<LivingHurtEvent> onHurt = event -> {
            if (event.getEntity() == blaze && blaze.onGround()) standingHits.add(event.getSource().getMsgId() + "@" + helper.getTick());
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingHurtEvent.class, onHurt);
        // Armed once the blaze has landed, whenever that is (a slow first tick or two with more mods loaded made a fixed
        // "landed by tick 10" fail now and then).
        long[] armedAt = {-1};
        helper.onEachTick(() -> {
            if (armedAt[0] >= 0 || !blaze.onGround()) return;
            helper.assertTrue(!AntiAirWeapon.flying(blaze), "a standing blaze counts as flying");
            turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.ANTI_AIR_TURRET.get()));
            armedAt[0] = helper.getTick();
        });
        helper.runAtTickTime(130, () -> {
            MinecraftForge.EVENT_BUS.unregister(onHurt);
            disarm(turret);
            helper.assertTrue(armedAt[0] >= 0 && armedAt[0] <= 60, "the blaze had not landed by tick 60 (armed at " + armedAt[0] + ")");
            helper.assertTrue(standingHits.isEmpty(), "the blaze was hurt while standing: " + standingHits);
            helper.succeed();
        });
    }

    /** The flying rule: a phantom in the air yes; a zombie in mid-jump or knocked up no; a zombie on the ground no. */
    @GameTest(template = RANGE, batch = "antiAirFlyingRule")
    public static void antiAirFlyingRule(GameTestHelper helper) {
        LivingEntity phantom = helper.spawnWithNoFreeWill(EntityType.PHANTOM, LARGE.offset(4, 5, 1));
        LivingEntity zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, LARGE.offset(6, 0, 1));
        phantom.setOnGround(false);
        helper.assertTrue(AntiAirWeapon.flying(phantom), "a phantom in the air is not flying");
        zombie.setOnGround(true);
        helper.assertTrue(!AntiAirWeapon.flying(zombie), "a zombie on the ground is flying");
        zombie.setOnGround(false);
        zombie.setDeltaMovement(0, 0.42, 0);
        helper.assertTrue(!AntiAirWeapon.flying(zombie), "a jumping zombie is flying");
        // A Wither attacking from a hover has its gravity flag off-and-on (FlyingMoveControl, hoversInPlace false): it is a
        // flying kind whatever the flag says (review 2026-11-21). Made, not added, so it never starts its spawn blast.
        net.minecraft.world.entity.boss.wither.WitherBoss wither = EntityType.WITHER.create(helper.getLevel());
        wither.setOnGround(false);
        wither.setNoGravity(false);
        helper.assertTrue(AntiAirWeapon.flying(wither), "a Wither in the air with its gravity flag on is not flying");
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 400, batch = "assemblerMakesTheAntiAir")
    public static void assemblerMakesTheAntiAir(GameTestHelper helper) {
        stationMakes(helper, BastionBlocks.PART_ASSEMBLER, "anti_air_turret",
                List.of(new ItemStack(part("anti_air_barrels")), new ItemStack(part("anti_air_housing")), new ItemStack(part("anti_air_mount"))),
                BastionItems.ANTI_AIR_TURRET.get());
    }

    @GameTest(template = ARENA, timeoutTicks = 400, batch = "assemblerMakesTheFlakCannon")
    public static void assemblerMakesTheFlakCannon(GameTestHelper helper) {
        stationMakes(helper, BastionBlocks.PART_ASSEMBLER, "flak_cannon_turret",
                List.of(new ItemStack(BastionItems.SHOTGUN_TURRET_MK2.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK3.get()),
                        new ItemStack(part("flak_barrels")), new ItemStack(part("flak_magazine"))),
                BastionItems.FLAK_CANNON_TURRET.get());
    }
}
