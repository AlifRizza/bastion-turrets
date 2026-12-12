package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.research.ResearchTree;
import dev.bastion.turret.BaseKind;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponDataLoader;
import dev.bastion.turret.FortressTurretBaseBlock;
import dev.bastion.turret.ManualControl;
import dev.bastion.turret.TurretState;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.weapon.WeaponState;
import dev.bastion.weapon.types.AntiAirWeapon;
import dev.bastion.weapon.types.SkyguardWeapon;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Turret upgrades, fourth batch (0.6.0, spec 2026-12-12 "jalur Anti-Air"): Anti-Air Mk2 hits harder on the Large Turret
 * Base; the Skyguard (Mk3, Fortress Turret Base) aims three pods at up to three flyers; every Anti-Air shoots a target dummy
 * only once it hangs high up (user 2026-12-12 15:02).
 */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class AntiAirUpgradeTests {
    private static final String ARENA = "arena", RANGE = "range";
    private static final BlockPos LARGE = new BlockPos(2, 2, 5);
    /** The Skyguard's Fortress core: the range's middle, so flyers fit east, west and south of it (its front faces north). */
    private static final BlockPos CORE = new BlockPos(12, 2, 6);

    static TurretBaseBlockEntity large(GameTestHelper helper, Item weapon, Item ammo, int count) {
        LargeTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(LARGE), BastionBlocks.LARGE_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(LARGE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
        if (count > 0) turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(ammo, count));
        return turret;
    }

    /** A phantom that takes many hits: no AI, fire-proof (daylight), {@code health} max and current. */
    static LivingEntity phantom(GameTestHelper helper, BlockPos pos, double health) {
        LivingEntity phantom = helper.spawnWithNoFreeWill(EntityType.PHANTOM, pos);
        phantom.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        phantom.setHealth((float) health);
        phantom.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 2000));
        return phantom;
    }

    static TurretBaseBlockEntity fortress(GameTestHelper helper, Item weapon, Item ammo, int count) {
        FortressTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(CORE), BastionBlocks.FORTRESS_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(CORE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
        if (count > 0) turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(ammo, count));
        return turret;
    }

    static TurretBaseBlockEntity skyguard(GameTestHelper helper) {
        return fortress(helper, BastionItems.SKYGUARD_TURRET.get(), BastionItems.CREATIVE_AMMO.get(), 1);
    }

    /** A flyer {@code dx}, {@code dz} blocks off the Fortress's middle, 6 up (the range's air: x 1..24, z 1..11, y 1..10). */
    static LivingEntity flyer(GameTestHelper helper, double dx, double dz) {
        return phantom(helper, BlockPos.containing(CORE.getX() + 0.5 + dx, CORE.getY() + 6, CORE.getZ() + 0.5 + dz), 1000);
    }

    /** Pods aimed at {@code target} (their podTarget) that have fired. */
    static long podsOn(WeaponState state, LivingEntity target) {
        int n = 0;
        for (int i = 0; i < SkyguardWeapon.PODS; i++) if (state.podTarget[i] == target.getId() && state.podFiredAt[i] > 0) n++;
        return n;
    }

    static void assertRest(GameTestHelper helper, TurretBaseBlockEntity turret, String when) {
        WeaponState state = turret.weaponState();
        helper.assertTrue(!state.podsEngaged, when + ": the pods are still engaged");
        for (int i = 0; i < SkyguardWeapon.PODS; i++) {
            helper.assertTrue(Math.abs(Mth.wrapDegrees(state.podYaw[i] - SkyguardWeapon.restYaw(i))) < 1e-3 && Math.abs(state.podPitch[i] + 35) < 1e-3,
                    when + ": pod " + i + " at yaw " + state.podYaw[i] + " pitch " + state.podPitch[i] + ", rest " + SkyguardWeapon.restYaw(i) + " / -35");
        }
    }

    static WeaponData data(String weapon) {
        return WeaponDataLoader.get(Bastion.id(weapon));
    }

    // --- Mk2 ------------------------------------------------------------------------------------

    /** Same flyer as the Mk1's test (UpgradeTests.antiAirShootsFlyers), 16 a bullet. */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "antiAirMk2HitsHarder")
    public static void antiAirMk2HitsHarder(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.ANTI_AIR_TURRET_MK2.get(), BastionItems.CREATIVE_AMMO.get(), 1);
        LivingEntity target = phantom(helper, LARGE.offset(10, 6, 1), 1000);
        List<Float> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = GunUpgradeTests.listen(target, hurts);
        helper.succeedWhen(() -> {
            helper.assertTrue(hurts.size() >= 2, hurts.size() + " hits on the phantom, state " + turret.state());
            for (float amount : hurts) helper.assertTrue(Math.abs(amount - 16f) < 1e-4, "a hit of " + amount + ", expected 16");
            MinecraftForge.EVENT_BUS.unregister(listener);
            GunUpgradeTests.disarm(turret);
        });
    }

    @GameTest(template = RANGE, timeoutTicks = 160, batch = "antiAirMk2IgnoresGroundMobs")
    public static void antiAirMk2IgnoresGroundMobs(GameTestHelper helper) {
        TurretBaseBlockEntity turret = large(helper, BastionItems.ANTI_AIR_TURRET_MK2.get(), BastionItems.CREATIVE_AMMO.get(), 1);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, LARGE.offset(10, 0, 1));
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        husk.setHealth(200);
        helper.runAtTickTime(120, () -> {
            GunUpgradeTests.disarm(turret);
            helper.assertTrue(husk.getHealth() == husk.getMaxHealth(), "the Anti-Air Mk2 shot a husk on the ground");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 300, batch = "moduleWorkstationMakesAntiAirMk2")
    public static void moduleWorkstationMakesAntiAirMk2(GameTestHelper helper) {
        UpgradeTests.stationMakes(helper, BastionBlocks.MODULE_WORKSTATION, "anti_air_turret_mk2",
                List.of(new ItemStack(BastionItems.ANTI_AIR_TURRET.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK2.get())),
                BastionItems.ANTI_AIR_TURRET_MK2.get());
    }

    @GameTest(template = ARENA, batch = "antiAirMk2NeedsTheCoreResearchAndSharesTheMk1Model")
    public static void antiAirMk2NeedsTheCoreResearchAndSharesTheMk1Model(GameTestHelper helper) {
        var mk1 = BastionItems.ANTI_AIR_TURRET.get();
        var mk2 = BastionItems.ANTI_AIR_TURRET_MK2.get();
        helper.assertTrue(ResearchTree.unlocking(mk2).stream().anyMatch(n -> n.id().equals("augment_core_mk2")), "Anti-Air Mk2 is not opened by the Mk2 core");
        helper.assertTrue(mk2.modelName().equals("anti_air_turret") && mk2.mk2() && mk2.kind() == BaseKind.LARGE && mk2.floorOnly(),
                "Anti-Air Mk2 model " + mk2.modelName() + ", kind " + mk2.kind());
        helper.assertTrue(!mk1.mk2() && mk1.modelName().equals("anti_air_turret"), "Anti-Air Mk1 model " + mk1.modelName());
        helper.assertTrue(BastionItems.upgrades(mk1).get(0) == mk2, "Anti-Air upgrades: " + BastionItems.upgrades(mk1));
        helper.succeed();
    }

    // --- target dummy, high up only (every Anti-Air) ---------------------------------------------

    /** The pure rule: feet at least dummy_min_height (10) above the pivot. The always_targeted tag holds only the Target Dummy. */
    @GameTest(template = ARENA, batch = "antiAirShootsADummyOnlyHighUp")
    public static void antiAirShootsADummyOnlyHighUp(GameTestHelper helper) {
        // A module without the param (a Flak Cannon swapped in while a bullet still flies): never high enough, never a crash.
        helper.assertTrue(!AntiAirWeapon.highEnough(200, 100, data("flak_cannon")), "a weapon without dummy_min_height counts a dummy as high");
        for (String weapon : List.of("anti_air", "anti_air_mk2", "skyguard")) {
            WeaponData data = data(weapon);
            helper.assertTrue(AntiAirWeapon.highEnough(110, 100, data), weapon + ": a dummy 10 above the pivot is not high enough");
            helper.assertTrue(!AntiAirWeapon.highEnough(109.5, 100, data), weapon + ": a dummy 9.5 above the pivot counts as high");
        }
        // A zombie high up in the air (not a flying kind; no-gravity ones count as flyers, TargetSelector.flyingKind) is no dummy.
        TurretBaseBlockEntity turret = large(helper, BastionItems.ANTI_AIR_TURRET.get(), BastionItems.CREATIVE_AMMO.get(), 0);
        LivingEntity zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, LARGE.offset(4, 12, 1));
        zombie.setOnGround(false);
        helper.assertTrue(!new AntiAirWeapon().canTarget(zombie, turret), "the Anti-Air targets a zombie high up in the air");
        GunUpgradeTests.disarm(turret);
        helper.succeed();
    }

    // --- Skyguard (Mk3, Fortress Turret Base) ---------------------------------------------------

    @GameTest(template = RANGE, batch = "skyguardNeedsTheFortress")
    public static void skyguardNeedsTheFortress(GameTestHelper helper) {
        TurretBaseBlockEntity fortress = fortress(helper, BastionItems.CREATIVE_AMMO.get(), BastionItems.CREATIVE_AMMO.get(), 0);
        fortress.inventory().setStackInSlot(TurretInventory.WEAPON, ItemStack.EMPTY);
        TurretBaseBlockEntity large = large(helper, BastionItems.CREATIVE_AMMO.get(), BastionItems.CREATIVE_AMMO.get(), 0);
        large.inventory().setStackInSlot(TurretInventory.WEAPON, ItemStack.EMPTY);
        BlockPos smallPos = new BlockPos(20, 2, 2);
        helper.setBlock(smallPos, BastionBlocks.TURRET_BASE.get());
        TurretBaseBlockEntity small = (TurretBaseBlockEntity) helper.getBlockEntity(smallPos);
        Item sky = BastionItems.SKYGUARD_TURRET.get(), mk2 = BastionItems.ANTI_AIR_TURRET_MK2.get();
        helper.assertTrue(fortress.inventory().isItemValid(TurretInventory.WEAPON, new ItemStack(sky)), "a Fortress refuses the Skyguard");
        helper.assertTrue(!large.inventory().isItemValid(TurretInventory.WEAPON, new ItemStack(sky)), "a Large base takes the Skyguard");
        helper.assertTrue(!small.inventory().isItemValid(TurretInventory.WEAPON, new ItemStack(sky)), "a small base takes the Skyguard");
        helper.assertTrue(!fortress.inventory().isItemValid(TurretInventory.WEAPON, new ItemStack(mk2)), "a Fortress takes the Anti-Air Mk2");
        helper.assertTrue(((WeaponModuleItem) sky).kind() == BaseKind.FORTRESS, "the Skyguard is a " + ((WeaponModuleItem) sky).kind() + " module");
        helper.assertTrue(BastionItems.upgrades(BastionItems.ANTI_AIR_TURRET.get()).equals(List.of(mk2, sky)),
                "Anti-Air upgrades: " + BastionItems.upgrades(BastionItems.ANTI_AIR_TURRET.get()));
        helper.succeed();
    }

    /** A flyer east (pod 0's side), one west (pod 1's), one south (pod 2's, the rear): each pod takes its own, 16 a hit. */
    @GameTest(template = RANGE, timeoutTicks = 300, batch = "skyguardSplitsThreeFlyers")
    public static void skyguardSplitsThreeFlyers(GameTestHelper helper) {
        TurretBaseBlockEntity turret = skyguard(helper);
        List<LivingEntity> flyers = List.of(flyer(helper, 10, -1), flyer(helper, -10, -1), flyer(helper, 0, 4));
        List<List<Float>> hurts = new ArrayList<>();
        List<Consumer<LivingHurtEvent>> listeners = new ArrayList<>();
        for (LivingEntity flyer : flyers) {
            List<Float> list = new ArrayList<>();
            hurts.add(list);
            listeners.add(GunUpgradeTests.listen(flyer, list));
        }
        boolean[] split = {false};
        helper.onEachTick(() -> {
            Set<Integer> ids = new HashSet<>();
            for (int id : turret.weaponState().podTarget) if (id != -1) ids.add(id);
            if (ids.size() == 3) split[0] = true;
        });
        helper.succeedWhen(() -> {
            for (int i = 0; i < 3; i++) {
                helper.assertTrue(!hurts.get(i).isEmpty(), "flyer " + i + " not hit yet, pods on " + Arrays.toString(turret.weaponState().podTarget));
                for (float amount : hurts.get(i)) helper.assertTrue(Math.abs(amount - 16f) < 1e-4, "a hit of " + amount + ", expected 16");
            }
            helper.assertTrue(split[0], "the pods never held three different flyers at once");
            LivingEntity shown = turret.target(); // what Jade and the Control Hub name
            helper.assertTrue(shown != null, "the turret names no target");
            Vec3 to = turret.toLocal(shown.getBoundingBox().getCenter().subtract(turret.pivot(data("skyguard"))));
            helper.assertTrue(Math.abs(Mth.wrapDegrees(dev.bastion.turret.targeting.TargetSelector.yaw(to) - turret.yaw())) < 15,
                    "the radar points at yaw " + turret.yaw() + ", not at the turret's target " + shown);
            listeners.forEach(MinecraftForge.EVENT_BUS::unregister);
            GunUpgradeTests.disarm(turret);
        });
    }

    /**
     * One flyer, held north, east, south, west in turn (user "3 pod semua"): at each bearing every pod turns to it and
     * fires, the pods across the deck over the radar too.
     */
    @GameTest(template = RANGE, timeoutTicks = 600, batch = "skyguardGangsUpOnALoneFlyer")
    public static void skyguardGangsUpOnALoneFlyer(GameTestHelper helper) {
        TurretBaseBlockEntity turret = skyguard(helper);
        double[][] spots = {{0, -4.5}, {10, 0}, {0, 4.5}, {-10, 0}};
        LivingEntity flyer = flyer(helper, 0, -4.5);
        int[] at = {0};
        long[] since = {0};
        helper.onEachTick(() -> {
            if (at[0] >= spots.length) return;
            WeaponState state = turret.weaponState();
            boolean all = true;
            for (int i = 0; i < SkyguardWeapon.PODS; i++) all &= state.podTarget[i] == flyer.getId() && state.podFiredAt[i] > since[0];
            if (all && ++at[0] < spots.length) since[0] = helper.getLevel().getGameTime();
            double[] spot = spots[Math.min(at[0], spots.length - 1)];
            Vec3 to = helper.absoluteVec(new Vec3(CORE.getX() + 0.5 + spot[0], CORE.getY() + 6, CORE.getZ() + 0.5 + spot[1]));
            flyer.teleportTo(to.x, to.y, to.z); // held: a no-AI phantom drifts
        });
        helper.succeedWhen(() -> {
            WeaponState state = turret.weaponState();
            helper.assertTrue(at[0] >= spots.length, "bearing " + at[0] + ": pods on " + Arrays.toString(state.podTarget) + " (flyer "
                    + flyer.getId() + "), fired at " + Arrays.toString(state.podFiredAt) + " since " + since[0]);
            GunUpgradeTests.disarm(turret);
        });
    }

    /**
     * Review focus: a flyer jumping round all eight bearings, low (below the pods) and high, never pitches a pod past its
     * limits, nor below the horizon while it faces the radar (SkyguardWeapon.lowest: the barrels lift over it).
     */
    @GameTest(template = RANGE, timeoutTicks = 300, batch = "skyguardNeverAimsIntoTheRadar")
    public static void skyguardNeverAimsIntoTheRadar(GameTestHelper helper) {
        TurretBaseBlockEntity turret = skyguard(helper);
        WeaponData data = data("skyguard");
        LivingEntity flyer = flyer(helper, 10, 0);
        double[][] spots = {{10, 0, 1}, {-7, 4, 1}, {0, -4.5, 1}, {7, 4, 6}, {-10, 0, 1}, {7, -4.5, 1}, {0, 4.5, 1}, {-7, -4.5, 6}};
        List<String> bad = new ArrayList<>();
        boolean[] inward = {false};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            double[] spot = spots[(int) (tick / 30) % spots.length];
            Vec3 at = helper.absoluteVec(new Vec3(CORE.getX() + 0.5 + spot[0], CORE.getY() + spot[2], CORE.getZ() + 0.5 + spot[1]));
            flyer.teleportTo(at.x, at.y, at.z);
            WeaponState state = turret.weaponState();
            if (!state.podsPlaced) return; // before the weapon's first tick
            for (int i = 0; i < SkyguardWeapon.PODS; i++) {
                float up = -state.podPitch[i];
                inward[0] |= Math.abs(Mth.wrapDegrees(state.podYaw[i] - SkyguardWeapon.restYaw(i))) > 150;
                if (up < SkyguardWeapon.lowest(i, state.podYaw[i], data) - 1e-3 || up > data.aim().maxPitch() + 1e-3) {
                    bad.add("tick " + tick + " pod " + i + " yaw off " + Mth.wrapDegrees(state.podYaw[i] - SkyguardWeapon.restYaw(i)) + " up " + up);
                }
            }
        });
        helper.runAtTickTime(290, () -> {
            helper.assertTrue(bad.isEmpty(), "pods outside their limits: " + bad.subList(0, Math.min(5, bad.size())));
            helper.assertTrue(inward[0], "no pod ever turned to face the radar");
            helper.assertTrue(Arrays.stream(turret.weaponState().podFiredAt).anyMatch(t -> t > 0), "no pod ever fired");
            GunUpgradeTests.disarm(turret);
            helper.succeed();
        });
    }

    /**
     * Review focus 1: two flyers; the one a pod holds is killed: within 3 ticks no pod holds it any more (not at the next
     * 10-tick split) and the other is still shot; then that one leaves the range: within 3 ticks no pod holds it either.
     */
    @GameTest(template = RANGE, timeoutTicks = 300, batch = "skyguardRetargetsWhenATargetDies")
    public static void skyguardRetargetsWhenATargetDies(GameTestHelper helper) {
        TurretBaseBlockEntity turret = skyguard(helper);
        LivingEntity east = flyer(helper, 10, -1), west = flyer(helper, -10, -1);
        List<Float> westHurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = GunUpgradeTests.listen(west, westHurts);
        long[] killedAt = {-1}, goneAt = {-1};
        int[] westHits = {0};
        helper.onEachTick(() -> {
            WeaponState state = turret.weaponState();
            long tick = helper.getTick();
            if (killedAt[0] < 0 && tick > 40 && Arrays.stream(state.podTarget).anyMatch(id -> id == east.getId()) && Arrays.stream(state.podFiredAt).anyMatch(t -> t > 0)) {
                killedAt[0] = tick;
                east.kill();
            }
            if (killedAt[0] >= 0 && tick == killedAt[0] + 3) {
                helper.assertTrue(Arrays.stream(state.podTarget).noneMatch(id -> id == east.getId()), "3 ticks after its flyer died a pod still holds it: " + Arrays.toString(state.podTarget));
                westHits[0] = westHurts.size();
            }
            if (killedAt[0] >= 0 && goneAt[0] < 0 && tick >= killedAt[0] + 40) {
                helper.assertTrue(westHurts.size() > westHits[0], "the other flyer was not shot after the first died");
                goneAt[0] = tick;
                west.teleportTo(west.getX(), west.getY() + 70, west.getZ()); // out of the 48-block range
            }
            if (goneAt[0] >= 0 && tick == goneAt[0] + 3) {
                helper.assertTrue(Arrays.stream(state.podTarget).noneMatch(id -> id == west.getId()), "3 ticks after its flyer left the range a pod still holds it: " + Arrays.toString(state.podTarget));
                MinecraftForge.EVENT_BUS.unregister(listener);
                GunUpgradeTests.disarm(turret);
                helper.succeed();
            }
        });
    }

    /**
     * Review M6: a block just past the east pod's muzzle on its line to the flyer hides the flyer from it (not from the
     * radar, whose line passes beside the block): it never fires into the wall; another pod takes the flyer.
     */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "skyguardPodsSeeFromTheirOwnBarrels")
    public static void skyguardPodsSeeFromTheirOwnBarrels(GameTestHelper helper) {
        TurretBaseBlockEntity turret = skyguard(helper);
        LivingEntity flyer = flyer(helper, 10, -1);
        Vec3 pivot = SkyguardWeapon.podPivot(turret, 0), to = flyer.getBoundingBox().getCenter().subtract(pivot);
        helper.getLevel().setBlockAndUpdate(BlockPos.containing(pivot.add(to.normalize().scale(SkyguardWeapon.POD_MUZZLE + 1))),
                net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        Vec3 hold = flyer.position();
        helper.onEachTick(() -> { // a phantom drifts even without AI: held behind the block
            flyer.setDeltaMovement(Vec3.ZERO);
            flyer.teleportTo(hold.x, hold.y, hold.z);
        });
        helper.runAtTickTime(180, () -> {
            WeaponState state = turret.weaponState();
            helper.assertTrue(state.podFiredAt[0] == 0, "the east pod fired into the block in front of it, pods on " + Arrays.toString(state.podTarget));
            helper.assertTrue(state.podFiredAt[1] > 0 || state.podFiredAt[2] > 0, "no other pod took the flyer, fired " + Arrays.toString(state.podFiredAt));
            GunUpgradeTests.disarm(turret);
            helper.succeed();
        });
    }

    /** Review M10: the pods' pivots, rest yaws, rest pitch and muzzle reach in the code are the geo's. */
    @GameTest(template = RANGE, batch = "skyguardPodsMatchTheModel")
    public static void skyguardPodsMatchTheModel(GameTestHelper helper) {
        TurretBaseBlockEntity turret = skyguard(helper);
        com.google.gson.JsonArray bones;
        try (java.io.InputStream in = AntiAirUpgradeTests.class.getResourceAsStream("/assets/bastion/geo/skyguard_turret.geo.json")) {
            bones = com.google.gson.JsonParser.parseString(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        java.util.Map<String, com.google.gson.JsonObject> byName = new java.util.HashMap<>();
        for (com.google.gson.JsonElement b : bones) byName.put(b.getAsJsonObject().get("name").getAsString(), b.getAsJsonObject());
        java.util.function.BiFunction<String, String, double[]> vec = (bone, key) -> {
            com.google.gson.JsonArray a = byName.get(bone).getAsJsonArray(key);
            return a == null ? new double[3] : new double[]{a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
        };
        for (int i = 0; i < SkyguardWeapon.PODS; i++) {
            double[] p = vec.apply("pod_pitch_" + i, "pivot");
            Vec3 geo = turret.modelToWorld(-p[0] / 16, TurretBaseBlockEntity.BASE_HEIGHT + p[1] / 16, p[2] / 16);
            helper.assertTrue(geo.distanceTo(SkyguardWeapon.podPivot(turret, i)) < 1e-3, "pod " + i + " pivot " + SkyguardWeapon.podPivot(turret, i) + ", geo " + geo);
            float geoYaw = (float) vec.apply("pod_yaw_" + i, "rotation")[1]; // GeckoLib turns the bone by -y: setRotY((180 - yaw)) at rest
            helper.assertTrue(Math.abs(Mth.wrapDegrees(geoYaw + (180 - SkyguardWeapon.restYaw(i)))) < 0.2, "pod " + i + " rest yaw " + SkyguardWeapon.restYaw(i) + ", geo " + geoYaw);
            helper.assertTrue(Math.abs(vec.apply("pod_pitch_" + i, "rotation")[0] + data("skyguard").aim().rest()) < 1e-3, "pod " + i + " rest pitch in the geo");
            for (int b = 0; b < 2; b++) {
                double[] m = vec.apply("muzzle_" + (2 * i + b), "pivot");
                double reach = Math.sqrt(Math.pow(m[0] - p[0], 2) + Math.pow(m[1] - p[1], 2) + Math.pow(m[2] - p[2], 2)) / 16;
                helper.assertTrue(Math.abs(reach - SkyguardWeapon.POD_MUZZLE) < 0.1, "muzzle " + (2 * i + b) + " is " + reach + " out, POD_MUZZLE " + SkyguardWeapon.POD_MUZZLE);
            }
        }
        GunUpgradeTests.disarm(turret);
        helper.succeed();
    }

    /** Review focus 2: with nothing to shoot, switched off mid-fight, or out of ammo, every pod settles at rest. */
    @GameTest(template = RANGE, timeoutTicks = 260, batch = "skyguardRestsWhenOffOrDry")
    public static void skyguardRestsWhenOffOrDry(GameTestHelper helper) {
        TurretBaseBlockEntity turret = skyguard(helper);
        LivingEntity[] flyer = {null};
        helper.runAtTickTime(60, () -> {
            assertRest(helper, turret, "no target");
            helper.assertTrue(turret.state() == TurretState.IDLE, "no target, state " + turret.state());
            flyer[0] = flyer(helper, 10, -1);
        });
        helper.runAtTickTime(130, () -> {
            helper.assertTrue(Arrays.stream(turret.weaponState().podFiredAt).anyMatch(t -> t > 0), "no pod fired at the flyer");
            turret.setEnabled(false);
        });
        helper.runAtTickTime(170, () -> {
            assertRest(helper, turret, "switched off");
            helper.assertTrue(turret.state() == TurretState.DISABLED, "switched off, state " + turret.state());
            turret.inventory().setStackInSlot(TurretInventory.AMMO_START, ItemStack.EMPTY);
            turret.setEnabled(true);
        });
        helper.runAtTickTime(230, () -> {
            assertRest(helper, turret, "out of ammo");
            helper.assertTrue(turret.state() == TurretState.NO_AMMO, "out of ammo, state " + turret.state());
            GunUpgradeTests.disarm(turret);
            helper.succeed();
        });
    }

    /** Review focus 5: three pods pay for each shot from the one ammo slot; six rounds make at most six hits. */
    @GameTest(template = RANGE, timeoutTicks = 300, batch = "skyguardPaysForEveryPodShot")
    public static void skyguardPaysForEveryPodShot(GameTestHelper helper) {
        TurretBaseBlockEntity turret = fortress(helper, BastionItems.SKYGUARD_TURRET.get(), BastionItems.KINETIC_ROUNDS.get(), 6);
        List<Float> hurts = new ArrayList<>();
        List<Consumer<LivingHurtEvent>> listeners = new ArrayList<>();
        for (LivingEntity flyer : List.of(flyer(helper, 10, -1), flyer(helper, -10, -1), flyer(helper, 0, 4))) listeners.add(GunUpgradeTests.listen(flyer, hurts));
        helper.runAtTickTime(250, () -> {
            listeners.forEach(MinecraftForge.EVENT_BUS::unregister);
            helper.assertTrue(turret.inventory().getStackInSlot(TurretInventory.AMMO_START).isEmpty(), "rounds left: " + turret.inventory().getStackInSlot(TurretInventory.AMMO_START));
            helper.assertTrue(!hurts.isEmpty() && hurts.size() <= 6, hurts.size() + " hits from six rounds");
            helper.assertTrue(turret.state() == TurretState.NO_AMMO, "dry, state " + turret.state());
            GunUpgradeTests.disarm(turret);
            helper.succeed();
        });
    }

    @GameTest(template = RANGE, timeoutTicks = 200, batch = "skyguardIgnoresGroundMobs")
    public static void skyguardIgnoresGroundMobs(GameTestHelper helper) {
        TurretBaseBlockEntity turret = skyguard(helper);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(20, 2, 6));
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        husk.setHealth(200);
        helper.runAtTickTime(150, () -> {
            GunUpgradeTests.disarm(turret);
            helper.assertTrue(husk.getHealth() == husk.getMaxHealth(), "the Skyguard shot a husk on the ground");
            helper.succeed();
        });
    }

    /**
     * Review focus 3: under Overwatch, trigger held, a point ahead a little under the pods: the front pods aim there and fire,
     * the back pod holds (it would face the radar under the horizon, lowest()); a point right under the Fortress (below every
     * pod's pitch) fires nothing and crashes nothing.
     */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "skyguardFollowsTheController")
    public static void skyguardFollowsTheController(GameTestHelper helper) {
        TurretBaseBlockEntity turret = skyguard(helper);
        WeaponData data = data("skyguard");
        ManualControl control = new ManualControl(UUID.randomUUID(), "Tester");
        turret.setManual(control);
        Vec3 north = helper.absoluteVec(new Vec3(CORE.getX() + 0.5, 0, CORE.getZ() + 0.5 - 5));
        Vec3 ahead = new Vec3(north.x, SkyguardWeapon.podPivot(turret, 2).y - 0.6, north.z);
        Vec3 under = helper.absoluteVec(new Vec3(CORE.getX() + 0.5, CORE.getY() - 1, CORE.getZ() + 0.5));
        Vec3[] point = {ahead};
        helper.onEachTick(() -> control.input(point[0], -1, true, helper.getLevel().getGameTime()));
        long[] fired = new long[SkyguardWeapon.PODS];
        helper.runAtTickTime(80, () -> {
            WeaponState state = turret.weaponState();
            int onIt = 0;
            for (int i = 0; i < SkyguardWeapon.PODS; i++) {
                Vec3 to = ahead.subtract(SkyguardWeapon.podPivot(turret, i));
                float yaw = dev.bastion.turret.targeting.TargetSelector.yaw(to), up = dev.bastion.turret.targeting.TargetSelector.elevation(to);
                float error = Math.max(Math.abs(Mth.wrapDegrees(yaw - state.podYaw[i])), Math.abs(up + state.podPitch[i]));
                if (error <= data.aim().tolerance() + 1e-3 && state.podFiredAt[i] > 0) onIt++;
            }
            helper.assertTrue(onIt >= 2, onIt + " pods on the controller's point, yaws " + Arrays.toString(state.podYaw) + " fired " + Arrays.toString(state.podFiredAt));
            point[0] = under;
        });
        helper.runAtTickTime(100, () -> System.arraycopy(turret.weaponState().podFiredAt, 0, fired, 0, fired.length));
        helper.runAtTickTime(160, () -> {
            helper.assertTrue(Arrays.equals(fired, turret.weaponState().podFiredAt), "a pod fired at a point under the Fortress: "
                    + Arrays.toString(fired) + " -> " + Arrays.toString(turret.weaponState().podFiredAt));
            helper.assertTrue(fired[2] == 0, "the back pod, which would aim into the radar, fired");
            helper.assertTrue(turret.state() != TurretState.FIRING, "nothing can reach the point under it, yet the state reads FIRING");
            turret.setManual(null);
            GunUpgradeTests.disarm(turret);
            helper.succeed();
        });
    }

    /** PodSync carries the turret and every pod's yaw and pitch through the wire unchanged. */
    @GameTest(template = ARENA, batch = "podSyncSurvivesTheWire")
    public static void podSyncSurvivesTheWire(GameTestHelper helper) {
        dev.bastion.network.PodSync sent = new dev.bastion.network.PodSync(new BlockPos(12, -60, 7), new float[]{-120.05f, 33.5f, 179.9f},
                new float[]{-35f, 10f, -89.5f});
        net.minecraft.network.FriendlyByteBuf buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        sent.encode(buf);
        dev.bastion.network.PodSync got = dev.bastion.network.PodSync.decode(buf);
        helper.assertTrue(got.pos().equals(sent.pos()) && buf.readableBytes() == 0, "pos " + got.pos() + ", " + buf.readableBytes() + " bytes left");
        for (int i = 0; i < SkyguardWeapon.PODS; i++) {
            helper.assertTrue(Math.abs(got.yaw()[i] - sent.yaw()[i]) < 1e-4 && Math.abs(got.pitch()[i] - sent.pitch()[i]) < 1e-4,
                    "pod " + i + ": " + got.yaw()[i] + " / " + got.pitch()[i]);
        }
        helper.succeed();
    }

    /** The Skyguard's own shot (heard to 48 blocks) and far tail (64), with files and a subtitle in both lang files. */
    @GameTest(template = ARENA, batch = "skyguardSoundsAreRegistered")
    public static void skyguardSoundsAreRegistered(GameTestHelper helper) {
        helper.assertTrue(BastionItems.SKYGUARD_TURRET.get() != null && dev.bastion.registry.BastionSounds.SKYGUARD_FIRE.get() != null
                && dev.bastion.registry.BastionSounds.SKYGUARD_FIRE_TAIL.get() != null, "Skyguard sounds missing");
        com.google.gson.JsonObject sounds;
        try (java.io.InputStream in = AntiAirUpgradeTests.class.getResourceAsStream("/assets/bastion/sounds.json")) {
            sounds = com.google.gson.JsonParser.parseString(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        for (var entry : java.util.Map.of("skyguard.fire", 48, "skyguard.fire_tail", 64).entrySet()) {
            com.google.gson.JsonObject event = sounds.getAsJsonObject(entry.getKey());
            helper.assertTrue(event != null, "sounds.json lacks " + entry.getKey());
            helper.assertTrue("subtitles.bastion.skyguard.fire".equals(event.get("subtitle").getAsString()), entry.getKey() + " subtitle " + event.get("subtitle"));
            for (com.google.gson.JsonElement sound : event.getAsJsonArray("sounds")) {
                com.google.gson.JsonObject s = sound.getAsJsonObject();
                helper.assertTrue(s.get("attenuation_distance").getAsInt() == entry.getValue(), entry.getKey() + " heard to " + s.get("attenuation_distance"));
                String file = s.get("name").getAsString().replace("bastion:", "");
                helper.assertTrue(AntiAirUpgradeTests.class.getResource("/assets/bastion/sounds/" + file + ".ogg") != null, entry.getKey() + " plays a missing " + file);
            }
        }
        for (String lang : List.of("en_us", "id_id")) {
            try (java.io.InputStream in = AntiAirUpgradeTests.class.getResourceAsStream("/assets/bastion/lang/" + lang + ".json")) {
                helper.assertTrue(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).contains("\"subtitles.bastion.skyguard.fire\""), lang + " lacks the subtitle");
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
        }
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 400, batch = "assemblerMakesTheSkyguard")
    public static void assemblerMakesTheSkyguard(GameTestHelper helper) {
        UpgradeTests.stationMakes(helper, BastionBlocks.PART_ASSEMBLER, "skyguard_turret",
                List.of(new ItemStack(BastionItems.ANTI_AIR_TURRET_MK2.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK3.get()),
                        new ItemStack(UpgradeTests.part("skyguard_pods")), new ItemStack(UpgradeTests.part("skyguard_radar"))),
                BastionItems.SKYGUARD_TURRET.get());
    }

    /** Pods, and the most a lone flyer takes a second with every pod on it: 16 x 3 x 20 / 8 = 120. */
    @GameTest(template = ARENA, batch = "skyguardAbilityNamesItsNumbers")
    public static void skyguardAbilityNamesItsNumbers(GameTestHelper helper) {
        Object[] args = new SkyguardWeapon().abilityArgs(data("skyguard"));
        helper.assertTrue(Arrays.equals(args, new Object[]{"3", "120"}), "ability args " + Arrays.toString(args));
        helper.succeed();
    }
}