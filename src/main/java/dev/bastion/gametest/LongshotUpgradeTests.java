package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.network.MarkSync;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionEntities;
import dev.bastion.registry.BastionItems;
import dev.bastion.registry.BastionWeaponTypes;
import dev.bastion.research.ResearchTree;
import dev.bastion.turret.BaseKind;
import dev.bastion.turret.HuntersMark;
import dev.bastion.turret.Superheat;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponDataLoader;
import dev.bastion.weapon.WeaponState;
import dev.bastion.weapon.types.SniperWeapon;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Longshot Mk2 (0.6.5, spec 2026-12-24): three targets in a line, half their armor ignored, and the Hunter's Mark it leaves
 * on whoever survives. Shots are fired by hand at a target three blocks ahead, so each test knows whom the round meets.
 */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class LongshotUpgradeTests {
    private static final String ARENA = "arena", RANGE = "range";
    /** Shots fired by hand wait for this tick: in the first one the test area's chunks may not show their entities yet. */
    private static final int READY = 10;
    private static final BlockPos BASE = new BlockPos(2, 2, 6), OTHER = new BlockPos(2, 2, 10);

    /** A husk with 1000 health and no armor that stands still. */
    static LivingEntity husk(GameTestHelper helper, double x, double z) {
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(x, 2, z));
        Loaded.await(helper, husk.position());
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        husk.getAttribute(Attributes.ARMOR).setBaseValue(0);
        husk.setHealth(1000);
        return husk;
    }

    /** Without ammo: it never fires by itself. */
    private static TurretBaseBlockEntity idle(GameTestHelper helper, BlockPos at, Item weapon) {
        helper.setBlock(at, BastionBlocks.TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(at);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
        return turret;
    }

    /** The turret's next round, from three blocks before {@code target} straight at it, eastward. */
    private static void shoot(GameTestHelper helper, TurretBaseBlockEntity turret, LivingEntity target) {
        StatSheet stats = StatSheet.of(turret.inventory().weaponData(), turret.tier(), turret.inventory().modifierEffect());
        Vec3 east = new Vec3(1, 0, 0), muzzle = target.getBoundingBox().getCenter().subtract(east.scale(3));
        BastionWeaponTypes.SNIPER.get().onFire(new FireContext(helper.getLevel(), turret, muzzle, east, target, stats, new WeaponState(), 1, false, null));
    }

    private static List<Float> hurts(LivingEntity target, Runnable shot) {
        List<Float> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = GunUpgradeTests.listen(target, hurts);
        shot.run();
        MinecraftForge.EVENT_BUS.unregister(listener);
        return hurts;
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 0.01;
    }

    private static DamageSource source(GameTestHelper helper, ResourceKey<DamageType> type) {
        return BastionDamageTypes.of(helper.getLevel(), type);
    }

    private static boolean marked(LivingEntity entity) {
        return HuntersMark.view(entity) != null;
    }

    @GameTest(template = RANGE, batch = "mk2PiercesThree")
    public static void mk2PiercesThree(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = idle(helper, BASE, BastionItems.SNIPER_TURRET_MK2.get());
            List<LivingEntity> row = List.of(husk(helper, 8, 6), husk(helper, 9.5, 6), husk(helper, 11, 6), husk(helper, 12.5, 6));
            shoot(helper, turret, row.get(0));
            for (int i = 0; i < 4; i++) {
                float lost = 1000 - row.get(i).getHealth();
                helper.assertTrue(near(lost, i < 3 ? 36 : 0), "husk " + (i + 1) + " lost " + lost);
                helper.assertTrue(marked(row.get(i)) == i < 3, "husk " + (i + 1) + " marked: " + marked(row.get(i)));
            }
            helper.succeed();
        });
    }

    /** 100 ticks from the last hit; the dead carry none. */
    @GameTest(template = RANGE, timeoutTicks = 300, batch = "survivorsAreMarked")
    public static void survivorsAreMarked(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = idle(helper, BASE, BastionItems.SNIPER_TURRET_MK2.get());
            LivingEntity strong = husk(helper, 8, 6), weak = husk(helper, 9.5, 6);
            weak.setHealth(20);
            shoot(helper, turret, strong);
            helper.assertTrue(marked(strong) && HuntersMark.view(strong).ticks() == 100, "no fresh mark on the survivor: " + HuntersMark.view(strong));
            helper.assertTrue(!weak.isAlive() && !marked(weak), "the dead one is marked, or alive");
            helper.runAtTickTime(READY + 80, () -> shoot(helper, turret, strong));
            helper.runAtTickTime(READY + 170, () -> helper.assertTrue(marked(strong), "a second hit did not start the mark over"));
            helper.runAtTickTime(READY + 190, () -> {
                helper.assertTrue(!marked(strong), "still marked " + HuntersMark.view(strong));
                helper.succeed();
            });
        });
    }

    @GameTest(template = RANGE, batch = "markBoostsOtherTurretsOnly")
    public static void markBoostsOtherTurretsOnly(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = idle(helper, BASE, BastionItems.SNIPER_TURRET_MK2.get());
            LivingEntity husk = husk(helper, 8, 6);
            var vanilla = helper.getLevel().damageSources();
            List<Float> own = hurts(husk, () -> {
                shoot(helper, turret, husk);
                shoot(helper, turret, husk);
            });
            helper.assertTrue(own.equals(List.of(36f, 36f)), "its own mark changed its own shots: " + own);
            for (ResourceKey<DamageType> type : List.of(BastionDamageTypes.TURRET_SHOT, BastionDamageTypes.TURRET_LASER, BastionDamageTypes.TURRET_RAIL,
                    BastionDamageTypes.TURRET_SHOCK, BastionDamageTypes.TURRET_PLASMA, dev.bastion.damage.BastionExplosion.TURRET_BLAST)) {
                husk.invulnerableTime = 0;
                float got = SuperheatTests.hurtFor(husk, source(helper, type), 10);
                helper.assertTrue(near(got, 12.5), type.location() + " made 10 into " + got);
            }
            for (DamageSource other : List.of(vanilla.generic(), vanilla.playerAttack(helper.makeMockPlayer()), vanilla.arrow(new net.minecraft.world.entity.projectile.Arrow(helper.getLevel(), 0, 0, 0), null))) {
                husk.invulnerableTime = 0;
                float got = SuperheatTests.hurtFor(husk, other, 10);
                helper.assertTrue(near(got, 10), other.getMsgId() + " made 10 into " + got);
            }
            helper.succeed();
        });
    }

    /** What burns on and the turrets' units count too: a spider's bite and a Volley Launcher arrow hurt with vanilla types. */
    @GameTest(template = RANGE, batch = "markBoostsUnitsAndBurns")
    public static void markBoostsUnitsAndBurns(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = idle(helper, BASE, BastionItems.SNIPER_TURRET_MK2.get());
            LivingEntity husk = husk(helper, 8, 6), skeleton = helper.spawnWithNoFreeWill(EntityType.SKELETON, new Vec3(12, 2, 10));
            shoot(helper, turret, husk);
            var vanilla = helper.getLevel().damageSources();
            for (ResourceKey<DamageType> type : List.of(BastionDamageTypes.TURRET_FLAME, BastionDamageTypes.TURRET_BURN, BastionDamageTypes.TURRET_SEAR)) {
                helper.assertTrue(near(HuntersMark.bonus(husk, source(helper, type)), 0.25), type.location() + ": " + HuntersMark.bonus(husk, source(helper, type)));
            }
            Entity spider = BastionEntities.BROOD_SPIDER.get().create(helper.getLevel()), drone = BastionEntities.HIVE_DRONE.get().create(helper.getLevel());
            Entity arrow = BastionEntities.TURRET_ARROW.get().create(helper.getLevel());
            for (Entity unit : List.of(spider, drone, arrow)) {
                DamageSource bite = new DamageSource(vanilla.generic().typeHolder(), unit);
                helper.assertTrue(near(HuntersMark.bonus(husk, bite), 0.25), unit.getType() + ": " + HuntersMark.bonus(husk, bite));
            }
            helper.assertTrue(HuntersMark.bonus(husk, vanilla.mobAttack(skeleton)) == 0, "a skeleton hits a marked husk harder");
            helper.succeed();
        });
    }

    @GameTest(template = RANGE, batch = "markAddsToSuperheat")
    public static void markAddsToSuperheat(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = idle(helper, BASE, BastionItems.SNIPER_TURRET_MK2.get());
            LivingEntity husk = husk(helper, 8, 6);
            shoot(helper, turret, husk);
            Superheat.add(husk, 8, 8, false);
            husk.invulnerableTime = 0;
            float turrets = SuperheatTests.hurtFor(husk, source(helper, BastionDamageTypes.TURRET_SHOT), 10);
            husk.invulnerableTime = 0;
            float players = SuperheatTests.hurtFor(husk, helper.getLevel().damageSources().generic(), 10);
            helper.assertTrue(near(turrets, 16.5), "8 stacks and a mark made 10 into " + turrets);
            helper.assertTrue(near(players, 14), "for anyone else 10 became " + players);
            helper.succeed();
        });
    }

    /** The last one to mark it gets nothing from the mark, the other one does. */
    @GameTest(template = RANGE, batch = "twoLongshotsBoostEachOther")
    public static void twoLongshotsBoostEachOther(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity one = idle(helper, BASE, BastionItems.SNIPER_TURRET_MK2.get()), two = idle(helper, OTHER, BastionItems.SNIPER_TURRET_MK2.get());
            LivingEntity husk = husk(helper, 8, 6);
            List<Float> hurts = hurts(husk, () -> {
                for (TurretBaseBlockEntity turret : List.of(one, two, one, one)) shoot(helper, turret, husk);
            });
            helper.assertTrue(hurts.equals(List.of(36f, 45f, 45f, 36f)), "hits " + hurts);
            helper.succeed();
        });
    }

    /** Half of what armor is left: 10 counts as 5, and melted to 4 as 2. */
    @GameTest(template = RANGE, batch = "armorPierceHalvesArmor")
    public static void armorPierceHalvesArmor(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = idle(helper, BASE, BastionItems.SNIPER_TURRET_MK2.get());
            LivingEntity husk = husk(helper, 8, 6), hot = husk(helper, 8, 9);
            for (LivingEntity one : List.of(husk, hot)) one.getAttribute(Attributes.ARMOR).setBaseValue(10);
            Superheat.add(hot, 8, 8, false);
            shoot(helper, turret, husk);
            shoot(helper, turret, hot);
            float cool = 1000 - husk.getHealth(), melted = 1000 - hot.getHealth();
            helper.assertTrue(near(cool, CombatRules.getDamageAfterAbsorb(36, 5, 0)), "10 armor: " + cool + " of 36 came through");
            helper.assertTrue(near(melted, CombatRules.getDamageAfterAbsorb(36 * 1.4f, 2, 0)), "melted armor: " + melted + " of 50.4 came through");
            helper.assertTrue(near(husk.getAttributeValue(Attributes.ARMOR), 10) && near(hot.getAttributeValue(Attributes.ARMOR), 4), "the armor did not come back");
            helper.succeed();
        });
    }

    @GameTest(template = RANGE, batch = "mk1MarksNothing")
    public static void mk1MarksNothing(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = idle(helper, BASE, BastionItems.SNIPER_TURRET.get());
            LivingEntity husk = husk(helper, 8, 6);
            husk.getAttribute(Attributes.ARMOR).setBaseValue(10);
            shoot(helper, turret, husk);
            helper.assertTrue(near(1000 - husk.getHealth(), CombatRules.getDamageAfterAbsorb(24, 10, 0)), "a Mk1 took " + (1000 - husk.getHealth()));
            helper.assertTrue(!marked(husk), "a Mk1 marks");
            helper.succeed();
        });
    }

    @GameTest(template = RANGE, batch = "bossCanBeMarked")
    public static void bossCanBeMarked(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = idle(helper, BASE, BastionItems.SNIPER_TURRET_MK2.get());
            LivingEntity wither = helper.spawnWithNoFreeWill(EntityType.WITHER, new Vec3(9, 2, 6));
            shoot(helper, turret, wither);
            helper.assertTrue(marked(wither), "the Wither lost " + (wither.getMaxHealth() - wither.getHealth()) + " and carries no mark");
            wither.discard();
            helper.succeed();
        });
    }

    /** The turret itself, with its own aim and charge. */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "longshotMk2FiresByItself")
    public static void longshotMk2FiresByItself(GameTestHelper helper) {
        LivingEntity husk = husk(helper, 12, 6);
        TurretBaseBlockEntity turret = idle(helper, BASE, BastionItems.SNIPER_TURRET_MK2.get());
        turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.SNIPER_ROUNDS.get(), 8));
        List<Float> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = GunUpgradeTests.listen(husk, hurts);
        helper.succeedWhen(() -> {
            helper.assertTrue(hurts.size() >= 2, "hits " + hurts + ", state " + turret.state());
            MinecraftForge.EVENT_BUS.unregister(listener);
            GunUpgradeTests.disarm(turret);
            helper.assertTrue(hurts.get(0) == 36 && hurts.get(1) == 36 && marked(husk), "hits " + hurts + ", marked " + marked(husk));
        });
    }

    /** The barrel sticks out through a wall and the husk is pressed against its far side: the shot must not start in the wall (review 2026-12-24). */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "barrelThroughAWallStillHits")
    public static void barrelThroughAWallStillHits(GameTestHelper helper) {
        for (int z = 4; z <= 8; z++) for (int y = 2; y <= 5; y++) helper.setBlock(new BlockPos(3, y, z), net.minecraft.world.level.block.Blocks.STONE);
        LivingEntity husk = husk(helper, 4.3, 6.5);
        TurretBaseBlockEntity turret = idle(helper, BASE, BastionItems.SNIPER_TURRET_MK2.get());
        turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.SNIPER_ROUNDS.get(), 8));
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.getHealth() < 1000, "never hit; state " + turret.state() + ", rounds left " + turret.inventory().getStackInSlot(TurretInventory.AMMO_START).getCount());
            GunUpgradeTests.disarm(turret);
        });
    }

    @GameTest(template = ARENA, batch = "markSyncRoundTrips")
    public static void markSyncRoundTrips(GameTestHelper helper) {
        LivingEntity husk = husk(helper, 8, 3);
        HuntersMark.mark(husk, net.minecraft.core.GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(BASE)), 0.25f, 100);
        MarkSync view = HuntersMark.view(husk);
        helper.assertTrue(view != null && view.equals(new MarkSync(husk.getId(), 100)), "view " + view);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        view.encode(buf);
        helper.assertTrue(MarkSync.decode(buf).equals(view) && buf.readableBytes() == 0, "changed on the wire");
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 300, batch = "moduleWorkstationMakesLongshotMk2")
    public static void moduleWorkstationMakesLongshotMk2(GameTestHelper helper) {
        UpgradeTests.stationMakes(helper, BastionBlocks.MODULE_WORKSTATION, "sniper_turret_mk2",
                List.of(new ItemStack(BastionItems.SNIPER_TURRET.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK2.get())), BastionItems.SNIPER_TURRET_MK2.get());
    }

    @GameTest(template = ARENA, batch = "longshotUpgradesAreWired")
    public static void longshotUpgradesAreWired(GameTestHelper helper) {
        var mk1 = BastionItems.SNIPER_TURRET.get();
        var mk2 = BastionItems.SNIPER_TURRET_MK2.get();
        helper.assertTrue(ResearchTree.unlocking(mk2).stream().anyMatch(n -> n.id().equals("augment_core_mk2")), "not opened by the Mk2 core");
        helper.assertTrue(mk2.modelName().equals("sniper_turret") && mk2.mk2() && mk2.kind() == BaseKind.STANDARD, "model " + mk2.modelName() + ", kind " + mk2.kind());
        helper.assertTrue(BastionItems.upgrades(mk1).equals(List.of(mk2, BastionItems.REAPER_TURRET.get())), "upgrades " + BastionItems.upgrades(mk1));
        Object[] args = new SniperWeapon().abilityArgs(WeaponDataLoader.get(Bastion.id("sniper_mk2")));
        helper.assertTrue(List.of(args).equals(List.of(3, "50", "25", "5")), "tooltip numbers " + List.of(args));
        helper.succeed();
    }
}
