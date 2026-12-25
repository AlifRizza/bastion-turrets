package dev.bastion.dev;

import dev.bastion.Bastion;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.TurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretHitboxEntity;
import dev.bastion.turret.TurretInventory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import java.util.ArrayList;
import java.util.function.Consumer;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.entity.PartEntity;
import dev.bastion.turret.targeting.TargetFilter;
import dev.bastion.api.TurretHitEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Method;
import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Predicate;

/**
 * Dev-only: turrets against other content mods (-PwithCompatMods). Each test passes at once when its mod is not in
 * the run. Fungal Infection: Spore mobs are shot and attack turrets, and its Howitzer leaves turrets standing; TaCZ
 * bullets can hit a turret's hitbox.
 */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class CompatModTests {
    private static final String ARENA = "arena";
    private static final BlockPos BASE = new BlockPos(2, 2, 3);
    private static final ResourceLocation INFECTED = new ResourceLocation("spore", "inf_human");
    /** Xersian's grazer (../Xersian, -PwithXersian): a 2x2 creature whose head, neck and tail are Anatomy part entities. */
    private static final ResourceLocation GRAZER = new ResourceLocation("xersian", "grazer");

    /** MmmMmmMmmMmm's Target Dummy (-PwithDummy): a passive mob that records the damage it takes (DPS). */
    private static final ResourceLocation DUMMY = new ResourceLocation("dummmmmmy", "target_dummy");

    private static TurretBaseBlockEntity gunTurret(GameTestHelper helper, boolean armed) {
        helper.setBlock(BASE, BastionBlocks.TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(BASE);
        if (armed) {
            turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.GUN_TURRET.get()));
            turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.CREATIVE_AMMO.get()));
        }
        return turret;
    }

    @SuppressWarnings("unchecked")
    private static EntityType<Mob> mob(EntityType<?> type) {
        return (EntityType<Mob>) type;
    }

    /**
     * The Howitzer's bombs (Utilities.explodeCircle), its bulldozing (grief) and its stomp take the stone round a turret,
     * never the turret or the stone it stands on (mixin/compat, user 2026-10-27).
     */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "sporeSparesTurrets")
    public static void sporeSparesTurrets(GameTestHelper helper) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("spore")) {
            helper.succeed();
            return;
        }
        BlockPos platform = new BlockPos(6, 3, 3), turret = platform.above();
        List<BlockPos> round = List.of(platform.east(), platform.west(), turret.north());
        ServerLevel level = helper.getLevel();
        Method blast = Class.forName("com.Harbinger.Spore.ExtremelySusThings.Utilities").getMethod("explodeCircle", ServerLevel.class,
                Entity.class, BlockPos.class, double.class, float.class, double.class, Predicate.class);
        Entity howitzer = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("spore", "howitzer")).create(level);
        howitzer.moveTo(Vec3.atCenterOf(helper.absolutePos(turret)));
        Method grief = howitzer.getClass().getDeclaredMethod("grief", AABB.class);
        Method stomp = howitzer.getClass().getDeclaredMethod("damageStomp", Level.class, BlockPos.class, double.class, double.class);
        grief.setAccessible(true);
        stomp.setAccessible(true);
        for (String what : List.of("blast", "grief", "stomp")) {
            for (BlockPos p : round) helper.setBlock(p, Blocks.STONE);
            helper.setBlock(platform, Blocks.STONE);
            helper.setBlock(turret, BastionBlocks.TURRET_BASE.get().defaultBlockState().setValue(TurretBaseBlock.FACING, Direction.UP));
            switch (what) {
                case "blast" -> blast.invoke(null, level, null, helper.absolutePos(turret), 2.5, 0f, 10.0, (Predicate<Entity>) e -> false);
                case "grief" -> grief.invoke(howitzer, new AABB(helper.absolutePos(platform)).inflate(1.5));
                // 30 % a block, only blocks with air under them (the platform, the stone beside it): 40 stomps take any of them.
                default -> {
                    for (int i = 0; i < 40; i++) stomp.invoke(howitzer, level, helper.absolutePos(platform), 3.0, 0.0);
                }
            }
            helper.assertBlockPresent(BastionBlocks.TURRET_BASE.get(), turret);
            helper.assertTrue(helper.getBlockState(platform).is(Blocks.STONE), "the " + what + " took the turret's platform");
            helper.assertTrue(round.stream().anyMatch(p -> !helper.getBlockState(p).is(Blocks.STONE)), "the " + what + " took nothing at all");
        }
        helper.succeed();
    }

    /**
     * Xersian's grazer is a creature, so the turret gets a rule to shoot it: it is hit, every TurretHitEvent names the grazer
     * as its target, and any part a hit reports is one of that grazer's (0.5.2 part entities, with the real Anatomy mob).
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "xersianGrazerIsShotThroughItsParts")
    public static void xersianGrazerIsShotThroughItsParts(GameTestHelper helper) {
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(GRAZER);
        if (!ForgeRegistries.ENTITY_TYPES.containsKey(GRAZER) || type == null) {
            helper.succeed();
            return;
        }
        TurretBaseBlockEntity turret = gunTurret(helper, true);
        TargetFilter filter = turret.filter().copy();
        filter.rules.put(GRAZER, TargetFilter.Rule.ALWAYS);
        turret.setFilter(filter);
        LivingEntity grazer = helper.spawnWithNoFreeWill(mob(type), new BlockPos(9, 2, 3));
        List<TurretHitEvent> hits = new ArrayList<>();
        Consumer<TurretHitEvent> onHit = event -> {
            if (event.getTarget() == grazer || event.getHitPart() instanceof PartEntity<?> part && part.getParent() == grazer) hits.add(event);
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, TurretHitEvent.class, onHit);
        helper.succeedWhen(() -> {
            helper.assertTrue(!hits.isEmpty(), "no hit on the grazer, state " + turret.state() + ", target " + turret.target());
            for (TurretHitEvent hit : hits) {
                helper.assertTrue(hit.getTarget() == grazer, "a hit names " + hit.getTarget() + " as the target");
                helper.assertTrue(hit.getHitPart() == null || hit.getHitPart() instanceof PartEntity<?> part && part.getParent() == grazer,
                        "a hit reports a part of something else: " + hit.getHitPart());
            }
            MinecraftForge.EVENT_BUS.unregister(onHit);
            turret.inventory().setStackInSlot(TurretInventory.WEAPON, ItemStack.EMPTY);
        });
    }

    /** A Spore Infected Human in range is a hostile target: the turret shoots it. */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "sporeMobIsShot")
    public static void sporeMobIsShot(GameTestHelper helper) {
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(INFECTED);
        if (!ForgeRegistries.ENTITY_TYPES.containsKey(INFECTED) || type == null) {
            helper.succeed();
            return;
        }
        TurretBaseBlockEntity turret = gunTurret(helper, true);
        LivingEntity infected = helper.spawnWithNoFreeWill(mob(type), new BlockPos(9, 2, 3));
        helper.succeedWhen(() -> {
            helper.assertTrue(infected.getHealth() < infected.getMaxHealth() || !infected.isAlive(), "never shot, state " + turret.state());
            turret.inventory().setStackInSlot(TurretInventory.WEAPON, ItemStack.EMPTY);
        });
    }

    /** An unarmed turret and a free-willed Infected Human: it walks up and damages the turret. */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = "sporeMobAttacksTurret")
    public static void sporeMobAttacksTurret(GameTestHelper helper) {
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(INFECTED);
        if (!ForgeRegistries.ENTITY_TYPES.containsKey(INFECTED) || type == null) {
            helper.succeed();
            return;
        }
        TurretBaseBlockEntity turret = gunTurret(helper, false);
        Mob infected = helper.spawn(mob(type), new BlockPos(8, 2, 3));
        helper.succeedWhen(() -> helper.assertTrue(turret.health() < turret.maxHealth(),
                "turret untouched; the infected targets " + infected.getTarget()));
    }

    /**
     * A TaCZ bullet a husk fires at a Repulsor Dome comes back and hurts the husk (spec 2026-12-24, 6): TaCZ looks for its
     * victims itself, along the bullet's own motion, without the vanilla impact event.
     */
    @GameTest(template = "yard", timeoutTicks = 60, batch = "taczBulletsAreDeflected")
    public static void taczBulletsAreDeflected(GameTestHelper helper) throws ReflectiveOperationException {
        Class<?> bulletClass, pair;
        try {
            bulletClass = Class.forName("com.tacz.guns.entity.EntityKineticBullet");
            pair = Class.forName("com.tacz.guns.resource.pojo.data.gun.ExtraDamage$DistanceDamagePair");
        } catch (ClassNotFoundException absent) {
            helper.succeed();
            return;
        }
        BlockPos dome = new BlockPos(14, 2, 14);
        dev.bastion.turret.LargeTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(dome), BastionBlocks.LARGE_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(dome);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.REPULSOR_DOME_TURRET.get()));
        turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.CREATIVE_AMMO.get()));
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(2, 2, 15));
        Projectile bullet = (Projectile) bulletClass.getConstructor(EntityType.class, Level.class)
                .newInstance(ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("tacz", "bullet")), helper.getLevel());
        bullet.setOwner(husk);
        java.util.LinkedList<Object> damage = new java.util.LinkedList<>();
        damage.add(pair.getConstructor(float.class, float.class).newInstance(1000f, 6f));
        Vec3 from = helper.absoluteVec(new Vec3(3.5, 3.4, 15.5));
        for (var set : java.util.Map.<String, Object>of("damageAmount", damage, "distanceAmount", 1000f, "damageModifier", 1f, "life", 100,
                "speed", 6f, "pierce", 1, "startPos", from, "gunId", new ResourceLocation("tacz", "ak47"), "gunDisplayId", new ResourceLocation("tacz", "ak47_display"), "ammoId", new ResourceLocation("tacz", "762x39")).entrySet()) {
            java.lang.reflect.Field field = bulletClass.getDeclaredField(set.getKey());
            field.setAccessible(true);
            field.set(bullet, set.getValue());
        }
        bullet.setPos(from);
        bullet.setDeltaMovement(6, 0, 0);
        helper.runAtTickTime(20, () -> helper.getLevel().addFreshEntity(bullet));
        helper.succeedWhen(() -> helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "the husk was not hit by its own bullet: bullet at "
                + bullet.position().subtract(from) + ", removed " + bullet.isRemoved()));
    }

    /**
     * TaCZ picks what its bullets hit with EntityUtil.findEntityOnPath (entities that are isPickable and not spectators).
     * A path straight through a turret's hitbox must find the hitbox, or gun bullets fly through turrets.
     */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "taczBulletsFindTurrets")
    public static void taczBulletsFindTurrets(GameTestHelper helper) throws ReflectiveOperationException {
        Class<?> util;
        try {
            util = Class.forName("com.tacz.guns.util.EntityUtil");
        } catch (ClassNotFoundException absent) {
            helper.succeed();
            return;
        }
        gunTurret(helper, true);
        helper.succeedWhen(() -> { // the hitbox appears within 20 ticks
            List<TurretHitboxEntity> hitboxes = helper.getLevel().getEntitiesOfClass(TurretHitboxEntity.class, new AABB(helper.absolutePos(BASE)).inflate(2));
            helper.assertTrue(hitboxes.size() == 1, "expected one turret hitbox, found " + hitboxes.size());
            Vec3 centre = hitboxes.get(0).getBoundingBox().getCenter();
            Projectile probe = new Arrow(EntityType.ARROW, helper.getLevel());
            Vec3 from = centre.add(-5, 0, 0), to = centre.add(5, 0, 0);
            probe.setPos(from);
            probe.setDeltaMovement(to.subtract(from)); // TaCZ searches the bullet's box swept by its motion
            Object hit;
            try {
                hit = util.getMethod("findEntityOnPath", Projectile.class, Vec3.class, Vec3.class).invoke(null, probe, from, to);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            helper.assertTrue(hit != null, "a TaCZ bullet path through the turret found nothing (the hitbox is not pickable)");
        });
    }

    /** A Target Dummy 4 blocks in front of an armed Gun Turret, and every TurretHitEvent on it. */
    private static List<TurretHitEvent> dummyUnderFire(GameTestHelper helper, TurretBaseBlockEntity turret, Consumer<Consumer<TurretHitEvent>> keep) {
        Entity dummy = dummy(helper, new Vec3(6.5, 2, 3.5));
        List<TurretHitEvent> hits = new ArrayList<>();
        Consumer<TurretHitEvent> listener = event -> {
            if (event.getTarget() == dummy) hits.add(event);
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, TurretHitEvent.class, listener);
        keep.accept(listener);
        return hits;
    }

    /** A Target Dummy at {@code at} (relative), facing the turret. */
    private static LivingEntity dummy(GameTestHelper helper, Vec3 at) {
        LivingEntity dummy = (LivingEntity) ForgeRegistries.ENTITY_TYPES.getValue(DUMMY).create(helper.getLevel());
        Vec3 pos = helper.absoluteVec(at);
        dummy.moveTo(pos.x, pos.y, pos.z, 90, 0);
        helper.getLevel().addFreshEntity(dummy);
        return dummy;
    }

    /**
     * A player watching the dummy from 4.5 blocks: a FakePlayer (its connection swallows packets; a GameTest mock player's
     * has no channel) joined to the level so it is among its players, keeping every DPS figure that lands on its action bar
     * (-1 for any other message).
     */
    private static ServerPlayer watcher(GameTestHelper helper, String name, List<Float> dps) {
        ServerPlayer watcher = new net.minecraftforge.common.util.FakePlayer(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(name.getBytes()), name)) {
            @Override
            public void displayClientMessage(net.minecraft.network.chat.Component message, boolean actionBar) {
                if (actionBar) dps.add(dpsIn(message));
            }
        };
        Vec3 near = helper.absoluteVec(new Vec3(4.5, 2, 6.5));
        watcher.moveTo(near.x, near.y, near.z);
        helper.getLevel().addNewPlayer(watcher);
        return watcher;
    }

    /**
     * Ends a dummy test, passed or not: the hit listeners off, the turret disarmed and the watcher gone, so no later test
     * meets them. Run it on success; it also runs on its own a tick before {@code timeout} (a test that is about to fail).
     */
    private static Runnable cleanup(GameTestHelper helper, int timeout, List<Consumer<TurretHitEvent>> listeners,
                                    @Nullable TurretBaseBlockEntity turret, @Nullable ServerPlayer watcher) {
        boolean[] done = {false};
        Runnable cleanup = () -> {
            if (done[0]) return;
            done[0] = true;
            listeners.forEach(MinecraftForge.EVENT_BUS::unregister);
            if (turret != null) turret.inventory().setStackInSlot(TurretInventory.WEAPON, ItemStack.EMPTY);
            if (watcher != null) helper.getLevel().removePlayerImmediately(watcher, Entity.RemovalReason.DISCARDED);
        };
        helper.runAtTickTime(timeout - 1, cleanup);
        return cleanup;
    }

    /** Whether the dummy shows its numbers and DPS to anyone (its PlayersTracker has a player). */
    private static boolean tracksPlayers(Entity dummy) {
        try {
            var field = dummy.getClass().getDeclaredField("playersTracker");
            field.setAccessible(true);
            Object tracker = field.get(dummy);
            var has = tracker.getClass().getDeclaredMethod("hasPlayers");
            has.setAccessible(true);
            return (boolean) has.invoke(tracker);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Whether the dummy's vanilla combat tracker is in a fight: the dummy counts DPS only then. */
    private static boolean inCombat(LivingEntity dummy) {
        try {
            return net.minecraftforge.fml.util.ObfuscationReflectionHelper.findField(net.minecraft.world.damagesource.CombatTracker.class, "f_19281_")
                    .getBoolean(dummy.getCombatTracker());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The dummy's DPS_mode (MmmMmmMmmMmm's common config): DYNAMIC, STATIC or OFF. */
    private static String dpsMode() {
        try {
            Object setting = Class.forName("net.mehvahdjukaar.dummmmmmy.configs.CommonConfigs").getField("DYNAMIC_DPS").get(null);
            return String.valueOf(((java.util.function.Supplier<?>) setting).get());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Turrets shoot MmmMmmMmmMmm's Target Dummy with the default filter (it is passive, but in the tag
     * bastion:always_targeted, user 2026-11-22: to measure DPS on it).
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "turretsShootTargetDummies")
    public static void turretsShootTargetDummies(GameTestHelper helper) {
        if (!ModList.get().isLoaded("dummmmmmy")) {
            helper.succeed();
            return;
        }
        TurretBaseBlockEntity turret = gunTurret(helper, true);
        List<Consumer<TurretHitEvent>> listener = new ArrayList<>();
        List<TurretHitEvent> hits = dummyUnderFire(helper, turret, listener::add);
        Runnable cleanup = cleanup(helper, 100, listener, turret, null);
        helper.succeedWhen(() -> {
            helper.assertTrue(hits.size() >= 2, hits.size() + " hits on the dummy, turret " + turret.state());
            cleanup.run();
        });
    }

    /** A Never rule for the dummy in a turret's filter still spares it (the tag only changes the default). */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "aNeverRuleSparesTargetDummies")
    public static void aNeverRuleSparesTargetDummies(GameTestHelper helper) {
        if (!ModList.get().isLoaded("dummmmmmy")) {
            helper.succeed();
            return;
        }
        TurretBaseBlockEntity turret = gunTurret(helper, true);
        turret.filter().rules.put(DUMMY, TargetFilter.Rule.NEVER);
        List<Consumer<TurretHitEvent>> listener = new ArrayList<>();
        List<TurretHitEvent> hits = dummyUnderFire(helper, turret, listener::add);
        Runnable cleanup = cleanup(helper, 100, listener, turret, null);
        helper.runAtTickTime(80, () -> {
            cleanup.run();
            helper.assertTrue(hits.isEmpty(), "a Never rule still let " + hits.size() + " shots at the dummy");
            helper.succeed();
        });
    }

    /**
     * The dummy shows damage numbers and its DPS only to players it tracks, and tracks a player only when one hits it:
     * before a turret hurts it, the players within 32 blocks are tracked, so a player watching sees the turret's numbers.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "targetDummyShowsTurretDamageToPlayersNearby")
    public static void targetDummyShowsTurretDamageToPlayersNearby(GameTestHelper helper) {
        if (!ModList.get().isLoaded("dummmmmmy")) {
            helper.succeed();
            return;
        }
        ServerPlayer watcher = watcher(helper, "bastion_dps_watcher", new ArrayList<>());
        TurretBaseBlockEntity turret = gunTurret(helper, true);
        List<Consumer<TurretHitEvent>> listener = new ArrayList<>();
        List<TurretHitEvent> hits = dummyUnderFire(helper, turret, listener::add);
        Runnable cleanup = cleanup(helper, 100, listener, turret, watcher);
        helper.succeedWhen(() -> {
            helper.assertTrue(!hits.isEmpty(), "no hit on the dummy yet");
            helper.assertTrue(tracksPlayers(hits.get(0).getTarget()), "the dummy tracks no player after " + hits.size() + " turret hits: nobody sees the numbers");
            cleanup.run();
        });
    }

    /**
     * The dummy's DPS (its action bar message to the players it tracks) counts only while its combat tracker is in combat,
     * and vanilla starts combat only for an attacker that is a living entity; a turret is none. Turret damage starts it from
     * the first hit that lands, so the fight is no older than that hit, and (DPS_mode DYNAMIC, the default) a player near a
     * dummy under turret fire reads a DPS above zero (user 2026-11-22).
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "targetDummyShowsTurretDpsToPlayersNearby")
    public static void targetDummyShowsTurretDpsToPlayersNearby(GameTestHelper helper) {
        if (!ModList.get().isLoaded("dummmmmmy")) {
            helper.succeed();
            return;
        }
        List<Float> dps = new ArrayList<>();
        ServerPlayer watcher = watcher(helper, "bastion_dps_reader", dps);
        TurretBaseBlockEntity turret = gunTurret(helper, true);
        List<Consumer<TurretHitEvent>> listener = new ArrayList<>();
        List<TurretHitEvent> hits = dummyUnderFire(helper, turret, listener::add);
        Runnable cleanup = cleanup(helper, 100, listener, turret, watcher);
        long[] firstHit = {-1};
        boolean dynamic = dpsMode().equals("DYNAMIC");
        helper.succeedWhen(() -> {
            if (firstHit[0] < 0 && !hits.isEmpty()) firstHit[0] = helper.getTick(); // seen within a tick of the hit
            helper.assertTrue(hits.size() >= 2, hits.size() + " hits on the dummy yet");
            LivingEntity dummy = (LivingEntity) hits.get(0).getTarget();
            helper.assertTrue(inCombat(dummy), "after " + hits.size() + " turret hits the dummy is in no fight: it counts no DPS");
            long since = helper.getTick() - firstHit[0];
            helper.assertTrue(dummy.getCombatTracker().getCombatDuration() <= since + 2,
                    "the dummy's fight is " + dummy.getCombatTracker().getCombatDuration() + " ticks old, the first hit " + since);
            if (dynamic) helper.assertTrue(dps.stream().anyMatch(d -> d > 0), "after " + hits.size() + " turret hits the watcher read no DPS: " + dps);
            cleanup.run();
        });
    }

    /**
     * A turret hit that lands nothing (another mod cancels it, the dummy is recharging, armour or absorption takes it all)
     * starts no fight: vanilla would never end one begun without damage taken, and the next fight's DPS would be spread
     * over the time since. The next hit that lands starts it.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "aTurretHitThatLandsNothingStartsNoFightOnADummy")
    public static void aTurretHitThatLandsNothingStartsNoFightOnADummy(GameTestHelper helper) {
        if (!ModList.get().isLoaded("dummmmmmy")) {
            helper.succeed();
            return;
        }
        LivingEntity dummy = dummy(helper, new Vec3(6.5, 2, 3.5));
        Consumer<net.minecraftforge.event.entity.living.LivingAttackEvent> cancel = event -> {
            if (event.getEntity() == dummy) event.setCanceled(true);
        };
        helper.runAtTickTime(2, () -> {
            MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, net.minecraftforge.event.entity.living.LivingAttackEvent.class, cancel);
            try {
                dev.bastion.weapon.Hitscan.damage(dummy, helper.getLevel(), 5);
            } finally {
                MinecraftForge.EVENT_BUS.unregister(cancel);
            }
            helper.assertFalse(inCombat(dummy), "a cancelled turret hit started a fight on the dummy");
            dev.bastion.weapon.Hitscan.damage(dummy, helper.getLevel(), 5);
            helper.assertTrue(inCombat(dummy), "a turret hit that landed started no fight on the dummy");
            helper.succeed();
        });
    }

    /**
     * The Arrow Launcher's arrows hurt through vanilla's arrow code, not Hitscan.damage: on a dummy they too show to the
     * players nearby and start its fight (review 2026-11-22). A launcher with arrows in the pit (room for its volleys, as in
     * EarlyTurretTests), a dummy 13 blocks off, a watcher beside the dummy.
     */
    @GameTest(template = "pit", timeoutTicks = 200, batch = "arrowLauncherHitsOnADummyShowToPlayersNearby")
    public static void arrowLauncherHitsOnADummyShowToPlayersNearby(GameTestHelper helper) {
        if (!ModList.get().isLoaded("dummmmmmy")) {
            helper.succeed();
            return;
        }
        BlockPos at = new BlockPos(2, 2, 6);
        helper.setBlock(at, BastionBlocks.MAKESHIFT_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(at);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.ARROW_LAUNCHER.get()));
        turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(net.minecraft.world.item.Items.ARROW, 64));
        ServerPlayer watcher = watcher(helper, "bastion_arrow_watcher", new ArrayList<>());
        Vec3 near = helper.absoluteVec(new Vec3(13.5, 2, 9.5));
        watcher.moveTo(near.x, near.y, near.z);
        LivingEntity dummy = dummy(helper, new Vec3(15.5, 2, 6.5));
        Runnable cleanup = cleanup(helper, 200, List.of(), turret, watcher);
        java.util.Set<String> seen = new java.util.LinkedHashSet<>(); // what the turret did, before the cleanup disarms it
        helper.onEachTick(() -> {
            if (turret.inventory().weaponData() != null) {
                seen.add(turret.state() + (turret.target() == dummy ? " at the dummy" : turret.target() == null ? "" : " at " + turret.target()));
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(dummy.getLastDamageSource() != null, "no arrow has hit the dummy yet: turret " + seen + ", arrows "
                    + helper.getLevel().getEntitiesOfClass(dev.bastion.projectile.TurretArrowEntity.class, dummy.getBoundingBox().inflate(30)).size());
            helper.assertTrue(tracksPlayers(dummy), "an Arrow Launcher hit on the dummy tracks no player: nobody sees its numbers");
            helper.assertTrue(inCombat(dummy), "an Arrow Launcher hit on the dummy started no fight: no DPS");
            cleanup.run();
        });
    }

    /**
     * A Brood spider's bite is vanilla mob melee (Mob.doHurtTarget), not Hitscan.damage: on a dummy it too shows to the
     * players nearby (review 2026-11-22). Bites given directly (its AI picks its own moment) until one lands.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "broodSpiderBitesOnADummyShowToPlayersNearby")
    public static void broodSpiderBitesOnADummyShowToPlayersNearby(GameTestHelper helper) {
        if (!ModList.get().isLoaded("dummmmmmy")) {
            helper.succeed();
            return;
        }
        ServerPlayer watcher = watcher(helper, "bastion_bite_watcher", new ArrayList<>());
        LivingEntity dummy = dummy(helper, new Vec3(6.5, 2, 3.5));
        dev.bastion.unit.BroodSpiderEntity spider = dev.bastion.unit.BroodSpiderEntity.spawn(helper.getLevel(), helper.absoluteVec(new Vec3(7.5, 2, 3.5)),
                helper.absolutePos(new BlockPos(11, 2, 3)), new TargetFilter(), null,
                new dev.bastion.unit.SpiderStats(16, 0.27f, 8, 20, 16, 15, 4, 200, 5, 8, 60));
        Runnable cleanup = cleanup(helper, 40, List.of(), null, watcher);
        helper.runAtTickTime(39, spider::discard);
        boolean[] bit = {false};
        helper.succeedWhen(() -> {
            if (!bit[0] && helper.getTick() >= 3) bit[0] = spider.doHurtTarget(dummy); // until one lands
            helper.assertTrue(bit[0], "no bite of the spider has landed on the dummy yet");
            helper.assertTrue(tracksPlayers(dummy), "a spider's bite on the dummy tracks no player: nobody sees its numbers");
            spider.discard();
            cleanup.run(); // after the asserts: the watcher leaving untracks it
        });
    }

    /**
     * The dummy turns its own gravity off every tick to stand still, and a mob without gravity counts as a flyer: then the
     * ground-only weapons (Arrow Launcher, Mortar, Javelin, Brood spiders) would never aim at it and their DPS could not be
     * measured. It counts as standing on the ground (tag bastion:grounded); the Anti-Air still leaves it be.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "aTargetDummyStandsOnTheGround")
    public static void aTargetDummyStandsOnTheGround(GameTestHelper helper) {
        if (!ModList.get().isLoaded("dummmmmmy")) {
            helper.succeed();
            return;
        }
        LivingEntity dummy = dummy(helper, new Vec3(6.5, 2, 3.5));
        helper.runAtTickTime(3, () -> { // past its first tick, which turns its gravity off
            helper.assertTrue(dummy.isNoGravity(), "the dummy keeps its gravity: this test no longer tests anything");
            helper.assertFalse(dev.bastion.turret.targeting.TargetSelector.flyingKind(dummy), "a Target Dummy counts as a flyer");
            helper.succeed();
        });
    }

    /**
     * The Anti-Air shoots the Target Dummy only once it hangs high up (dummy_min_height, 10 blocks above the pivot; user
     * 2026-12-12 "boleh hanya jika posisi dummy berada jauh diatas"): a dummy on the ground 6 blocks ahead is never shot,
     * one 12 blocks above the pivot (standing on a block) is.
     */
    @GameTest(template = "pit", timeoutTicks = 240, batch = "antiAirShootsTheDummyOnlyHighUp")
    public static void antiAirShootsTheDummyOnlyHighUp(GameTestHelper helper) {
        if (!ModList.get().isLoaded("dummmmmmy")) {
            helper.succeed();
            return;
        }
        BlockPos at = new BlockPos(2, 2, 5);
        dev.bastion.turret.LargeTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(at), BastionBlocks.LARGE_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(at);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.ANTI_AIR_TURRET.get()));
        turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.CREATIVE_AMMO.get()));
        LivingEntity ground = dummy(helper, new Vec3(9.5, 2, 6));
        List<Entity> high = new ArrayList<>();
        List<Entity> hit = new ArrayList<>();
        Consumer<TurretHitEvent> listener = event -> hit.add(event.getTarget());
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, TurretHitEvent.class, listener);
        Runnable cleanup = cleanup(helper, 240, List.of(listener), turret, null);
        helper.runAtTickTime(80, () -> { // the ground dummy alone for 80 ticks, then one high up
            // on a block (a dummy over air breaks itself), far enough out that the shot passes beside that block
            int feet = (int) Math.ceil(helper.relativeVec(turret.pivot(turret.inventory().weaponData())).y + 12);
            helper.setBlock(new BlockPos(15, feet - 1, 5), Blocks.STONE);
            high.add(dummy(helper, new Vec3(15.5, feet, 5.5)));
        });
        helper.succeedWhen(() -> {
            helper.assertFalse(hit.contains(ground), "the Anti-Air shot a target dummy on the ground");
            helper.assertTrue(!high.isEmpty() && hit.contains(high.get(0)), "no hit on the dummy 12 blocks up yet, turret " + turret.state() + " at " + turret.target());
            cleanup.run();
        });
    }

    /** The DPS figure in one of the dummy's messages ("message.dummmmmmy.dps" with the number), or -1 for any other. */
    private static float dpsIn(net.minecraft.network.chat.Component message) {
        if (message.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text) {
            if (text.getKey().equals("message.dummmmmmy.dps") && text.getArgs().length > 0) {
                try {
                    return Float.parseFloat(String.valueOf(text.getArgs()[0]).replace(',', '.'));
                } catch (NumberFormatException e) {
                    return -1;
                }
            }
            for (Object arg : text.getArgs()) {
                if (arg instanceof net.minecraft.network.chat.Component inner && dpsIn(inner) >= 0) return dpsIn(inner);
            }
        }
        return -1;
    }

    /** The Rail-Cannon's slug on every body part of Xersian's mobs (user 2026-12-25): the part takes it and the body still takes it whole. */
    /** A piercing shot that a Mourn's barrier stops has ended there: its weapon is told, as at the end of its range (the Supernova's ball goes off). */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "barrierEndsAShotProperly")
    public static void barrierEndsAShotProperly(GameTestHelper helper) {
        ResourceLocation id = new ResourceLocation("xersian", "mourn");
        if (!ForgeRegistries.ENTITY_TYPES.containsKey(id)) {
            helper.succeed();
            return;
        }
        Mob mourn = helper.spawnWithNoFreeWill(mob(ForgeRegistries.ENTITY_TYPES.getValue(id)), new BlockPos(7, 2, 3));
        List<Vec3> ends = new ArrayList<>();
        List<Vec3> starts = new ArrayList<>(), ways = new ArrayList<>();
        helper.runAtTickTime(5, () -> {
            for (int up = 1; up < 9; up++) {
                starts.add(mourn.position().add(-5, 0.3 * up, 0));
                ways.add(new Vec3(1, 0, 0));
            }
            dev.bastion.weapon.Bullets.launch(dev.bastion.weapon.Bullets.create(helper.getLevel(), starts, ways, 1, 9, 5, e -> e == mourn, new dev.bastion.weapon.Bullets.Hit() {
                @Override
                public void hit(dev.bastion.weapon.Bullets.Bullet bullet, net.minecraft.world.phys.EntityHitResult hit) {
                }

                @Override
                public void expired(dev.bastion.weapon.Bullets.Bullet bullet, Vec3 at) {
                    ends.add(at);
                }
            }));
        });
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(ends.size() == starts.size(), ends.size() + " of " + starts.size() + " shots told where they ended");
            helper.assertTrue(ends.stream().anyMatch(at -> at.x < mourn.getX() + 2), "no barrier stopped one");
            mourn.discard();
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 60, batch = "xersianMobsTakeTheWholeSlug")
    public static void xersianMobsTakeTheWholeSlug(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        // A shot through a gap in the Mourn's turning slabs hits nothing: Anatomy cancels it, and whether one is there depends on the clock.
        boolean[] gap = new boolean[1];
        Consumer<net.minecraftforge.event.entity.living.LivingHurtEvent> gaps = event -> gap[0] = event.isCanceled();
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, net.minecraftforge.event.entity.living.LivingHurtEvent.class, gaps);
        for (String name : new String[]{"grazer", "rhask", "mourn", "tank", "brute", "perayap"}) {
            ResourceLocation id = new ResourceLocation("xersian", name);
            if (!ForgeRegistries.ENTITY_TYPES.containsKey(id)) continue;
            var source = dev.bastion.damage.BastionDamageTypes.of(helper.getLevel(), dev.bastion.damage.BastionDamageTypes.TURRET_RAIL);
            for (int aim = 0; aim < 16; aim++) {
                LivingEntity mob = helper.spawnWithNoFreeWill(mob(ForgeRegistries.ENTITY_TYPES.getValue(id)), new BlockPos(6, 2, 3));
                mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
                mob.setHealth(1000);
                PartEntity<?>[] parts = mob.getParts() == null ? new PartEntity<?>[0] : mob.getParts();
                AABB box = aim < 4 ? mob.getBoundingBox() : aim - 4 < parts.length ? parts[aim - 4].getBoundingBox() : null;
                if (box != null) { // four heights of its own box, then every piece
                    Vec3 at = aim < 4 ? new Vec3(box.minX, box.minY + (0.1 + 0.25 * aim) * box.getYsize(), box.getCenter().z) : box.getCenter();
                    gap[0] = false;
                    boolean hurt = dev.bastion.weapon.Hitscan.damage(mob, source, 400, at, new Vec3(1, 0, 0), new ResourceLocation(Bastion.MOD_ID, "oblivion"), aim < 4 ? null : parts[aim - 4]);
                    if (hurt && !gap[0] && mob.isAlive() && mob.getHealth() > 601) wrong.add(name + " " + (aim < 4 ? "height " + aim : "piece " + (aim - 4)) + " lost " + (1000 - mob.getHealth()));
                }
                mob.discard();
            }
        }
        MinecraftForge.EVENT_BUS.unregister(gaps);
        helper.assertTrue(wrong.isEmpty(), "of 400: " + wrong);
        helper.succeed();
    }
}
