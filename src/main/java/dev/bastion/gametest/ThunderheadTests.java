package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.BaseKind;
import dev.bastion.turret.FortressTurretBaseBlock;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.ManualControl;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.turret.TurretState;
import dev.bastion.turret.TurretStun;
import dev.bastion.weapon.StaticFields;
import dev.bastion.weapon.WeaponDataLoader;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.weapon.types.ThunderheadWeapon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Thunderhead Obelisk (0.6.1, Mk3 of the Tesla Coil, spec 2026-12-13): five custom lightning strikes from the sky on
 * valid ground targets under open sky, a flyer in the bolt's column takes it instead (no field), each ground strike
 * leaves a Static Field that hurts and stuns valid targets in pulses. As in JavelinTests, each test builds a stone
 * platform high up at Y_SKY under open sky, clears it first and runs in its own batch.
 */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class ThunderheadTests {
    private static final String ARENA = "arena", RANGE = "range";
    private static final int Y_SKY = 230, SIZE = 26;
    private static final int CAPACITY = 60000, PER_SHOT = 15000;
    private static final float STRIKE = 24f;

    private static BlockPos sky(GameTestHelper helper, int x, int y, int z) {
        return new BlockPos(x, Y_SKY - helper.absolutePos(BlockPos.ZERO).getY() + y, z);
    }

    private static BlockPos core(GameTestHelper helper) {
        return sky(helper, 4, 1, 13);
    }

    private static TurretBaseBlockEntity thunderhead(GameTestHelper helper, boolean charged) {
        Vec3 centre = helper.absoluteVec(Vec3.atCenterOf(core(helper)));
        helper.getLevel().getEntitiesOfClass(Mob.class, new AABB(centre, centre).inflate(60)).forEach(Entity::discard);
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                for (int y = 1; y < 10; y++) helper.setBlock(sky(helper, x, y, z), Blocks.AIR);
                helper.setBlock(sky(helper, x, 0, z), Blocks.STONE);
            }
        }
        FortressTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(core(helper)), BastionBlocks.FORTRESS_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(core(helper));
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.THUNDERHEAD_TURRET.get()));
        if (charged) charge(helper, Integer.MAX_VALUE);
        return turret;
    }

    /** Feeds up to {@code amount} FE through the core, max_input at a time. */
    private static void charge(GameTestHelper helper, int amount) {
        IEnergyStorage energy = helper.getBlockEntity(core(helper)).getCapability(ForgeCapabilities.ENERGY, Direction.UP).orElseThrow(IllegalStateException::new);
        int left = amount, got;
        while (left > 0 && (got = energy.receiveEnergy(left, false)) > 0) left -= got;
    }

    private static void done(GameTestHelper helper, TurretBaseBlockEntity turret) {
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, ItemStack.EMPTY);
        Vec3 centre = helper.absoluteVec(Vec3.atCenterOf(core(helper)));
        helper.getLevel().getEntitiesOfClass(Mob.class, new AABB(centre, centre).inflate(40)).forEach(Entity::discard);
        helper.getLevel().destroyBlock(helper.absolutePos(core(helper)), false);
    }

    private static LivingEntity husk(GameTestHelper helper, BlockPos pos) {
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, pos);
        Loaded.await(helper, husk.position());
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        husk.setHealth(1000);
        return husk;
    }

    /** What hit an entity: amounts and game times. */
    private static final class Hits {
        final List<Float> amounts = new ArrayList<>();
        final List<Long> times = new ArrayList<>();
        Consumer<LivingHurtEvent> listener;

        static Hits on(GameTestHelper helper, LivingEntity target) {
            Hits hits = new Hits();
            hits.listener = event -> {
                if (event.getEntity() == target) {
                    hits.amounts.add(event.getAmount());
                    hits.times.add(helper.getLevel().getGameTime());
                }
            };
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingHurtEvent.class, hits.listener);
            return hits;
        }

        List<Long> strikes() {
            List<Long> out = new ArrayList<>();
            for (int i = 0; i < amounts.size(); i++) if (Math.abs(amounts.get(i) - STRIKE) < 1e-3) out.add(times.get(i));
            return out;
        }

        void stop() {
            MinecraftForge.EVENT_BUS.unregister(listener);
        }
    }

    @GameTest(template = RANGE, batch = "thunderheadNeedsTheFortress")
    public static void thunderheadNeedsTheFortress(GameTestHelper helper) {
        BlockPos core = new BlockPos(12, 2, 6), large = new BlockPos(2, 2, 5), small = new BlockPos(20, 2, 2);
        FortressTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(core), BastionBlocks.FORTRESS_TURRET_BASE.get());
        LargeTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(large), BastionBlocks.LARGE_TURRET_BASE.get());
        helper.setBlock(small, BastionBlocks.TURRET_BASE.get());
        ItemStack obelisk = new ItemStack(BastionItems.THUNDERHEAD_TURRET.get());
        helper.assertTrue(((TurretBaseBlockEntity) helper.getBlockEntity(core)).inventory().isItemValid(TurretInventory.WEAPON, obelisk), "a Fortress refuses the Thunderhead");
        helper.assertTrue(!((TurretBaseBlockEntity) helper.getBlockEntity(large)).inventory().isItemValid(TurretInventory.WEAPON, obelisk), "a Large base takes the Thunderhead");
        helper.assertTrue(!((TurretBaseBlockEntity) helper.getBlockEntity(small)).inventory().isItemValid(TurretInventory.WEAPON, obelisk), "a small base takes the Thunderhead");
        helper.assertTrue(BastionItems.THUNDERHEAD_TURRET.get().kind() == BaseKind.FORTRESS, "kind " + BastionItems.THUNDERHEAD_TURRET.get().kind());
        helper.assertTrue(BastionItems.upgrades(BastionItems.TESLA_TURRET.get()).equals(List.of(BastionItems.TESLA_TURRET_MK2.get(), BastionItems.THUNDERHEAD_TURRET.get())),
                "Tesla upgrades: " + BastionItems.upgrades(BastionItems.TESLA_TURRET.get()));
        helper.succeed();
    }

    /** A lone husk takes all five strikes of a cycle (24 each), strike_interval (4) apart, for one energy_per_shot. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "thunderheadStrikesALoneTargetFiveTimes")
    public static void thunderheadStrikesALoneTargetFiveTimes(GameTestHelper helper) {
        TurretBaseBlockEntity turret = thunderhead(helper, true);
        LivingEntity target = husk(helper, core(helper).offset(14, 0, 0));
        Hits hits = Hits.on(helper, target);
        helper.succeedWhen(() -> {
            List<Long> strikes = hits.strikes();
            helper.assertTrue(strikes.size() >= 5, strikes.size() + " strikes so far, state " + turret.state());
            helper.assertTrue(turret.energy() == CAPACITY - PER_SHOT, "expected one cycle, energy " + turret.energy());
            for (int i = 1; i < 5; i++) helper.assertTrue(strikes.get(i) - strikes.get(i - 1) >= 3, "strikes at " + strikes);
            hits.stop();
            done(helper, turret);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 300, batch = "thunderheadSpreadsOverAScatteredCrowd")
    public static void thunderheadSpreadsOverAScatteredCrowd(GameTestHelper helper) {
        TurretBaseBlockEntity turret = thunderhead(helper, true);
        List<Hits> all = new ArrayList<>();
        for (BlockPos at : List.of(new BlockPos(12, 0, -10), new BlockPos(12, 0, 0), new BlockPos(12, 0, 10), new BlockPos(20, 0, -6), new BlockPos(20, 0, 6))) {
            all.add(Hits.on(helper, husk(helper, core(helper).offset(at))));
        }
        helper.succeedWhen(() -> {
            int strikes = all.stream().mapToInt(h -> h.strikes().size()).sum();
            helper.assertTrue(strikes >= 5, strikes + " strikes so far");
            long struck = all.stream().filter(h -> !h.strikes().isEmpty()).count();
            helper.assertTrue(struck >= 2, "all five strikes on one husk of a scattered five");
            all.forEach(Hits::stop);
            done(helper, turret);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 200, batch = "thunderheadIgnoresRoofedAndFlyingTargets")
    public static void thunderheadIgnoresRoofedAndFlyingTargets(GameTestHelper helper) {
        TurretBaseBlockEntity turret = thunderhead(helper, true);
        BlockPos roofed = core(helper).offset(12, 0, 0);
        helper.setBlock(roofed.above(3), Blocks.STONE);
        LivingEntity husk = husk(helper, roofed);
        LivingEntity phantom = helper.spawnWithNoFreeWill(EntityType.PHANTOM, core(helper).offset(14, 5, 6));
        phantom.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 2000));
        ((Mob) phantom).setNoAi(true);
        helper.runAtTickTime(180, () -> {
            helper.assertTrue(husk.getHealth() == husk.getMaxHealth(), "struck a husk under a roof");
            helper.assertTrue(phantom.getHealth() == phantom.getMaxHealth(), "picked a lone phantom");
            helper.assertTrue(turret.energy() == CAPACITY, "spent energy with nothing to strike");
            done(helper, turret);
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 300, batch = "thunderheadNeedsOpenSkyAboveItsCrown")
    public static void thunderheadNeedsOpenSkyAboveItsCrown(GameTestHelper helper) {
        TurretBaseBlockEntity turret = thunderhead(helper, true);
        BlockPos lid = core(helper).above(8);
        helper.setBlock(lid, Blocks.STONE);
        LivingEntity target = husk(helper, core(helper).offset(14, 0, 0));
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(!ThunderheadWeapon.crownSeesSky(turret), "the crown sees the sky under a block");
            helper.assertTrue(target.getHealth() == target.getMaxHealth() && turret.energy() == CAPACITY, "struck under a roofed crown");
            helper.setBlock(lid, Blocks.AIR);
        });
        helper.runAfterDelay(101, () -> helper.succeedWhen(() -> {
            helper.assertTrue(target.getHealth() < target.getMaxHealth(), "no strike once the crown sees the sky, state " + turret.state());
            done(helper, turret);
        }));
    }

    /** A phantom (a valid target) 6 blocks over the husk takes the strike: the husk none of it, and no field is left. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "aFlyerInTheColumnTakesTheStrike")
    public static void aFlyerInTheColumnTakesTheStrike(GameTestHelper helper) {
        TurretBaseBlockEntity turret = thunderhead(helper, true);
        BlockPos at = core(helper).offset(14, 0, 0);
        LivingEntity target = husk(helper, at);
        LivingEntity phantom = helper.spawnWithNoFreeWill(EntityType.PHANTOM, at.above(6));
        phantom.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        phantom.setHealth(1000);
        phantom.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 2000));
        ((Mob) phantom).setNoAi(true); // without AI its move control still flies it off
        Hits onHusk = Hits.on(helper, target), onPhantom = Hits.on(helper, phantom);
        Vec3 ground = helper.absoluteVec(Vec3.atBottomCenterOf(at));
        helper.succeedWhen(() -> {
            helper.assertTrue(onPhantom.strikes().size() >= 5, onPhantom.strikes().size() + " strikes on the phantom (its hits " + onPhantom.amounts + ", at "
                    + phantom.position() + " alive " + phantom.isAlive() + "; husk hits " + onHusk.amounts + " at " + target.position() + "; energy " + turret.energy() + ", state " + turret.state() + ")");
            helper.assertTrue(onHusk.amounts.isEmpty(), "the husk under the phantom was hurt: " + onHusk.amounts);
            helper.assertTrue(StaticFields.near(helper.getLevel(), ground, 3) == 0, "a field lies under the phantom's strikes");
            onHusk.stop();
            onPhantom.stop();
            done(helper, turret);
        });
    }

    /** A bat (no valid target) over the husk is no shield: the husk is struck, the bat untouched, the field is left. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "aBatInTheColumnDoesNotBlock")
    public static void aBatInTheColumnDoesNotBlock(GameTestHelper helper) {
        TurretBaseBlockEntity turret = thunderhead(helper, true);
        BlockPos at = core(helper).offset(14, 0, 0);
        LivingEntity target = husk(helper, at);
        LivingEntity bat = helper.spawnWithNoFreeWill(EntityType.BAT, at.above(5));
        Hits onHusk = Hits.on(helper, target);
        Vec3 ground = helper.absoluteVec(Vec3.atBottomCenterOf(at));
        boolean[] field = {false};
        helper.onEachTick(() -> field[0] |= StaticFields.near(helper.getLevel(), ground, 3) > 0);
        helper.succeedWhen(() -> {
            helper.assertTrue(!onHusk.strikes().isEmpty(), "the husk under the bat was never struck");
            helper.assertTrue(bat.getHealth() == bat.getMaxHealth(), "the bat was hurt");
            helper.assertTrue(field[0], "no field under the struck husk");
            onHusk.stop();
            done(helper, turret);
        });
    }

    /** The blast reaches another husk 2 blocks off (between edge 12 and full 24); a villager and a cow next to it neither. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "strikesSpareNonTargets")
    public static void strikesSpareNonTargets(GameTestHelper helper) {
        TurretBaseBlockEntity turret = thunderhead(helper, true);
        BlockPos at = core(helper).offset(14, 0, 0);
        LivingEntity target = husk(helper, at);
        LivingEntity other = husk(helper, at.offset(0, 0, 2));
        LivingEntity villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, at.offset(1, 0, 0));
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, at.offset(-1, 0, 0));
        Hits onOther = Hits.on(helper, other);
        helper.runAtTickTime(200, () -> {
            helper.assertTrue(villager.getHealth() == villager.getMaxHealth() && !TurretStun.isStunned(villager) && !TurretStun.immune(villager), "the villager was hurt or stunned");
            helper.assertTrue(cow.getHealth() == cow.getMaxHealth() && !TurretStun.isStunned(cow) && !TurretStun.immune(cow), "the cow was hurt or stunned");
            helper.assertTrue(onOther.amounts.stream().anyMatch(a -> a >= 12 - 1e-3 && a <= STRIKE + 1e-3), "the second husk got " + onOther.amounts);
            helper.assertTrue(target.getHealth() < target.getMaxHealth(), "nothing struck");
            onOther.stop();
            done(helper, turret);
            helper.succeed();
        });
    }

    /** A field hurts (field_damage 2 a pulse) and stuns a valid target inside it, spares the rest, and ends after field_ticks. */
    @GameTest(template = ARENA, timeoutTicks = 120, batch = "staticFieldStunsAndHurtsValidTargets")
    public static void staticFieldStunsAndHurtsValidTargets(GameTestHelper helper) {
        LivingEntity target = husk(helper, new BlockPos(4, 2, 4));
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(5, 2, 4));
        Hits hits = Hits.on(helper, target);
        Vec3 at = helper.absoluteVec(new Vec3(4.5, 2, 4.5));
        StaticFields.start(helper.getLevel(), at, new StaticFields.Field(2.5, 60, 10, 2f, 6, 0x86A8FF, StaticFields.Kind.STATIC), e -> e instanceof Monster);
        helper.runAtTickTime(3, () -> helper.assertTrue(TurretStun.isStunned(target), "the husk in the field is not stunned"));
        helper.runAtTickTime(70, () -> {
            helper.assertTrue(hits.amounts.size() >= 5 && hits.amounts.stream().allMatch(a -> Math.abs(a - 2f) < 1e-3), "field hits " + hits.amounts);
            helper.assertTrue(cow.getHealth() == cow.getMaxHealth(), "the cow was hurt");
            helper.assertTrue(StaticFields.near(helper.getLevel(), at, 1) == 0, "the field outlived field_ticks");
            int before = hits.amounts.size();
            helper.runAfterDelay(20, () -> {
                helper.assertTrue(hits.amounts.size() == before, "hurt after the field ended");
                hits.stop();
                helper.succeed();
            });
        });
    }

    /** Two fields on the same spot stack in full (user 2026-12-13 19:45): each pulses on its own, twice the hits. */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "overlappingFieldsStack")
    public static void overlappingFieldsStack(GameTestHelper helper) {
        LivingEntity target = husk(helper, new BlockPos(4, 2, 4));
        Hits hits = Hits.on(helper, target);
        Vec3 at = helper.absoluteVec(new Vec3(4.5, 2, 4.5));
        StaticFields.Field field = new StaticFields.Field(2.5, 60, 10, 2f, 6, 0x86A8FF, StaticFields.Kind.STATIC);
        StaticFields.start(helper.getLevel(), at, field, e -> e instanceof Monster);
        StaticFields.start(helper.getLevel(), at, field, e -> e instanceof Monster);
        helper.runAtTickTime(65, () -> {
            helper.assertTrue(hits.amounts.size() >= 11 && hits.amounts.size() <= 13, hits.amounts.size() + " pulses in 60 ticks from two fields, expected 12");
            hits.stop();
            helper.succeed();
        });
    }

    /** No fire on the grass or planks round a strike, and a struck creeper does not become charged. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "noFireNoConversion")
    public static void noFireNoConversion(GameTestHelper helper) {
        TurretBaseBlockEntity turret = thunderhead(helper, true);
        BlockPos at = core(helper).offset(14, 0, 0);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) helper.setBlock(at.offset(dx, -1, dz), (dx + dz) % 2 == 0 ? Blocks.GRASS_BLOCK : Blocks.OAK_PLANKS);
        Creeper creeper = helper.spawnWithNoFreeWill(EntityType.CREEPER, at);
        creeper.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        creeper.setHealth(1000);
        Hits hits = Hits.on(helper, creeper);
        helper.succeedWhen(() -> {
            helper.assertTrue(hits.strikes().size() >= 5, hits.strikes().size() + " strikes on the creeper");
            helper.assertTrue(!creeper.isPowered(), "the strike charged the creeper");
            for (BlockPos spot : BlockPos.betweenClosed(at.offset(-3, -1, -3), at.offset(3, 2, 3))) {
                helper.assertTrue(!(helper.getBlockState(spot).getBlock() instanceof BaseFireBlock), "fire at " + spot);
            }
            hits.stop();
            done(helper, turret);
        });
    }

    /** Exactly one energy_per_shot stored: one full cycle of five strikes, then NO_AMMO. */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = "thunderheadPaysOncePerCycle")
    public static void thunderheadPaysOncePerCycle(GameTestHelper helper) {
        TurretBaseBlockEntity turret = thunderhead(helper, false);
        charge(helper, PER_SHOT);
        LivingEntity target = husk(helper, core(helper).offset(14, 0, 0));
        Hits hits = Hits.on(helper, target);
        helper.runAtTickTime(300, () -> {
            helper.assertTrue(hits.strikes().size() == 5, hits.strikes().size() + " strikes from one cycle's energy");
            helper.assertTrue(turret.energy() == 0 && turret.state() == TurretState.NO_AMMO, "energy " + turret.energy() + ", state " + turret.state());
            hits.stop();
            done(helper, turret);
            helper.succeed();
        });
    }

    /** Switched off after its second strike: no more strikes; the fields already down still run out on their own. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "thunderheadStopsStrikingWhenSwitchedOff")
    public static void thunderheadStopsStrikingWhenSwitchedOff(GameTestHelper helper) {
        TurretBaseBlockEntity turret = thunderhead(helper, true);
        BlockPos at = core(helper).offset(14, 0, 0);
        LivingEntity target = husk(helper, at);
        Hits hits = Hits.on(helper, target);
        Vec3 ground = helper.absoluteVec(Vec3.atBottomCenterOf(at));
        long[] off = {-1};
        helper.onEachTick(() -> {
            if (off[0] < 0 && hits.strikes().size() >= 2) {
                turret.setEnabled(false);
                off[0] = helper.getTick();
            }
        });
        helper.runAtTickTime(260, () -> {
            helper.assertTrue(off[0] > 0, "never struck twice");
            helper.assertTrue(hits.strikes().size() == 2, hits.strikes().size() + " strikes, switched off after 2");
            helper.assertTrue(StaticFields.near(helper.getLevel(), ground, 3) == 0, "a field outlived its time");
            hits.stop();
            done(helper, turret);
            helper.succeed();
        });
    }

    /** Its target killed after the first strike, the rest of the cycle goes to the husk that turns up. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "thunderheadRepicksWhenItsTargetDies")
    public static void thunderheadRepicksWhenItsTargetDies(GameTestHelper helper) {
        TurretBaseBlockEntity turret = thunderhead(helper, true);
        LivingEntity first = husk(helper, core(helper).offset(14, 0, -4));
        Hits onFirst = Hits.on(helper, first);
        LivingEntity[] second = {null};
        Hits[] onSecond = {null};
        long[] killed = {-1};
        helper.onEachTick(() -> {
            if (second[0] == null && !onFirst.strikes().isEmpty()) {
                first.kill();
                killed[0] = helper.getLevel().getGameTime();
                second[0] = husk(helper, core(helper).offset(14, 0, 6));
                onSecond[0] = Hits.on(helper, second[0]);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(onSecond[0] != null && !onSecond[0].strikes().isEmpty(), "the second husk was never struck");
            long after = onSecond[0].strikes().get(0) - killed[0];
            helper.assertTrue(after <= 20, "the second husk was struck " + after + " ticks after the first died: not in the same cycle");
            onFirst.stop();
            onSecond[0].stop();
            done(helper, turret);
        });
    }

    /** Under Overwatch: one cycle on the spot under the crosshair, every strike within manual_scatter (1.5) of it. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "manualThunderheadStrikesTheCrosshair")
    public static void manualThunderheadStrikesTheCrosshair(GameTestHelper helper) {
        TurretBaseBlockEntity turret = thunderhead(helper, true);
        ManualControl control = new ManualControl(UUID.randomUUID(), "Tester");
        turret.setManual(control);
        Vec3 spot = helper.absoluteVec(Vec3.atBottomCenterOf(core(helper).offset(16, 0, 5)));
        helper.onEachTick(() -> control.input(spot, -1, true, helper.getLevel().getGameTime()));
        helper.succeedWhen(() -> {
            helper.assertTrue(StaticFields.near(helper.getLevel(), spot, 1.5 + 0.01) >= 5, StaticFields.near(helper.getLevel(), spot, 1.5 + 0.01)
                    + " fields within 1.5 of the crosshair, " + StaticFields.near(helper.getLevel(), spot, 10) + " within 10, state " + turret.state()
                    + ", energy " + turret.energy() + ", steering " + turret.steering() + ", aim " + new ThunderheadWeapon().manualAim(turret, spot, dev.bastion.weapon.StatSheet.of(
                    turret.inventory().weaponData(), turret.tier(), turret.inventory().modifierEffect())) + ", crown sky " + ThunderheadWeapon.crownSeesSky(turret));
            turret.setManual(null);
            done(helper, turret);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 200, batch = "manualThunderheadRefusesRoofedPoints")
    public static void manualThunderheadRefusesRoofedPoints(GameTestHelper helper) {
        TurretBaseBlockEntity turret = thunderhead(helper, true);
        ManualControl control = new ManualControl(UUID.randomUUID(), "Tester");
        turret.setManual(control);
        BlockPos roofed = core(helper).offset(16, 0, 0);
        helper.setBlock(roofed.above(3), Blocks.STONE);
        Vec3 under = helper.absoluteVec(Vec3.atBottomCenterOf(roofed));
        helper.onEachTick(() -> control.input(under, -1, true, helper.getLevel().getGameTime()));
        helper.runAtTickTime(160, () -> {
            helper.assertTrue(turret.energy() == CAPACITY, "fired on a roofed spot: energy " + turret.energy());
            turret.setManual(null);
            done(helper, turret);
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 400, batch = "assemblerMakesTheThunderhead")
    public static void assemblerMakesTheThunderhead(GameTestHelper helper) {
        UpgradeTests.stationMakes(helper, BastionBlocks.PART_ASSEMBLER, "thunderhead_turret",
                List.of(new ItemStack(BastionItems.TESLA_TURRET_MK2.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK3.get()),
                        new ItemStack(UpgradeTests.part("thunderhead_spire")), new ItemStack(UpgradeTests.part("thunderhead_uplink"))),
                BastionItems.THUNDERHEAD_TURRET.get());
    }

    @GameTest(template = ARENA, batch = "thunderheadSoundsAreRegistered")
    public static void thunderheadSoundsAreRegistered(GameTestHelper helper) {
        for (var sound : List.of(dev.bastion.registry.BastionSounds.THUNDERHEAD_CHARGE, dev.bastion.registry.BastionSounds.THUNDERHEAD_STRIKE,
                dev.bastion.registry.BastionSounds.THUNDERHEAD_STRIKE_TAIL)) {
            helper.assertTrue(sound.isPresent(), "missing sound " + sound.getId());
        }
        try (var in = ThunderheadTests.class.getResourceAsStream("/assets/bastion/sounds.json")) {
            var json = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            for (String key : List.of("thunderhead.charge", "thunderhead.strike", "thunderhead.strike_tail")) {
                helper.assertTrue(json.has(key), "sounds.json has no " + key);
            }
            int far = json.getAsJsonObject("thunderhead.strike_tail").getAsJsonArray("sounds").get(0).getAsJsonObject().get("attenuation_distance").getAsInt();
            helper.assertTrue(far == 128, "the far thunder carries " + far + " blocks");
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = "thunderImpactKindsSurviveTheWire")
    public static void thunderImpactKindsSurviveTheWire(GameTestHelper helper) {
        for (var event : List.of(new dev.bastion.network.TurretImpactEvent(new Vec3(1.5, 64, -2.5), dev.bastion.network.TurretImpactEvent.THUNDER_STRIKE, 3f, new Vec3(0, 40, 0), -1),
                new dev.bastion.network.TurretImpactEvent(new Vec3(1.5, 64, -2.5), dev.bastion.network.TurretImpactEvent.STATIC_FIELD, 3f, new Vec3(2.5, 0, 0), -1))) {
            var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            event.encode(buf);
            var back = dev.bastion.network.TurretImpactEvent.decode(buf);
            helper.assertTrue(back.kind() == event.kind() && back.pos().equals(event.pos()) && back.scale() == event.scale()
                    && back.normal().distanceTo(event.normal()) < 1e-4, "decoded " + back + " from " + event);
        }
        helper.succeed();
    }

    /** A controller taking over mid-cycle ends it: under their rule the rest would fall on villagers (review 2026-12-13). */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "takingControlEndsTheCycle")
    public static void takingControlEndsTheCycle(GameTestHelper helper) {
        TurretBaseBlockEntity turret = thunderhead(helper, true);
        LivingEntity target = husk(helper, core(helper).offset(14, 0, 0));
        LivingEntity villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, core(helper).offset(14, 0, 8));
        Hits hits = Hits.on(helper, target);
        ManualControl control = new ManualControl(UUID.randomUUID(), "Tester");
        long[] taken = {-1};
        helper.onEachTick(() -> {
            if (taken[0] < 0 && hits.strikes().size() >= 1) {
                turret.setManual(control); // no input: the controller never fires
                taken[0] = helper.getTick();
                helper.assertTrue(turret.weaponState().strikesLeft == 0, "the cycle runs on under the controller: " + turret.weaponState().strikesLeft + " left");
            }
        });
        helper.runAtTickTime(200, () -> {
            helper.assertTrue(taken[0] > 0, "never struck");
            helper.assertTrue(hits.strikes().size() == 1, hits.strikes().size() + " strikes after the takeover");
            helper.assertTrue(villager.getHealth() == villager.getMaxHealth(), "the villager was struck under the controller");
            turret.setManual(null);
            hits.stop();
            done(helper, turret);
            helper.succeed();
        });
    }

    /** Strikes a cycle, damage a strike, seconds a field lasts, seconds a hit stuns. */
    @GameTest(template = ARENA, batch = "thunderheadAbilityNamesItsNumbers")
    public static void thunderheadAbilityNamesItsNumbers(GameTestHelper helper) {
        Object[] args = new ThunderheadWeapon().abilityArgs(WeaponDataLoader.get(Bastion.id("thunderhead")));
        helper.assertTrue(Arrays.equals(args, new Object[]{"5", "24", "5", "0.3"}), "ability args " + Arrays.toString(args));
        helper.assertTrue(((WeaponModuleItem) BastionItems.THUNDERHEAD_TURRET.get()).floorOnly(), "the Thunderhead hangs from walls");
        helper.succeed();
    }
}
