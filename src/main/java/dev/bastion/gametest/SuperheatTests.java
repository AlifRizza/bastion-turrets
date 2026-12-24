package dev.bastion.gametest;

import com.mojang.authlib.GameProfile;
import dev.bastion.Bastion;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.network.SuperheatSync;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.research.ResearchTree;
import dev.bastion.turret.BaseKind;
import dev.bastion.turret.Superheat;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.weapon.Hitscan;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Superheated (spec 2026-12-23 "jalur Plasma Repeater"): the stacks a Plasma Repeater leaves, what they do to armour, damage
 * and speed, how they end, and the Plasma Repeater Mk2.
 */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class SuperheatTests {
    private static final String ARENA = "arena", RANGE = "range";
    private static final BlockPos BASE = new BlockPos(2, 2, 5), TARGET = new BlockPos(8, 2, 5);

    static LivingEntity tank(GameTestHelper helper, BlockPos at, double armor) {
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, at);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        husk.getAttribute(Attributes.ARMOR).setBaseValue(armor);
        husk.setHealth(1000);
        return husk;
    }

    private static TurretBaseBlockEntity repeater(GameTestHelper helper, Item weapon) {
        helper.setBlock(BASE, BastionBlocks.TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(BASE);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
        turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.CREATIVE_AMMO.get()));
        return turret;
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 0.01;
    }

    private static double speed(LivingEntity e) {
        return e.getAttributeValue(Attributes.MOVEMENT_SPEED) / e.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
    }

    /** The amount one hit of {@code damage} is worth when it reaches LivingHurtEvent; -1 if it never got there. */
    static float hurtFor(LivingEntity target, DamageSource source, float damage) {
        List<Float> hurts = new ArrayList<>();
        Consumer<LivingHurtEvent> listener = GunUpgradeTests.listen(target, hurts);
        target.hurt(source, damage);
        MinecraftForge.EVENT_BUS.unregister(listener);
        return hurts.isEmpty() ? -1 : hurts.get(0);
    }

    @GameTest(template = RANGE, timeoutTicks = 200, batch = "repeaterStacksToFive")
    public static void repeaterStacksToFive(GameTestHelper helper) {
        TurretBaseBlockEntity turret = repeater(helper, BastionItems.PLASMA_REPEATER_TURRET.get());
        LivingEntity husk = tank(helper, TARGET, 20);
        int[] most = {0};
        long[] full = {-1};
        helper.onEachTick(() -> {
            most[0] = Math.max(most[0], Superheat.stacks(husk));
            if (full[0] < 0 && most[0] == 5) full[0] = helper.getTick();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(full[0] >= 0 && helper.getTick() > full[0] + 40, "waiting for 5 stacks and 40 ticks more, most " + most[0] + ", state " + turret.state());
            helper.assertTrue(most[0] == 5, "a Mk1 stacked to " + most[0]);
            helper.assertTrue(speed(husk) == 1, "a Mk1 slowed its target to " + speed(husk));
            helper.assertTrue(near(husk.getArmorValue(), 12), "armour at 5 stacks " + husk.getArmorValue());
            GunUpgradeTests.disarm(turret);
        });
    }

    @GameTest(template = ARENA, batch = "superheatMeltsArmor")
    public static void superheatMeltsArmor(GameTestHelper helper) {
        LivingEntity husk = tank(helper, TARGET, 20);
        Superheat.add(husk, 5, 5, false);
        helper.assertTrue(near(husk.getAttributeValue(Attributes.ARMOR), 12), "5 stacks: " + husk.getAttributeValue(Attributes.ARMOR));
        Superheat.add(husk, 3, 8, false);
        helper.assertTrue(near(husk.getAttributeValue(Attributes.ARMOR), 8), "8 stacks (capped at 60%): " + husk.getAttributeValue(Attributes.ARMOR));
        helper.succeed();
    }

    /** Everything hurts it more, not only turrets; /kill and the void stay as they are. */
    @GameTest(template = ARENA, batch = "superheatRaisesEveryDamage")
    public static void superheatRaisesEveryDamage(GameTestHelper helper) {
        var sources = helper.getLevel().damageSources();
        LivingEntity five = tank(helper, TARGET, 0), eight = tank(helper, new BlockPos(5, 2, 5), 0), none = tank(helper, new BlockPos(3, 2, 3), 0);
        Superheat.add(five, 5, 5, false);
        Superheat.add(eight, 8, 8, false);
        helper.assertTrue(near(hurtFor(none, sources.generic(), 10), 10), "a cool husk took more");
        helper.assertTrue(near(hurtFor(five, sources.generic(), 10), 12.5), "5 stacks should make 10 into 12.5");
        helper.assertTrue(near(hurtFor(eight, sources.generic(), 10), 14), "8 stacks should make 10 into 14");
        five.invulnerableTime = 0;
        helper.assertTrue(near(hurtFor(five, sources.fellOutOfWorld(), 10), 10), "the void hurt more");
        helper.succeed();
    }

    /** All stacks go at once superheatTicks (100) after the last one; another before that keeps them. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "superheatEndsTogether")
    public static void superheatEndsTogether(GameTestHelper helper) {
        LivingEntity husk = tank(helper, TARGET, 20);
        Superheat.add(husk, 4, 5, true);
        helper.runAtTickTime(90, () -> Superheat.add(husk, 1, 5, true));
        helper.runAtTickTime(180, () -> helper.assertTrue(Superheat.stacks(husk) == 5, "gone too early: " + Superheat.stacks(husk)));
        helper.runAtTickTime(200, () -> {
            helper.assertTrue(Superheat.stacks(husk) == 0, "still " + Superheat.stacks(husk) + " stacks");
            helper.assertTrue(husk.getAttributeValue(Attributes.ARMOR) == 20 && speed(husk) == 1, "armour or speed did not come back");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = "mk2SlowsAtThreeAndSix")
    public static void mk2SlowsAtThreeAndSix(GameTestHelper helper) {
        LivingEntity husk = tank(helper, TARGET, 0);
        Superheat.add(husk, 2, 8, true);
        helper.assertTrue(speed(husk) == 1, "slow at 2 stacks");
        Superheat.add(husk, 1, 8, true);
        helper.assertTrue(near(speed(husk), 0.85), "3 stacks: " + speed(husk));
        Superheat.add(husk, 3, 8, true);
        helper.assertTrue(near(speed(husk), 0.7), "6 stacks: " + speed(husk));
        helper.succeed();
    }

    @GameTest(template = RANGE, timeoutTicks = 200, batch = "mk2StacksToEightAndHitsHarder")
    public static void mk2StacksToEightAndHitsHarder(GameTestHelper helper) {
        TurretBaseBlockEntity turret = repeater(helper, BastionItems.PLASMA_REPEATER_TURRET_MK2.get());
        LivingEntity husk = tank(helper, TARGET, 0), behind = tank(helper, TARGET.east(), 0);
        List<Float> direct = new ArrayList<>(), splash = new ArrayList<>();
        Consumer<LivingHurtEvent> a = GunUpgradeTests.listen(husk, direct), b = GunUpgradeTests.listen(behind, splash);
        helper.succeedWhen(() -> {
            helper.assertTrue(Superheat.stacks(husk) == 8 && Superheat.stacks(behind) == 8, "stacks " + Superheat.stacks(husk) + ", " + Superheat.stacks(behind));
            helper.assertTrue(direct.get(0) == 7 && splash.get(0) == 4, "first hits " + direct.get(0) + " and " + splash.get(0));
            MinecraftForge.EVENT_BUS.unregister(a);
            MinecraftForge.EVENT_BUS.unregister(b);
            GunUpgradeTests.disarm(turret);
        });
    }

    /** A Mk1 hit on a target with more stacks than it can reach leaves them, and keeps them alive. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "mk1LeavesHigherStacksAlone")
    public static void mk1LeavesHigherStacksAlone(GameTestHelper helper) {
        LivingEntity husk = tank(helper, TARGET, 0);
        Superheat.add(husk, 8, 8, true);
        helper.runAtTickTime(80, () -> Superheat.add(husk, 1, 5, false));
        helper.runAtTickTime(150, () -> {
            helper.assertTrue(Superheat.stacks(husk) == 8, "stacks " + Superheat.stacks(husk));
            helper.assertTrue(near(speed(husk), 0.7), "the Mk1 took the slowness away");
            helper.succeed();
        });
    }

    @GameTest(template = RANGE, timeoutTicks = 200, batch = "splashHeatsNeighboursButNotVillagers")
    public static void splashHeatsNeighboursButNotVillagers(GameTestHelper helper) {
        TurretBaseBlockEntity turret = repeater(helper, BastionItems.PLASMA_REPEATER_TURRET.get());
        LivingEntity husk = tank(helper, TARGET, 0), behind = tank(helper, TARGET.east(), 0);
        LivingEntity villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, TARGET.north());
        helper.succeedWhen(() -> {
            helper.assertTrue(Superheat.stacks(husk) == 5 && Superheat.stacks(behind) == 5, "stacks " + Superheat.stacks(husk) + ", " + Superheat.stacks(behind));
            helper.assertTrue(Superheat.stacks(villager) == 0 && villager.getHealth() == villager.getMaxHealth(), "the villager was heated or hurt");
            GunUpgradeTests.disarm(turret);
        });
    }

    /**
     * Plasma leaves vanilla's hurt cooldown alone: a sword lands in full on a mob under fire, and still counts only once in
     * its own cooldown.
     */
    @GameTest(template = RANGE, timeoutTicks = 200, batch = "plasmaLeavesTheHurtCooldownAlone")
    public static void plasmaLeavesTheHurtCooldownAlone(GameTestHelper helper) {
        TurretBaseBlockEntity turret = repeater(helper, BastionItems.PLASMA_REPEATER_TURRET.get());
        LivingEntity husk = tank(helper, TARGET, 0);
        var player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "swordsman"));
        DamageSource sword = helper.getLevel().damageSources().playerAttack(player);
        long[] struck = {-1};
        float[] second = {0};
        helper.onEachTick(() -> {
            if (struck[0] < 0 && Superheat.stacks(husk) == 5) {
                float got = hurtFor(husk, sword, 7);
                helper.assertTrue(near(got, 8.75), "a 7 damage blow under fire came to " + got);
                struck[0] = helper.getTick();
            } else if (struck[0] >= 0 && helper.getTick() == struck[0] + 6) second[0] = hurtFor(husk, sword, 7);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(second[0] != 0, "waiting, stacks " + Superheat.stacks(husk));
            helper.assertTrue(second[0] == -1, "a second blow inside its own cooldown landed for " + second[0]);
            GunUpgradeTests.disarm(turret);
        });
    }

    /** Hitscan.aside puts the cooldown back; an ordinary turret hit starts one as before. */
    @GameTest(template = ARENA, batch = "onlyPlasmaIsAside")
    public static void onlyPlasmaIsAside(GameTestHelper helper) {
        LivingEntity husk = tank(helper, TARGET, 0);
        DamageSource plasma = BastionDamageTypes.of(helper.getLevel(), BastionDamageTypes.TURRET_PLASMA);
        Hitscan.aside(husk, () -> Hitscan.damage(husk, plasma, 5));
        helper.assertTrue(husk.invulnerableTime == 0 && husk.getHealth() == 995, "aside: cooldown " + husk.invulnerableTime + ", health " + husk.getHealth());
        Hitscan.damage(husk, plasma, 5);
        helper.assertTrue(husk.invulnerableTime == 20, "an ordinary hit: cooldown " + husk.invulnerableTime);
        helper.succeed();
    }

    /** Nothing of it is saved with the mob: loaded again it has its armour and its speed. */
    @GameTest(template = ARENA, batch = "superheatLeavesNothingBehind")
    public static void superheatLeavesNothingBehind(GameTestHelper helper) {
        LivingEntity husk = tank(helper, TARGET, 20);
        Superheat.add(husk, 8, 8, true);
        CompoundTag saved = husk.saveWithoutId(new CompoundTag());
        Husk loaded = EntityType.HUSK.create(helper.getLevel());
        loaded.load(saved);
        helper.assertTrue(loaded.getAttributeValue(Attributes.ARMOR) == 20 && speed(loaded) == 1,
                "loaded with armour " + loaded.getAttributeValue(Attributes.ARMOR) + ", speed " + speed(loaded));
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = "bossesHeatToo")
    public static void bossesHeatToo(GameTestHelper helper) {
        LivingEntity wither = helper.spawnWithNoFreeWill(EntityType.WITHER, TARGET);
        double armor = wither.getAttributeValue(Attributes.ARMOR);
        Superheat.add(wither, 5, 8, true);
        helper.assertTrue(near(speed(wither), 0.85), "the wither's speed " + speed(wither));
        helper.assertTrue(armor > 0 && near(wither.getAttributeValue(Attributes.ARMOR), armor * 0.6), "armour " + armor + " -> " + wither.getAttributeValue(Attributes.ARMOR));
        helper.assertTrue(near(hurtFor(wither, helper.getLevel().damageSources().generic(), 10), 12.5), "the wither did not take more");
        wither.discard();
        helper.succeed();
    }

    /** Molten: the full debuff without stacks, and nothing adds to it until it ends. */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "moltenKeepsTheFullDebuff")
    public static void moltenKeepsTheFullDebuff(GameTestHelper helper) {
        LivingEntity husk = tank(helper, TARGET, 20);
        Superheat.add(husk, 5, 8, true);
        Superheat.melt(husk, 40);
        Superheat.add(husk, 3, 8, true);
        helper.assertTrue(Superheat.stacks(husk) == 0 && Superheat.molten(husk), "molten with " + Superheat.stacks(husk) + " stacks");
        helper.assertTrue(near(husk.getAttributeValue(Attributes.ARMOR), 8) && near(speed(husk), 0.7), "armour " + husk.getAttributeValue(Attributes.ARMOR) + ", speed " + speed(husk));
        helper.assertTrue(near(hurtFor(husk, helper.getLevel().damageSources().generic(), 10), 14), "molten should make 10 into 14");
        helper.runAtTickTime(45, () -> {
            helper.assertTrue(!Superheat.molten(husk) && husk.getAttributeValue(Attributes.ARMOR) == 20 && speed(husk) == 1, "still molten after 45 ticks");
            Superheat.add(husk, 1, 8, true);
            helper.assertTrue(Superheat.stacks(husk) == 1, "it does not heat again");
            helper.succeed();
        });
    }

    /** What a player who comes into sight is told: view(), sent at StartTracking (the last lines catch the packet itself). */
    @GameTest(template = ARENA, batch = "superheatReachesLateWatchers")
    public static void superheatReachesLateWatchers(GameTestHelper helper) {
        LivingEntity husk = tank(helper, TARGET, 0);
        helper.assertTrue(Superheat.view(husk) == null, "a cool husk has something to tell");
        Superheat.add(husk, 4, 5, false);
        SuperheatSync view = Superheat.view(husk);
        helper.assertTrue(view != null && view.entityId() == husk.getId() && view.stacks() == 4 && view.ticks() > 90 && !view.molten(), "view " + view);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        view.encode(buf);
        helper.assertTrue(SuperheatSync.decode(buf).equals(view), "changed on the wire");
        int[] sent = {0};
        var player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "latecomer"));
        var before = player.connection;
        player.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(helper.getLevel().getServer(), new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND) {
            @Override
            public void send(net.minecraft.network.protocol.Packet<?> packet) {
                sent[0]++;
            }

            @Override
            public void send(net.minecraft.network.protocol.Packet<?> packet, @javax.annotation.Nullable net.minecraft.network.PacketSendListener listener) {
                sent[0]++;
            }
        }, player);
        MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.player.PlayerEvent.StartTracking(player, husk));
        player.connection = before;
        helper.assertTrue(sent[0] == 1, sent[0] + " packets to a player who comes into sight");
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 300, batch = "moduleWorkstationMakesPlasmaRepeaterMk2")
    public static void moduleWorkstationMakesPlasmaRepeaterMk2(GameTestHelper helper) {
        UpgradeTests.stationMakes(helper, BastionBlocks.MODULE_WORKSTATION, "plasma_repeater_turret_mk2",
                List.of(new ItemStack(BastionItems.PLASMA_REPEATER_TURRET.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK2.get())),
                BastionItems.PLASMA_REPEATER_TURRET_MK2.get());
    }

    @GameTest(template = ARENA, batch = "plasmaRepeaterMk2NeedsTheCoreResearchAndSharesTheMk1Model")
    public static void plasmaRepeaterMk2NeedsTheCoreResearchAndSharesTheMk1Model(GameTestHelper helper) {
        var mk2 = BastionItems.PLASMA_REPEATER_TURRET_MK2.get();
        helper.assertTrue(ResearchTree.unlocking(mk2).stream().anyMatch(n -> n.id().equals("augment_core_mk2")), "not opened by the Mk2 core");
        helper.assertTrue(mk2.modelName().equals("plasma_repeater_turret") && mk2.mk2() && mk2.kind() == BaseKind.STANDARD, "model " + mk2.modelName() + ", kind " + mk2.kind());
        helper.assertTrue(BastionItems.upgrades(BastionItems.PLASMA_REPEATER_TURRET.get()).get(0) == mk2, "not listed as the Repeater's upgrade");
        helper.succeed();
    }
}
