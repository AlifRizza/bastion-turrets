package dev.bastion.gametest;

import dev.bastion.Bastion;
import dev.bastion.damage.BastionExplosion;
import dev.bastion.network.ClusterSplit;
import dev.bastion.projectile.TurretRocketEntity;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.registry.BastionSounds;
import dev.bastion.turret.BaseKind;
import dev.bastion.turret.FortressTurretBaseBlock;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.ManualControl;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.turret.targeting.TargetFilter;
import dev.bastion.weapon.Bullets;
import dev.bastion.weapon.StatSheet;
import dev.bastion.weapon.WeaponDataLoader;
import dev.bastion.weapon.types.ClusterBatteryWeapon;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Devastator Cluster Battery (0.6.2, Mk3 of the Salvo Pod, spec 2026-12-22): four parent rockets split over the densest
 * crowd into 24 bomblets, lower under a roof, never without room or a way in. As in JavelinTests, each test builds a stone
 * platform high up at Y_SKY under open sky, clears it first and runs in its own batch; its chunks are forced, so mobs and
 * rockets tick on all of it.
 */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class ClusterBatteryTests {
    private static final String ARENA = "arena";
    private static final int Y_SKY = 230, LENGTH = 44, WIDTH = 30, CEILING = 18;

    private static BlockPos sky(GameTestHelper helper, int x, int y, int z) {
        return new BlockPos(x, Y_SKY - helper.absolutePos(BlockPos.ZERO).getY() + y, z);
    }

    private static BlockPos core(GameTestHelper helper) {
        return sky(helper, 4, 1, 14);
    }

    private static AABB around(GameTestHelper helper) {
        Vec3 centre = helper.absoluteVec(Vec3.atCenterOf(core(helper)));
        return new AABB(centre, centre).inflate(90);
    }

    private static void force(GameTestHelper helper, boolean on) {
        ChunkPos a = new ChunkPos(helper.absolutePos(sky(helper, 0, 0, 0))), b = new ChunkPos(helper.absolutePos(sky(helper, LENGTH, 0, WIDTH)));
        for (int x = Math.min(a.x, b.x); x <= Math.max(a.x, b.x); x++) {
            for (int z = Math.min(a.z, b.z); z <= Math.max(a.z, b.z); z++) helper.getLevel().setChunkForced(x, z, on);
        }
        if (!on) return;
        for (double x : new double[]{0, LENGTH}) for (double z : new double[]{0, WIDTH}) Loaded.await(helper, helper.absoluteVec(Vec3.atLowerCornerOf(sky(helper, 0, 1, 0)).add(x, 0, z)));
    }

    private static void clear(GameTestHelper helper) {
        helper.getLevel().getEntitiesOfClass(Mob.class, around(helper)).forEach(Entity::discard);
        helper.getLevel().getEntitiesOfClass(TurretRocketEntity.class, around(helper)).forEach(Entity::discard);
    }

    private static TurretBaseBlockEntity battery(GameTestHelper helper, int rockets) {
        force(helper, true);
        clear(helper);
        for (int x = 0; x < LENGTH; x++) {
            for (int z = 0; z < WIDTH; z++) {
                for (int y = 1; y < CEILING; y++) helper.setBlock(sky(helper, x, y, z), Blocks.AIR);
                helper.setBlock(sky(helper, x, 0, z), Blocks.STONE);
            }
        }
        return place(helper, core(helper), rockets);
    }

    private static TurretBaseBlockEntity place(GameTestHelper helper, BlockPos at, int rockets) {
        LargeTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(at), BastionBlocks.LARGE_TURRET_BASE.get());
        TurretBaseBlockEntity turret = (TurretBaseBlockEntity) helper.getBlockEntity(at);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.CLUSTER_BATTERY_TURRET.get()));
        load(turret, rockets);
        return turret;
    }

    private static void load(TurretBaseBlockEntity turret, int rockets) {
        turret.inventory().setStackInSlot(TurretInventory.AMMO_START, rockets == 0 ? ItemStack.EMPTY : new ItemStack(BastionItems.ROCKETS.get(), rockets));
    }

    private static int rockets(TurretBaseBlockEntity turret) {
        return turret.inventory().getStackInSlot(TurretInventory.AMMO_START).getCount();
    }

    private static void done(GameTestHelper helper) {
        clear(helper);
        for (int z = 0; z < WIDTH; z++) helper.getLevel().destroyBlock(helper.absolutePos(sky(helper, 4, 1, z)), false);
        force(helper, false);
    }

    /** A sturdy husk that stays where it is; {@code x} and {@code z} from the battery. */
    private static LivingEntity husk(GameTestHelper helper, double x, double z) {
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityType.HUSK, Vec3.atBottomCenterOf(core(helper)).add(x, 0, z));
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        husk.setHealth(1000);
        return husk;
    }

    private static List<LivingEntity> crowd(GameTestHelper helper, int count, double x, double z) {
        List<LivingEntity> out = new ArrayList<>();
        for (int i = 0; i < count; i++) out.add(husk(helper, x + i % 2, z + i / 2));
        return out;
    }

    private static List<TurretRocketEntity> flying(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(TurretRocketEntity.class, around(helper), r -> r.dropPoint() != null);
    }

    /** Stone over the floor: a slab {@code height} blocks of air above it, from x0 to x1 (from the battery) over the whole width given. */
    private static void roof(GameTestHelper helper, int height, int x0, int x1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) helper.setBlock(core(helper).offset(x, height, z), Blocks.STONE);
    }

    /** Every parent rocket's last position before it split, the tick it was first seen, and the most bomblets in the air at once. */
    private static final class Watch {
        final Map<Integer, Vec3> last = new HashMap<>();
        final Map<Integer, Long> first = new HashMap<>();
        int bomblets;

        Watch(GameTestHelper helper) {
            helper.onEachTick(() -> {
                for (TurretRocketEntity rocket : flying(helper)) {
                    last.put(rocket.getId(), rocket.position());
                    first.putIfAbsent(rocket.getId(), helper.getTick());
                }
                bomblets = Math.max(bomblets, Bullets.active(helper.getLevel()));
            });
        }
    }

    /** Blast damage an entity takes; unregister with stop(). */
    private static final class Blasts {
        final List<Float> amounts = new ArrayList<>();
        private final Consumer<LivingHurtEvent> listener;

        Blasts(LivingEntity target) {
            listener = event -> {
                if (event.getEntity() == target && event.getSource().is(BastionExplosion.TURRET_BLAST)) amounts.add(event.getAmount());
            };
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingHurtEvent.class, listener);
        }

        double total() {
            return amounts.stream().mapToDouble(Float::doubleValue).sum();
        }

        void stop() {
            MinecraftForge.EVENT_BUS.unregister(listener);
        }
    }

    // --- item -----------------------------------------------------------------------------------

    @GameTest(template = "range", batch = "clusterNeedsTheLargeBase")
    public static void clusterNeedsTheLargeBase(GameTestHelper helper) {
        BlockPos core = new BlockPos(12, 2, 6), large = new BlockPos(2, 2, 5), small = new BlockPos(20, 2, 2);
        FortressTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(core), BastionBlocks.FORTRESS_TURRET_BASE.get());
        LargeTurretBaseBlock.placeAt(helper.getLevel(), helper.absolutePos(large), BastionBlocks.LARGE_TURRET_BASE.get());
        helper.setBlock(small, BastionBlocks.TURRET_BASE.get());
        ItemStack battery = new ItemStack(BastionItems.CLUSTER_BATTERY_TURRET.get());
        helper.assertTrue(((TurretBaseBlockEntity) helper.getBlockEntity(large)).inventory().isItemValid(TurretInventory.WEAPON, battery), "a Large base refuses the Cluster Battery");
        helper.assertTrue(!((TurretBaseBlockEntity) helper.getBlockEntity(core)).inventory().isItemValid(TurretInventory.WEAPON, battery), "a Fortress takes the Cluster Battery");
        helper.assertTrue(!((TurretBaseBlockEntity) helper.getBlockEntity(small)).inventory().isItemValid(TurretInventory.WEAPON, battery), "a small base takes the Cluster Battery");
        helper.assertTrue(BastionItems.CLUSTER_BATTERY_TURRET.get().kind() == BaseKind.LARGE, "kind " + BastionItems.CLUSTER_BATTERY_TURRET.get().kind());
        helper.assertTrue(BastionItems.upgrades(BastionItems.ROCKET_LAUNCHER_TURRET.get()).equals(
                List.of(BastionItems.ROCKET_LAUNCHER_TURRET_MK2.get(), BastionItems.CLUSTER_BATTERY_TURRET.get())),
                "Salvo Pod upgrades: " + BastionItems.upgrades(BastionItems.ROCKET_LAUNCHER_TURRET.get()));
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 400, batch = "assemblerMakesTheClusterBattery")
    public static void assemblerMakesTheClusterBattery(GameTestHelper helper) {
        UpgradeTests.stationMakes(helper, BastionBlocks.PART_ASSEMBLER, "cluster_battery_turret",
                List.of(new ItemStack(BastionItems.ROCKET_LAUNCHER_TURRET_MK2.get()), new ItemStack(BastionItems.AUGMENT_CORE_MK3.get()),
                        new ItemStack(BuiltInRegistries.ITEM.get(Bastion.id("cluster_tubes"))), new ItemStack(BuiltInRegistries.ITEM.get(Bastion.id("cluster_warheads")))),
                BastionItems.CLUSTER_BATTERY_TURRET.get());
    }

    @GameTest(template = ARENA, batch = "clusterAbilityNamesItsNumbers")
    public static void clusterAbilityNamesItsNumbers(GameTestHelper helper) {
        Object[] args = new ClusterBatteryWeapon().abilityArgs(WeaponDataLoader.get(Bastion.id("cluster_battery")));
        helper.assertTrue(Arrays.equals(args, new Object[]{"24", "80", "12", "4", "8", "5"}), "ability args " + Arrays.toString(args));
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = "clusterSplitSurvivesTheWire")
    public static void clusterSplitSurvivesTheWire(GameTestHelper helper) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        new ClusterSplit(42, new Vec3(100, 80, -30), new float[]{1.25f, 1.5f}, new int[]{7, 900}, new Vec3[]{new Vec3(103, 68, -28), new Vec3(98, 68, -35)}, 0x3DFF6E).encode(buf);
        ClusterSplit back = ClusterSplit.decode(buf);
        helper.assertTrue(back.rocket() == 42 && back.at().equals(new Vec3(100, 80, -30)) && Arrays.equals(back.speeds(), new float[]{1.25f, 1.5f})
                && Arrays.equals(back.bullets(), new int[]{7, 900}) && back.ends()[1].distanceTo(new Vec3(98, 68, -35)) < 1e-3, "decoded " + back);
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = "clusterSoundsAreRegistered")
    public static void clusterSoundsAreRegistered(GameTestHelper helper) {
        for (var sound : List.of(BastionSounds.CLUSTER_FIRE, BastionSounds.CLUSTER_TAIL, BastionSounds.CLUSTER_SPLIT, BastionSounds.CLUSTER_BOMBLET)) {
            helper.assertTrue(sound.isPresent(), "missing sound " + sound.getId());
        }
        try (var in = ClusterBatteryTests.class.getResourceAsStream("/assets/bastion/sounds.json")) {
            var json = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            for (String key : List.of("cluster.fire", "cluster.tail", "cluster.split", "cluster.bomblet")) {
                helper.assertTrue(json.has(key), "sounds.json has no " + key);
                for (var entry : json.getAsJsonObject(key).getAsJsonArray("sounds")) {
                    String file = "/assets/bastion/sounds/" + entry.getAsJsonObject().get("name").getAsString().substring("bastion:".length()) + ".ogg";
                    helper.assertTrue(ClusterBatteryTests.class.getResource(file) != null, key + " has no file " + file);
                }
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        helper.succeed();
    }

    // --- pattern and damage ---------------------------------------------------------------------

    /** Nowhere within 9 blocks of the middle is farther than a blast radius (3.5) from the nearest of the 24 landing points. */
    @GameTest(template = ARENA, batch = "clusterCoversItsAreaEvenly")
    public static void clusterCoversItsAreaEvenly(GameTestHelper helper) {
        for (int seed = 0; seed < 50; seed++) {
            List<Vec3> points = ClusterBatteryWeapon.pattern(Vec3.ZERO, 10, 24, RandomSource.create(seed));
            helper.assertTrue(points.size() == 24, points.size() + " points");
            for (double x = -9; x <= 9; x += 0.5) {
                for (double z = -9; z <= 9; z += 0.5) {
                    if (x * x + z * z > 81) continue;
                    Vec3 spot = new Vec3(x, 0, z);
                    double nearest = points.stream().mapToDouble(p -> p.distanceTo(spot)).min().orElseThrow();
                    helper.assertTrue(nearest <= 3.5, "seed " + seed + ": " + spot + " is " + nearest + " from the nearest bomblet");
                }
            }
        }
        helper.succeed();
    }

    /** One bomblet onto a husk: up to its 80, most of it; nothing 4 blocks off. And one that meets a phantom on its way bursts there. */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "clusterBombDealsItsDamage")
    public static void clusterBombDealsItsDamage(GameTestHelper helper) {
        TurretBaseBlockEntity turret = battery(helper, 0);
        Blasts under = new Blasts(husk(helper, 14, 0)), beside = new Blasts(husk(helper, 14, 4.6));
        LivingEntity phantom = helper.spawnWithNoFreeWill(EntityType.PHANTOM, Vec3.atBottomCenterOf(core(helper)).add(24, 6, 0));
        ((Mob) phantom).setNoAi(true);
        phantom.setInvulnerable(false);
        Blasts flyer = new Blasts(phantom);
        ClusterBatteryWeapon.Bomblet bomblet = new ClusterBatteryWeapon.Bomblet(helper.getLevel(), turret.inventory().weaponData().damage(), 3.5f, 0.3f, ClusterBatteryWeapon.rule(turret));
        helper.runAfterDelay(20, () -> { // the chunks just forced have their entities by then
            for (double x : new double[]{14, 24}) {
                Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(core(helper)).add(x, 0, 0));
                ClusterBatteryWeapon.release(-1, at.add(0, 12, 0), List.of(at), bomblet, RandomSource.create(1));
            }
        });
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(under.amounts.size() == 1 && under.amounts.get(0) > 50 && under.amounts.get(0) <= 80, "a bomblet on a husk dealt " + under.amounts);
            helper.assertTrue(beside.amounts.isEmpty(), "a bomblet reached 4.6 blocks: " + beside.amounts);
            helper.assertTrue(flyer.amounts.size() == 1, "a bomblet fell through a phantom: " + flyer.amounts);
            under.stop();
            beside.stop();
            flyer.stop();
            done(helper);
            helper.succeed();
        });
    }

    /** A bomblet that runs into a wall bursts just off its face: on the face itself, clients find the wall instead of the ground below. */
    @GameTest(template = ARENA, batch = "clusterBombBurstsOffTheWall")
    public static void clusterBombBurstsOffTheWall(GameTestHelper helper) {
        TurretBaseBlockEntity turret = battery(helper, 0);
        LivingEntity husk = husk(helper, 14, 0);
        Blasts blasts = new Blasts(husk);
        ClusterBatteryWeapon.Bomblet bomblet = new ClusterBatteryWeapon.Bomblet(helper.getLevel(), 80, 3.5f, 0, ClusterBatteryWeapon.rule(turret));
        helper.runAfterDelay(20, () -> {
            Vec3 middle = husk.getBoundingBox().getCenter(), way = new Vec3(1, 0, 0);
            bomblet.blocked(Bullets.create(helper.getLevel(), List.of(middle), List.of(way), 1, 4, 0, e -> true, bomblet).get(0), middle.add(2, 0, 0));
            blasts.stop();
            helper.assertTrue(blasts.amounts.size() == 1 && Math.abs(blasts.amounts.get(0) - 80 * (1 - 1.9 / 3.5)) < 0.1,
                    "a bomblet on a wall 2 blocks off dealt " + blasts.amounts + ", expected " + 80 * (1 - 1.9 / 3.5));
            done(helper);
            helper.succeed();
        });
    }

    /** Planning a volley beside terrain that is not loaded (an Overwatch crosshair) leaves it unloaded. */
    @GameTest(template = ARENA, batch = "clusterPlanLoadsNoChunks")
    public static void clusterPlanLoadsNoChunks(GameTestHelper helper) {
        TurretBaseBlockEntity turret = battery(helper, 4);
        helper.runAfterDelay(20, () -> {
            BlockPos core = turret.getBlockPos();
            int x = core.getX() >> 4, z = core.getZ() >> 4;
            while (helper.getLevel().hasChunk(x, z)) x++;
            int edge = x;
            List<Integer> unloaded = java.util.stream.IntStream.rangeClosed(z - 1, z + 1).filter(i -> !helper.getLevel().hasChunk(edge, i)).boxed().toList();
            ClusterBatteryWeapon.Volley volley = ClusterBatteryWeapon.plan(turret, turret.inventory().weaponData(), new Vec3(edge * 16 - 3, core.getY(), core.getZ() + 0.5));
            helper.assertTrue(volley != null, "no volley " + (edge * 16 - 3 - core.getX()) + " blocks off");
            for (int i : unloaded) helper.assertTrue(!helper.getLevel().hasChunk(edge, i), "planning loaded chunk " + edge + ", " + i);
            done(helper);
            helper.succeed();
        });
    }

    // --- volley ---------------------------------------------------------------------------------

    /** Open sky: four rockets in one tick for four Rockets, all split 12 above the target, 24 bomblets. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "clusterFiresFourRocketsThatSplitTwelveUp")
    public static void clusterFiresFourRocketsThatSplitTwelveUp(GameTestHelper helper) {
        TurretBaseBlockEntity turret = battery(helper, 4);
        LivingEntity target = husk(helper, 24, 0);
        Watch watch = new Watch(helper);
        Blasts blasts = new Blasts(target);
        helper.succeedWhen(() -> {
            helper.assertTrue(!blasts.amounts.isEmpty() && flying(helper).isEmpty(), "waiting for the blasts, state " + turret.state());
            helper.assertTrue(watch.first.size() == 4 && watch.first.values().stream().distinct().count() == 1, "rockets first seen at " + watch.first.values());
            helper.assertTrue(rockets(turret) == 0, rockets(turret) + " Rockets left of 4");
            for (Vec3 at : watch.last.values()) helper.assertTrue(Math.abs(at.y - target.getY() - 12) < 0.5, "split " + (at.y - target.getY()) + " above the target");
            helper.assertTrue(watch.bomblets == 24, watch.bomblets + " bomblets, expected 24");
            blasts.stop();
            done(helper);
        });
    }

    /** Under a roof 8 up: they split a block below it, over a smaller area, and the roof stays whole. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "clusterSplitsLowerUnderARoof")
    public static void clusterSplitsLowerUnderARoof(GameTestHelper helper) {
        TurretBaseBlockEntity turret = battery(helper, 4);
        roof(helper, 8, 10, 34, -12, 12);
        LivingEntity target = husk(helper, 22, 0);
        Watch watch = new Watch(helper);
        Blasts blasts = new Blasts(target);
        ClusterBatteryWeapon.Volley volley = ClusterBatteryWeapon.plan(turret, turret.inventory().weaponData(), target.position());
        helper.assertTrue(volley != null && Math.abs(volley.spread() - 10 * 7 / 12.0) < 0.01, "volley under the roof: " + volley);
        helper.succeedWhen(() -> {
            helper.assertTrue(!blasts.amounts.isEmpty() && flying(helper).isEmpty(), "waiting for the blasts, state " + turret.state());
            helper.assertTrue(watch.last.size() == 4, watch.last.size() + " rockets");
            for (Vec3 at : watch.last.values()) helper.assertTrue(Math.abs(at.y - target.getY() - 7) < 0.5, "split " + (at.y - target.getY()) + " above the target");
            for (int x = 10; x <= 34; x++) for (int z = -12; z <= 12; z++) helper.assertBlockPresent(Blocks.STONE, core(helper).offset(x, 8, z));
            blasts.stop();
            done(helper);
        });
    }

    /** Overlapping bomblets count in full (user 2026-12-22 14:00): under a low roof one volley gives more than five bomblets' worth (80 each). */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "clusterStacksWithoutACap")
    public static void clusterStacksWithoutACap(GameTestHelper helper) {
        TurretBaseBlockEntity turret = battery(helper, 4);
        roof(helper, 5, 14, 30, -8, 8);
        Blasts blasts = new Blasts(husk(helper, 22, 0));
        helper.succeedWhen(() -> {
            helper.assertTrue(blasts.total() > 400, "one volley dealt " + blasts.total() + " under a 5-block roof, state " + turret.state());
            blasts.stop();
            done(helper);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 260, batch = "clusterRefusesTooLittleRoom")
    public static void clusterRefusesTooLittleRoom(GameTestHelper helper) {
        TurretBaseBlockEntity turret = battery(helper, 4);
        roof(helper, 3, 16, 28, -6, 6);
        husk(helper, 22, 0);
        helper.runAtTickTime(200, () -> {
            helper.assertTrue(rockets(turret) == 4 && flying(helper).isEmpty(), "fired into 3 blocks of room, " + rockets(turret) + " Rockets left");
            done(helper);
            helper.succeed();
        });
    }

    /** A wall 6 high between them: over it, and it still stands. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "clusterFiresOverAWall")
    public static void clusterFiresOverAWall(GameTestHelper helper) {
        TurretBaseBlockEntity turret = battery(helper, 4);
        for (int z = -14; z <= 15; z++) for (int y = 0; y < 6; y++) helper.setBlock(core(helper).offset(8, y, z), Blocks.STONE);
        Blasts blasts = new Blasts(husk(helper, 24, 0));
        helper.succeedWhen(() -> {
            helper.assertTrue(!blasts.amounts.isEmpty(), "nothing came over the wall, state " + turret.state());
            for (int z = -14; z <= 15; z++) for (int y = 0; y < 6; y++) helper.assertBlockPresent(Blocks.STONE, core(helper).offset(8, y, z));
            blasts.stop();
            done(helper);
        });
    }

    /** A closed box 8 high round the target: room enough, no way in. */
    @GameTest(template = ARENA, timeoutTicks = 260, batch = "clusterRefusesABlockedPath")
    public static void clusterRefusesABlockedPath(GameTestHelper helper) {
        TurretBaseBlockEntity turret = battery(helper, 4);
        roof(helper, 8, 16, 28, -6, 6);
        for (int i = -6; i <= 6; i++) {
            for (int y = 0; y < 8; y++) {
                for (BlockPos at : List.of(new BlockPos(22 + i, y, -6), new BlockPos(22 + i, y, 6), new BlockPos(16, y, i), new BlockPos(28, y, i))) {
                    helper.setBlock(core(helper).offset(at), Blocks.STONE);
                }
            }
        }
        husk(helper, 22, 0);
        helper.runAtTickTime(200, () -> {
            helper.assertTrue(rockets(turret) == 4 && turret.target() == null, "aimed at a walled-in target, " + rockets(turret) + " Rockets left");
            done(helper);
            helper.succeed();
        });
    }

    /** A wall 5 high two blocks off: the lower tubes sit under the barrel's axis, and their rockets clear it too. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "clusterClearsACloseWallWithEveryTube")
    public static void clusterClearsACloseWallWithEveryTube(GameTestHelper helper) {
        TurretBaseBlockEntity turret = battery(helper, 4);
        for (int z = -14; z <= 15; z++) for (int y = 0; y < 5; y++) helper.setBlock(core(helper).offset(3, y, z), Blocks.STONE);
        LivingEntity target = husk(helper, 27, 0);
        Watch watch = new Watch(helper);
        helper.succeedWhen(() -> {
            helper.assertTrue(watch.last.size() == 4 && flying(helper).isEmpty(), "waiting for the volley, state " + turret.state());
            for (Vec3 at : watch.last.values()) helper.assertTrue(Math.abs(at.y - target.getY() - 12) < 0.5, "a rocket ended " + (at.y - target.getY()) + " above the target's feet, at " + at);
            done(helper);
        });
    }

    /** Sixteen spots of husks in a closed box, one husk outside it: the box is tried and passed over, not tried for ever. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "anUnreachableCrowdDoesNotHideAReachableOne")
    public static void anUnreachableCrowdDoesNotHideAReachableOne(GameTestHelper helper) {
        TurretBaseBlockEntity turret = battery(helper, 4);
        roof(helper, 8, 16, 34, -10, 8);
        for (int i = 0; i <= 18; i++) {
            for (int y = 0; y < 8; y++) {
                for (BlockPos at : List.of(new BlockPos(16 + i, y, -10), new BlockPos(16 + i, y, 8), new BlockPos(16, y, i - 10), new BlockPos(34, y, i - 10))) {
                    helper.setBlock(core(helper).offset(at), Blocks.STONE);
                }
            }
        }
        List<LivingEntity> shut = new ArrayList<>();
        for (int i = 0; i < 16; i++) shut.add(husk(helper, 19 + i % 4 * 4, -7 + i / 4 * 4));
        LivingEntity open = husk(helper, 12, 13);
        StatSheet stats = StatSheet.of(turret.inventory().weaponData(), turret.tier());
        int tries = new ClusterBatteryWeapon().rank(turret, shut, stats).size();
        turret.weaponState().missedSearches = 0;
        helper.assertTrue(tries == 12, tries + " crowds tried in one search, expected 12 of the 16");
        helper.succeedWhen(() -> {
            helper.assertTrue(turret.target() == open, "target " + turret.target() + ", expected the husk outside the box");
            done(helper);
        });
    }

    // --- picking a crowd ------------------------------------------------------------------------

    @GameTest(template = ARENA, timeoutTicks = 200, batch = "clusterPicksTheDensestCrowd")
    public static void clusterPicksTheDensestCrowd(GameTestHelper helper) {
        TurretBaseBlockEntity turret = battery(helper, 4);
        crowd(helper, 2, 11, -8);
        List<LivingEntity> dense = crowd(helper, 6, 28, 6);
        helper.succeedWhen(() -> {
            helper.assertTrue(turret.target() != null && dense.contains(turret.target()), "target " + turret.target() + ", not one of the six");
            done(helper);
        });
    }

    /** The crowd another battery's rockets are on their way to goes last. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "secondBatteryTakesAnotherCrowd")
    public static void secondBatteryTakesAnotherCrowd(GameTestHelper helper) {
        TurretBaseBlockEntity first = battery(helper, 4);
        List<LivingEntity> six = crowd(helper, 6, 24, -11), four = crowd(helper, 4, 24, 10);
        first.setEnabled(false); // until both crowds are there to be counted: the chunks were only just forced
        helper.runAfterDelay(20, () -> first.setEnabled(true));
        TurretBaseBlockEntity[] second = new TurretBaseBlockEntity[1];
        LivingEntity[] picked = new LivingEntity[1];
        helper.onEachTick(() -> {
            if (second[0] == null && !flying(helper).isEmpty()) second[0] = place(helper, core(helper).offset(0, 0, 8), 4);
            if (second[0] != null && picked[0] == null) picked[0] = (LivingEntity) second[0].target();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(picked[0] != null, "the second battery has no target yet");
            helper.assertTrue(four.contains(picked[0]), "the second battery picked " + (six.contains(picked[0]) ? "the crowd already shelled" : "" + picked[0]));
            done(helper);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 200, batch = "clusterNeverAimsAtFlyers")
    public static void clusterNeverAimsAtFlyers(GameTestHelper helper) {
        TurretBaseBlockEntity turret = battery(helper, 4);
        ((Mob) helper.spawnWithNoFreeWill(EntityType.PHANTOM, Vec3.atBottomCenterOf(core(helper)).add(20, 4, 0))).setNoAi(true);
        husk(helper, 5, 0); // inside min_range
        helper.runAtTickTime(120, () -> {
            helper.assertTrue(turret.target() == null && rockets(turret) == 4, "target " + turret.target() + ", " + rockets(turret) + " Rockets left");
            done(helper);
            helper.succeed();
        });
    }

    /** 400 mobs cost about four times what 100 do, not sixteen, all in one packed crowd. Best of several, taken in turns. */
    @GameTest(template = ARENA, batch = "densestCrowdIsCheapForHundreds")
    public static void densestCrowdIsCheapForHundreds(GameTestHelper helper) {
        List<LivingEntity> mobs = new ArrayList<>();
        for (int i = 0; i < 400; i++) {
            LivingEntity husk = EntityType.HUSK.create(helper.getLevel());
            husk.setPos(helper.absoluteVec(new Vec3(i % 20 * 0.7, 2, i / 20 * 0.7)));
            mobs.add(husk);
        }
        List<LivingEntity> few = mobs.subList(0, 100);
        long best100 = Long.MAX_VALUE, best400 = Long.MAX_VALUE;
        for (int i = 0; i < 60; i++) {
            long t0 = System.nanoTime();
            for (int k = 0; k < 20; k++) ClusterBatteryWeapon.densest(few, 10);
            long t1 = System.nanoTime();
            for (int k = 0; k < 20; k++) ClusterBatteryWeapon.densest(mobs, 10);
            long t2 = System.nanoTime();
            best100 = Math.min(best100, t1 - t0);
            best400 = Math.min(best400, t2 - t1);
        }
        helper.assertTrue(best400 < 8 * best100, "400 mobs took " + best400 / (double) best100 + " times as long as 100");
        helper.succeed();
    }

    // --- who gets hurt, ammo, timing ------------------------------------------------------------

    @GameTest(template = ARENA, timeoutTicks = 300, batch = "clusterSparesNonTargets")
    public static void clusterSparesNonTargets(GameTestHelper helper) {
        TurretBaseBlockEntity turret = battery(helper, 4);
        List<LivingEntity> husks = crowd(helper, 6, 22, 0);
        LivingEntity villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, Vec3.atBottomCenterOf(core(helper)).add(22.5, 0, 3.5));
        Watch watch = new Watch(helper);
        helper.succeedWhen(() -> {
            helper.assertTrue(watch.bomblets > 0 && flying(helper).isEmpty() && Bullets.active(helper.getLevel()) == 0, "waiting for the volley, state " + turret.state());
            helper.assertTrue(husks.stream().anyMatch(h -> h.getHealth() < h.getMaxHealth()), "no husk was hurt");
            helper.assertTrue(villager.getHealth() == villager.getMaxHealth(), "the villager has " + villager.getHealth());
            for (int x = 0; x < LENGTH; x++) {
                for (int z = 0; z < WIDTH; z++) {
                    helper.assertBlockPresent(Blocks.STONE, sky(helper, x, 0, z));
                    helper.assertTrue(!(helper.getBlockState(sky(helper, x, 1, z)).getBlock() instanceof BaseFireBlock), "a bomblet lit a fire");
                }
            }
            done(helper);
        });
    }

    /** Three Rockets: it waits and spends none; the fourth sets it off. */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = "clusterWaitsForFourRockets")
    public static void clusterWaitsForFourRockets(GameTestHelper helper) {
        TurretBaseBlockEntity turret = battery(helper, 3);
        husk(helper, 22, 0);
        helper.runAtTickTime(120, () -> {
            helper.assertTrue(rockets(turret) == 3 && flying(helper).isEmpty(), "fired with three Rockets, " + rockets(turret) + " left");
            load(turret, 4);
        });
        helper.runAtTickTime(121, () -> helper.succeedWhen(() -> {
            helper.assertTrue(rockets(turret) == 0, rockets(turret) + " Rockets left, state " + turret.state());
            done(helper);
        }));
    }

    @GameTest(template = ARENA, timeoutTicks = 500, batch = "clusterCyclesEvery160Ticks")
    public static void clusterCyclesEvery160Ticks(GameTestHelper helper) {
        TurretBaseBlockEntity turret = battery(helper, 8);
        husk(helper, 22, 0);
        Watch watch = new Watch(helper);
        int[] idle = {0};
        helper.onEachTick(() -> {
            if (!watch.first.isEmpty() && turret.target() == null) idle[0]++;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(idle[0] == 0, "without a target for " + idle[0] + " ticks between volleys (picking its crowd anew)");
            List<Long> ticks = watch.first.values().stream().distinct().sorted().toList();
            helper.assertTrue(ticks.size() >= 2, "volleys at " + ticks + ", state " + turret.state());
            helper.assertTrue(Math.abs(ticks.get(1) - ticks.get(0) - 160) <= 2, "volleys " + (ticks.get(1) - ticks.get(0)) + " ticks apart");
            done(helper);
        });
    }

    /** A wall raised in front of rockets already flying: they split against it, it stands, nothing gets past. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "aParentHittingABlockSplitsThere")
    public static void aParentHittingABlockSplitsThere(GameTestHelper helper) {
        battery(helper, 4);
        LivingEntity target = husk(helper, 30, 0);
        Watch watch = new Watch(helper);
        boolean[] walled = {false};
        int[] firstId = {0};
        helper.onEachTick(() -> {
            if (walled[0] || flying(helper).isEmpty()) return;
            walled[0] = true;
            firstId[0] = nextBulletId(helper);
            for (int z = -14; z <= 15; z++) for (int y = 0; y < 34; y++) helper.setBlock(core(helper).offset(16, y, z), Blocks.STONE);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(walled[0] && flying(helper).isEmpty() && Bullets.active(helper.getLevel()) == 0, "waiting for the rockets");
            double wall = helper.absoluteVec(Vec3.atLowerCornerOf(core(helper).offset(16, 0, 0))).x;
            for (Vec3 at : watch.last.values()) helper.assertTrue(at.x < wall, "a rocket got to " + (at.x - wall) + " past the wall");
            int bomblets = nextBulletId(helper) - firstId[0] - 1;
            helper.assertTrue(bomblets == 24, bomblets + " bomblets came out of the rockets, expected 24");
            helper.assertTrue(target.getHealth() == target.getMaxHealth(), "bomblets got through the wall");
            for (int z = -14; z <= 15; z++) {
                for (int y = 0; y < 34; y++) {
                    helper.assertBlockPresent(Blocks.STONE, core(helper).offset(16, y, z));
                    helper.setBlock(core(helper).offset(16, y, z), Blocks.AIR);
                }
            }
            done(helper);
        });
    }

    /** The id the next bullet in the level gets (a bullet made here and never launched takes one). */
    private static int nextBulletId(GameTestHelper helper) {
        return Bullets.create(helper.getLevel(), List.of(Vec3.ZERO), List.of(new Vec3(0, 1, 0)), 1, 1, 0, e -> false, (bullet, hit) -> {
        }).get(0).id;
    }

    @GameTest(template = ARENA, timeoutTicks = 300, batch = "clusterFinishesAfterItsTurretIsGone")
    public static void clusterFinishesAfterItsTurretIsGone(GameTestHelper helper) {
        keepsItsRule(helper, turret -> helper.getLevel().destroyBlock(helper.absolutePos(core(helper)), false));
    }

    @GameTest(template = ARENA, timeoutTicks = 300, batch = "clusterFinishesAfterItsModuleIsPulled")
    public static void clusterFinishesAfterItsModuleIsPulled(GameTestHelper helper) {
        keepsItsRule(helper, turret -> turret.inventory().setStackInSlot(TurretInventory.WEAPON, ItemStack.EMPTY));
    }

    /**
     * Something happens to the battery while its rockets fly: they still split, by the filter they were fired under. It
     * hunts cows and leaves husks alone here, so a fallback to "whatever is hostile" would hurt the wrong one.
     */
    private static void keepsItsRule(GameTestHelper helper, Consumer<TurretBaseBlockEntity> midFlight) {
        TurretBaseBlockEntity turret = battery(helper, 4);
        turret.filter().rules.put(EntityType.getKey(EntityType.COW), TargetFilter.Rule.ALWAYS);
        turret.filter().rules.put(EntityType.getKey(EntityType.HUSK), TargetFilter.Rule.NEVER);
        LivingEntity cow = cow(helper, 24, 0), husk = husk(helper, 24, 1.5);
        Watch watch = new Watch(helper);
        boolean[] gone = {false};
        helper.onEachTick(() -> {
            if (gone[0] || flying(helper).isEmpty()) return;
            gone[0] = true;
            midFlight.accept(turret);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(gone[0] && watch.bomblets == 24 && Bullets.active(helper.getLevel()) == 0, "waiting for the volley, bomblets " + watch.bomblets);
            helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "the volley did nothing to its target");
            helper.assertTrue(husk.getHealth() == husk.getMaxHealth(), "the volley hurt a husk its filter spares: " + husk.getHealth());
            done(helper);
        });
    }

    private static LivingEntity cow(GameTestHelper helper, double x, double z) {
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, Vec3.atBottomCenterOf(core(helper)).add(x, 0, z));
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        cow.setHealth(1000);
        return cow;
    }

    // --- Overwatch ------------------------------------------------------------------------------

    /** Letting go while the rockets fly: the volley keeps the controller's rule, so a cow the filter ignores is hurt. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "manualClusterKeepsTheControllersRule")
    public static void manualClusterKeepsTheControllersRule(GameTestHelper helper) {
        TurretBaseBlockEntity turret = battery(helper, 4);
        ManualControl control = new ManualControl(UUID.randomUUID(), "Tester");
        turret.setManual(control);
        LivingEntity cow = cow(helper, 22, 0);
        Vec3 spot = cow.position();
        Watch watch = new Watch(helper);
        helper.onEachTick(() -> {
            if (flying(helper).isEmpty() && watch.first.isEmpty()) control.input(spot, -1, true, helper.getLevel().getGameTime());
            else if (turret.steering()) turret.setManual(null);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(watch.bomblets == 24 && Bullets.active(helper.getLevel()) == 0, "waiting for the volley, state " + turret.state());
            helper.assertTrue(!turret.steering() && cow.getHealth() < cow.getMaxHealth(), "the cow under the crosshair has " + cow.getHealth());
            done(helper);
        });
    }

    /** Under Overwatch: the volley comes down on the crosshair; a spot with under 4 blocks of room is refused. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "manualClusterStrikesTheCrosshair")
    public static void manualClusterStrikesTheCrosshair(GameTestHelper helper) {
        TurretBaseBlockEntity turret = battery(helper, 4);
        ManualControl control = new ManualControl(UUID.randomUUID(), "Tester");
        turret.setManual(control);
        roof(helper, 3, 11, 15, -13, -9);
        Vec3 low = helper.absoluteVec(Vec3.atBottomCenterOf(core(helper).offset(13, 0, -11))), spot = helper.absoluteVec(Vec3.atBottomCenterOf(core(helper).offset(20, 0, 6)));
        StatSheet stats = StatSheet.of(turret.inventory().weaponData(), turret.tier());
        helper.assertTrue(new ClusterBatteryWeapon().manualAim(turret, low, stats) == null, "aims at a spot with 3 blocks of room");
        helper.onEachTick(() -> control.input(helper.getTick() < 40 ? low : spot, -1, true, helper.getLevel().getGameTime()));
        helper.runAtTickTime(39, () -> helper.assertTrue(rockets(turret) == 4, "fired at a spot with 3 blocks of room"));
        helper.succeedWhen(() -> {
            List<TurretRocketEntity> flying = flying(helper);
            helper.assertTrue(flying.size() == 4, flying.size() + " rockets, state " + turret.state());
            helper.assertTrue(flying.stream().allMatch(r -> r.dropPoint().distanceTo(spot) < 0.01), "the volley goes to " + flying.get(0).dropPoint() + ", not the crosshair " + spot);
            turret.setManual(null);
            done(helper);
        });
    }
}
