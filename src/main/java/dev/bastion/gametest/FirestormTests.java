package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.network.StormSync;
import dev.bastion.projectile.TurretRocketEntity;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.FortressTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.weapon.FirePatches;
import dev.bastion.weapon.Firestorm;
import dev.bastion.weapon.Repulsion;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponDataLoader;
import dev.bastion.weapon.types.ClusterBatteryWeapon;
import dev.bastion.weapon.types.FirestormWeapon;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/** Cataclysm Firestorm (spec 2026-12-24 mortar-upgrades): how its tornado walks, whom it hurts, and who flies. The yard is 28 x 6 x 28 inside. */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class FirestormTests {
    private static final String YARD = "yard", PIT = "pit";
    private static final Vec3 MIDDLE = new Vec3(14.5, 2, 14.5);
    private static final int Y_SKY = 230;

    private static WeaponData data() {
        return WeaponDataLoader.get(Bastion.id("firestorm"));
    }

    private static Firestorm.Rule rule() {
        return FirestormWeapon.rule(data(), 1);
    }

    /** The same storm on one spot, without the damage of its trail. */
    private static Firestorm.Rule still() {
        Firestorm.Rule r = rule();
        return new Firestorm.Rule(r.ticks(), 0, r.radius(), r.seek(), r.pulseTicks(), r.damage(), r.throwHeight(), new FirePatches.Patch(1.5f, 100, 60, 0, false)); // its trail burns for nothing
    }

    private static void start(GameTestHelper helper, Vec3 at, Firestorm.Rule rule, Predicate<Entity> canHit) {
        Firestorm.start(helper.getLevel(), helper.absoluteVec(at), rule, e -> e.isAlive() && canHit.test(e));
    }

    private static List<Vec3> storms(GameTestHelper helper) {
        return Firestorm.near(helper.getLevel(), helper.absoluteVec(MIDDLE), 20);
    }

    /** Blocks (horizontally) between the one storm here and {@code at}; 99 when there is none. */
    private static double off(GameTestHelper helper, Vec3 at) {
        List<Vec3> storms = storms(helper);
        return storms.isEmpty() ? 99 : storms.get(0).subtract(helper.absoluteVec(at)).horizontalDistance();
    }

    /** Able to move (a mob without AI is not moved by its own speed) but with nothing it wants to do. */
    private static <E extends Mob> E idle(GameTestHelper helper, EntityType<E> type, Vec3 at) {
        E mob = helper.spawn(type, at);
        Loaded.await(helper, mob.position());
        mob.goalSelector.removeAllGoals(g -> true);
        mob.targetSelector.removeAllGoals(g -> true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        mob.setHealth(1000);
        return mob;
    }

    /** One no storm moves. */
    private static <E extends Mob> E rock(GameTestHelper helper, EntityType<E> type, Vec3 at) {
        E mob = idle(helper, type, at);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        return mob;
    }

    private static void wall(GameTestHelper helper, int x, int z0, int z1, int y0, int y1) {
        for (int z = z0; z <= z1; z++) for (int y = y0; y <= y1; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE_BRICKS);
    }

    /** It crosses 0.15 blocks a tick to the nearer of two husks, and is on it after 8 blocks. */
    @GameTest(template = YARD, timeoutTicks = 100, batch = "stormWalksToTheNearest")
    public static void stormWalksToTheNearest(GameTestHelper helper) {
        LivingEntity near = rock(helper, EntityType.HUSK, MIDDLE.add(8, 0, 0)), far = rock(helper, EntityType.HUSK, MIDDLE.add(-11, 0, 0));
        helper.runAtTickTime(3, () -> start(helper, MIDDLE, rule(), e -> e == near || e == far));
        helper.runAtTickTime(28, () -> helper.assertTrue(Math.abs(off(helper, MIDDLE.add(8, 0, 0)) - 4.4) < 0.7, "after 25 ticks " + off(helper, MIDDLE.add(8, 0, 0)) + " blocks to go"));
        helper.runAtTickTime(70, () -> {
            helper.assertTrue(off(helper, MIDDLE.add(8, 0, 0)) < 0.4, "not there: " + off(helper, MIDDLE.add(8, 0, 0)));
            helper.assertTrue(near.getHealth() < 1000 && far.getHealth() == 1000, "near " + near.getHealth() + ", far " + far.getHealth());
            helper.succeed();
        });
    }

    /** A wall right across: it never gets through, and does not hurt the husk close behind it. */
    @GameTest(template = YARD, timeoutTicks = 140, batch = "stormStopsAtAWall")
    public static void stormStopsAtAWall(GameTestHelper helper) {
        wall(helper, 17, 1, 28, 2, 7);
        LivingEntity husk = rock(helper, EntityType.HUSK, new Vec3(18.6, 2, 14.5));
        helper.runAtTickTime(3, () -> start(helper, MIDDLE, rule(), e -> e == husk));
        double[] most = {0};
        helper.onEachTick(() -> storms(helper).forEach(s -> most[0] = Math.max(most[0], s.x - helper.absoluteVec(Vec3.ZERO).x)));
        helper.runAtTickTime(118, () -> {
            helper.assertTrue(most[0] > 14 && most[0] < 17, "it got to x " + most[0]);
            helper.assertTrue(husk.getHealth() == 1000, "hurt through the wall");
            helper.succeed();
        });
    }

    /** A short wall in the way: round it. */
    @GameTest(template = YARD, timeoutTicks = 140, batch = "stormGoesRoundAWall")
    public static void stormGoesRoundAWall(GameTestHelper helper) {
        wall(helper, 17, 12, 17, 2, 5);
        Vec3 spot = new Vec3(20.5, 2, 14.5);
        LivingEntity husk = rock(helper, EntityType.HUSK, spot);
        helper.runAtTickTime(3, () -> start(helper, MIDDLE, rule(), e -> e == husk));
        helper.succeedWhen(() -> helper.assertTrue(off(helper, spot) < 0.6, "still " + off(helper, spot) + " blocks off"));
    }

    /** Its shell burst on a wall, a fifth of a block off it: it walks away from there. */
    @GameTest(template = YARD, timeoutTicks = 100, batch = "stormBornAtAWallWalksOff")
    public static void stormBornAtAWallWalksOff(GameTestHelper helper) {
        wall(helper, 13, 8, 20, 2, 6);
        Vec3 spot = new Vec3(20.5, 2, 14.5);
        LivingEntity husk = rock(helper, EntityType.HUSK, spot);
        helper.runAtTickTime(3, () -> start(helper, new Vec3(14.2, 2, 14.5), rule(), e -> e == husk));
        helper.succeedWhen(() -> helper.assertTrue(off(helper, spot) < 0.6, "still " + off(helper, spot) + " blocks off"));
    }

    /** A husk walled in close by, another in the open further off: it goes for the one it sees. */
    @GameTest(template = YARD, timeoutTicks = 100, batch = "stormPrefersWhomItSees")
    public static void stormPrefersWhomItSees(GameTestHelper helper) {
        for (int x = 10; x <= 12; x++) for (int z = 13; z <= 15; z++) for (int y = 2; y <= 5; y++) if (x != 11 || z != 14 || y == 5) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE_BRICKS);
        Vec3 open = new Vec3(20.5, 2, 14.5);
        LivingEntity shut = rock(helper, EntityType.HUSK, new Vec3(11.5, 2, 14.5)), seen = rock(helper, EntityType.HUSK, open);
        helper.runAtTickTime(3, () -> start(helper, MIDDLE, rule(), e -> e == shut || e == seen));
        helper.succeedWhen(() -> helper.assertTrue(off(helper, open) < 0.6, "still " + off(helper, open) + " blocks off"));
    }

    /** One step up is no wall. */
    @GameTest(template = YARD, timeoutTicks = 100, batch = "stormClimbsOneBlock")
    public static void stormClimbsOneBlock(GameTestHelper helper) {
        for (int x = 18; x <= 24; x++) for (int z = 10; z <= 19; z++) helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
        Vec3 spot = new Vec3(20.5, 3, 14.5);
        LivingEntity husk = rock(helper, EntityType.HUSK, spot);
        helper.runAtTickTime(3, () -> start(helper, MIDDLE, rule(), e -> e == husk));
        helper.succeedWhen(() -> {
            helper.assertTrue(off(helper, spot) < 0.6, "still " + off(helper, spot) + " blocks off");
            helper.assertTrue(Math.abs(storms(helper).get(0).y - helper.absoluteVec(spot).y) < 0.1, "not up on it: " + storms(helper).get(0).y);
        });
    }

    /** On a block four high it stays: no drop that deep. */
    @GameTest(template = YARD, timeoutTicks = 100, batch = "stormStaysOffACliff")
    public static void stormStaysOffACliff(GameTestHelper helper) {
        for (int x = 12; x <= 16; x++) for (int z = 12; z <= 16; z++) for (int y = 2; y <= 5; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        LivingEntity husk = rock(helper, EntityType.HUSK, new Vec3(21.5, 2, 14.5));
        helper.runAtTickTime(3, () -> start(helper, MIDDLE.add(0, 4, 0), rule(), e -> e == husk));
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(storms(helper).size() == 1 && Math.abs(storms(helper).get(0).y - helper.absoluteVec(MIDDLE).y - 4) < 0.1, "it fell: " + storms(helper));
            helper.succeed();
        });
    }

    @GameTest(template = YARD, timeoutTicks = 160, batch = "stormEndsAfterSixSeconds")
    public static void stormEndsAfterSixSeconds(GameTestHelper helper) {
        helper.runAtTickTime(3, () -> start(helper, MIDDLE, rule(), e -> false));
        helper.runAtTickTime(120, () -> helper.assertTrue(storms(helper).size() == 1, "gone early"));
        helper.runAtTickTime(126, () -> {
            helper.assertTrue(storms(helper).isEmpty(), "still there");
            helper.succeed();
        });
    }

    /** An iron golem stands in it: 8 damage every ten ticks, and not an inch moved. */
    @GameTest(template = YARD, timeoutTicks = 100, batch = "stormHurtsEveryHalfSecond")
    public static void stormHurtsEveryHalfSecond(GameTestHelper helper) {
        LivingEntity golem = idle(helper, EntityType.IRON_GOLEM, MIDDLE);
        Vec3[] from = new Vec3[1];
        helper.runAtTickTime(3, () -> {
            from[0] = golem.position();
            start(helper, MIDDLE, still(), e -> e == golem);
        });
        helper.runAtTickTime(58, () -> {
            float took = 1000 - golem.getHealth();
            helper.assertTrue(took == 48, "it took " + took + " in 55 ticks, expected 48"); // pulses at 0, 10, .. 50
            helper.assertTrue(golem.position().distanceTo(from[0]) < 0.2, "it moved " + golem.position().distanceTo(from[0]));
            helper.succeed();
        });
    }

    /** By size and weight (user): 1.8 cubic blocks over the body's volume, less its knockback resistance; the named heavies and bosses never. */
    @GameTest(template = YARD, batch = "liftFollowsSizeAndWeight")
    public static void liftFollowsSizeAndWeight(GameTestHelper helper) {
        record Case(EntityType<? extends Mob> type, double lift) {
        }
        for (Case c : List.of(new Case(EntityType.ZOMBIE, 1), new Case(EntityType.CREEPER, 1), new Case(EntityType.SPIDER, 1), new Case(EntityType.HORSE, 0.58), new Case(EntityType.HOGLIN, 0.26),
                new Case(EntityType.RAVAGER, 0), new Case(EntityType.IRON_GOLEM, 0), new Case(EntityType.WARDEN, 0), new Case(EntityType.WITHER, 0))) {
            double lift = Repulsion.lift(c.type.create(helper.getLevel()));
            helper.assertTrue(Math.abs(lift - c.lift) < 0.02, c.type + ": " + lift + ", expected " + c.lift);
        }
        helper.succeed();
    }

    /** A husk is swept up, circles the storm twice at least up there, then is flung out seven blocks high; it comes down outside the storm with a hard landing, and is not taken again at once; two storms on one spot do no more. */
    @GameTest(template = PIT, timeoutTicks = 120, batch = "lightMobsAreThrownOnce")
    public static void lightMobsAreThrownOnce(GameTestHelper helper) {
        Vec3 at = new Vec3(12.5, 2, 6.5);
        LivingEntity husk = idle(helper, EntityType.HUSK, at.add(0.8, 0, 0));
        helper.runAtTickTime(3, () -> {
            for (int i = 0; i < 2; i++) start(helper, at, still(), e -> e == husk);
        });
        double ground = helper.absoluteVec(at).y;
        double[] top = {0};
        int[] flights = {0};
        boolean[] up = {false};
        double[] turned = {0}, last = {Double.NaN};
        helper.onEachTick(() -> {
            double y = husk.getY() - ground;
            Vec3 from = husk.position().subtract(helper.absoluteVec(at));
            double angle = Math.atan2(from.z, from.x);
            if (y > 3 && from.horizontalDistance() < 3 && !Double.isNaN(last[0])) turned[0] += Math.abs(net.minecraft.util.Mth.wrapDegrees(Math.toDegrees(angle - last[0])));
            last[0] = angle;
            top[0] = Math.max(top[0], y);
            if (y > 2 && !up[0]) flights[0]++;
            up[0] = y > 2;
        });
        helper.runAtTickTime(92, () -> {
            helper.assertTrue(turned[0] >= 540, "it circled only " + turned[0] + " degrees up there");
            helper.assertTrue(top[0] > 5.5 && top[0] < 8.5, "it flew " + top[0] + " blocks high, expected about 7");
            helper.assertTrue(flights[0] == 1, "thrown " + flights[0] + " times");
            helper.assertTrue(husk.onGround(), "still in the air at " + (husk.getY() - ground));
            helper.assertTrue(husk.position().subtract(helper.absoluteVec(at)).horizontalDistance() > 2.5, "it came down inside the storm");
            helper.succeed();
        });
    }

    /** A hoglin only staggers: a short hop outwards. */
    @GameTest(template = PIT, timeoutTicks = 80, batch = "heavyMobsOnlyStagger")
    public static void heavyMobsOnlyStagger(GameTestHelper helper) {
        Vec3 at = new Vec3(12.5, 2, 6.5);
        LivingEntity hoglin = idle(helper, EntityType.HOGLIN, at.add(0.5, 0, 0));
        helper.runAtTickTime(3, () -> start(helper, at, still(), e -> e == hoglin));
        double[] top = {0};
        helper.onEachTick(() -> top[0] = Math.max(top[0], hoglin.getY() - helper.absoluteVec(at).y));
        helper.runAtTickTime(40, () -> {
            double moved = hoglin.position().subtract(helper.absoluteVec(at.add(0.5, 0, 0))).horizontalDistance();
            helper.assertTrue(top[0] > 0.2 && top[0] < 1.2, "it hopped " + top[0]);
            helper.assertTrue(moved > 0.5 && moved < 3, "it was shoved " + moved);
            helper.succeed();
        });
    }

    /** Taken out of its grip mid-air (a teleport): the storm lets go of it. */
    @GameTest(template = PIT, timeoutTicks = 80, batch = "thrownMobMayLeave")
    public static void thrownMobMayLeave(GameTestHelper helper) {
        Vec3 at = new Vec3(8.5, 2, 6.5), away = new Vec3(20.5, 2, 6.5);
        LivingEntity husk = idle(helper, EntityType.HUSK, at.add(0.8, 0, 0));
        helper.runAtTickTime(3, () -> start(helper, at, still(), e -> e == husk));
        helper.runAtTickTime(9, () -> {
            helper.assertTrue(husk.getY() > helper.absoluteVec(at).y + 0.5, "not in the air");
            Vec3 to = helper.absoluteVec(away);
            husk.teleportTo(to.x, to.y, to.z);
            husk.setDeltaMovement(Vec3.ZERO);
        });
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(husk.position().distanceTo(helper.absoluteVec(away)) < 1, "still pulled: " + husk.position().distanceTo(helper.absoluteVec(away)));
            helper.succeed();
        });
    }

    /** Fire-proof mobs are hurt too: it is wind and debris. */
    @GameTest(template = YARD, timeoutTicks = 60, batch = "stormHurtsFireproofMobs")
    public static void stormHurtsFireproofMobs(GameTestHelper helper) {
        LivingEntity blaze = rock(helper, EntityType.BLAZE, MIDDLE);
        helper.runAtTickTime(3, () -> start(helper, MIDDLE, rule(), e -> e == blaze));
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(blaze.getHealth() < 1000, "the blaze is not hurt");
            helper.succeed();
        });
    }

    private static TurretBaseBlockEntity fortress(GameTestHelper helper, BlockPos at, int shells) {
        FortressTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(at), BastionBlocks.FORTRESS_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(at);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.FIRESTORM_TURRET.get()));
        if (shells > 0) turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.MORTAR_SHELLS.get(), shells));
        return turret;
    }

    /** With the turret's own rule: villager and tame wolf untouched and on their feet, the husk hurt, also once the turret is gone. */
    @GameTest(template = YARD, timeoutTicks = 120, batch = "stormSparesFriendsAndOutlivesItsTurret")
    public static void stormSparesFriendsAndOutlivesItsTurret(GameTestHelper helper) {
        BlockPos base = new BlockPos(3, 2, 3);
        TurretBaseBlockEntity turret = fortress(helper, base, 0);
        LivingEntity villager = idle(helper, EntityType.VILLAGER, MIDDLE.add(0.8, 0, 0)), husk = rock(helper, EntityType.HUSK, MIDDLE.add(-0.8, 0, 0));
        Wolf wolf = idle(helper, EntityType.WOLF, MIDDLE.add(0, 0, 0.9));
        wolf.setTame(true); // its health is a tame wolf's 20 from here on
        wolf.setOwnerUUID(UUID.randomUUID());
        double[] top = {0};
        helper.onEachTick(() -> top[0] = Math.max(top[0], Math.max(villager.getY(), wolf.getY()) - helper.absoluteVec(MIDDLE).y));
        helper.runAtTickTime(3, () -> FirestormWeapon.land(helper.getLevel(), helper.absoluteVec(MIDDLE), data(), 1, ClusterBatteryWeapon.rule(turret), ClusterBatteryWeapon.rule(turret), -1));
        float[] then = {0};
        helper.runAtTickTime(20, () -> {
            helper.getLevel().removeBlock(helper.absolutePos(base), false);
            then[0] = husk.getHealth();
        });
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(villager.getHealth() == 1000 && wolf.getHealth() == 20, "friends hurt: " + villager.getHealth() + ", " + wolf.getHealth());
            helper.assertTrue(top[0] < 1.3, "a friend flew " + top[0]);
            helper.assertTrue(then[0] < 1000 && husk.getHealth() < then[0], "the husk went " + then[0] + " -> " + husk.getHealth());
            helper.succeed();
        });
    }

    /** It leaves fire where it walked, on dry ground only. */
    @GameTest(template = YARD, timeoutTicks = 100, batch = "stormLeavesATrail")
    public static void stormLeavesATrail(GameTestHelper helper) {
        for (int x = 18; x <= 20; x++) for (int z = 8; z <= 21; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.WATER);
        LivingEntity husk = rock(helper, EntityType.HUSK, MIDDLE.add(9, 0, 0));
        helper.runAtTickTime(3, () -> start(helper, MIDDLE, rule(), e -> e == husk));
        helper.runAtTickTime(75, () -> {
            helper.assertTrue(off(helper, MIDDLE.add(9, 0, 0)) < 0.6, "it did not cross the water: " + off(helper, MIDDLE.add(9, 0, 0)));
            helper.assertTrue(FirePatches.near(helper.getLevel(), helper.absoluteVec(MIDDLE.add(1.5, 0, 0)), 2).size() >= 3, "no trail");
            helper.assertTrue(FirePatches.near(helper.getLevel(), helper.absoluteVec(new Vec3(19.5, 2, 14.5)), 1).isEmpty(), "fire on the water");
            helper.succeed();
        });
    }

    /** The whole turret under open sky: 4 shells, one shot at a crowd 24 blocks away, and the storm stands in it. */
    @GameTest(template = YARD, timeoutTicks = 260, batch = "firestormShellsACrowd")
    public static void firestormShellsACrowd(GameTestHelper helper) {
        int y = Y_SKY - helper.absolutePos(BlockPos.ZERO).getY();
        BlockPos base = new BlockPos(3, y + 1, 7);
        ChunkPos a = new ChunkPos(helper.absolutePos(new BlockPos(0, y, 0))), b = new ChunkPos(helper.absolutePos(new BlockPos(34, y, 14)));
        Runnable[] chunks = new Runnable[2];
        for (int on = 0; on < 2; on++) {
            boolean force = on == 0;
            chunks[on] = () -> {
                for (int x = Math.min(a.x, b.x); x <= Math.max(a.x, b.x); x++) for (int z = Math.min(a.z, b.z); z <= Math.max(a.z, b.z); z++) helper.getLevel().setChunkForced(x, z, force);
            };
        }
        chunks[0].run();
        for (int x : new int[]{0, 34}) for (int z : new int[]{0, 14}) Loaded.await(helper, helper.absoluteVec(new Vec3(x, y + 1, z)));
        AABB around = new AABB(helper.absolutePos(new BlockPos(17, y, 7))).inflate(80);
        helper.getLevel().getEntitiesOfClass(Mob.class, around).forEach(Entity::discard);
        for (int x = 0; x < 34; x++) for (int z = 0; z < 15; z++) {
            for (int up = 1; up < 8; up++) helper.setBlock(new BlockPos(x, y + up, z), Blocks.AIR);
            helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        }
        TurretBaseBlockEntity turret = fortress(helper, base, 4);
        Vec3 crowd = new Vec3(28.5, y + 1, 7.5);
        LivingEntity[] husks = new LivingEntity[4];
        for (int i = 0; i < 4; i++) husks[i] = rock(helper, EntityType.HUSK, crowd.add(i % 2, 0, i / 2));
        helper.succeedWhen(() -> {
            List<Vec3> storms = Firestorm.near(helper.getLevel(), helper.absoluteVec(crowd), 4);
            helper.assertTrue(!storms.isEmpty(), "no storm yet, state " + turret.state() + ", shells in the air "
                    + helper.getLevel().getEntitiesOfClass(TurretRocketEntity.class, around).size());
            helper.assertTrue(turret.inventory().getStackInSlot(TurretInventory.AMMO_START).isEmpty(), "ammo left");
            for (LivingEntity husk : husks) helper.assertTrue(husk.getHealth() < 975, "the blast took only " + (1000 - husk.getHealth()));
            turret.inventory().setStackInSlot(TurretInventory.WEAPON, ItemStack.EMPTY);
            helper.getLevel().getEntitiesOfClass(Mob.class, around).forEach(Entity::discard);
            helper.getLevel().destroyBlock(helper.absolutePos(base), false);
            chunks[1].run();
        });
    }

    @GameTest(template = YARD, batch = "stormSyncRoundTrips")
    public static void stormSyncRoundTrips(GameTestHelper helper) {
        StormSync sent = new StormSync(7, new Vec3(1.5, 64, -2.25), 2.5f, 87);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        sent.encode(buf);
        helper.assertTrue(sent.equals(StormSync.decode(buf)) && buf.readableBytes() == 0, "changed on the way");
        helper.succeed();
    }
}
