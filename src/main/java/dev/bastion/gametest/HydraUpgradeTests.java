package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.network.OverwatchLocks;
import dev.bastion.network.RackSync;
import dev.bastion.projectile.TurretRocketEntity;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionEntities;
import dev.bastion.registry.BastionItems;
import dev.bastion.registry.BastionWeaponTypes;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.ManualControl;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponDataLoader;
import dev.bastion.weapon.WeaponState;
import dev.bastion.weapon.types.MissileLauncherWeapon;
import io.netty.buffer.Unpooled;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Hydra Missile Pod Mk2 (0.6.7, spec 2026-12-24 railgun-hydra): sixteen tubes, sixteen locks, and missiles that look farther for a new target. */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class HydraUpgradeTests {
    private static final String RANGE = "range";
    private static final BlockPos LARGE = new BlockPos(2, 2, 5);

    /** Every tube filled by hand and no missiles to reload with; {@code expected} of them must leave in one salvo. */
    private static void salvo(GameTestHelper helper, Item weapon, int expected) {
        LargeTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(LARGE), BastionBlocks.LARGE_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(LARGE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
        turret.setSalvo(true);
        turret.weaponState().tubes = 0xFFFF;
        LongshotUpgradeTests.husk(helper, 20, 7);
        Set<Integer> seen = new HashSet<>();
        AABB room = new AABB(helper.absolutePos(LARGE)).inflate(40);
        helper.onEachTick(() -> helper.getLevel().getEntitiesOfClass(TurretRocketEntity.class, room).forEach(m -> seen.add(m.getId())));
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(turret.weaponState().tubes == 0 && seen.size() == expected, seen.size() + " missiles, tubes left " + turret.weaponState().tubes);
            helper.succeed();
        });
    }

    @GameTest(template = RANGE, timeoutTicks = 200, batch = "hydraMk2FiresSixteen")
    public static void hydraMk2FiresSixteen(GameTestHelper helper) {
        salvo(helper, BastionItems.MISSILE_LAUNCHER_TURRET_MK2.get(), 16);
    }

    @GameTest(template = RANGE, timeoutTicks = 200, batch = "hydraMk1StaysTwelve")
    public static void hydraMk1StaysTwelve(GameTestHelper helper) {
        salvo(helper, BastionItems.MISSILE_LAUNCHER_TURRET.get(), 12);
    }

    @GameTest(template = RANGE, batch = "hydraTubesDoNotOverlap")
    public static void hydraTubesDoNotOverlap(GameTestHelper helper) {
        for (int a = 0; a < 16; a++) for (int b = 0; b < a; b++) {
            helper.assertTrue(MissileLauncherWeapon.tubeOffsetPx(a).distanceTo(MissileLauncherWeapon.tubeOffsetPx(b)) > 5, "tubes " + a + " and " + b + " overlap");
        }
        helper.succeed();
    }

    @GameTest(template = RANGE, batch = "hydraMk2TakesSixteenLocks")
    public static void hydraMk2TakesSixteenLocks(GameTestHelper helper) {
        WeaponState state = new WeaponState();
        state.salvoMode = true;
        StatSheet one = StatSheet.of(WeaponDataLoader.get(Bastion.id("missile_launcher")), dev.bastion.turret.TurretTier.T1), two = StatSheet.of(WeaponDataLoader.get(Bastion.id("missile_launcher_mk2")), dev.bastion.turret.TurretTier.T1);
        MissileLauncherWeapon type = (MissileLauncherWeapon) BastionWeaponTypes.MISSILE_LAUNCHER.get();
        helper.assertTrue(type.manualLocks(one, state) == 12 && type.manualLocks(two, state) == 16, "locks " + type.manualLocks(one, state) + " / " + type.manualLocks(two, state));
        ManualControl control = new ManualControl(UUID.randomUUID(), "Tester");
        for (int i = 0; i < 20; i++) control.addLock(100 + i);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        new OverwatchLocks(control.lockIds()).encode(buf);
        int got = OverwatchLocks.decode(buf).ids().length;
        helper.assertTrue(got == 16, got + " locks arrived");
        helper.succeed();
    }

    @GameTest(template = RANGE, batch = "hydraMk2TakesTheAutoloader")
    public static void hydraMk2TakesTheAutoloader(GameTestHelper helper) {
        LargeTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(LARGE), BastionBlocks.LARGE_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(LARGE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.MISSILE_LAUNCHER_TURRET_MK2.get()));
        helper.assertTrue(turret.inventory().isItemValid(TurretInventory.MODIFIER_START, new ItemStack(BastionItems.AUTOLOADER.get())), "the Mk2 refuses the Autoloader");
        helper.succeed();
    }

    @GameTest(template = RANGE, batch = "rackSyncCarriesSixteen")
    public static void rackSyncCarriesSixteen(GameTestHelper helper) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        new RackSync(BlockPos.ZERO, 0xFFFF).encode(buf);
        int tubes = RackSync.decode(buf).tubes();
        helper.assertTrue(tubes == 0xFFFF, "sixteen loaded tubes arrived as " + tubes);
        helper.succeed();
    }

    /** Two missiles without a target, a husk 13 blocks on: only the one that looks 16 blocks turns to it. */
    @GameTest(template = RANGE, timeoutTicks = 100, batch = "hydraMk2RetargetsFarther")
    public static void hydraMk2RetargetsFarther(GameTestHelper helper) {
        LongshotUpgradeTests.husk(helper, 18, 6);
        TurretRocketEntity[] missiles = new TurretRocketEntity[2];
        for (int i = 0; i < 2; i++) {
            missiles[i] = new TurretRocketEntity(BastionEntities.TURRET_MISSILE.get(), helper.getLevel(), helper.absolutePos(LARGE), 1, 0, 0.5f, 0, 90)
                    .homing(null, 11, 0.12f, 0.01f, 0).retargetRange(i == 0 ? 10 : 16);
            missiles[i].setPos(helper.absoluteVec(new Vec3(5, 3, 5 + 2 * i)));
            missiles[i].launch(new Vec3(-0.05, 0.05, 0));
            helper.getLevel().addFreshEntity(missiles[i]);
        }
        helper.runAtTickTime(40, () -> {
            double lost = missiles[0].getDeltaMovement().x, found = missiles[1].getDeltaMovement().x;
            helper.assertTrue(lost < 0 && found > 0.05, "eastward speed " + lost + " looking 10 blocks, " + found + " looking 16");
            helper.succeed();
        });
    }
}
