package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.network.SearSync;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.BaseKind;
import dev.bastion.turret.FortressTurretBaseBlock;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.Searing;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.turret.TurretState;
import dev.bastion.turret.TurretTier;
import dev.bastion.weapon.Implosion;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.StaticFields;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponDataLoader;
import dev.bastion.weapon.types.PlasmaCannonWeapon;
import dev.bastion.weapon.types.SupernovaCannonWeapon;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** The Plasma Cannon path (spec 2026-12-24): implosion, Ionized Searing, the Mk2's collisions and the Supernova Cannon. */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class PlasmaCannonUpgradeTests {
    private static final String ARENA = "arena", RANGE = "range";
    private static final int Y_SKY = 230, SIZE = 26, GREEN = 0x3DFF6E;
    private static final BlockPos CANNON = new BlockPos(2, 2, 4);
    private static final Predicate<Entity> HUSKS = e -> e instanceof Husk && e.isAlive(), HOSTILE = e -> (e instanceof Husk || e instanceof EnderMan) && e.isAlive();
    private static final Searing.Rule NO_SEAR = new Searing.Rule(0, 0, false, GREEN);

    private static WeaponData data(String weapon) {
        return WeaponDataLoader.get(Bastion.id(weapon));
    }

    private static void open(GameTestHelper helper, Vec3 at, Implosion.Rule rule, Predicate<Entity> canHit, Consumer<Vec3> after) {
        Implosion.open(helper.getLevel(), helper.absoluteVec(at), Vec3.ZERO, rule, canHit, BastionDamageTypes.of(helper.getLevel(), BastionDamageTypes.TURRET_PLASMA), after);
    }

    /** Able to move (a mob without AI is not moved by its own speed) but with nothing it wants to do. */
    private static <E extends Mob> E idle(GameTestHelper helper, EntityType<E> type, Vec3 at) {
        E mob = helper.spawn(type, at);
        mob.goalSelector.removeAllGoals(g -> true);
        mob.targetSelector.removeAllGoals(g -> true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        mob.setHealth(1000);
        return mob;
    }

    private static double away(GameTestHelper helper, Entity e, Vec3 at) {
        return e.position().subtract(helper.absoluteVec(at)).horizontalDistance();
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 0.02;
    }

    /** What {@code target} is hurt for, by damage type. */
    private static final class Hurts {
        final List<String> all = new ArrayList<>();
        final Consumer<LivingHurtEvent> listener;

        Hurts(LivingEntity... targets) {
            listener = event -> {
                if (Arrays.asList(targets).contains(event.getEntity())) all.add(event.getSource().getMsgId() + " " + event.getAmount());
            };
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingHurtEvent.class, listener);
        }

        int count(String type) {
            return (int) all.stream().filter(h -> h.startsWith("bastion." + type + " ")).count();
        }

        float first(String type) {
            return all.stream().filter(h -> h.startsWith("bastion." + type + " ")).map(h -> Float.parseFloat(h.substring(h.indexOf(' ') + 1))).findFirst().orElse(-1f);
        }

        void stop() {
            MinecraftForge.EVENT_BUS.unregister(listener);
        }
    }

    // --- implosion ------------------------------------------------------------------------------

    /** 8 ticks of pull without a scratch, then the blast on a husk it brought from 3.5 blocks out to the middle. */
    @GameTest(template = RANGE, timeoutTicks = 100, batch = "implosionGathersThenBlasts")
    public static void implosionGathersThenBlasts(GameTestHelper helper) {
        Vec3 at = new Vec3(10.5, 3, 5.5);
        Husk husk = idle(helper, EntityType.HUSK, new Vec3(14, 2, 5.5));
        LivingEntity cow = idle(helper, EntityType.COW, new Vec3(10.5, 2, 8));
        Vec3 cowAt = cow.position();
        Hurts hurts = new Hurts(husk, cow);
        double[] distance = {-1};
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(away(helper, husk, at) > 3.3, "it starts " + away(helper, husk, at) + " off");
            open(helper, at, PlasmaCannonWeapon.rule(data("plasma_cannon"), 1, false), HUSKS, null);
        });
        helper.onEachTick(() -> {
            if (distance[0] >= 0 || hurts.all.isEmpty()) return;
            distance[0] = away(helper, husk, at);
            helper.assertTrue(helper.getTick() >= 27 && helper.getTick() <= 30, "the blast came at " + helper.getTick());
        });
        helper.runAtTickTime(40, () -> {
            helper.assertTrue(distance[0] >= 0 && distance[0] <= 1.5, "at the blast it was " + distance[0] + " off");
            helper.assertTrue(hurts.first("turret_plasma") > 12.5 && hurts.first("turret_plasma") <= 14, "blast " + hurts.all);
            helper.assertTrue(cow.position().distanceTo(cowAt) < 0.2 && cow.getHealth() == 1000, "the cow was pulled or hurt");
            hurts.stop();
            helper.succeed();
        });
    }

    /** 40 husks from all over: gathered in a tight disc, and vanilla's cramming takes nothing from anyone. */
    @GameTest(template = RANGE, timeoutTicks = 160, batch = "implosionPacksWithoutCramming")
    public static void implosionPacksWithoutCramming(GameTestHelper helper) {
        Vec3 at = new Vec3(10.5, 3, 6);
        List<Husk> crowd = new ArrayList<>();
        for (int i = 0; i < 40; i++) crowd.add(idle(helper, EntityType.HUSK, new Vec3(7.5 + i % 8 * 0.85, 2, 3.5 + i / 8 * 1.1)));
        int[] crammed = {0};
        Consumer<LivingHurtEvent> listener = event -> {
            if (crowd.contains(event.getEntity()) && event.getSource().is(DamageTypes.CRAMMING)) crammed[0]++;
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingHurtEvent.class, listener);
        Implosion.Rule rule = new Implosion.Rule(5.5, 8, false, 0, 5, 0, NO_SEAR, GREEN);
        helper.runAtTickTime(20, () -> open(helper, at, rule, HUSKS, null));
        helper.runAtTickTime(28, () -> {
            double far = crowd.stream().mapToDouble(h -> away(helper, h, at)).max().orElse(99);
            helper.assertTrue(far <= 3, "one is still " + far + " off");
        });
        helper.runAtTickTime(80, () -> {
            Husk one = crowd.get(0);
            one.hurt(helper.getLevel().damageSources().cramming(), 6);
            helper.assertTrue(crammed[0] == 0 && one.getHealth() == 1000, "crammed " + crammed[0] + " times");
        });
        helper.runAtTickTime(100, () -> { // an ordinary crowd again
            crowd.get(0).hurt(helper.getLevel().damageSources().cramming(), 6);
            MinecraftForge.EVENT_BUS.unregister(listener);
            helper.assertTrue(crammed[0] == 1, "cramming never hurts it again: " + crammed[0]);
            helper.succeed();
        });
    }

    /** Bosses stay where they are, and full knockback resistance holds; half of it halves the reach. */
    @GameTest(template = RANGE, timeoutTicks = 80, batch = "implosionLeavesBossesAndHeavies")
    public static void implosionLeavesBossesAndHeavies(GameTestHelper helper) {
        Vec3 at = new Vec3(10.5, 3, 5.5);
        WitherBoss wither = helper.spawn(EntityType.WITHER, new Vec3(13.5, 2, 5.5));
        wither.setInvulnerableTicks(1000); // it only waits
        Husk rock = idle(helper, EntityType.HUSK, new Vec3(7.5, 2, 5.5)), half = idle(helper, EntityType.HUSK, new Vec3(10.5, 2, 9));
        rock.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        half.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.5);
        Vec3[] from = new Vec3[2];
        helper.runAtTickTime(20, () -> {
            from[0] = wither.position();
            from[1] = rock.position();
            open(helper, at, new Implosion.Rule(5, 8, false, 0, 4, 0, NO_SEAR, GREEN), e -> (e instanceof Husk || e == wither) && e.isAlive(), null);
        });
        helper.runAtTickTime(29, () -> {
            double moved = wither.position().subtract(from[0]).horizontalDistance(), rolled = rock.position().subtract(from[1]).horizontalDistance();
            wither.discard();
            helper.assertTrue(moved < 0.3 && rolled < 0.1, "the boss moved " + moved + ", the rock " + rolled);
            helper.assertTrue(away(helper, half, at) > 0.75 && away(helper, half, at) < 2.5, "the half-resisting one is " + away(helper, half, at) + " off");
            helper.succeed();
        });
    }

    /** Two that are thrown together take 8 each; one alone takes nothing. */
    @GameTest(template = RANGE, timeoutTicks = 80, batch = "slamHurtsThoseThatCollide")
    public static void slamHurtsThoseThatCollide(GameTestHelper helper) {
        Implosion.Rule rule = new Implosion.Rule(4, 6, false, 8, 4, 0, NO_SEAR, GREEN);
        Husk a = idle(helper, EntityType.HUSK, new Vec3(5, 2, 5.5)), b = idle(helper, EntityType.HUSK, new Vec3(9, 2, 5.5)), alone = idle(helper, EntityType.HUSK, new Vec3(18, 2, 5.5));
        Hurts pair = new Hurts(a, b), one = new Hurts(alone);
        helper.runAtTickTime(20, () -> {
            open(helper, new Vec3(7, 3, 5.5), rule, HUSKS, null);
            open(helper, new Vec3(16, 3, 5.5), rule, HUSKS, null);
        });
        helper.runAtTickTime(40, () -> {
            pair.stop();
            one.stop();
            helper.assertTrue(pair.count("turret_shot") == 2 && near(pair.first("turret_shot"), 8), "the pair took " + pair.all);
            helper.assertTrue(one.all.isEmpty(), "the lone one took " + one.all);
            helper.succeed();
        });
    }

    /** A lone spider jockey does not run into itself; a zombie with a villager in one boat stays where it is, and so does the villager. */
    @GameTest(template = RANGE, timeoutTicks = 80, batch = "sharedVehiclesStay")
    public static void sharedVehiclesStay(GameTestHelper helper) {
        Implosion.Rule rule = new Implosion.Rule(4, 6, false, 8, 4, 0, NO_SEAR, GREEN);
        Husk rider = idle(helper, EntityType.HUSK, new Vec3(5, 2, 5.5));
        Mob spider = idle(helper, EntityType.SPIDER, new Vec3(5, 2, 5.5)), villager = idle(helper, EntityType.VILLAGER, new Vec3(18, 2, 5.5));
        rider.startRiding(spider, true);
        Entity boat = helper.spawn(EntityType.BOAT, new Vec3(18, 2, 5.5));
        Husk passenger = idle(helper, EntityType.HUSK, new Vec3(18, 2, 5.5));
        passenger.startRiding(boat, true);
        villager.startRiding(boat, true);
        Hurts hurts = new Hurts(rider, spider);
        Vec3[] from = {null, null};
        helper.runAtTickTime(20, () -> {
            from[0] = spider.position();
            from[1] = boat.position();
            open(helper, new Vec3(7.5, 3, 5.5), rule, e -> (e == rider || e == spider) && e.isAlive(), null);
            open(helper, new Vec3(15.5, 3, 5.5), rule, e -> e == passenger && e.isAlive(), null);
        });
        helper.runAtTickTime(32, () -> {
            hurts.stop();
            helper.assertTrue(villager.isPassengerOfSameVehicle(passenger), "they do not share the boat");
            helper.assertTrue(hurts.all.isEmpty(), "the lone jockey took " + hurts.all);
            helper.assertTrue(spider.position().distanceTo(from[0]) > 1.5, "the jockey was not pulled: " + spider.position().distanceTo(from[0]));
            helper.assertTrue(boat.position().distanceTo(from[1]) < 0.3, "the boat moved " + boat.position().distanceTo(from[1]));
            helper.succeed();
        });
    }

    /** High in the air: a Mk1's well over the same crowd does not loosen the Supernova's hold, and no one is hurt by the drop after it. */
    @GameTest(template = ARENA, timeoutTicks = 160, batch = "heldHighAndSetDownUnhurt")
    public static void heldHighAndSetDownUnhurt(GameTestHelper helper) {
        platform(helper);
        double floor = y(helper) + 1;
        Vec3 at = new Vec3(13, floor + 9, 13);
        EnderMan enderman = idle(helper, EntityType.ENDERMAN, new Vec3(11, floor, 13));
        Hurts hurts = new Hurts(enderman);
        Implosion.Rule holds = new Implosion.Rule(12, 40, true, 0, 1, 0, NO_SEAR, GREEN), brief = new Implosion.Rule(12, 40, false, 0, 1, 0, NO_SEAR, GREEN);
        helper.runAtTickTime(20, () -> {
            open(helper, at, brief, HOSTILE, null);
            open(helper, at, holds, HOSTILE, null);
        });
        double[] high = {0};
        helper.onEachTick(() -> high[0] = Math.max(high[0], enderman.getY() - helper.absoluteVec(new Vec3(0, floor, 0)).y));
        helper.runAtTickTime(50, () -> helper.assertTrue(Implosion.held(enderman) && ForgeEventFactory.onEnderTeleport(enderman, 0, 0, 0).isCanceled(), "the other well loosened the hold"));
        helper.runAtTickTime(110, () -> {
            hurts.stop();
            helper.assertTrue(high[0] > 5 && enderman.onGround(), "it hung " + high[0] + " up, on the ground " + enderman.onGround());
            helper.assertTrue(hurts.all.isEmpty(), "it took " + hurts.all);
            clear(helper);
            helper.succeed();
        });
    }

    /** A real Mk1: the cell is spent, 18 on the one it struck, its neighbour dragged in; the turret is gone before the blast. */
    @GameTest(template = RANGE, timeoutTicks = 240, batch = "implosionOutlivesItsTurret")
    public static void implosionOutlivesItsTurret(GameTestHelper helper) {
        LargeTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(CANNON), BastionBlocks.LARGE_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(CANNON);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.PLASMA_CANNON_TURRET.get()));
        turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.PLASMA_CELL.get(), 1));
        Husk struck = idle(helper, EntityType.HUSK, new Vec3(13.5, 2, 5)), beside = idle(helper, EntityType.HUSK, new Vec3(14, 2, 8));
        Hurts hurts = new Hurts(struck, beside);
        boolean[] gone = {false};
        helper.onEachTick(() -> {
            if (gone[0] || !Implosion.near(helper.getLevel(), struck.position(), 4)) return;
            gone[0] = true;
            turret.takeDamage(helper.getLevel().damageSources().generic(), turret.maxHealth() + 1); // shot down, its module lost with it
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(gone[0] && hurts.count("turret_plasma") >= 3, "waiting for hit and blast: " + hurts.all + ", state " + turret.state());
            hurts.stop();
            helper.assertTrue(near(hurts.first("turret_plasma"), 18), "the ball hit for " + hurts.all);
            helper.assertTrue(struck.distanceTo(beside) < 2, "they are " + struck.distanceTo(beside) + " apart");
            helper.assertTrue(Searing.seared(struck) && Searing.seared(beside), "not seared");
        });
    }

    // --- searing --------------------------------------------------------------------------------

    /** 3 a second for 3 seconds through 20 armor, 30 % slower meanwhile, and nothing left of it after. */
    @GameTest(template = ARENA, timeoutTicks = 120, batch = "searingBurnsThroughArmor")
    public static void searingBurnsThroughArmor(GameTestHelper helper) {
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(3, 2, 3));
        husk.getAttribute(Attributes.ARMOR).setBaseValue(20);
        husk.setHealth(20);
        double speed = husk.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.runAtTickTime(2, () -> {
            Searing.sear(husk, new Searing.Rule(3, 60, false, GREEN));
            Searing.sear(husk, new Searing.Rule(2, 40, false, GREEN)); // a weaker one changes nothing
            helper.assertTrue(near(husk.getAttributeValue(Attributes.MOVEMENT_SPEED), speed * 0.7), "speed");
            helper.assertTrue(near(husk.getAttributeValue(Attributes.ARMOR), 20), "it took the armor");
            husk.invulnerableTime = 7;
        });
        helper.runAtTickTime(25, () -> helper.assertTrue(near(husk.getHealth(), 17) && husk.invulnerableTime == 0, "after a second " + husk.getHealth() + ", cooldown " + husk.invulnerableTime));
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(near(husk.getHealth(), 11), "it took " + (20 - husk.getHealth()));
            helper.assertTrue(!Searing.seared(husk) && near(husk.getAttributeValue(Attributes.MOVEMENT_SPEED), speed), "still seared or slow");
            helper.succeed();
        });
    }

    /** No fire: a magma cube takes it, and so does a husk standing in water. A stripping one leaves no armor for its time only. */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "searingIsNoFire")
    public static void searingIsNoFire(GameTestHelper helper) {
        LivingEntity cube = helper.spawnWithNoFreeWill(EntityType.MAGMA_CUBE, new BlockPos(3, 2, 3)), wet = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(7, 2, 3));
        cube.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        cube.setHealth(100);
        helper.setBlock(new BlockPos(7, 2, 3), Blocks.WATER);
        wet.getAttribute(Attributes.ARMOR).setBaseValue(10);
        helper.runAtTickTime(5, () -> {
            Searing.sear(cube, new Searing.Rule(5, 60, false, GREEN));
            Searing.sear(wet, new Searing.Rule(3, 60, false, GREEN));
            Searing.sear(wet, new Searing.Rule(3, 25, true, GREEN));
            helper.assertTrue(wet.getAttributeValue(Attributes.ARMOR) == 0, "it still has armor");
        });
        helper.runAtTickTime(35, () -> {
            helper.assertTrue(near(cube.getHealth(), 95) && near(wet.getHealth(), 17), "cube " + cube.getHealth() + ", wet husk " + wet.getHealth());
            helper.assertTrue(near(wet.getAttributeValue(Attributes.ARMOR), 10) && Searing.seared(wet), "armor not back, or the searing is over too");
            CompoundTag saved = new CompoundTag();
            wet.save(saved);
            helper.assertTrue(!saved.toString().contains("Bastion searing"), "it is saved with the mob");
            helper.setBlock(new BlockPos(7, 2, 3), Blocks.AIR);
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = "searSyncSurvivesTheWire")
    public static void searSyncSurvivesTheWire(GameTestHelper helper) {
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(3, 2, 3));
        Searing.sear(husk, new Searing.Rule(5, 100, true, GREEN));
        SearSync view = Searing.view(husk);
        helper.assertTrue(new SearSync(husk.getId(), 100, true, GREEN).equals(view), "view " + view);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        view.encode(buf);
        helper.assertTrue(view.equals(SearSync.decode(buf)) && !buf.isReadable(), "the packet changed on its way");
        Searing.end(husk);
        helper.assertTrue(Searing.view(husk) == null && husk.getAttributeValue(Attributes.ARMOR) == 2, "it did not end");
        helper.succeed();
    }

    // --- Mk2 and Mk3: items, numbers ------------------------------------------------------------

    @GameTest(template = ARENA, batch = "plasmaCannonUpgradesAndTheirNumbers")
    public static void plasmaCannonUpgradesAndTheirNumbers(GameTestHelper helper) {
        helper.assertTrue(BastionItems.upgrades(BastionItems.PLASMA_CANNON_TURRET.get()).equals(
                List.of(BastionItems.PLASMA_CANNON_TURRET_MK2.get(), BastionItems.SUPERNOVA_CANNON_TURRET.get())), "the Cannon's upgrades");
        helper.assertTrue(BastionItems.PLASMA_CANNON_TURRET_MK2.get().kind() == BaseKind.LARGE && BastionItems.SUPERNOVA_CANNON_TURRET.get().kind() == BaseKind.FORTRESS, "kinds");
        Object[] mk1 = new PlasmaCannonWeapon().abilityArgs(data("plasma_cannon")), mk2 = new PlasmaCannonWeapon().abilityArgs(data("plasma_cannon_mk2")),
                mk3 = new SupernovaCannonWeapon().abilityArgs(data("supernova_cannon"));
        helper.assertTrue(Arrays.equals(mk1, new Object[]{"14", "4", "4", "0.4", "3", "3", "4", "0", "1"}), "Mk1 " + Arrays.toString(mk1));
        helper.assertTrue(Arrays.equals(mk2, new Object[]{"20", "5", "5.5", "0.3", "4", "4", "4", "8", "1"}), "Mk2 " + Arrays.toString(mk2));
        helper.assertTrue(Arrays.equals(mk3, new Object[]{"80", "8", "9", "1.5", "5", "5", "8", "12", "4", "8", "10", "5", "6"}), "Mk3 " + Arrays.toString(mk3));
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 400, batch = "moduleWorkstationMakesPlasmaCannonMk2")
    public static void moduleWorkstationMakesPlasmaCannonMk2(GameTestHelper helper) {
        UpgradeTests.stationMakes(helper, BastionBlocks.MODULE_WORKSTATION, "plasma_cannon_turret_mk2",
                List.of(new ItemStack(BastionItems.PLASMA_CANNON_TURRET.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK2.get())), BastionItems.PLASMA_CANNON_TURRET_MK2.get());
    }

    @GameTest(template = ARENA, timeoutTicks = 400, batch = "assemblerMakesTheSupernova")
    public static void assemblerMakesTheSupernova(GameTestHelper helper) {
        UpgradeTests.stationMakes(helper, BastionBlocks.PART_ASSEMBLER, "supernova_cannon_turret",
                List.of(new ItemStack(BastionItems.PLASMA_CANNON_TURRET_MK2.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK3.get()),
                        new ItemStack(BuiltInRegistries.ITEM.get(Bastion.id("supernova_barrel"))), new ItemStack(BuiltInRegistries.ITEM.get(Bastion.id("supernova_core")))),
                BastionItems.SUPERNOVA_CANNON_TURRET.get());
    }

    // --- Supernova Cannon, on a platform in the sky ---------------------------------------------

    private static double y(GameTestHelper helper) {
        return Y_SKY - helper.absolutePos(BlockPos.ZERO).getY();
    }

    /** A clean stone floor (its top at y() + 1) with 12 blocks of air over it. */
    private static void platform(GameTestHelper helper) {
        int y = (int) y(helper);
        clear(helper);
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                for (int up = 1; up < 13; up++) helper.setBlock(new BlockPos(x, y + up, z), Blocks.AIR);
                helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
            }
        }
    }

    private static void clear(GameTestHelper helper) {
        Vec3 centre = helper.absoluteVec(new Vec3(SIZE / 2.0, y(helper) + 2, SIZE / 2.0));
        helper.getLevel().getEntitiesOfClass(Mob.class, new AABB(centre, centre).inflate(60)).forEach(Entity::discard);
    }

    /**
     * Mobs 3 to 8 blocks off: off the ground and held for its whole time, an Enderman cannot teleport out; then the supernova
     * takes them all (with no armor), eight fragments leave eight pools round it, and landing costs no one anything.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "supernovaHoldsThenBursts")
    public static void supernovaHoldsThenBursts(GameTestHelper helper) {
        platform(helper);
        double floor = y(helper) + 1;
        Vec3 at = new Vec3(13, floor + 1, 13);
        List<Mob> mobs = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3, r = 3 + i;
            Husk husk = idle(helper, EntityType.HUSK, new Vec3(13 + Math.cos(a) * r, floor, 13 + Math.sin(a) * r));
            husk.getAttribute(Attributes.ARMOR).setBaseValue(20);
            mobs.add(husk);
        }
        EnderMan enderman = idle(helper, EntityType.ENDERMAN, new Vec3(9, floor, 13));
        mobs.add(enderman);
        Hurts hurts = new Hurts(mobs.toArray(LivingEntity[]::new));
        WeaponData nova = data("supernova_cannon");
        var source = BastionDamageTypes.of(helper.getLevel(), BastionDamageTypes.TURRET_PLASMA);
        helper.runAtTickTime(20, () -> open(helper, at, PlasmaCannonWeapon.rule(nova, 1, true), HOSTILE,
                c -> SupernovaCannonWeapon.scatter(helper.getLevel(), c, nova, 1, HOSTILE, source, helper.getLevel().random)));
        helper.runAtTickTime(44, () -> {
            for (Mob mob : mobs) {
                double up = mob.getY() - helper.absoluteVec(at).y + 1;
                helper.assertTrue(Implosion.held(mob) && away(helper, mob, at) < 3 && up > 0.25, mob.getType() + " held " + Implosion.held(mob) + ", " + away(helper, mob, at) + " off, " + up + " up");
            }
            helper.assertTrue(hurts.all.isEmpty(), "hurt while held: " + hurts.all);
            helper.assertTrue(ForgeEventFactory.onEnderTeleport(enderman, 0, 0, 0).isCanceled(), "the Enderman may teleport");
        });
        helper.runAtTickTime(54, () -> {
            helper.assertTrue(hurts.count("turret_plasma") == mobs.size() && hurts.first("turret_plasma") > 60, "supernova: " + hurts.all);
            helper.assertTrue(hurts.count("turret_shot") >= 2 && near(hurts.first("turret_shot"), 12), "collisions: " + hurts.all);
            for (Mob mob : mobs) helper.assertTrue(mob.getAttributeValue(Attributes.ARMOR) == 0, "one kept armor " + mob.getAttributeValue(Attributes.ARMOR));
            helper.assertTrue(!ForgeEventFactory.onEnderTeleport(enderman, 0, 0, 0).isCanceled(), "it is still held");
        });
        helper.runAtTickTime(80, () -> {
            int pools = StaticFields.near(helper.getLevel(), helper.absoluteVec(new Vec3(13, floor, 13)), 6), inner = StaticFields.near(helper.getLevel(), helper.absoluteVec(new Vec3(13, floor, 13)), 3.5);
            hurts.stop();
            helper.assertTrue(pools == 8 && inner == 0, pools + " pools, " + inner + " too near");
            helper.assertTrue(hurts.all.stream().noneMatch(h -> h.startsWith("fall")), "falling hurt: " + hurts.all);
            clear(helper);
            helper.succeed();
        });
    }

    /** The pools hurt a husk 3 per half second, and not the villager in the same one. */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "plasmaPoolsHurtOnlyTargets")
    public static void plasmaPoolsHurtOnlyTargets(GameTestHelper helper) {
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(5, 2, 3)), villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(6, 2, 3));
        Hurts hurts = new Hurts(husk, villager);
        helper.runAtTickTime(3, () -> StaticFields.start(helper.getLevel(), helper.absoluteVec(new Vec3(5.5, 2.2, 3.5)),
                new StaticFields.Field(2.5, 40, 10, 3, 0, GREEN, StaticFields.Kind.PLASMA), HUSKS));
        helper.runAtTickTime(60, () -> {
            hurts.stop();
            helper.assertTrue(hurts.count("turret_plasma") == 4 && near(hurts.first("turret_plasma"), 3), "it took " + hurts.all);
            helper.assertTrue(villager.getHealth() == villager.getMaxHealth(), "the villager was hurt");
            helper.succeed();
        });
    }

    private static TurretBaseBlockEntity supernova(GameTestHelper helper, int cells) {
        platform(helper);
        BlockPos core = new BlockPos(3, (int) y(helper) + 1, 13);
        FortressTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(core), BastionBlocks.FORTRESS_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(core);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.SUPERNOVA_CANNON_TURRET.get()));
        turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.PLASMA_CELL.get(), cells));
        return turret;
    }

    /** A straggler 9 blocks in front of a crowd is within reach of it, and nearer: it must not be aimed at, wherever the 4-block grid falls. */
    @GameTest(template = ARENA, batch = "densestIsTheMiddleNotTheEdge")
    public static void densestIsTheMiddleNotTheEdge(GameTestHelper helper) {
        for (int shift = 0; shift < 4; shift++) {
            List<LivingEntity> all = new ArrayList<>();
            for (double x : new double[] {11.5, 20, 20.5, 21, 21.5, 22}) {
                LivingEntity husk = EntityType.HUSK.create(helper.getLevel());
                husk.setPos(1000 + shift + x, 100, 1000);
                all.add(husk);
            }
            helper.assertTrue(dev.bastion.weapon.types.ClusterBatteryWeapon.densest(all, 9).get(0) != all.get(0), "the straggler comes first with the grid shifted by " + shift);
        }
        helper.succeed();
    }

    /** Four cells a shot: with three it holds fire and keeps them; a fourth and it fires, through whom it meets, at the crowd and not at the nearer loner. */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = "supernovaTakesFourCellsForACrowd")
    public static void supernovaTakesFourCellsForACrowd(GameTestHelper helper) {
        TurretBaseBlockEntity turret = supernova(helper, 3);
        double floor = y(helper) + 1;
        LivingEntity loner = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(13.5, floor, 3.5));
        List<LivingEntity> crowd = new ArrayList<>();
        for (int i = 0; i < 5; i++) crowd.add(helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(20 + 0.5 * i, floor, 13.5)));
        helper.setBlock(new BlockPos(11, (int) floor, 13), Blocks.STONE);
        LivingEntity guard = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(11.5, floor + 1, 13.5)); // right in the ball's way
        guard.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        guard.setHealth(1000);
        Hurts hurts = new Hurts(guard);
        StatSheet stats = StatSheet.of(data("supernova_cannon"), TurretTier.T1);
        List<LivingEntity> ranked = new SupernovaCannonWeapon().rank(turret, List.of(loner, crowd.get(0), crowd.get(1), crowd.get(2), crowd.get(3), crowd.get(4)), stats);
        helper.assertTrue(ranked.get(5) == loner, "the loner is not last");
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(turret.inventory().getStackInSlot(TurretInventory.AMMO_START).getCount() == 3 && turret.state() == TurretState.NO_AMMO,
                    "with 3 cells: " + turret.inventory().getStackInSlot(TurretInventory.AMMO_START) + ", " + turret.state());
            turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.PLASMA_CELL.get(), 5));
        });
        String[] seen = {""}; // what the guard had taken while the well was open: a timeout only reports the last tick
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > 100 && Implosion.near(helper.getLevel(), helper.absoluteVec(new Vec3(21, floor + 1, 13.5)), 5), "no supernova over the crowd, state " + turret.state() + seen[0]);
            seen[0] = "; the one in its way had taken " + hurts.all;
            helper.assertTrue(hurts.all.size() == 1 && near(hurts.first("turret_plasma"), 40), "the one in its way took " + hurts.all);
            helper.assertTrue(turret.inventory().getStackInSlot(TurretInventory.AMMO_START).getCount() == 1, "left " + turret.inventory().getStackInSlot(TurretInventory.AMMO_START));
            hurts.stop();
            GunUpgradeTests.disarm(turret);
            clear(helper);
            helper.getLevel().destroyBlock(turret.getBlockPos(), false);
        });
    }

    /** A flyer 16 blocks up, over a pillar 10 high, is taken, and the plasma still comes down: all its fragments leave their pools on the ground round it. */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = "supernovaTakesAFlyer")
    public static void supernovaTakesAFlyer(GameTestHelper helper) {
        TurretBaseBlockEntity turret = supernova(helper, 4);
        double floor = y(helper) + 1;
        LivingEntity blaze = helper.spawnWithNoFreeWill(EntityType.BLAZE, new Vec3(18.5, floor + 16, 13.5));
        ((Mob) blaze).setNoAi(true); // else it sinks to the ground while the cannon charges
        for (int up = 0; up < 10; up++) helper.setBlock(new BlockPos(18, (int) floor + up, 13), net.minecraft.world.level.block.Blocks.STONE);
        blaze.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        blaze.setHealth(1000);
        Hurts hurts = new Hurts(blaze);
        helper.succeedWhen(() -> {
            int pools = StaticFields.near(helper.getLevel(), helper.absoluteVec(new Vec3(18.5, floor, 13.5)), 7);
            helper.assertTrue(pools == 8, pools + " pools on the ground, state " + turret.state() + ", the blaze took " + hurts.all);
            helper.assertTrue(near(hurts.first("turret_plasma"), 40) && hurts.count("turret_plasma") >= 2, "the blaze took " + hurts.all);
            hurts.stop();
            GunUpgradeTests.disarm(turret);
            clear(helper);
            helper.getLevel().destroyBlock(turret.getBlockPos(), false);
        });
    }

    /** Its ball goes off on the first of the crowd it touches, on whom it was aimed at wherever that one flew, and steered on anyone. */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "supernovaGoesOffOnTouch")
    public static void supernovaGoesOffOnTouch(GameTestHelper helper) {
        TurretBaseBlockEntity turret = supernova(helper, 0);
        double floor = y(helper) + 1;
        StatSheet stats = StatSheet.of(data("supernova_cannon"), TurretTier.T1);
        Vec3 east = new Vec3(1, 0, 0);
        // Three lanes 8 up, each ball aimed 18 blocks out: one of the crowd 3 short of it; its target, come 10 closer; steered, a stranger 10 short of it.
        LivingEntity[] met = new LivingEntity[3], aimed = new LivingEntity[3];
        for (int lane = 0; lane < 3; lane++) {
            double z = 4.5 + 8 * lane;
            if (lane < 2) {
                aimed[lane] = helper.spawnWithNoFreeWill(EntityType.BLAZE, new Vec3(23.5, floor + 8, z));
                ((Mob) aimed[lane]).setNoAi(true); // or it sinks, and the ball is led below it
            }
            met[lane] = lane == 1 ? aimed[1] : helper.spawnWithNoFreeWill(EntityType.BLAZE, new Vec3(lane == 0 ? 20.5 : 13.5, floor + 8, z));
            ((Mob) met[lane]).setNoAi(true);
            met[lane].getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            met[lane].setHealth(1000);
        }
        helper.runAtTickTime(10, () -> {
            for (int lane = 0; lane < 3; lane++) {
                Vec3 muzzle = helper.absoluteVec(new Vec3(5.5, floor + 9, 4.5 + 8 * lane)), mark = muzzle.add(18, 0, 0);
                dev.bastion.registry.BastionWeaponTypes.SUPERNOVA_CANNON.get().onFire(new dev.bastion.weapon.FireContext(helper.getLevel(), turret, muzzle, east, aimed[lane], stats,
                        new dev.bastion.weapon.WeaponState(), 1, false, lane == 2 ? mark : null));
            }
        });
        helper.runAtTickTime(12, () -> met[1].setPos(met[1].position().add(-10, 0, 0)));
        // 0.7 blocks a tick: 18 blocks take 26 ticks, 15 take 21, 8 take 11.
        helper.runAtTickTime(24, () -> {
            for (int lane = 1; lane < 3; lane++) helper.assertTrue(Implosion.near(helper.getLevel(), met[lane].position(), 2.5), "lane " + lane + " did not go off on the one it touched");
            helper.assertTrue(!Implosion.near(helper.getLevel(), met[0].position(), 2.5), "lane 0 is early");
        });
        helper.runAtTickTime(34, () -> {
            helper.assertTrue(Implosion.near(helper.getLevel(), met[0].position().add(-0.5, 1, 0), 1.6), "the first of the crowd did not set it off");
            clear(helper);
            helper.getLevel().destroyBlock(turret.getBlockPos(), false);
            helper.succeed();
        });
    }
}
