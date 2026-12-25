package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.registry.BastionWeaponTypes;
import dev.bastion.turret.ManualControl;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.weapon.Bullets;
import dev.bastion.weapon.FireContext;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponDataLoader;
import dev.bastion.weapon.WeaponState;
import dev.bastion.weapon.types.IonRifleWeapon;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.function.Predicate;

/** Ion Projector Mk2 (0.6.8, spec 2026-12-25): a harder bolt, a wider field, and the field's one jump. Bolts are launched by hand. */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class IonUpgradeTests {
    private static final String RANGE = "range";
    private static final int READY = 10;
    private static final Predicate<Entity> HUSKS = e -> e instanceof Husk;

    static float lost(LivingEntity entity) {
        return entity.getMaxHealth() - entity.getHealth();
    }

    static boolean near(double a, double b) {
        return Math.abs(a - b) < 0.02;
    }

    private static LivingEntity husk(GameTestHelper helper, double x, double z) {
        return LongshotUpgradeTests.husk(helper, x, z);
    }

    /** A bolt with {@code weapon}'s own numbers, eastward into {@code target} from three blocks off. */
    private static void bolt(GameTestHelper helper, String weapon, LivingEntity target) {
        WeaponData data = WeaponDataLoader.get(Bastion.id(weapon));
        var level = helper.getLevel();
        Vec3 from = target.getBoundingBox().getCenter().add(-3, 0, 0);
        Bullets.launch(Bullets.create(level, List.of(from), List.of(new Vec3(1, 0, 0)), data.param("bolt_speed"), 20, 0, HUSKS,
                IonRifleWeapon.bolt(level, data.damage(), IonRifleWeapon.field(data, 1), HUSKS, BastionDamageTypes.of(level, BastionDamageTypes.TURRET_SHOCK))));
    }

    /** The Mk1 as before: 8 to the one struck, 5 within three blocks, nothing beyond and no jump. */
    @GameTest(template = RANGE, batch = "ionMk1KeepsItsNumbers")
    public static void ionMk1KeepsItsNumbers(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            LivingEntity struck = husk(helper, 8, 6.5), close = husk(helper, 10.5, 6.5), out = husk(helper, 12.2, 6.5);
            bolt(helper, "ion_rifle", struck);
            later.at(READY + 12, () -> {
                helper.assertTrue(near(lost(struck), 8) && near(lost(close), 5) && lost(out) == 0, "lost " + lost(struck) + ", " + lost(close) + ", " + lost(out));
                helper.succeed();
            });
        });
    }

    /**
     * 11 to the one struck, 7 within four blocks; four ticks later once more round the one of those with most new foes about it.
     * Nobody is hit twice, the jump does not jump again, and the cow is left alone.
     */
    @GameTest(template = RANGE, batch = "ionFieldJumpsOnce")
    public static void ionFieldJumpsOnce(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            LivingEntity struck = husk(helper, 6, 6.5), behind = husk(helper, 9.5, 6.5), aside = husk(helper, 6, 9.5);
            LivingEntity second = husk(helper, 13, 6.5), too = husk(helper, 12.5, 8), third = husk(helper, 17, 6.5);
            LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(11, 2, 5));
            bolt(helper, "ion_rifle_mk2", struck);
            long[] at = new long[2];
            later.each(() -> {
                if (at[0] == 0 && lost(struck) > 0) at[0] = helper.getTick();
                if (at[1] == 0 && lost(second) > 0) at[1] = helper.getTick();
            });
            later.at(READY + 3, () -> {
                helper.assertTrue(near(lost(struck), 11) && near(lost(behind), 7) && near(lost(aside), 7), "the first field: " + lost(struck) + ", " + lost(behind) + ", " + lost(aside));
                helper.assertTrue(lost(second) == 0, "it jumped at once");
            });
            later.at(READY + 20, () -> {
                helper.assertTrue(near(lost(second), 7) && near(lost(too), 7), "the jump: " + lost(second) + ", " + lost(too));
                helper.assertTrue(near(lost(struck), 11) && near(lost(behind), 7) && near(lost(aside), 7), "someone was hit twice: " + lost(struck) + ", " + lost(behind) + ", " + lost(aside));
                helper.assertTrue(at[1] - at[0] == 4, "it jumped after " + (at[1] - at[0]) + " ticks");
                helper.assertTrue(lost(third) == 0, "it jumped again: " + lost(third));
                helper.assertTrue(lost(cow) == 0, "the cow was hit");
                helper.succeed();
            });
        });
    }

    /** A config with two jumps: each comes jump_delay ticks after the field before it. */
    @GameTest(template = RANGE, batch = "everyIonJumpWaitsAlike")
    public static void everyIonJumpWaitsAlike(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            LivingEntity struck = husk(helper, 5, 6.5), first = husk(helper, 7.5, 6.5), second = husk(helper, 10, 6.5), third = husk(helper, 12.5, 6.5);
            var level = helper.getLevel();
            Bullets.launch(Bullets.create(level, List.of(struck.getBoundingBox().getCenter().add(-3, 0, 0)), List.of(new Vec3(1, 0, 0)), 4, 20, 0, HUSKS,
                    IonRifleWeapon.bolt(level, 11, new IonRifleWeapon.Field(3, 7, 0x8099FF, 10, 2, 4), HUSKS, BastionDamageTypes.of(level, BastionDamageTypes.TURRET_SHOCK))));
            long[] at = new long[3];
            later.each(() -> {
                LivingEntity[] foes = {first, second, third};
                for (int i = 0; i < 3; i++) if (at[i] == 0 && lost(foes[i]) > 0) at[i] = helper.getTick();
            });
            later.at(READY + 20, () -> {
                helper.assertTrue(at[1] - at[0] == 4 && at[2] - at[1] == 4, "the jumps came after " + (at[1] - at[0]) + " and " + (at[2] - at[1]) + " ticks");
                helper.succeed();
            });
        });
    }

    /** Under Overwatch the player aims the bolt; whom the field jumps on to is the turret's choice, never a villager. */
    @GameTest(template = RANGE, batch = "ionJumpSparesFriendsUnderOverwatch")
    public static void ionJumpSparesFriendsUnderOverwatch(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            BlockPos at = new BlockPos(2, 2, 10);
            helper.setBlock(at, BastionBlocks.TURRET_BASE.get());
            TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(at);
            turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.ION_RIFLE_TURRET_MK2.get()));
            RailgunUpgradeTests.charge(turret);
            LivingEntity struck = husk(helper, 6, 5), behind = husk(helper, 9.5, 5), second = husk(helper, 13, 5);
            LivingEntity villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(12.5, 2, 6.5));
            Vec3 east = new Vec3(1, 0, 0), middle = struck.getBoundingBox().getCenter();
            StatSheet stats = StatSheet.of(turret.inventory().weaponData(), turret.tier(), turret.inventory().modifierEffect());
            turret.setManual(new ManualControl(java.util.UUID.randomUUID(), "Tester"));
            BastionWeaponTypes.ION_RIFLE.get().onFire(new FireContext(helper.getLevel(), turret, middle.subtract(east.scale(3)), east, null, stats, new WeaponState(), 1, false, middle));
            turret.setManual(null);
            later.at(READY + 20, () -> {
                helper.assertTrue(near(lost(behind), 7) && near(lost(second), 7), "the jump: " + lost(behind) + ", " + lost(second));
                helper.assertTrue(lost(villager) == 0, "the villager lost " + lost(villager));
                helper.succeed();
            });
        });
    }

    /** The one it would jump from is gone by then: it jumps from where that one was, without an error. */
    @GameTest(template = RANGE, batch = "ionJumpsFromWhereItWas")
    public static void ionJumpsFromWhereItWas(GameTestHelper helper) {
        Later later = new Later(helper);
        later.at(READY, () -> {
            LivingEntity struck = husk(helper, 6, 6.5), behind = husk(helper, 9.5, 6.5), second = husk(helper, 13, 6.5);
            bolt(helper, "ion_rifle_mk2", struck);
            later.at(READY + 2, behind::discard);
            later.at(READY + 20, () -> {
                helper.assertTrue(near(lost(second), 7), "the jump: " + lost(second));
                helper.succeed();
            });
        });
    }
}