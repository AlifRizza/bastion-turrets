package dev.bastion.gametest;

import com.mojang.authlib.GameProfile;
import dev.bastion.Bastion;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** The Repulsors' deflector (spec 2026-12-24, 3.2): enemy projectiles go back to whoever shot them, nobody else's do. */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class DeflectorTests {
    private static final String YARD = "yard";
    /** Lowest corner of the dome's 2x2 base; its middle is at (15, 3, 15). It deflects within 9 blocks. */
    private static final BlockPos DOME = new BlockPos(14, 2, 14);
    private static final Vec3 MIDDLE = new Vec3(15, 3, 15);
    /** Where the shooter stands: 12.5 blocks out, so the dome never pushes it. */
    private static final BlockPos SHOOTER = new BlockPos(2, 2, 15);
    private static final int FULL = 40000, COST = 200;

    private static TurretBaseBlockEntity dome(GameTestHelper helper, BlockPos pos, boolean charged) {
        LargeTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(pos), BastionBlocks.LARGE_TURRET_BASE.get());
        TurretBaseBlockEntity base = (TurretBaseBlockEntity) helper.getBlockEntity(pos);
        base.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.REPULSOR_DOME_TURRET.get()));
        if (charged) {
            IEnergyStorage energy = base.getCapability(ForgeCapabilities.ENERGY, Direction.UP).orElseThrow(IllegalStateException::new);
            while (energy.receiveEnergy(Integer.MAX_VALUE, false) > 0) ;
        }
        return base;
    }

    private static LivingEntity husk(GameTestHelper helper, BlockPos at) {
        return helper.spawnWithNoFreeWill(EntityType.HUSK, at);
    }

    private static <P extends Projectile> P launch(GameTestHelper helper, P projectile, Vec3 from, Vec3 to, double speed) {
        projectile.setPos(helper.absoluteVec(from));
        projectile.setDeltaMovement(to.subtract(from).normalize().scale(speed));
        helper.getLevel().addFreshEntity(projectile);
        return projectile;
    }

    private static Arrow arrow(GameTestHelper helper, @Nullable LivingEntity owner, Vec3 from, Vec3 to, double speed) {
        Arrow arrow = new Arrow(EntityType.ARROW, helper.getLevel());
        if (owner != null) arrow.setOwner(owner);
        return launch(helper, arrow, from, to, speed);
    }

    private static double fromMiddle(GameTestHelper helper, Projectile projectile) {
        return projectile.position().distanceTo(helper.absoluteVec(MIDDLE));
    }

    /** A husk's arrow from 12 blocks out never gets near the dome: it flies back and hurts the husk. 200 FE. */
    @GameTest(template = YARD, timeoutTicks = 100, batch = "domeSendsAnArrowBack")
    public static void domeSendsAnArrowBack(GameTestHelper helper) {
        TurretBaseBlockEntity turret = dome(helper, DOME, true);
        LivingEntity husk = husk(helper, SHOOTER);
        Arrow[] arrow = new Arrow[1];
        helper.runAtTickTime(20, () -> arrow[0] = arrow(helper, husk, new Vec3(3.5, 3.6, 15.5), new Vec3(15, 4, 15), 1.6));
        helper.onEachTick(() -> helper.assertTrue(arrow[0] == null || arrow[0].isRemoved() || fromMiddle(helper, arrow[0]) > 7,
                "the arrow came within 7 blocks of the dome"));
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "the husk was not hit by its own arrow");
            helper.assertTrue(turret.energy() == FULL - COST, "one deflection should cost 200 FE, capacitor at " + turret.energy());
        });
    }

    /** The way back is aimed: a shooter 12 blocks off to the side is hit too, though the arrow came from elsewhere. */
    @GameTest(template = YARD, timeoutTicks = 100, batch = "deflectorAimsAtTheShooter")
    public static void deflectorAimsAtTheShooter(GameTestHelper helper) {
        dome(helper, DOME, true);
        LivingEntity husk = husk(helper, new BlockPos(3, 2, 24));
        helper.runAtTickTime(20, () -> arrow(helper, husk, new Vec3(4, 4, 10), new Vec3(15, 4, 15), 1.6));
        helper.succeedWhen(() -> helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "the deflected arrow missed its shooter"));
    }

    /** Ten blocks a tick (a gun's bullet) would jump the whole field between two ticks: its path is checked, not its place. */
    @GameTest(template = YARD, timeoutTicks = 60, batch = "deflectorCatchesAFastRound")
    public static void deflectorCatchesAFastRound(GameTestHelper helper) {
        TurretBaseBlockEntity turret = dome(helper, DOME, true);
        LivingEntity husk = husk(helper, new BlockPos(2, 2, 22));
        Arrow[] shot = new Arrow[2];
        helper.runAtTickTime(20, () -> {
            shot[0] = arrow(helper, husk, new Vec3(3, 4.5, 15), new Vec3(15, 4.5, 15), 10);
            shot[1] = arrow(helper, husk, new Vec3(11, 5, 15), new Vec3(15, 5, 15), 1); // let loose inside the field
        });
        helper.onEachTick(() -> helper.assertTrue(shot[0] == null || shot[0].isRemoved() || fromMiddle(helper, shot[0]) > 8.5, "the fast round got in"));
        helper.runAtTickTime(22, () -> {
            helper.assertTrue(turret.energy() == FULL - 2 * COST, "both should be deflected at once, capacitor at " + turret.energy());
            helper.assertTrue(shot[1].getDeltaMovement().x < 0, "the arrow from inside flies on: " + shot[1].getDeltaMovement());
            helper.succeed();
        });
    }

    /** With players switched on as targets: the owner's arrow, a trusted player's and one nobody shot (a dispenser's) fly over the dome as if it were not there, a stranger's does not. */
    @GameTest(template = YARD, timeoutTicks = 60, batch = "deflectorLeavesFriendlyShotsAlone")
    public static void deflectorLeavesFriendlyShotsAlone(GameTestHelper helper) {
        TurretBaseBlockEntity turret = dome(helper, DOME, true);
        UUID id = UUID.randomUUID();
        FakePlayer owner = FakePlayerFactory.get(helper.getLevel(), new GameProfile(id, "deflector_owner"));
        turret.setOwner(id);
        var filter = turret.filter().copy();
        filter.setCategory(dev.bastion.turret.targeting.TargetFilter.Category.PLAYERS, true);
        filter.trusted.add("deflector_friend");
        turret.setFilter(filter);
        FakePlayer friend = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "deflector_friend"));
        FakePlayer stranger = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "deflector_foe"));
        List<Arrow> arrows = new ArrayList<>();
        Arrow[] foe = new Arrow[1];
        helper.runAtTickTime(20, () -> {
            arrows.add(arrow(helper, owner, new Vec3(3, 6, 13), new Vec3(27, 7, 13), 1.6));
            arrows.add(arrow(helper, null, new Vec3(3, 6, 17), new Vec3(27, 7, 17), 1.6));
            arrows.add(arrow(helper, friend, new Vec3(3, 6, 15), new Vec3(27, 7, 15), 1.6));
            foe[0] = arrow(helper, stranger, new Vec3(3, 6, 11), new Vec3(27, 7, 11), 1.6);
        });
        helper.runAtTickTime(30, () -> {
            for (Arrow arrow : arrows) helper.assertTrue(arrow.getDeltaMovement().x > 1, "a friendly arrow was turned: " + arrow.getDeltaMovement());
            helper.assertTrue(foe[0].getDeltaMovement().x < 0, "a stranger's arrow flew on");
            helper.assertTrue(turret.energy() == FULL - COST, "paid for one arrow: " + turret.energy());
            helper.succeed();
        });
    }

    /** A villager stands right in the way back: the arrow passes it and hits the husk behind. */
    @GameTest(template = YARD, timeoutTicks = 100, batch = "deflectedArrowSparesAVillager")
    public static void deflectedArrowSparesAVillager(GameTestHelper helper) {
        dome(helper, DOME, true);
        LivingEntity husk = husk(helper, SHOOTER), villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(4, 2, 15));
        helper.runAtTickTime(20, () -> arrow(helper, husk, new Vec3(5.6, 3.4, 15.5), new Vec3(15, 3.6, 15.5), 1.6));
        helper.succeedWhen(() -> {
            helper.assertTrue(villager.getHealth() == villager.getMaxHealth(), "the villager was hurt");
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "the arrow did not pass the villager");
        });
    }

    /** Under Overwatch the turret's own filter still decides whom the arrow may hurt: the villager in its way is safe (a steered shot would hit it). */
    @GameTest(template = "range", timeoutTicks = 80, batch = "steeredDeflectorSparesAVillager")
    public static void steeredDeflectorSparesAVillager(GameTestHelper helper) {
        TurretBaseBlockEntity turret = small(helper, new BlockPos(18, 2, 6), BastionItems.REPULSOR_TURRET_MK2.get());
        turret.setManual(new dev.bastion.turret.ManualControl(UUID.randomUUID(), "Tester"));
        LivingEntity husk = husk(helper, new BlockPos(5, 2, 6)), villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(8, 2, 6));
        helper.runAtTickTime(20, () -> arrow(helper, husk, new Vec3(11, 3.3, 6.5), new Vec3(18.5, 3.3, 6.5), 1.6));
        helper.runAtTickTime(50, () -> {
            helper.assertTrue(villager.getHealth() == villager.getMaxHealth() && husk.getHealth() < husk.getMaxHealth(),
                    "villager " + villager.getHealth() + ", husk " + husk.getHealth());
            turret.setManual(null);
            helper.succeed();
        });
    }

    /** A villager with his back to a wall: the arrow passes him and stops in the wall, not beyond it. */
    @GameTest(template = YARD, timeoutTicks = 80, batch = "deflectedArrowStopsAtTheWallBehindAFriend")
    public static void deflectedArrowStopsAtTheWallBehindAFriend(GameTestHelper helper) {
        dome(helper, DOME, true);
        for (int y = 2; y <= 5; y++) for (int z = 14; z <= 16; z++) helper.setBlock(new BlockPos(3, y, z), Blocks.OAK_PLANKS);
        LivingEntity husk = husk(helper, new BlockPos(2, 2, 15)), villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(4, 2, 15));
        Arrow[] arrow = new Arrow[1];
        // Fast enough that one step from the field's edge (x 6) ends beyond the wall.
        helper.runAtTickTime(20, () -> arrow[0] = arrow(helper, husk, new Vec3(5.6, 3.4, 15.5), new Vec3(15, 3.5, 15.5), 3.6));
        helper.runAtTickTime(45, () -> {
            double x = helper.relativeVec(arrow[0].position()).x;
            helper.assertTrue(!arrow[0].isRemoved() && x > 3.8 && x < 4.3, "the arrow ended at x " + x + ", removed " + arrow[0].isRemoved());
            helper.assertTrue(husk.getHealth() == husk.getMaxHealth() && villager.getHealth() == villager.getMaxHealth(), "somebody was hurt");
            helper.succeed();
        });
    }

    /** A mob shooting from inside the field is hit as well: its arrow is let loose within its own body. */
    @GameTest(template = YARD, timeoutTicks = 60, batch = "deflectorHitsAShooterInsideTheField")
    public static void deflectorHitsAShooterInsideTheField(GameTestHelper helper) {
        dome(helper, DOME, true);
        LivingEntity[] husk = new LivingEntity[1];
        helper.runAtTickTime(20, () -> {
            husk[0] = husk(helper, new BlockPos(8, 2, 15));
            arrow(helper, husk[0], new Vec3(8.5, 3.52, 15.5), new Vec3(3, 3.5, 15.5), 1.6);
        });
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(husk[0].getHealth() < husk[0].getMaxHealth(), "the arrow missed the one who shot it");
            helper.succeed();
        });
    }

    /** A returned splash potion slows the husk who threw it, not the villager beside him; a lingering one and dragon's breath are destroyed. */
    @GameTest(template = YARD, timeoutTicks = 80, batch = "deflectedPotionSparesAVillager")
    public static void deflectedPotionSparesAVillager(GameTestHelper helper) {
        dome(helper, DOME, true);
        LivingEntity husk = husk(helper, SHOOTER), villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(2, 2, 16));
        Projectile[] shot = new Projectile[3];
        helper.runAtTickTime(20, () -> {
            for (int i = 0; i < 2; i++) {
                var potion = new net.minecraft.world.entity.projectile.ThrownPotion(helper.getLevel(), husk);
                potion.setItem(net.minecraft.world.item.alchemy.PotionUtils.setPotion(new ItemStack(i == 0 ? net.minecraft.world.item.Items.SPLASH_POTION
                        : net.minecraft.world.item.Items.LINGERING_POTION), net.minecraft.world.item.alchemy.Potions.SLOWNESS));
                shot[i] = launch(helper, potion, new Vec3(5.6, 3.6, 15.5 + 3 * i), new Vec3(15, 4, 15.5), 1);
            }
            shot[2] = launch(helper, new net.minecraft.world.entity.projectile.DragonFireball(helper.getLevel(), husk, 1, 0, 0), new Vec3(8, 6, 12), new Vec3(15, 6, 12), 0.5);
        });
        helper.runAtTickTime(24, () -> helper.assertTrue(shot[1].isRemoved() && shot[2].isRemoved(), "a cloud maker flies on"));
        helper.runAtTickTime(55, () -> {
            var slow = net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN;
            helper.assertTrue(husk.hasEffect(slow) && !villager.hasEffect(slow), "slowed: husk " + husk.hasEffect(slow) + ", villager " + villager.hasEffect(slow));
            helper.succeed();
        });
    }

    /** Fire does not hurt a Ghast, its own returned fireball does; a hostile player's trident stays his, and pearls and boost rockets are left alone. */
    @GameTest(template = YARD, timeoutTicks = 80, batch = "ghastDiesByItsOwnFireball")
    public static void ghastDiesByItsOwnFireball(GameTestHelper helper) {
        TurretBaseBlockEntity turret = dome(helper, DOME, true);
        LivingEntity ghast = helper.spawnWithNoFreeWill(EntityType.GHAST, new BlockPos(2, 2, 15)), husk = husk(helper, new BlockPos(27, 2, 27));
        Projectile[] shot = new Projectile[3];
        helper.runAtTickTime(20, () -> {
            launch(helper, new LargeFireball(helper.getLevel(), ghast, 1, 0, 0, 0), new Vec3(7, 4, 15.5), new Vec3(15, 4, 15.5), 0.9);
            shot[0] = launch(helper, new net.minecraft.world.entity.projectile.ThrownTrident(helper.getLevel(), husk, new ItemStack(net.minecraft.world.item.Items.TRIDENT)),
                    new Vec3(23, 5, 15), new Vec3(15, 5, 15), 1.5);
            shot[1] = launch(helper, new net.minecraft.world.entity.projectile.ThrownEnderpearl(helper.getLevel(), husk), new Vec3(15, 5, 7), new Vec3(15, 5.4, 25), 1);
            shot[2] = launch(helper, new net.minecraft.world.entity.projectile.FireworkRocketEntity(helper.getLevel(), new ItemStack(net.minecraft.world.item.Items.FIREWORK_ROCKET), husk),
                    new Vec3(17, 5, 23), new Vec3(17, 5.5, 7), 0.5);
        });
        helper.runAtTickTime(23, () -> {
            helper.assertTrue(shot[0].getDeltaMovement().x > 0 && shot[0].getOwner() == husk, "trident: " + shot[0].getDeltaMovement() + ", owner " + shot[0].getOwner());
            helper.assertTrue(turret.energy() == FULL - 2 * COST, "only the fireball and the trident cost FE, capacitor at " + turret.energy());
        });
        helper.runAtTickTime(50, () -> {
            helper.assertTrue(!ghast.isAlive(), "the Ghast has " + ghast.getHealth() + " HP left");
            helper.succeed();
        });
    }

    /** With mobGriefing off a returned Blaze fireball lights nothing, though it no longer knows a mob shot it. */
    @GameTest(template = YARD, timeoutTicks = 80, batch = "deflectedFireballKeepsToMobGriefing")
    public static void deflectedFireballKeepsToMobGriefing(GameTestHelper helper) {
        dome(helper, DOME, true);
        for (int y = 2; y <= 6; y++) for (int z = 13; z <= 17; z++) helper.setBlock(new BlockPos(3, y, z), Blocks.OAK_PLANKS);
        LivingEntity husk = husk(helper, new BlockPos(1, 2, 15));
        var griefing = helper.getLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
        griefing.set(false, helper.getLevel().getServer());
        Projectile[] shot = new Projectile[1];
        helper.runAtTickTime(20, () -> shot[0] = launch(helper, new net.minecraft.world.entity.projectile.SmallFireball(helper.getLevel(), husk, 1, 0, 0),
                new Vec3(7, 4, 15.5), new Vec3(15, 4, 15.5), 0.9));
        helper.runAtTickTime(45, () -> {
            griefing.set(true, helper.getLevel().getServer());
            boolean fire = BlockPos.betweenClosedStream(helper.absolutePos(new BlockPos(2, 2, 12)), helper.absolutePos(new BlockPos(5, 7, 18)))
                    .anyMatch(p -> helper.getLevel().getBlockState(p).is(net.minecraft.tags.BlockTags.FIRE));
            helper.assertTrue(shot[0].isRemoved() && !fire, "removed " + shot[0].isRemoved() + ", fire " + fire);
            helper.succeed();
        });
    }

    /** Ten fast arrows at once: the dome holds eight charges. Two seconds later it holds eight again. */
    @GameTest(template = YARD, timeoutTicks = 120, batch = "domeDeflectsEightOfTen")
    public static void domeDeflectsEightOfTen(GameTestHelper helper) {
        TurretBaseBlockEntity turret = dome(helper, DOME, true);
        LivingEntity husk = husk(helper, new BlockPos(2, 2, 26));
        Runnable volley = () -> {
            for (int i = 0; i < 10; i++) {
                Vec3 from = new Vec3(5.4, 4.5, 12.75 + i * 0.5);
                arrow(helper, husk, from, from.add(10, 0, 0), 10);
            }
        };
        helper.runAtTickTime(20, () -> volley.run()); // a lambda each time: GameTest keys what it runs by the Runnable
        helper.runAtTickTime(21, () -> helper.assertTrue(turret.energy() == FULL - 8 * COST, "eight of ten: capacitor at " + turret.energy()));
        int[] before = new int[1];
        helper.runAtTickTime(70, () -> {
            before[0] = turret.energy();
            volley.run();
        });
        helper.runAtTickTime(71, () -> {
            helper.assertTrue(before[0] - turret.energy() == 8 * COST, "charges came back for " + (before[0] - turret.energy()) / COST);
            helper.succeed();
        });
    }

    /** Without FE, and switched off, nothing is deflected. */
    @GameTest(template = YARD, timeoutTicks = 80, batch = "deflectorNeedsEnergyAndItsSwitch")
    public static void deflectorNeedsEnergyAndItsSwitch(GameTestHelper helper) {
        TurretBaseBlockEntity turret = dome(helper, DOME, false);
        LivingEntity husk = husk(helper, SHOOTER);
        Arrow[] arrow = new Arrow[1];
        Runnable shoot = () -> arrow[0] = arrow(helper, husk, new Vec3(4, 6, 15), new Vec3(27, 7, 15), 1.6);
        helper.runAtTickTime(20, () -> shoot.run()); // a lambda each time: GameTest keys what it runs by the Runnable
        helper.runAtTickTime(28, () -> {
            helper.assertTrue(arrow[0].getDeltaMovement().x > 1, "deflected without FE");
            arrow[0].discard();
            IEnergyStorage energy = turret.getCapability(ForgeCapabilities.ENERGY, Direction.UP).orElseThrow(IllegalStateException::new);
            while (energy.receiveEnergy(Integer.MAX_VALUE, false) > 0) ;
            turret.setEnabled(false);
        });
        helper.runAtTickTime(32, () -> shoot.run());
        helper.runAtTickTime(40, () -> {
            helper.assertTrue(arrow[0].getDeltaMovement().x > 1, "deflected while switched off");
            helper.assertTrue(turret.energy() == FULL, "FE spent while switched off");
            helper.succeed();
        });
    }

    /** Two domes over the same ground: one arrow is turned and paid for once, and never turned back again. */
    @GameTest(template = YARD, timeoutTicks = 100, batch = "deflectedOnlyOnce")
    public static void deflectedOnlyOnce(GameTestHelper helper) {
        TurretBaseBlockEntity a = dome(helper, DOME, true), b = dome(helper, new BlockPos(14, 2, 19), true);
        LivingEntity husk = husk(helper, SHOOTER);
        helper.runAtTickTime(20, () -> arrow(helper, husk, new Vec3(3.5, 3.6, 16), new Vec3(15, 4, 17), 1.6));
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(a.energy() + b.energy() == 2 * FULL - COST, "paid " + (2 * FULL - a.energy() - b.energy()) + " FE for one arrow");
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "the arrow did not come back to the husk");
            helper.succeed();
        });
    }

    /** A Shulker's bullet would only steer round again: it is destroyed. A big fireball turns, its thrust too. */
    @GameTest(template = YARD, timeoutTicks = 60, batch = "deflectorTurnsFireballsAndEndsShulkerBullets")
    public static void deflectorTurnsFireballsAndEndsShulkerBullets(GameTestHelper helper) {
        TurretBaseBlockEntity turret = dome(helper, DOME, true);
        LivingEntity husk = husk(helper, SHOOTER), victim = husk(helper, new BlockPos(27, 2, 27));
        Projectile[] shot = new Projectile[2];
        helper.runAtTickTime(20, () -> {
            shot[0] = launch(helper, new ShulkerBullet(helper.getLevel(), husk, victim, Direction.Axis.X), new Vec3(8, 5, 12), new Vec3(15, 5, 12), 0.3);
            shot[1] = launch(helper, new LargeFireball(helper.getLevel(), husk, 1, 0, 0, 1), new Vec3(8, 5, 18), new Vec3(15, 5, 18), 0.5);
        });
        helper.runAtTickTime(23, () -> {
            helper.assertTrue(shot[0].isRemoved(), "the Shulker bullet flies on");
            LargeFireball fireball = (LargeFireball) shot[1];
            Vec3 home = husk.getBoundingBox().getCenter().subtract(fireball.position()).normalize();
            double way = fireball.getDeltaMovement().normalize().dot(home);
            double thrust = new Vec3(fireball.xPower, fireball.yPower, fireball.zPower).normalize().dot(home);
            fireball.discard();
            helper.assertTrue(way > 0.99 && thrust > 0.99, "the fireball does not fly home: way " + way + ", thrust " + thrust);
            helper.assertTrue(turret.energy() == FULL - 2 * COST, "capacitor at " + turret.energy());
            helper.succeed();
        });
    }

    /**
     * An arrow whose shooter is gone by the time it arrives goes back the way it came; one turned just before the turret and
     * its shooter vanish flies on and still spares a villager.
     */
    @GameTest(template = YARD, timeoutTicks = 100, batch = "deflectedArrowOutlivesTurretAndShooter")
    public static void deflectedArrowOutlivesTurretAndShooter(GameTestHelper helper) {
        dome(helper, DOME, true);
        LivingEntity husk = husk(helper, SHOOTER), villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(3, 2, 15));
        Arrow[] arrow = new Arrow[1];
        helper.runAtTickTime(20, () -> {
            arrow[0] = arrow(helper, husk, new Vec3(5.2, 3.2, 15.5), new Vec3(15, 3.7, 15.5), 1.2);
            husk.discard();
        });
        helper.runAtTickTime(22, () -> {
            helper.assertTrue(arrow[0].getDeltaMovement().x < 0, "an arrow whose shooter is gone flew on: " + arrow[0].getDeltaMovement());
            helper.getLevel().removeBlock(helper.absolutePos(DOME), false);
        });
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(villager.getHealth() == villager.getMaxHealth(), "the villager was hurt after the turret was gone");
            helper.succeed();
        });
    }

    private static TurretBaseBlockEntity small(GameTestHelper helper, BlockPos pos, net.minecraft.world.item.Item weapon) {
        helper.setBlock(pos, BastionBlocks.TURRET_BASE.get());
        TurretBaseBlockEntity base = (TurretBaseBlockEntity) helper.getBlockEntity(pos);
        base.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
        IEnergyStorage energy = base.getCapability(ForgeCapabilities.ENERGY, Direction.UP).orElseThrow(IllegalStateException::new);
        while (energy.receiveEnergy(Integer.MAX_VALUE, false) > 0) ;
        return base;
    }

    /** The Mk2 holds one charge, back after half a second: of five arrows at once one goes back, and so does the next that comes later. */
    @GameTest(template = "range", timeoutTicks = 80, batch = "repulsorMk2DeflectsOneAtATime")
    public static void repulsorMk2DeflectsOneAtATime(GameTestHelper helper) {
        TurretBaseBlockEntity turret = small(helper, new BlockPos(18, 2, 6), BastionItems.REPULSOR_TURRET_MK2.get());
        LivingEntity husk = husk(helper, new BlockPos(3, 2, 6));
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(turret.energy() == 15000, "the Mk2 holds " + turret.energy() + " FE");
            for (int i = 0; i < 5; i++) arrow(helper, husk, new Vec3(12, 5, 5.7 + i * 0.4), new Vec3(18, 5.2, 5.7 + i * 0.4), 1.6);
        });
        helper.runAtTickTime(27, () -> helper.assertTrue(turret.energy() == 15000 - COST, "of five at once it paid for " + (15000 - turret.energy()) / COST));
        helper.runAtTickTime(34, () -> arrow(helper, husk, new Vec3(12, 5, 6.5), new Vec3(18, 5.2, 6.5), 1.6));
        helper.runAtTickTime(38, () -> {
            helper.assertTrue(turret.energy() == 15000 - 2 * COST, "the charge did not come back: " + turret.energy());
            helper.succeed();
        });
    }

    /** Whichever way its horn points: arrows from both sides go back. The Mk1 deflects none. */
    @GameTest(template = "range", timeoutTicks = 100, batch = "repulsorMk2GuardsEveryWay")
    public static void repulsorMk2GuardsEveryWay(GameTestHelper helper) {
        BlockPos at = new BlockPos(13, 2, 6);
        TurretBaseBlockEntity turret = small(helper, at, BastionItems.REPULSOR_TURRET_MK2.get());
        LivingEntity west = husk(helper, new BlockPos(2, 2, 6)), east = husk(helper, new BlockPos(24, 2, 6));
        Arrow[] shot = new Arrow[1];
        helper.runAtTickTime(20, () -> arrow(helper, west, new Vec3(4, 3.4, 6.5), new Vec3(13.5, 3.2, 6.5), 1.6));
        helper.runAtTickTime(40, () -> arrow(helper, east, new Vec3(23, 3.4, 6.5), new Vec3(13.5, 3.2, 6.5), 1.6));
        helper.runAtTickTime(70, () -> {
            helper.assertTrue(west.getHealth() < west.getMaxHealth() && east.getHealth() < east.getMaxHealth(),
                    "hit by their own arrows: west " + west.getHealth() + ", east " + east.getHealth());
            turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.REPULSOR_TURRET.get()));
            shot[0] = arrow(helper, west, new Vec3(9, 5, 6.5), new Vec3(20, 5.5, 6.5), 1.6);
        });
        helper.runAtTickTime(76, () -> {
            helper.assertTrue(shot[0].getDeltaMovement().x > 1, "the Mk1 deflected an arrow");
            helper.succeed();
        });
    }

    /** An arrow stuck in a block inside the field stays there (it keeps a little speed of its own, which must not count). */
    @GameTest(template = YARD, timeoutTicks = 80, batch = "deflectorLeavesStuckArrows")
    public static void deflectorLeavesStuckArrows(GameTestHelper helper) {
        TurretBaseBlockEntity turret = dome(helper, DOME, false);
        LivingEntity husk = husk(helper, SHOOTER);
        for (int y = 2; y <= 6; y++) helper.setBlock(new BlockPos(10, y, 15), Blocks.OAK_PLANKS);
        Arrow[] arrow = new Arrow[1];
        helper.runAtTickTime(10, () -> arrow[0] = arrow(helper, husk, new Vec3(8, 4.5, 15.5), new Vec3(15, 4.6, 15.5), 1.6));
        helper.runAtTickTime(16, () -> {
            IEnergyStorage energy = turret.getCapability(ForgeCapabilities.ENERGY, Direction.UP).orElseThrow(IllegalStateException::new);
            while (energy.receiveEnergy(Integer.MAX_VALUE, false) > 0) ;
        });
        helper.runAtTickTime(40, () -> {
            helper.assertTrue(!arrow[0].isRemoved() && fromMiddle(helper, arrow[0]) < 6, "the stuck arrow left its block");
            helper.assertTrue(turret.energy() == FULL, "FE spent on a stuck arrow: " + turret.energy());
            helper.succeed();
        });
    }
}
