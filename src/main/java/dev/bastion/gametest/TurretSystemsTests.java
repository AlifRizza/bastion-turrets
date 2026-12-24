package dev.bastion.gametest;

import net.minecraft.core.registries.BuiltInRegistries;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.Bastion;
import dev.bastion.config.BastionConfig;
import dev.bastion.modifier.ModifierItem;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.TurretBaseBlock;
import dev.bastion.turret.BaseKind;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretBaseItem;
import dev.bastion.turret.TurretHitboxEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.turret.TurretState;
import dev.bastion.turret.TurretTier;
import dev.bastion.weapon.types.RocketLauncherWeapon;
import dev.bastion.projectile.TurretRocketEntity;
import dev.bastion.turret.targeting.TargetFilter.Rule;
import dev.bastion.weapon.StatSheet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Fase 3-7 acceptance checks (PLAN 8): Machine Gun and Shotgun, modifiers, the target filter, redstone,
 * HP, the hitbox and destruction. Same arena rules as {@link TurretCombatTests}.
 */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class TurretSystemsTests {
    private static final String ARENA = "arena";
    private static final BlockPos BASE = new BlockPos(2, 2, 3);
    private static final BlockPos MID = new BlockPos(6, 2, 3);
    private static final BlockPos FAR = new BlockPos(9, 2, 3);

    private static TurretBaseBlockEntity turret(GameTestHelper helper, Item weapon, Item ammo, int count) {
        helper.setBlock(BASE, BastionBlocks.TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(BASE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
        if (count > 0) turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(ammo, count));
        return turret;
    }

    private static TurretBaseBlockEntity gun(GameTestHelper helper) {
        return turret(helper, BastionItems.GUN_TURRET.get(), BastionItems.KINETIC_ROUNDS.get(), 10);
    }

    private static void disarm(TurretBaseBlockEntity turret) {
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, ItemStack.EMPTY);
    }

    private static boolean untouched(LivingEntity entity) {
        return entity.getHealth() == entity.getMaxHealth();
    }

    // --- weapons ------------------------------------------------------------------------------

    @GameTest(template = ARENA, timeoutTicks = 200, batch = "machineGunKills")
    public static void machineGunKills(GameTestHelper helper) {
        TurretBaseBlockEntity turret = turret(helper, BastionItems.MACHINE_GUN_TURRET.get(), BastionItems.KINETIC_ROUNDS.get(), 64);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, FAR);
        helper.succeedWhen(() -> {
            helper.assertTrue(!husk.isAlive(), "husk still alive, state " + turret.state());
            disarm(turret);
        });
    }

    /**
     * Switched off mid-burst, the Machine Gun's barrels wind down (user 2026-10-21: they kept spinning): the spin falls to
     * 0 within spin_down_ticks (30) and the clients are told.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "machineGunSpinsDownWhenSwitchedOff")
    public static void machineGunSpinsDownWhenSwitchedOff(GameTestHelper helper) {
        TurretBaseBlockEntity turret = turret(helper, BastionItems.MACHINE_GUN_TURRET.get(), BastionItems.KINETIC_ROUNDS.get(), 64);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, FAR);
        husk.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        husk.setHealth(1000);
        long[] offAt = {-1};
        helper.onEachTick(() -> {
            if (offAt[0] < 0 && turret.weaponState().spin >= 0.5f) {
                turret.setEnabled(false);
                offAt[0] = helper.getTick();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(offAt[0] >= 0, "never spun up, state " + turret.state());
            helper.assertTrue(helper.getTick() >= offAt[0] + 40, "waiting for the spin-down");
            helper.assertTrue(turret.weaponState().spin == 0, "still spinning " + turret.weaponState().spin + " while off");
            turret.setEnabled(true);
            husk.discard();
            disarm(turret);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 200, batch = "shotgunHits")
    public static void shotgunHits(GameTestHelper helper) {
        TurretBaseBlockEntity turret = turret(helper, BastionItems.SHOTGUN_TURRET.get(), BastionItems.SCATTER_SHELLS.get(), 8);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, MID);
        helper.succeedWhen(() -> {
            helper.assertTrue(!untouched(husk), "shotgun never hit, state " + turret.state());
            helper.assertTrue(turret.inventory().getStackInSlot(TurretInventory.AMMO_START).getCount() < 8, "no shell spent");
            disarm(turret);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 200, batch = "creativeAmmoNeverRunsOut")
    public static void creativeAmmoNeverRunsOut(GameTestHelper helper) {
        // Shotgun, so the scatter-shell weapon proves Creative Ammo is not tied to one ammo tag.
        TurretBaseBlockEntity turret = turret(helper, BastionItems.SHOTGUN_TURRET.get(), BastionItems.CREATIVE_AMMO.get(), 1);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, MID);
        helper.succeedWhen(() -> {
            helper.assertTrue(!husk.isAlive(), "husk still alive, state " + turret.state());
            ItemStack ammo = turret.inventory().getStackInSlot(TurretInventory.AMMO_START);
            helper.assertTrue(ammo.is(BastionItems.CREATIVE_AMMO.get()) && ammo.getCount() == 1, "creative ammo was used up: " + ammo);
            disarm(turret);
        });
    }

    // --- mounting: floor, wall, ceiling ------------------------------------------------------------

    @GameTest(template = ARENA, batch = "mountFrameMatchesFacing")
    public static void mountFrameMatchesFacing(GameTestHelper helper) {
        for (Direction facing : Direction.values()) {
            helper.setBlock(BASE, BastionBlocks.TURRET_BASE.get().defaultBlockState().setValue(TurretBaseBlock.FACING, facing));
            TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(BASE);
            Vec3 up = turret.toWorld(new Vec3(0, 1, 0));
            helper.assertTrue(up.distanceTo(Vec3.atLowerCornerOf(facing.getNormal())) < 1e-4, facing + ": mount axis points to " + up);
            Vec3 v = new Vec3(0.3, -0.7, 0.2);
            helper.assertTrue(turret.toLocal(turret.toWorld(v)).distanceTo(v) < 1e-4, facing + ": toLocal does not undo toWorld");
            Vec3 face = Vec3.atCenterOf(helper.absolutePos(BASE)).subtract(Vec3.atLowerCornerOf(facing.getNormal()).scale(0.5));
            helper.assertTrue(turret.alongMount(0).distanceTo(face) < 1e-4, facing + ": mount does not start on the attached face");
        }
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200, batch = "wallTurretKills")
    public static void wallTurretKills(GameTestHelper helper) {
        BlockPos wall = new BlockPos(1, 4, 3);
        helper.setBlock(wall.west(), Blocks.STONE);
        TurretBaseBlockEntity turret = mounted(helper, wall, Direction.EAST);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, FAR);
        helper.succeedWhen(() -> {
            helper.assertTrue(!husk.isAlive(), "wall turret never killed the husk, state " + turret.state());
            disarm(turret);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 200, batch = "ceilingTurretKills")
    public static void ceilingTurretKills(GameTestHelper helper) {
        BlockPos ceiling = new BlockPos(5, 6, 3);
        helper.setBlock(ceiling.above(), Blocks.STONE);
        TurretBaseBlockEntity turret = mounted(helper, ceiling, Direction.DOWN);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, FAR);
        helper.succeedWhen(() -> {
            helper.assertTrue(!husk.isAlive(), "ceiling turret never killed the husk, state " + turret.state());
            disarm(turret);
        });
    }

    private static TurretBaseBlockEntity mounted(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, BastionBlocks.TURRET_BASE.get().defaultBlockState().setValue(TurretBaseBlock.FACING, facing));
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(pos);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.GUN_TURRET.get()));
        turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.KINETIC_ROUNDS.get(), 10));
        return turret;
    }

    // --- Sniper & Rocket Launcher ------------------------------------------------------------------

    @GameTest(template = ARENA, timeoutTicks = 200, batch = "sniperPierces")
    public static void sniperPierces(GameTestHelper helper) {
        TurretBaseBlockEntity turret = turret(helper, BastionItems.SNIPER_TURRET.get(), BastionItems.SNIPER_ROUNDS.get(), 10);
        LivingEntity front = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(7, 2, 3));
        LivingEntity back = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(9, 2, 3));
        helper.succeedWhen(() -> {
            helper.assertTrue(!front.isAlive() && !back.isAlive(), "husks alive, state " + turret.state());
            int used = 10 - turret.inventory().getStackInSlot(TurretInventory.AMMO_START).getCount();
            helper.assertTrue(used == 1, "expected one round through both husks, used " + used);
            disarm(turret);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 240, batch = "rocketKills")
    public static void rocketKills(GameTestHelper helper) {
        TurretBaseBlockEntity turret = turret(helper, BastionItems.ROCKET_LAUNCHER_TURRET.get(), BastionItems.ROCKETS.get(), 8);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, FAR);
        helper.succeedWhen(() -> {
            helper.assertTrue(!husk.isAlive(), "husk alive, state " + turret.state());
            disarm(turret);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 240, batch = "rocketSparesNonTargets")
    public static void rocketSparesNonTargets(GameTestHelper helper) {
        TurretBaseBlockEntity turret = turret(helper, BastionItems.ROCKET_LAUNCHER_TURRET.get(), BastionItems.ROCKETS.get(), 8);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, FAR);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, FAR.south());
        helper.succeedWhen(() -> {
            helper.assertTrue(!husk.isAlive(), "husk alive, state " + turret.state());
            helper.assertTrue(untouched(cow), "the blast hurt a cow the turret may not target: " + cow.getHealth());
            disarm(turret);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 120, batch = "rocketMinRange")
    public static void rocketMinRange(GameTestHelper helper) {
        TurretBaseBlockEntity turret = turret(helper, BastionItems.ROCKET_LAUNCHER_TURRET.get(), BastionItems.ROCKETS.get(), 8);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, BASE.east(3));
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(untouched(husk), "fired at a target inside min_range");
            helper.assertTrue(turret.inventory().getStackInSlot(TurretInventory.AMMO_START).getCount() == 8, "spent a rocket inside min_range");
            disarm(turret);
            helper.succeed();
        });
    }

    /**
     * Salvo (user 10-14): all four tubes in the same tick, side by side, at one target; then a full reload at the
     * single-mode rate, and the next salvo only once the last rocket has slid into its tube (user: it used to launch
     * before the rocket showed).
     */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "rocketSalvo")
    public static void rocketSalvoFiresFourTogetherThenReloadsAll(GameTestHelper helper) {
        TurretBaseBlockEntity turret = turret(helper, BastionItems.ROCKET_LAUNCHER_TURRET.get(), BastionItems.ROCKETS.get(), 16);
        turret.setSalvo(true);
        tanky(helper, FAR);
        List<Long> shots = shots(helper, turret, 16);
        long[] lastOneOut = {-1}; // before the second salvo: the last tick a single tube was still empty
        double[] closest = {-1};
        helper.onEachTick(() -> {
            if (shots.size() < 5 && Integer.bitCount(turret.weaponState().spentTubes) == 1) lastOneOut[0] = helper.getTick();
            if (closest[0] < 0 && shots.size() >= 4) closest[0] = closestPair(helper);
        });
        helper.runAtTickTime(280, () -> {
            long interval = Math.round(StatSheet.of(turret.inventory().weaponData(), TurretTier.T1).fireInterval());
            helper.assertTrue(shots.size() >= 5, "expected a second salvo by tick 280, shots at " + shots);
            helper.assertTrue(shots.get(3).equals(shots.get(0)), "the four should leave in the same tick: " + shots);
            helper.assertTrue(closest[0] > 0.2, "the four should leave side by side, one per tube; closest pair " + closest[0]);
            long gap = shots.get(4) - shots.get(3);
            helper.assertTrue(Math.abs(gap - 4 * interval) <= 3, "the next salvo should come four fire intervals ("
                    + 4 * interval + " ticks) later, came after " + gap + ": " + shots);
            long sinceLastReload = shots.get(4) - lastOneOut[0];
            helper.assertTrue(sinceLastReload > RocketLauncherWeapon.SLIDE_TICKS, "the second salvo left " + sinceLastReload
                    + " ticks after the last tube reloaded, before its rocket had slid in (" + RocketLauncherWeapon.SLIDE_TICKS + ")");
            disarm(turret);
            helper.succeed();
        });
    }

    /** Smallest distance between two rockets in flight in the test area, -1 with fewer than two. */
    private static double closestPair(GameTestHelper helper) {
        List<TurretRocketEntity> rockets = helper.getLevel().getEntitiesOfClass(TurretRocketEntity.class,
                new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(32));
        double closest = -1;
        for (int i = 0; i < rockets.size(); i++) {
            for (int j = i + 1; j < rockets.size(); j++) {
                double d = rockets.get(i).position().distanceTo(rockets.get(j).position());
                if (closest < 0 || d < closest) closest = d;
            }
        }
        return rockets.size() < 4 ? -1 : closest;
    }

    /** Single mode as before (one rocket per fire interval), and a spent tube reloads right after its shot. */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "rocketSingle")
    public static void rocketSingleFiresEveryIntervalAndReloadsAtOnce(GameTestHelper helper) {
        TurretBaseBlockEntity turret = turret(helper, BastionItems.ROCKET_LAUNCHER_TURRET.get(), BastionItems.ROCKETS.get(), 16);
        tanky(helper, FAR);
        List<Long> shots = shots(helper, turret, 16);
        long[] spentSince = {-1}, longestSpent = {-1};
        helper.onEachTick(() -> {
            if (turret.weaponState().spentTubes == 0) {
                spentSince[0] = -1;
            } else {
                if (spentSince[0] < 0) spentSince[0] = helper.getTick();
                longestSpent[0] = Math.max(longestSpent[0], helper.getTick() - spentSince[0]);
            }
        });
        helper.runAtTickTime(160, () -> {
            long interval = Math.round(StatSheet.of(turret.inventory().weaponData(), TurretTier.T1).fireInterval());
            helper.assertTrue(shots.size() >= 3, "expected three rockets by tick 160, shots at " + shots);
            for (int i = 1; i < shots.size(); i++) {
                helper.assertTrue(Math.abs(shots.get(i) - shots.get(i - 1) - interval) <= 1, "single mode should fire every " + interval + " ticks: " + shots);
            }
            helper.assertTrue(longestSpent[0] >= 0, "no tube was ever spent");
            helper.assertTrue(longestSpent[0] <= 10, "a tube stayed empty " + longestSpent[0] + " ticks (single mode reloads it 8 after the shot)");
            disarm(turret);
            helper.succeed();
        });
    }

    /** A husk the rockets can keep hitting for the whole test. */
    private static void tanky(GameTestHelper helper, BlockPos pos) {
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, pos);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2000);
        husk.setHealth(2000);
    }

    /** The tick of every launch, read off the ammo: one Rockets item per rocket. */
    static List<Long> shots(GameTestHelper helper, TurretBaseBlockEntity turret, int count) {
        List<Long> shots = new ArrayList<>();
        int[] left = {count};
        helper.onEachTick(() -> {
            int now = turret.inventory().getStackInSlot(TurretInventory.AMMO_START).getCount();
            for (; left[0] > now; left[0]--) shots.add(helper.getTick());
        });
        return shots;
    }

    // --- modifiers ----------------------------------------------------------------------------

    @GameTest(template = ARENA, batch = "modifiersApply")
    public static void modifiersApply(GameTestHelper helper) {
        TurretBaseBlockEntity turret = gun(helper);
        float baseRange = StatSheet.of(turret.inventory().weaponData(), TurretTier.T1).range();
        turret.inventory().setStackInSlot(TurretInventory.MODIFIER_START, new ItemStack(BastionItems.RANGE_MODULE.get()));
        float range = StatSheet.of(turret.inventory().weaponData(), TurretTier.T1, turret.inventory().modifierEffect()).range();
        helper.assertTrue(Math.abs(range - baseRange * 1.25f) < 1e-3, "Range Module: expected " + baseRange * 1.25f + ", got " + range);

        turret.inventory().setStackInSlot(TurretInventory.MODIFIER_START, new ItemStack(BastionItems.OVERCLOCK.get()));
        float expected = BastionConfig.maxHealth(TurretTier.T1) * 0.85f;
        helper.assertTrue(Math.abs(turret.maxHealth() - expected) < 1e-3, "Overclock: max HP " + turret.maxHealth() + ", expected " + expected);
        disarm(turret);
        helper.succeed();
    }

    /** Choke Module: Shotgun only, 40% tighter spread; refused next to another weapon, idle after a weapon swap. */
    @GameTest(template = ARENA, batch = "chokeFitsShotgunOnly")
    public static void chokeFitsShotgunOnly(GameTestHelper helper) {
        TurretBaseBlockEntity turret = gun(helper);
        TurretInventory inventory = turret.inventory();
        ItemStack choke = new ItemStack(BastionItems.CHOKE_MODULE.get());
        helper.assertTrue(!inventory.isItemValid(TurretInventory.MODIFIER_START, choke), "Choke Module accepted next to a Gun");

        inventory.setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.SHOTGUN_TURRET.get()));
        helper.assertTrue(inventory.isItemValid(TurretInventory.MODIFIER_START, choke), "Choke Module refused next to a Shotgun");
        float base = StatSheet.of(inventory.weaponData(), TurretTier.T1).spread();
        inventory.setStackInSlot(TurretInventory.MODIFIER_START, choke);
        float choked = StatSheet.of(inventory.weaponData(), TurretTier.T1, inventory.modifierEffect()).spread();
        helper.assertTrue(Math.abs(choked - base * 0.6f) < 1e-3, "spread " + choked + ", expected " + base * 0.6f);

        inventory.setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.GUN_TURRET.get()));
        helper.assertTrue(inventory.modifierEffect().spread() == 0 && inventory.inactiveModifier(TurretInventory.MODIFIER_START),
                "the Choke Module still works on a Gun");
        disarm(turret);
        helper.succeed();
    }

    /** Creative tabs: bases (+ tools), weapon modules, ammo, modules, workstations, parts apart; every Bastion item in exactly one of them. */
    @GameTest(template = ARENA, batch = "creativeTabsSortItems")
    public static void creativeTabsSortItems(GameTestHelper helper) {
        var params = new CreativeModeTab.ItemDisplayParameters(helper.getLevel().enabledFeatures(), true, helper.getLevel().registryAccess());
        List<CreativeModeTab> tabs = List.of(BastionItems.TAB.get(), BastionItems.WEAPONS_TAB.get(), BastionItems.AMMO_TAB.get(), BastionItems.MODULES_TAB.get(),
                BastionItems.WORKSHOP_TAB.get(), BastionItems.PARTS_TAB.get());
        tabs.forEach(tab -> tab.buildContents(params));
        for (var entry : BastionItems.REGISTER.getEntries()) {
            long in = tabs.stream().filter(tab -> tab.contains(new ItemStack(entry.get()))).count();
            helper.assertTrue(in == 1, entry.getId() + " is in " + in + " tabs");
        }
        helper.assertTrue(BastionItems.TAB.get().contains(new ItemStack(BastionItems.REPAIR_KIT.get())), "repair kit not with the bases");
        helper.assertTrue(BastionItems.WEAPONS_TAB.get().contains(new ItemStack(BastionItems.TESLA_TURRET.get())), "Tesla not with the weapons");
        helper.assertTrue(BastionItems.AMMO_TAB.get().contains(new ItemStack(BastionItems.CREATIVE_AMMO.get())), "Creative Ammo not with the ammo");
        helper.assertTrue(BastionItems.MODULES_TAB.get().contains(new ItemStack(BastionItems.CHOKE_MODULE.get())), "Choke not with the modules");
        helper.assertTrue(BastionItems.WORKSHOP_TAB.get().contains(new ItemStack(BastionItems.PART_ASSEMBLER.get())), "Part Assembler not in the workshop tab");
        helper.assertTrue(BastionItems.PARTS_TAB.get().contains(new ItemStack(BastionItems.PARTS.get(0).get())), "parts not in the parts tab");
        for (TurretTier tier : List.of(TurretTier.T2, TurretTier.T3)) { // ready-made T2/T3 bases (user 2026-10-07)
            helper.assertTrue(BastionItems.TAB.get().contains(TurretBaseItem.withTier(BastionItems.TURRET_BASE.get(), tier)), tier + " base missing");
            helper.assertTrue(BastionItems.TAB.get().contains(TurretBaseItem.withTier(BastionItems.LARGE_TURRET_BASE.get(), tier)), tier + " large base missing");
            helper.assertTrue(BastionItems.TAB.get().contains(TurretBaseItem.withTier(BastionItems.FORTRESS_TURRET_BASE.get(), tier)), tier + " Fortress missing");
        }
        helper.succeed();
    }

    /** The Shift tooltip of a module lists the turrets it changes something on, not every turret it fits (user 2026-10-07). */
    @GameTest(template = ARENA, batch = "moduleListsTurretsItWorksOn")
    public static void moduleListsTurretsItWorksOn(GameTestHelper helper) {
        helper.assertTrue(Set.copyOf(worksOn(BastionItems.COOLANT_LOOP)).equals(Set.of("machine_gun", "machine_gun_mk2", "autocannon", "plasma_repeater", "plasma_repeater_mk2", "hyperion_array")), "Coolant Loop: " + worksOn(BastionItems.COOLANT_LOOP));
        helper.assertTrue(Set.copyOf(worksOn(BastionItems.PENETRATOR)).equals(Set.of("gun", "gun_mk2", "executioner", "machine_gun", "machine_gun_mk2", "autocannon", "shotgun", "shotgun_mk2", "flak_cannon", "sniper", "sniper_mk2", "reaper", "railgun", "railgun_mk2", "anti_air", "anti_air_mk2", "skyguard")),
                "Penetrator: " + worksOn(BastionItems.PENETRATOR));
        helper.assertTrue(Set.copyOf(worksOn(BastionItems.CHOKE_MODULE)).equals(Set.of("shotgun", "shotgun_mk2", "flak_cannon")), "Choke: " + worksOn(BastionItems.CHOKE_MODULE));
        List<String> amplified = worksOn(BastionItems.DAMAGE_AMPLIFIER), recycled = worksOn(BastionItems.AMMO_RECYCLER);
        helper.assertTrue(!amplified.contains("repulsor") && !amplified.contains("repulsor_dome") && amplified.contains("tesla"), "Damage Amplifier: " + amplified);
        helper.assertTrue(!recycled.contains("tesla") && !recycled.contains("repulsor") && recycled.contains("railgun"), "Ammo Recycler: " + recycled);
        helper.assertTrue(amplified.contains("ion_rifle") && !recycled.contains("ion_rifle"), "Ion Rifle: amplified " + amplified + ", recycled " + recycled);
        long weapons = BuiltInRegistries.ITEM.stream().filter(i -> i instanceof WeaponModuleItem w && w.data() != null && w.kind() != BaseKind.MAKESHIFT).count(); // early weapons take no modifiers
        helper.assertTrue(worksOn(BastionItems.RANGE_MODULE).size() == weapons, "Range Module: " + worksOn(BastionItems.RANGE_MODULE));
        helper.succeed();
    }

    private static List<String> worksOn(RegistryObject<ModifierItem> module) {
        return module.get().worksOn().stream().map(w -> w.weaponId().getPath()).toList();
    }

    // --- target filter ------------------------------------------------------------------------

    @GameTest(template = ARENA, timeoutTicks = 200, batch = "alwaysRuleTargetsPassive")
    public static void alwaysRuleTargetsPassive(GameTestHelper helper) {
        TurretBaseBlockEntity turret = gun(helper);
        turret.filter().rules.put(new ResourceLocation("cow"), Rule.ALWAYS);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, FAR);
        helper.succeedWhen(() -> {
            helper.assertTrue(!untouched(cow), "the always-rule cow was never shot, state " + turret.state());
            disarm(turret);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 200, batch = "neverRuleSparesHostile")
    public static void neverRuleSparesHostile(GameTestHelper helper) {
        TurretBaseBlockEntity turret = gun(helper);
        turret.filter().rules.put(new ResourceLocation("husk"), Rule.NEVER);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, FAR);
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(untouched(husk), "shot a never-rule husk");
            helper.assertTrue(turret.state() == TurretState.IDLE, "expected IDLE, got " + turret.state());
            disarm(turret);
            helper.succeed();
        });
    }

    // --- on/off -------------------------------------------------------------------------------

    @GameTest(template = ARENA, timeoutTicks = 200, batch = "redstoneDisables")
    public static void redstoneDisables(GameTestHelper helper) {
        TurretBaseBlockEntity turret = gun(helper);
        helper.setBlock(BASE.north(), Blocks.REDSTONE_BLOCK);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, FAR);
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(untouched(husk), "fired while powered");
            helper.assertTrue(turret.state() == TurretState.DISABLED, "expected DISABLED, got " + turret.state());
            // Inverted: the same signal now switches it on.
            turret.setRedstoneInverted(true);
        });
        helper.runAtTickTime(180, () -> {
            helper.assertTrue(!untouched(husk), "inverted redstone did not enable the turret, state " + turret.state());
            disarm(turret);
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 200, batch = "switchedOff")
    public static void switchedOff(GameTestHelper helper) {
        TurretBaseBlockEntity turret = gun(helper);
        turret.setEnabled(false);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, FAR);
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(untouched(husk), "fired while switched off");
            helper.assertTrue(turret.state() == TurretState.DISABLED, "expected DISABLED, got " + turret.state());
            disarm(turret);
            helper.succeed();
        });
    }

    // --- health -------------------------------------------------------------------------------

    @GameTest(template = ARENA, timeoutTicks = 100, batch = "hitboxForwardsDamage")
    public static void hitboxForwardsDamage(GameTestHelper helper) {
        helper.setBlock(BASE, BastionBlocks.TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(BASE);
        helper.succeedWhen(() -> {
            List<TurretHitboxEntity> hitboxes = helper.getLevel().getEntitiesOfClass(TurretHitboxEntity.class,
                    new AABB(helper.absolutePos(BASE)).inflate(1));
            helper.assertTrue(hitboxes.size() == 1, "expected one hitbox, found " + hitboxes.size());
            float before = turret.health();
            hitboxes.get(0).hurt(helper.getLevel().damageSources().generic(), 10);
            helper.assertTrue(turret.health() == before, "environmental damage must not reach the turret");
            hitboxes.get(0).hurt(helper.getLevel().damageSources().explosion(null, null), 10);
            helper.assertTrue(Math.abs(turret.health() - (before - 10)) < 1e-3, "hitbox did not forward damage: " + turret.health());
        });
    }

    /**
     * Pushed off (a blast's knockback) or carried off (a mob it rides), the hitbox is back on its base: it used to drift away
     * for good, an invisible "turret" far from any turret that mobs kept chasing (user 2026-10-27).
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "hitboxStaysOnItsBase")
    public static void hitboxStaysOnItsBase(GameTestHelper helper) {
        helper.setBlock(BASE, BastionBlocks.TURRET_BASE.get());
        TurretHitboxEntity[] hitbox = {null};
        Vec3[] home = {null};
        long[] pushed = {-1};
        helper.onEachTick(() -> {
            if (hitbox[0] != null) return;
            List<TurretHitboxEntity> found = helper.getLevel().getEntitiesOfClass(TurretHitboxEntity.class, new AABB(helper.absolutePos(BASE)).inflate(1));
            if (found.size() != 1) return;
            hitbox[0] = found.get(0);
            home[0] = hitbox[0].position();
            hitbox[0].setDeltaMovement(0.8, 1.5, 0.8);
            hitbox[0].startRiding(helper.spawnWithNoFreeWill(EntityType.COW, MID), true);
            pushed[0] = helper.getTick();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(pushed[0] >= 0 && helper.getTick() >= pushed[0] + 10, "not pushed yet");
            helper.assertTrue(hitbox[0].isAlive() && !hitbox[0].isPassenger(), "it rides " + hitbox[0].getVehicle());
            helper.assertTrue(hitbox[0].position().distanceTo(home[0]) < 0.01, "it drifted to " + hitbox[0].position() + " from " + home[0]);
        });
    }

    /**
     * Hostile mobs seek out turrets (TurretAggro). Armed, so the base is solid up to the weapon, but without ammo,
     * so the turret cannot kill the zombie first.
     */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = "zombieAttacksTurret")
    public static void zombieAttacksTurret(GameTestHelper helper) {
        TurretBaseBlockEntity turret = turret(helper, BastionItems.GUN_TURRET.get(), BastionItems.KINETIC_ROUNDS.get(), 0);
        helper.spawn(EntityType.ZOMBIE, MID);
        helper.succeedWhen(() -> helper.assertTrue(turret.health() < turret.maxHealth(), "zombie never hit the turret"));
    }

    @GameTest(template = ARENA, batch = "repairAndUpgrade")
    public static void repairAndUpgrade(GameTestHelper helper) {
        helper.setBlock(BASE, BastionBlocks.TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(BASE);
        turret.takeDamage(helper.getLevel().damageSources().generic(), 50);
        turret.repair(20);
        helper.assertTrue(Math.abs(turret.health() - (turret.maxHealth() - 30)) < 1e-3, "repair: HP " + turret.health());
        helper.assertTrue(!turret.upgradeTo(TurretTier.T3), "a T1 base must not jump to T3");
        helper.assertTrue(turret.upgradeTo(TurretTier.T2), "T1 -> T2 upgrade refused");
        helper.assertTrue(turret.tier() == TurretTier.T2 && turret.health() == turret.maxHealth(), "upgrade must give full T2 HP");
        helper.succeed();
    }

    /** A base saved with Invulnerable (/bastiondev turrets ... true, user 2026-10-27) takes no damage and keeps the flag. */
    @GameTest(template = ARENA, batch = "invulnerableTurretTakesNoDamage")
    public static void invulnerableTurretTakesNoDamage(GameTestHelper helper) {
        helper.setBlock(BASE, BastionBlocks.TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(BASE);
        CompoundTag tag = turret.saveWithoutMetadata();
        tag.putBoolean("Invulnerable", true);
        turret.load(tag);
        helper.assertTrue(!turret.takeDamage(helper.getLevel().damageSources().generic(), 10_000), "an invulnerable turret took damage");
        helper.assertTrue(turret.health() == turret.maxHealth(), "HP " + turret.health() + " of " + turret.maxHealth());
        helper.assertBlockPresent(BastionBlocks.TURRET_BASE.get(), BASE);
        helper.assertTrue(turret.saveWithoutMetadata().getBoolean("Invulnerable"), "the flag was not saved");
        helper.succeed();
    }

    /** 0 HP (user 2026-10-07): the weapon and the ammo are lost, the modules drop, the base drops damaged. */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "destroyedLosesWeaponAndAmmo")
    public static void destroyedLosesWeaponAndAmmo(GameTestHelper helper) {
        // Asserts no rounds lie around: clear what an earlier test may have left at this arena spot.
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(BASE)).inflate(3)).forEach(ItemEntity::discard);
        TurretBaseBlockEntity turret = gun(helper);
        turret.inventory().setStackInSlot(TurretInventory.MODIFIER_START, new ItemStack(BastionItems.RANGE_MODULE.get()));
        turret.takeDamage(helper.getLevel().damageSources().generic(), 10_000);
        helper.assertBlockPresent(Blocks.AIR, BASE);
        helper.assertItemEntityPresent(BastionItems.DAMAGED_TURRET_BASE.get(), BASE, 2);
        helper.assertItemEntityPresent(BastionItems.RANGE_MODULE.get(), BASE, 2);
        helper.assertItemEntityNotPresent(BastionItems.GUN_TURRET.get(), BASE, 2);
        helper.assertItemEntityNotPresent(BastionItems.KINETIC_ROUNDS.get(), BASE, 2);
        helper.succeed();
    }

    /** A destroyed T3 drops a damaged base that remembers T3 (the Part Assembler restores it as T3), not a T2 base. */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "destroyedT3KeepsTierOnDamagedBase")
    public static void destroyedT3KeepsTierOnDamagedBase(GameTestHelper helper) {
        helper.setBlock(BASE, BastionBlocks.TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(BASE);
        turret.upgradeTo(TurretTier.T2);
        turret.upgradeTo(TurretTier.T3);
        turret.takeDamage(helper.getLevel().damageSources().generic(), 10_000);
        helper.assertItemEntityNotPresent(BastionItems.TURRET_BASE.get(), BASE, 2);
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(BASE)).inflate(2),
                e -> e.getItem().is(BastionItems.DAMAGED_TURRET_BASE.get()));
        helper.assertTrue(drops.size() == 1, "expected one damaged base drop, found " + drops.size());
        String tier = drops.get(0).getItem().getOrCreateTagElement("BlockEntityTag").getString("Tier");
        helper.assertTrue(tier.equals("T3"), "the damaged base must remember T3, got '" + tier + "'");
        helper.succeed();
    }
}
