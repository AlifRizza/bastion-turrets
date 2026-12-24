package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.network.FractureSync;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.registry.BastionWeaponTypes;
import dev.bastion.turret.Fracture;
import dev.bastion.turret.HuntersMark;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.turret.targeting.TargetFilter;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponState;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Railgun Mk2 (0.6.7, spec 2026-12-24 railgun-hydra): 85 damage, x2.2 to giants, and Fractured on what survives. Shots are fired by hand, three blocks from the target. */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class RailgunUpgradeTests {
    private static final String RANGE = "range";
    private static final int READY = 10;
    private static final BlockPos LARGE = new BlockPos(2, 2, 5);

    /** Full of energy but without a slug: it never fires by itself. */
    static TurretBaseBlockEntity gun(GameTestHelper helper, Item weapon) {
        LargeTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(LARGE), BastionBlocks.LARGE_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(LARGE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
        charge(turret);
        return turret;
    }

    static void charge(TurretBaseBlockEntity turret) {
        IEnergyStorage energy = turret.getCapability(ForgeCapabilities.ENERGY, Direction.UP).orElseThrow(IllegalStateException::new);
        while (energy.receiveEnergy(Integer.MAX_VALUE, false) > 0) ;
    }

    private static void shoot(GameTestHelper helper, TurretBaseBlockEntity turret, LivingEntity target) {
        StatSheet stats = StatSheet.of(turret.inventory().weaponData(), turret.tier(), turret.inventory().modifierEffect());
        Vec3 east = new Vec3(1, 0, 0), muzzle = target.getBoundingBox().getCenter().subtract(east.scale(3));
        BastionWeaponTypes.RAILGUN.get().onFire(new FireContext(helper.getLevel(), turret, muzzle, east, target, stats, new WeaponState(), 1, false, null));
    }

    /** No knockback, no armor; {@code health} decides whether it is a giant. */
    static LivingEntity husk(GameTestHelper helper, double x, double z, float health) {
        LivingEntity husk = LongshotUpgradeTests.husk(helper, x, z);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        husk.setHealth(health);
        return husk;
    }

    static boolean near(double a, double b) {
        return Math.abs(a - b) < 0.02;
    }

    private static float hurtFor(LivingEntity entity, DamageSource source) {
        entity.invulnerableTime = 0;
        return SuperheatTests.hurtFor(entity, source, 10);
    }

    @GameTest(template = RANGE, batch = "railMk2HitsGiantsHarder")
    public static void railMk2HitsGiantsHarder(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = gun(helper, BastionItems.RAILGUN_TURRET_MK2.get());
            LivingEntity small = husk(helper, 9, 3, 150), giant = husk(helper, 9, 9, 1000);
            shoot(helper, turret, small);
            helper.assertTrue(near(small.getHealth(), 65), "150 max health is no giant, lost " + (150 - small.getHealth()));
            shoot(helper, turret, giant);
            helper.assertTrue(near(giant.getHealth(), 1000 - 187), "a giant lost " + (1000 - giant.getHealth()));
            shoot(helper, turret, giant);
            helper.assertTrue(near(giant.getHealth(), 1000 - 187 - 224.4), "the second slug makes no use of the fracture: lost " + (1000 - giant.getHealth()));
            helper.succeed();
        });
    }

    /** With a least max health set in the GUI a slug flies past the small one in its way to the giant; a controller hits whom they shoot at. */
    @GameTest(template = RANGE, batch = "railSlugLeavesTheSmallOnes")
    public static void railSlugLeavesTheSmallOnes(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = gun(helper, BastionItems.RAILGUN_TURRET_MK2.get());
            TargetFilter filter = turret.filter().copy();
            filter.minHealth = 300;
            turret.setFilter(filter);
            LivingEntity small = husk(helper, 8, 6, 140), giant = husk(helper, 11, 6, 1000);
            shoot(helper, turret, small);
            helper.assertTrue(small.getHealth() == 140 && giant.getHealth() < 1000, "the slug left " + small.getHealth() + " of 140 and " + giant.getHealth() + " of 1000");
            Vec3 middle = small.getBoundingBox().getCenter(), east = new Vec3(1, 0, 0);
            StatSheet stats = StatSheet.of(turret.inventory().weaponData(), turret.tier(), turret.inventory().modifierEffect());
            charge(turret);
            BastionWeaponTypes.RAILGUN.get().onFire(new FireContext(helper.getLevel(), turret, middle.subtract(east.scale(3)), east, null, stats, new WeaponState(), 1, false, middle));
            helper.assertTrue(near(small.getHealth(), 55), "a controller's slug left it " + small.getHealth());
            helper.succeed();
        });
    }

    @GameTest(template = RANGE, batch = "railgunMk1KeepsItsNumbers")
    public static void railgunMk1KeepsItsNumbers(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = gun(helper, BastionItems.RAILGUN_TURRET.get());
            LivingEntity giant = husk(helper, 9, 6, 1000);
            shoot(helper, turret, giant);
            shoot(helper, turret, giant);
            helper.assertTrue(near(giant.getHealth(), 880) && Fracture.view(giant) == null, "two Mk1 slugs left " + giant.getHealth() + ", fracture " + Fracture.view(giant));
            helper.succeed();
        });
    }

    @GameTest(template = RANGE, batch = "fractureHurtsFromEverySource")
    public static void fractureHurtsFromEverySource(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            LivingEntity husk = husk(helper, 9, 6, 1000);
            var vanilla = helper.getLevel().damageSources();
            Fracture.apply(husk, 0.2f, 120);
            for (DamageSource source : List.of(BastionDamageTypes.of(helper.getLevel(), BastionDamageTypes.TURRET_SHOT), vanilla.generic(), vanilla.playerAttack(helper.makeMockPlayer()))) {
                float got = hurtFor(husk, source);
                helper.assertTrue(near(got, 12), source.getMsgId() + " made 10 into " + got);
            }
            HuntersMark.mark(husk, GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(LARGE)), 0.25f, 100);
            float both = hurtFor(husk, BastionDamageTypes.of(helper.getLevel(), BastionDamageTypes.TURRET_SHOT));
            helper.assertTrue(near(both, 14.5), "with a Hunter's Mark 10 became " + both);
            helper.succeed();
        });
    }

    /** 120 ticks from the last hit, never stacked; milk (clearing effects) and healing leave it. */
    @GameTest(template = RANGE, timeoutTicks = 300, batch = "fractureLastsSixSeconds")
    public static void fractureLastsSixSeconds(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = gun(helper, BastionItems.RAILGUN_TURRET_MK2.get());
            LivingEntity husk = husk(helper, 9, 6, 1000);
            shoot(helper, turret, husk);
            helper.assertTrue(Fracture.view(husk) != null && Fracture.view(husk).ticks() == 120, "no fresh fracture: " + Fracture.view(husk));
            husk.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100));
            husk.removeAllEffects();
            husk.heal(1000);
            helper.runAtTickTime(READY + 80, () -> {
                shoot(helper, turret, husk);
                helper.assertTrue(near(Fracture.bonus(husk), 0.2), "it stacked: " + Fracture.bonus(husk));
            });
            helper.runAtTickTime(READY + 190, () -> helper.assertTrue(Fracture.view(husk) != null, "a second hit did not start it over"));
            helper.runAtTickTime(READY + 210, () -> {
                helper.assertTrue(Fracture.view(husk) == null, "still fractured: " + Fracture.view(husk));
                helper.succeed();
            });
        });
    }

    /** The bonus of the harder hit stays as long as the crack does. */
    @GameTest(template = RANGE, batch = "fractureKeepsTheHigherBonus")
    public static void fractureKeepsTheHigherBonus(GameTestHelper helper) {
        LivingEntity husk = husk(helper, 9, 6, 1000);
        Fracture.apply(husk, 0.5f, 240);
        Fracture.apply(husk, 0.2f, 120);
        helper.assertTrue(near(Fracture.bonus(husk), 0.5) && Fracture.view(husk).ticks() == 240, "bonus " + Fracture.bonus(husk) + ", " + Fracture.view(husk));
        helper.succeed();
    }

    /** A Wither charging up takes no damage and gets no fracture. */
    @GameTest(template = RANGE, batch = "fractureNeedsAWound")
    public static void fractureNeedsAWound(GameTestHelper helper) {
        helper.runAtTickTime(READY, () -> {
            TurretBaseBlockEntity turret = gun(helper, BastionItems.RAILGUN_TURRET_MK2.get());
            net.minecraft.world.entity.boss.wither.WitherBoss wither = helper.spawnWithNoFreeWill(EntityType.WITHER, new Vec3(11, 2, 6));
            wither.setInvulnerableTicks(100);
            shoot(helper, turret, wither);
            boolean cracked = Fracture.view(wither) != null;
            wither.discard();
            helper.assertTrue(!cracked, "fractured without a wound");
            helper.succeed();
        });
    }

    @GameTest(template = RANGE, batch = "fractureSyncRoundTrips")
    public static void fractureSyncRoundTrips(GameTestHelper helper) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        FractureSync sent = new FractureSync(4711, 240);
        sent.encode(buf);
        helper.assertTrue(sent.equals(FractureSync.decode(buf)) && !buf.isReadable(), "FractureSync changed on the way");
        helper.succeed();
    }
}
