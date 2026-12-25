package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.network.IonWebEvent;
import dev.bastion.network.ResonanceBurst;
import dev.bastion.registry.BastionItems;
import dev.bastion.registry.BastionWeaponTypes;
import dev.bastion.turret.ManualControl;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.turret.TurretStun;
import dev.bastion.turret.targeting.TargetSelector;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.Hitscan;
import dev.bastion.weapon.IonWebs;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponState;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

import static dev.bastion.gametest.IonUpgradeTests.lost;
import static dev.bastion.gametest.IonUpgradeTests.near;

/** Phased Ion Resonator (0.6.8, spec 2026-12-25): the beam and its links, what a web shares, its zone and its blasts. Most shots are fired by hand. */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class IonResonatorTests {
    private static final String RANGE = "range";
    private static final int READY = 10;
    private static final Predicate<Entity> HUSKS = e -> e instanceof Husk;
    /** As in ion_resonator.json, but nobody is hurt by the zone or a blast unless a test asks for it. */
    private static final IonWebs.Rule QUIET = new IonWebs.Rule(80, 0.4f, 0.5f, 0, 10, 0.75, 0, 2.5, 0, 3, 0x8099FF);

    /** A Resonator on the Large Turret Base with one Rail... with its capacitor full; without a target it does not fire. */
    private static TurretBaseBlockEntity resonator(GameTestHelper helper) {
        return RailgunUpgradeTests.gun(helper, BastionItems.ION_RESONATOR_TURRET.get());
    }

    private static StatSheet stats(TurretBaseBlockEntity turret) {
        return StatSheet.of(turret.inventory().weaponData(), turret.tier(), turret.inventory().modifierEffect());
    }

    /** At {@code target}, from {@code from} blocks west of it. */
    private static void shoot(GameTestHelper helper, TurretBaseBlockEntity turret, LivingEntity target, double from) {
        RailgunUpgradeTests.charge(turret);
        Vec3 east = new Vec3(1, 0, 0), middle = target.getBoundingBox().getCenter();
        BastionWeaponTypes.ION_RESONATOR.get().onFire(new FireContext(helper.getLevel(), turret, middle.subtract(east.scale(from)), east, target, stats(turret), new WeaponState(), 1, false, middle));
    }

    private static LivingEntity husk(GameTestHelper helper, double x, double z) {
        return LongshotUpgradeTests.husk(helper, x, z);
    }

    private static LivingEntity husk(GameTestHelper helper, double x, double z, float health) {
        LivingEntity husk = husk(helper, x, z);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        husk.setHealth(health);
        return husk;
    }

    private static DamageSource shot(GameTestHelper helper) {
        return BastionDamageTypes.turretShot(helper.getLevel());
    }

    private static List<LivingEntity> tie(GameTestHelper helper, IonWebs.Rule rule, LivingEntity... foes) {
        IonWebs.tie(helper.getLevel(), Arrays.asList(foes), rule, HUSKS);
        return Arrays.asList(foes);
    }

    // --- the shot -----------------------------------------------------------------------------------

    /** 28 to the first on the line, 16 to seven more within eight blocks, one of them behind a wall; not an eighth, the far one or the villager. */
    @GameTest(template = RANGE, batch = "resonatorTiesEight")
    public static void resonatorTiesEight(GameTestHelper helper) {
        Later later = new Later(helper);
        for (int y = 2; y <= 5; y++) for (int z = 1; z <= 5; z++) helper.setBlock(new BlockPos(12, y, z), Blocks.STONE);
        later.at(READY, () -> {
            TurretBaseBlockEntity turret = resonator(helper);
            LivingEntity main = husk(helper, 10, 6.5), walled = husk(helper, 14, 3.5);
            List<LivingEntity> around = new ArrayList<>(List.of(walled, husk(helper, 10, 11.5)));
            for (int i = 0; i < 6; i++) around.add(husk(helper, 9 + i % 3 * 1.2, i < 3 ? 8.5 : 4.6));
            LivingEntity far = husk(helper, 20.5, 6.5);
            LivingEntity villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(9, 2, 6.5));
            shoot(helper, turret, main, 3);
            helper.assertTrue(near(lost(main), 28) && IonWebs.tied(main), "the main target lost " + lost(main));
            List<LivingEntity> links = around.stream().filter(e -> near(lost(e), 16) && IonWebs.tied(e)).toList();
            helper.assertTrue(links.size() == 7 && links.contains(walled), links.size() + " linked, behind the wall: " + links.contains(walled));
            helper.assertTrue(around.stream().filter(e -> lost(e) == 0 && !IonWebs.tied(e)).count() == 1 && lost(far) == 0, "too many hit, the far one lost " + lost(far));
            helper.assertTrue(villager.getHealth() == villager.getMaxHealth() && !IonWebs.tied(villager), "the villager is in it");
            helper.succeed();
        });
    }

    /** User 12-25: from the one in front the web goes to the farthest back, left and right, not to those pressed against it. */
    @GameTest(template = RANGE, batch = "theWebIsCastWide")
    public static void theWebIsCastWide(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            TurretBaseBlockEntity turret = resonator(helper);
            LivingEntity front = husk(helper, 8, 6.5);
            List<LivingEntity> heap = new ArrayList<>();
            for (int i = 0; i < 8; i++) heap.add(husk(helper, 8.7 + i % 2 * 0.5, 5.6 + i / 2 * 0.6));
            LivingEntity back = husk(helper, 15, 6.5), left = husk(helper, 11, 2.5), right = husk(helper, 11, 10.5);
            shoot(helper, turret, front, 3);
            helper.assertTrue(IonWebs.tied(front) && IonWebs.tied(back) && IonWebs.tied(left) && IonWebs.tied(right),
                    "tied: front " + IonWebs.tied(front) + ", back " + IonWebs.tied(back) + ", left " + IonWebs.tied(left) + ", right " + IonWebs.tied(right));
            long pressed = heap.stream().filter(IonWebs::tied).count();
            helper.assertTrue(pressed == 4, pressed + " of the heap fill the other four places");
            helper.succeed();
        });
    }

    /** Review 12-25: those far above (or in a cave below) are farther off than the back of the crowd, but the crowd comes first. */
    @GameTest(template = RANGE, batch = "theWebStaysOnTheTargetsLevel")
    public static void theWebStaysOnTheTargetsLevel(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            TurretBaseBlockEntity turret = resonator(helper);
            LivingEntity front = husk(helper, 8, 6.5);
            List<LivingEntity> crowd = new ArrayList<>(), above = new ArrayList<>();
            for (int i = 0; i < 9; i++) crowd.add(husk(helper, 9 + i % 3 * 1.5, 5 + i / 3 * 1.5));
            for (int i = 0; i < 4; i++) {
                LivingEntity high = husk(helper, 7 + i * 1.3, 6.5);
                high.setNoGravity(true);
                high.setPos(high.position().add(0, 5.5, 0));
                above.add(high);
            }
            shoot(helper, turret, front, 3);
            helper.assertTrue(above.stream().noneMatch(IonWebs::tied), above.stream().filter(IonWebs::tied).count() + " of those above are tied");
            helper.assertTrue(crowd.stream().filter(IonWebs::tied).count() == 7, crowd.stream().filter(IonWebs::tied).count() + " of the crowd are tied");
            helper.succeed();
        });
    }

    /** Behind a wall nobody is a target, and the beam stops at it. */
    @GameTest(template = RANGE, batch = "resonatorMustSeeItsTarget")
    public static void resonatorMustSeeItsTarget(GameTestHelper helper) {
        Later later = new Later(helper);
        for (int y = 2; y <= 8; y++) for (int z = 1; z <= 11; z++) helper.setBlock(new BlockPos(9, y, z), Blocks.STONE);
        later.at(READY, () -> {
            TurretBaseBlockEntity turret = resonator(helper);
            LivingEntity husk = husk(helper, 12, 6.5);
            helper.assertTrue(BastionWeaponTypes.ION_RESONATOR.get().sight(turret, husk, stats(turret)) == null, "it sees through the wall");
            shoot(helper, turret, husk, 5);
            helper.assertTrue(lost(husk) == 0 && !IonWebs.tied(husk), "the beam went through");
            helper.succeed();
        });
    }

    /** By itself, in any direction though it never turns: 12,000 FE a shot, 100 ticks apart. */
    @GameTest(template = RANGE, timeoutTicks = 300, batch = "resonatorCycleAndCost")
    public static void resonatorCycleAndCost(GameTestHelper helper) {
        Later later = new Later(helper);
        LivingEntity husk = husk(helper, 9, 9);
        TurretBaseBlockEntity turret = resonator(helper);
        int full = turret.energy();
        List<Long> at = new ArrayList<>();
        int[] energy = {full};
        float[] first = {0};
        later.each(() -> {
            if (turret.energy() < energy[0]) {
                at.add(helper.getTick());
                if (at.size() == 1) first[0] = lost(husk);
            }
            energy[0] = turret.energy();
        });
        later.at(240, () -> {
            helper.assertTrue(at.size() >= 2 && Math.abs(at.get(1) - at.get(0) - 100) <= 3, "shots at " + at + ", state " + turret.state());
            helper.assertTrue(turret.energy() == full - 12000 * at.size(), "FE left " + turret.energy() + " of " + full);
            helper.assertTrue(near(first[0], 28), "the first shot took " + first[0]);
            helper.succeed();
        });
    }

    // --- what the web shares --------------------------------------------------------------------------

    /** 10 to one is 4 to each other one, through their armor, once; the one struck gets nothing back. */
    @GameTest(template = RANGE, batch = "tiedFoesShareForty")
    public static void tiedFoesShareForty(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            LivingEntity a = husk(helper, 8, 4), b = husk(helper, 12, 4), c = husk(helper, 10, 8), other = husk(helper, 18, 8);
            b.getAttribute(Attributes.ARMOR).setBaseValue(20);
            tie(helper, QUIET, a, b, c);
            Hitscan.damage(a, shot(helper), 10);
            later.at(READY + 6, () -> {
                helper.assertTrue(near(lost(a), 10), "the one struck lost " + lost(a));
                helper.assertTrue(near(lost(b), 4) && near(lost(c), 4), "the others lost " + lost(b) + ", " + lost(c));
                helper.assertTrue(lost(other) == 0, "someone outside the web lost " + lost(other));
                helper.succeed();
            });
        });
    }

    /** One blast that hits everyone in the web adds nothing; one that hits two of three gives the third 40 % of the harder hit. Pellets on one foe add up. */
    @GameTest(template = RANGE, batch = "aBlastDoesNotMultiply")
    public static void aBlastDoesNotMultiply(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            LivingEntity a = husk(helper, 8, 4), b = husk(helper, 12, 4), c = husk(helper, 10, 8);
            List<LivingEntity> web = tie(helper, QUIET, a, b, c);
            DamageSource all = shot(helper), two = shot(helper), pellets = shot(helper);
            web.forEach(e -> Hitscan.damage(e, all, 10));
            later.at(READY + 5, () -> {
                for (LivingEntity e : web) helper.assertTrue(near(lost(e), 10), "a blast over all of them took " + lost(e));
                Hitscan.damage(a, two, 10);
                Hitscan.damage(b, two, 20);
            });
            later.at(READY + 10, () -> {
                helper.assertTrue(near(lost(a), 20) && near(lost(b), 30) && near(lost(c), 18), "a blast over two: " + lost(a) + ", " + lost(b) + ", " + lost(c));
                Hitscan.damage(a, pellets, 5);
                Hitscan.damage(a, pellets, 5);
            });
            later.at(READY + 15, () -> {
                helper.assertTrue(near(lost(b), 34) && near(lost(c), 22), "two pellets of 5: " + lost(b) + ", " + lost(c));
                helper.succeed();
            });
        });
    }

    /** A sword's sweep makes a new DamageSource for every mob it meets: still one blow, those it hit get no share of each other's. */
    @GameTest(template = RANGE, batch = "aSweepIsOneBlow")
    public static void aSweepIsOneBlow(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            LivingEntity a = husk(helper, 8, 4), b = husk(helper, 12, 4), c = husk(helper, 10, 8);
            tie(helper, QUIET, a, b, c);
            var player = helper.makeMockPlayer();
            a.hurt(helper.getLevel().damageSources().playerAttack(player), 10);
            b.hurt(helper.getLevel().damageSources().playerAttack(player), 5);
            later.at(READY + 5, () -> {
                helper.assertTrue(near(lost(a), 10) && near(lost(b), 5) && near(lost(c), 4), "a sweep of 10 and 5 took " + lost(a) + ", " + lost(b) + ", " + lost(c));
                helper.succeed();
            });
        });
    }

    /** What burns on by itself burns on each alone: eight tied mobs set alight together would burn almost four times as fast. */
    @GameTest(template = RANGE, batch = "burnsAreNotShared")
    public static void burnsAreNotShared(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            LivingEntity a = husk(helper, 8, 4), b = husk(helper, 12, 4);
            tie(helper, QUIET, a, b);
            Hitscan.damage(a, BastionDamageTypes.of(helper.getLevel(), BastionDamageTypes.TURRET_BURN), 3);
            Hitscan.damage(a, BastionDamageTypes.of(helper.getLevel(), BastionDamageTypes.TURRET_SEAR), 3);
            Hitscan.damage(a, helper.getLevel().damageSources().onFire(), 1);
            later.at(READY + 5, () -> {
                helper.assertTrue(near(lost(a), 7) && lost(b) == 0, "burning took " + lost(a) + " and of the other " + lost(b));
                helper.succeed();
            });
        });
    }

    /** One that is no target any more (tamed, trusted, its category switched off) takes no share. */
    @GameTest(template = RANGE, batch = "aFormerFoeTakesNoShare")
    public static void aFormerFoeTakesNoShare(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            LivingEntity a = husk(helper, 8, 4), b = husk(helper, 12, 4), friend = husk(helper, 10, 8);
            boolean[] trusted = {false};
            IonWebs.tie(helper.getLevel(), List.of(a, b, friend), QUIET, e -> e instanceof Husk && !(trusted[0] && e == friend));
            trusted[0] = true;
            Hitscan.damage(a, shot(helper), 10);
            later.at(READY + 5, () -> {
                helper.assertTrue(near(lost(b), 4) && lost(friend) == 0, "shares " + lost(b) + ", " + lost(friend));
                helper.succeed();
            });
        });
    }

    /** The void and /kill take one alone. */
    @GameTest(template = RANGE, batch = "voidDamageIsNotShared")
    public static void voidDamageIsNotShared(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            LivingEntity a = husk(helper, 8, 4), b = husk(helper, 12, 4);
            tie(helper, QUIET, a, b);
            a.hurt(helper.getLevel().damageSources().fellOutOfWorld(), 10);
            later.at(READY + 5, () -> {
                helper.assertTrue(near(lost(a), 10) && lost(b) == 0, "lost " + lost(a) + ", " + lost(b));
                helper.succeed();
            });
        });
    }

    /** A player's blow is shared, and the next one on someone who has just taken a share lands in full (no hurt cooldown from it). */
    @GameTest(template = RANGE, batch = "playersBlowStillLandsOnTiedFoes")
    public static void playersBlowStillLandsOnTiedFoes(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            LivingEntity a = husk(helper, 8, 4), b = husk(helper, 12, 4);
            var player = helper.getLevel().damageSources().playerAttack(helper.makeMockPlayer());
            tie(helper, QUIET, a, b);
            a.hurt(player, 10);
            later.at(READY + 3, () -> {
                helper.assertTrue(near(lost(b), 4), "its share was " + lost(b));
                b.hurt(helper.getLevel().damageSources().playerAttack(helper.makeMockPlayer()), 10);
                helper.assertTrue(near(lost(b), 14), "the blow after it left " + lost(b));
                helper.succeed();
            });
        });
    }

    /** Half as fast while tied, as before afterwards; so for those let go because they left the world's sight. */
    @GameTest(template = RANGE, timeoutTicks = 160, batch = "tiedFoesAreSlowed")
    public static void tiedFoesAreSlowed(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            LivingEntity a = husk(helper, 8, 4), b = husk(helper, 12, 4), gone = husk(helper, 10, 8);
            double before = a.getAttributeValue(Attributes.MOVEMENT_SPEED);
            tie(helper, QUIET, a, b, gone);
            helper.assertTrue(near(a.getAttributeValue(Attributes.MOVEMENT_SPEED), before / 2), "speed " + a.getAttributeValue(Attributes.MOVEMENT_SPEED) + " of " + before);
            gone.discard();
            later.at(READY + 4, () -> helper.assertTrue(!IonWebs.tied(gone) && near(gone.getAttributeValue(Attributes.MOVEMENT_SPEED), before), "one that is gone is still tied"));
            later.at(READY + 70, () -> helper.assertTrue(IonWebs.tied(a) && a.getAttributeValue(Attributes.MOVEMENT_SPEED) < before * 0.6, "it let go early"));
            later.at(READY + 100, () -> {
                helper.assertTrue(!IonWebs.tied(a) && !IonWebs.tied(b) && Math.abs(a.getAttributeValue(Attributes.MOVEMENT_SPEED) - before) < 1e-6, "still tied or slow after the web: "
                        + a.getAttributeValue(Attributes.MOVEMENT_SPEED));
                helper.succeed();
            });
        });
    }

    /** One that teleports away (an Enderman does when it is hurt) is let go: no blast, no slowing, no web stretched after it. The rest stay tied. */
    @GameTest(template = RANGE, batch = "aTeleportedOneIsLetGo")
    public static void aTeleportedOneIsLetGo(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            LivingEntity gone = husk(helper, 8, 4), b = husk(helper, 10, 4), c = husk(helper, 9, 7), between = husk(helper, 14, 5);
            double before = gone.getAttributeValue(Attributes.MOVEMENT_SPEED);
            tie(helper, new IonWebs.Rule(80, 0.4f, 0.5f, 4, 10, 0.75, 12, 2.5, 20, 3, 0x8099FF), gone, b, c);
            later.at(READY + 3, () -> gone.teleportTo(gone.getX() + 12, gone.getY(), gone.getZ() + 4));
            later.at(READY + 25, () -> {
                helper.assertTrue(!IonWebs.tied(gone) && IonWebs.tied(b) && IonWebs.tied(c), "tied: " + IonWebs.tied(gone) + ", " + IonWebs.tied(b) + ", " + IonWebs.tied(c));
                helper.assertTrue(lost(gone) == 0 && lost(between) == 0, "it lost " + lost(gone) + ", one on its way " + lost(between));
                helper.assertTrue(Math.abs(gone.getAttributeValue(Attributes.MOVEMENT_SPEED) - before) < 1e-6, "it is still slow");
                helper.succeed();
            });
        });
    }

    // --- the zone -------------------------------------------------------------------------------------

    /** A foe between three tied ones takes 4 every half second and is slowed, one beside a thread too; one outside, the cow inside and the tied ones take nothing. */
    @GameTest(template = RANGE, batch = "webZoneHurtsPassersBy")
    public static void webZoneHurtsPassersBy(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            LivingEntity a = husk(helper, 8, 3), b = husk(helper, 14, 3), c = husk(helper, 11, 9);
            LivingEntity inside = husk(helper, 11, 5), outside = husk(helper, 7, 8);
            LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(11, 2, 6.5));
            double before = inside.getAttributeValue(Attributes.MOVEMENT_SPEED);
            tie(helper, new IonWebs.Rule(80, 0.4f, 0.5f, 4, 10, 0.75, 0, 2.5, 0, 3, 0x8099FF), a, b, c);
            later.at(READY + 25, () -> {
                helper.assertTrue(near(lost(inside), 8), "two pulses took " + lost(inside));
                helper.assertTrue(inside.getAttributeValue(Attributes.MOVEMENT_SPEED) < before * 0.6, "it is not slowed");
                helper.assertTrue(lost(outside) == 0 && lost(cow) == 0 && lost(a) == 0, "outside " + lost(outside) + ", cow " + lost(cow) + ", tied " + lost(a));
                helper.succeed();
            });
        });
    }

    /** The shape by itself: the middle and the threads count, a point past an edge or three blocks overhead does not; one node is a point, two a line. */
    @GameTest(template = RANGE, batch = "webShape")
    public static void webShape(GameTestHelper helper) {
        List<Vec3> nodes = List.of(new Vec3(0, 0, 0), new Vec3(8, 0, 0), new Vec3(4, 1, 6));
        helper.assertTrue(IonWebs.inside(new Vec3(4, 0, 2), nodes, 0.5) && IonWebs.inside(new Vec3(4, 0, -0.4), nodes, 0.5), "the middle or a thread is out");
        helper.assertTrue(!IonWebs.inside(new Vec3(4, 0, -0.6), nodes, 0.5) && !IonWebs.inside(new Vec3(8, 0, 4), nodes, 0.5), "past an edge is in");
        helper.assertTrue(!IonWebs.inside(new Vec3(4, 4, 2), nodes, 0.5) && IonWebs.inside(new Vec3(4, 2.5, 2), nodes, 0.5), "its height is wrong");
        helper.assertTrue(IonWebs.inside(new Vec3(4, 0, 0.3), nodes.subList(0, 2), 0.5) && !IonWebs.inside(new Vec3(4, 0, 2), nodes.subList(0, 2), 0.5), "two nodes are no line");
        helper.assertTrue(IonWebs.inside(new Vec3(6.2, 0.5, 3.1), nodes, 0.5), "beside the string along the edge is out"); // 0.25 blocks past the edge from the second to the third
        List<Vec3> steep = List.of(new Vec3(0, 0, 0), new Vec3(6, 8, 0));
        helper.assertTrue(!IonWebs.inside(new Vec3(6, 0, 0), steep, 0.5) && IonWebs.inside(new Vec3(3, 3, 0), steep, 0.5), "a thread that climbs counts at its end's height");
        helper.assertTrue(IonWebs.inside(new Vec3(0.3, 0, 0), nodes.subList(0, 1), 0.5) && !IonWebs.inside(new Vec3(2, 0, 0), nodes.subList(0, 1), 0.5), "one node is no point");
        helper.succeed();
    }

    /** Without damage in the config the zone still slows and a blast still stuns. */
    @GameTest(template = RANGE, batch = "aHarmlessWebStillHolds")
    public static void aHarmlessWebStillHolds(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            LivingEntity a = husk(helper, 8, 3), b = husk(helper, 14, 3), dying = husk(helper, 11, 9, 5), inside = husk(helper, 11, 5), beside = husk(helper, 11, 10.5);
            double before = inside.getAttributeValue(Attributes.MOVEMENT_SPEED);
            tie(helper, new IonWebs.Rule(80, 0, 0.5f, 0, 10, 0.75, 0, 2.5, 20, 3, 0x8099FF), a, b, dying);
            later.at(READY + 13, () -> {
                helper.assertTrue(lost(inside) == 0 && inside.getAttributeValue(Attributes.MOVEMENT_SPEED) < before * 0.6, "the one inside is not slowed");
                Hitscan.damage(dying, shot(helper), 50);
            });
            later.at(READY + 17, () -> {
                helper.assertTrue(TurretStun.isStunned(beside) && lost(beside) == 0, "beside the blast: stunned " + TurretStun.isStunned(beside) + ", lost " + lost(beside));
                helper.succeed();
            });
        });
    }

    // --- the blasts ----------------------------------------------------------------------------------

    private static final IonWebs.Rule BLASTS = new IonWebs.Rule(40, 0, 0.5f, 0, 10, 0.75, 12, 2.5, 20, 3, 0x8099FF);

    /** One that dies blows up: 12 and a stun to whoever stands within 2.5 blocks, tied or not. The rest stay tied. */
    @GameTest(template = RANGE, batch = "aDeadOneBlowsUpAlone")
    public static void aDeadOneBlowsUpAlone(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            LivingEntity dying = husk(helper, 8, 4, 5), b = husk(helper, 14, 4), c = husk(helper, 14, 9), beside = husk(helper, 9.5, 4), away = husk(helper, 8, 9);
            LivingEntity villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(8, 2, 5.5));
            tie(helper, BLASTS, dying, b, c);
            Hitscan.damage(dying, shot(helper), 50);
            later.at(READY + 4, () -> {
                helper.assertTrue(near(lost(beside), 12) && TurretStun.isStunned(beside), "beside it: lost " + lost(beside) + ", stunned " + TurretStun.isStunned(beside));
                helper.assertTrue(lost(away) == 0 && villager.getHealth() == villager.getMaxHealth(), "too far or a friend: " + lost(away) + ", " + villager.getHealth());
                helper.assertTrue(IonWebs.tied(b) && IonWebs.tied(c) && lost(b) == 0 && lost(c) == 0, "the others blew up with it");
                helper.succeed();
            });
        });
    }

    /** When the time is up the rest blow up in a row, the main target first, each once, itself included; a boss is not stunned. */
    @GameTest(template = RANGE, timeoutTicks = 120, batch = "theRestBlowUpInARow")
    public static void theRestBlowUpInARow(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            LivingEntity a = husk(helper, 6, 4), b = husk(helper, 12, 4), c = husk(helper, 18, 4);
            tie(helper, BLASTS, a, b, c);
            long[] at = new long[3];
            List<LivingEntity> web = List.of(a, b, c);
            later.each(() -> {
                for (int i = 0; i < 3; i++) if (at[i] == 0 && lost(web.get(i)) > 0) at[i] = helper.getTick();
            });
            later.at(READY + 38, () -> helper.assertTrue(lost(a) == 0, "it blew up early"));
            later.at(READY + 60, () -> {
                for (LivingEntity e : web) helper.assertTrue(near(lost(e), 12) && !IonWebs.tied(e), "lost " + lost(e) + ", tied " + IonWebs.tied(e));
                helper.assertTrue(at[1] - at[0] == 3 && at[2] - at[1] == 3, "they went at " + Arrays.toString(at));
                helper.succeed();
            });
        });
    }

    /** Twenty weak ones in a heap, two webs: shares, blasts and deaths set each other off, and nothing breaks. */
    @GameTest(template = RANGE, batch = "aHeapOfDyingFoes")
    public static void aHeapOfDyingFoes(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            List<LivingEntity> heap = new ArrayList<>();
            for (int i = 0; i < 20; i++) heap.add(husk(helper, 8 + i % 5, 4 + i / 5, 14));
            IonWebs.Rule rule = new IonWebs.Rule(80, 0.4f, 0.5f, 4, 10, 0.75, 12, 2.5, 20, 3, 0x8099FF);
            IonWebs.tie(helper.getLevel(), heap.subList(0, 8), rule, HUSKS);
            IonWebs.tie(helper.getLevel(), heap.subList(6, 16), rule, HUSKS); // two of them are taken: they stay in the first
            Hitscan.damage(heap.get(0), shot(helper), 40);
            later.at(READY + 40, () -> {
                helper.assertTrue(heap.stream().noneMatch(LivingEntity::isAlive), "alive: " + heap.stream().filter(LivingEntity::isAlive).count());
                helper.assertTrue(heap.stream().noneMatch(IonWebs::tied), "a dead one is still tied");
                helper.succeed();
            });
        });
    }

    /** A Wither blown up with the web is hurt but not stunned. */
    @GameTest(template = RANGE, batch = "resonanceDoesNotStunABoss")
    public static void resonanceDoesNotStunABoss(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            var wither = helper.spawnWithNoFreeWill(EntityType.WITHER, new Vec3(11, 2, 6));
            LivingEntity dying = husk(helper, 11, 7.5, 5);
            IonWebs.tie(helper.getLevel(), List.of(dying, wither), BLASTS, e -> e instanceof Husk || e == wither);
            Hitscan.damage(dying, shot(helper), 50);
            later.at(READY + 4, () -> {
                boolean stunned = TurretStun.isStunned(wither);
                float lost = lost(wither);
                wither.discard();
                helper.assertTrue(lost > 5 && !stunned, "the Wither lost " + lost + ", stunned " + stunned);
                helper.succeed();
            });
        });
    }

    // --- who is tied ----------------------------------------------------------------------------------

    /** One web a foe: another shot at a tied one hurts it and ties those that are free; the turret looks for free ones first. */
    @GameTest(template = RANGE, batch = "oneWebPerFoe")
    public static void oneWebPerFoe(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            TurretBaseBlockEntity turret = resonator(helper);
            LivingEntity a = husk(helper, 10, 6.5), b = husk(helper, 12, 6.5), free = husk(helper, 14, 9);
            tie(helper, QUIET, a, b);
            var type = BastionWeaponTypes.ION_RESONATOR.get();
            helper.assertTrue(type.rank(turret, List.of(a, b, free), stats(turret)).get(0) == free, "it takes a tied one first");
            helper.assertTrue(IonWebs.tie(helper.getLevel(), List.of(a, b), QUIET, HUSKS) == 0, "a second web took them");
            shoot(helper, turret, a, 3);
            helper.assertTrue(near(lost(a), 28) && near(lost(b), 16) && near(lost(free), 16) && IonWebs.tied(free), "lost " + lost(a) + ", " + lost(b) + ", " + lost(free));
            helper.succeed();
        });
    }

    /** Under Overwatch a player chooses whom the beam hits, never whom it jumps on to: friends beside the target are left alone, behind walls too. */
    @GameTest(template = RANGE, timeoutTicks = 160, batch = "resonatorSparesFriendsUnderOverwatch")
    public static void resonatorSparesFriendsUnderOverwatch(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            TurretBaseBlockEntity turret = resonator(helper);
            LivingEntity main = husk(helper, 10, 6.5), other = husk(helper, 14, 6.5), third = husk(helper, 12, 10);
            LivingEntity beside = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(10, 2, 8)), inside = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(12, 2, 7.5));
            turret.setManual(new ManualControl(java.util.UUID.randomUUID(), "Tester"));
            shoot(helper, turret, main, 3);
            turret.setManual(null);
            helper.assertTrue(IonWebs.tied(main) && IonWebs.tied(other) && IonWebs.tied(third), "the foes are not tied");
            helper.assertTrue(!IonWebs.tied(beside) && !IonWebs.tied(inside), "a friend is tied");
            later.at(READY + 110, () -> {
                helper.assertTrue(lost(main) > 28, "no blast");
                helper.assertTrue(lost(beside) == 0 && lost(inside) == 0, "the villager lost " + lost(beside) + ", the cow " + lost(inside));
                helper.succeed();
            });
        });
    }

    /** A turret whose target another web has taken turns to one that is free. */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "resonatorLeavesATiedTarget")
    public static void resonatorLeavesATiedTarget(GameTestHelper helper) {
        Later later = new Later(helper);
        LivingEntity near = husk(helper, 7, 8.5), free = husk(helper, 21, 6.5);
        TurretBaseBlockEntity turret = resonator(helper);
        long[] tiedAt = {-1};
        later.each(() -> {
            if (tiedAt[0] < 0 && turret.target() == near) {
                tie(helper, QUIET, near);
                tiedAt[0] = helper.getTick();
            }
            if (tiedAt[0] >= 0 && helper.getTick() == tiedAt[0] + 10) {
                helper.assertTrue(turret.target() == free, "its target is " + (turret.target() == near ? "still the tied one" : String.valueOf(turret.target())));
                helper.succeed();
            }
        });
    }

    /** The turret is taken away while its web hangs: the web runs its course. */
    @GameTest(template = RANGE, timeoutTicks = 160, batch = "webOutlivesItsTurret")
    public static void webOutlivesItsTurret(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            TurretBaseBlockEntity turret = resonator(helper);
            LivingEntity a = husk(helper, 10, 6.5), b = husk(helper, 14, 6.5);
            shoot(helper, turret, a, 3);
            turret.inventory().setStackInSlot(TurretInventory.WEAPON, net.minecraft.world.item.ItemStack.EMPTY);
            helper.getLevel().removeBlock(turret.getBlockPos(), false);
            later.at(READY + 100, () -> {
                helper.assertTrue(near(lost(a), 40) && near(lost(b), 28), "with their blasts they lost " + lost(a) + ", " + lost(b));
                helper.assertTrue(!IonWebs.tied(a) && !IonWebs.tied(b), "still tied");
                helper.succeed();
            });
        });
    }

    @GameTest(template = RANGE, batch = "ionWebPacketsRoundTrip")
    public static void ionWebPacketsRoundTrip(GameTestHelper helper) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        new IonWebEvent(3, new int[]{7, 8, 900}, 80, 0x8099FF).encode(buf);
        IonWebEvent web = IonWebEvent.decode(buf);
        helper.assertTrue(web.web() == 3 && Arrays.equals(web.members(), new int[]{7, 8, 900}) && web.ticks() == 80 && web.color() == 0x8099FF && !buf.isReadable(), "IonWebEvent changed: " + web);
        ResonanceBurst burst = new ResonanceBurst(3, 900, new Vec3(1, 2.5, -3), 2.5f, 0x8099FF);
        burst.encode(buf);
        helper.assertTrue(burst.equals(ResonanceBurst.decode(buf)) && !buf.isReadable(), "ResonanceBurst changed on the way");
        helper.succeed();
    }
}