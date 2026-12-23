package dev.bastion.dev;

import dev.bastion.Bastion;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.BaseKind;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.turret.TurretTier;
import dev.bastion.weapon.WeaponModuleItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Dev-only look at the turret upgrades (-Pshowcase=upgrades in a scratch world, 0.6.0): Gun, Gun Mk2, Executioner (its husk
 * at 20% health under Resistance V, so its hits execute the whole scene: red bursts), Machine Gun, Machine Gun Mk2,
 * Autocannon, Shotgun, Shotgun Mk2, Flak Cannon, the Anti-Air Turret and Anti-Air Mk2 (their target: a phantom 7 blocks
 * up), the Skyguard on a Fortress (three phantoms, one in each pod's sector: east, west and south), the Tesla Coil, Tesla
 * Coil Mk2 and the Thunderhead Obelisk on a Fortress (a bunch of husks 12 north, a straggler, a phantom over the bunch), the Salvo
 * Pod and Salvo Pod Mk2, Flamethrower, Flamethrower Mk2, Blue Inferno, Laser Rifle, Laser Rifle Mk2, Laser Scythe and the
 * Cluster Battery (a crowd of 24 husks; frames through a whole volley, _fire_NN_volleyKK.png) in one row at T3, switched off: each shot
 * close and from 24 blocks with a narrow field of view (run/screenshots/showcase_upgrades_near_NN.png, _far_NN.png); then
 * all switched on with creative ammo and a sturdy husk north of each (12 blocks, nearer for a flamethrower: 2 inside its
 * range), one shot per turret while it fires (showcase_upgrades_fire_NN.png; the Laser Scythe also two frames mid-sweep,
 * _fire_NN_sweepK.png).
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID, value = Dist.CLIENT)
public final class UpgradesShowcase {
    private static final boolean ON = "upgrades".equals(System.getProperty("bastion.showcase"));
    private static final int SPACING = 8, TICKS = 24, TARGET = 12;
    private static volatile BlockPos origin = BlockPos.ZERO;
    private static int tick = -1, fov, sweepShots;
    private static volatile int scytheSweep = -1;

    private static List<WeaponModuleItem> weapons() {
        return List.of(BastionItems.GUN_TURRET.get(), BastionItems.GUN_TURRET_MK2.get(), BastionItems.EXECUTIONER_TURRET.get(),
                BastionItems.MACHINE_GUN_TURRET.get(), BastionItems.MACHINE_GUN_TURRET_MK2.get(), BastionItems.AUTOCANNON_TURRET.get(),
                BastionItems.SHOTGUN_TURRET.get(), BastionItems.SHOTGUN_TURRET_MK2.get(), BastionItems.FLAK_CANNON_TURRET.get(),
                BastionItems.ANTI_AIR_TURRET.get(), BastionItems.ANTI_AIR_TURRET_MK2.get(), BastionItems.SKYGUARD_TURRET.get(),
                BastionItems.TESLA_TURRET.get(), BastionItems.TESLA_TURRET_MK2.get(), BastionItems.THUNDERHEAD_TURRET.get(),
                BastionItems.ROCKET_LAUNCHER_TURRET.get(), BastionItems.ROCKET_LAUNCHER_TURRET_MK2.get(),
                BastionItems.FLAMETHROWER_TURRET.get(), BastionItems.FLAMETHROWER_TURRET_MK2.get(),
                BastionItems.BLUE_INFERNO_TURRET.get(), BastionItems.LASER_RIFLE_TURRET.get(), BastionItems.LASER_RIFLE_TURRET_MK2.get(),
                BastionItems.LASER_SCYTHE_TURRET.get(), BastionItems.CLUSTER_BATTERY_TURRET.get());
    }

    private static boolean antiAir(int i) {
        return weapons().get(i) == BastionItems.ANTI_AIR_TURRET.get() || weapons().get(i) == BastionItems.ANTI_AIR_TURRET_MK2.get()
                || weapons().get(i) == BastionItems.SKYGUARD_TURRET.get();
    }

    /** How far north of slot {@code i} its target stands: TARGET, or 2 blocks inside a shorter range (the flamethrowers). */
    private static int target(int i) {
        var data = weapons().get(i).data();
        return data == null ? TARGET : (int) Math.min(TARGET, data.range() - 2);
    }

    private UpgradesShowcase() {
    }

    /** The middle of slot {@code i}'s base footprint at floor level (a large base covers 2x2 from its core). */
    private static Vec3 centre(int i) {
        boolean large = weapons().get(i).kind() == BaseKind.LARGE;
        return Vec3.atBottomCenterOf(origin.offset(i * SPACING, 0, 0)).add(large ? 0.5 : 0, 0, large ? 0.5 : 0);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (!ON || event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.player == null || server == null) return;
        mc.options.pauseOnLostFocus = false;
        if (mc.screen instanceof PauseScreen) mc.setScreen(null);
        tick++;
        if (tick == 20) Showcase.server(server, UpgradesShowcase::build);
        if (tick == 30) {
            mc.options.hideGui = true;
            fov = mc.options.fov().get();
        }
        int slots = weapons().size(), start = 60;
        for (int i = 0; i < slots; i++) {
            BaseKind kind = weapons().get(i).kind();
            double reach = kind == BaseKind.FORTRESS ? 8 : kind == BaseKind.LARGE ? 5.5 : 3.4, height = kind == BaseKind.FORTRESS ? 2 : kind == BaseKind.LARGE ? 1.6 : 1.2;
            Vec3 at = centre(i).add(0, height, 0);
            int near = start + i * 2 * TICKS, far = near + TICKS;
            if (tick == near) {
                mc.options.fov().set(fov);
                Showcase.camera(server, at.add(reach * 0.7, reach * 0.45, -reach * 0.7), at);
            }
            if (tick == near + TICKS - 2) Showcase.shot(mc, String.format("upgrades_near_%02d", i));
            if (tick == far) {
                mc.options.fov().set(30); // the narrowest the game takes
                Showcase.camera(server, at.add(-17, 8, -15), at);
            }
            if (tick == far + TICKS - 2) Showcase.shot(mc, String.format("upgrades_far_%02d", i));
        }
        int fire = start + slots * 2 * TICKS;
        if (tick == fire) {
            mc.options.fov().set(fov);
            Showcase.server(server, UpgradesShowcase::arm);
        }
        for (int i = 0; i < slots; i++) {
            boolean cluster = weapons().get(i) == BastionItems.CLUSTER_BATTERY_TURRET.get(); // last, after the Scythe's 100 ticks of waiting
            int at = fire + 60 + i * 20 + (cluster ? 100 : 0);
            boolean sky = weapons().get(i) == BastionItems.SKYGUARD_TURRET.get(); // its flyers all round it: from above the south-east
            Vec3 mid = sky ? centre(i).add(0, 3, 0) : centre(i).add(0, 1.5, -target(i) / 2.0);
            if (cluster) mid = centre(i).add(0, 5, -8);
            if (tick == at) Showcase.camera(server, sky ? mid.add(11, 8, 10) : cluster ? mid.add(24, 7, 8) : mid.add(9, 4, 2), mid);
            if (cluster && tick > at && tick <= at + 200 && (tick - at) % 5 == 0) Showcase.shot(mc, String.format("upgrades_fire_%02d_volley%02d", i, (tick - at) / 5));
            // The Laser Scythe sweeps 20 ticks of each 100: two frames while the server says a sweep is under way, one on
            // its way out, one coming across. Read on the server thread (a server level hands no block entity to another
            // thread) into a volatile; ranges, since client and server ticks do not pair up one to one.
            if (weapons().get(i) == BastionItems.LASER_SCYTHE_TURRET.get() && tick >= at && tick < at + 100) {
                BlockPos core = origin.offset(i * SPACING, 0, 0);
                Showcase.server(server, s -> scytheSweep = s.overworld().getBlockEntity(core) instanceof TurretBaseBlockEntity t
                        ? t.weaponState().sweepTick : -1);
                int sweep = scytheSweep;
                if (sweepShots < 2 && sweep >= (sweepShots == 0 ? 4 : 12) && sweep <= (sweepShots == 0 ? 9 : 17)) {
                    Showcase.shot(mc, String.format("upgrades_fire_%02d_sweep%d", i, sweepShots++));
                }
            }
            // The Executioner's execute burst lives about a second: three frames in a row from its fire shot's moment catch one.
            if (weapons().get(i) == BastionItems.EXECUTIONER_TURRET.get() && tick >= at + 8 && tick <= at + 16 && (tick - at) % 4 == 0) {
                Showcase.shot(mc, String.format("upgrades_fire_%02d_execute%d", i, (tick - at - 8) / 4));
            }
            // The Anti-Air's bolts fly about 2 ticks of each 5.7: three frames in a row catch one in the air.
            if (antiAir(i) && tick >= at + 14 && tick <= at + 16) {
                Showcase.shot(mc, String.format("upgrades_fire_%02d_bolt%d", i, tick - at - 14));
            }
            if (tick == at + 18) {
                Showcase.shot(mc, String.format("upgrades_fire_%02d", i));
                int slot = i;
                Showcase.server(server, s -> report(s, slot));
            }
        }
        if (tick == fire + 60 + slots * 20 + 310) mc.stop(); // the Laser Scythe waits up to 100 ticks for a sweep, then the Cluster Battery's volley
    }

    /** A stone floor over the spawn, open to a fixed noon sky, and each slot SPACING blocks apart along +x, switched off. */
    private static void build(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        level.setWeatherParameters(6000, 0, false, false);
        level.setDayTime(6000);
        BlockPos spawn = level.getSharedSpawnPos();
        origin = new BlockPos(spawn.getX() - 60, 200, spawn.getZ());
        List<WeaponModuleItem> weapons = weapons();
        for (int x = -8; x <= weapons.size() * SPACING + 8; x++) {
            // The floor under the row and its targets; the air cleared wider and higher, so what other dev scenes left in
            // the scratch world (RefsShowcase's lime walls, 16 high, up to 17 blocks south of the spawn) is gone.
            for (int z = -30; z <= 30; z++) {
                if (z >= -TARGET - 6 && z <= 8) level.setBlock(origin.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState(), 2);
                else if (level.getBlockState(origin.offset(x, -1, z)).is(Blocks.LIME_CONCRETE)) level.setBlock(origin.offset(x, -1, z), Blocks.AIR.defaultBlockState(), 2);
                for (int y = 0; y < 20; y++) level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        // Mobs an earlier run left in the scratch world (a full-health husk where the Executioner's sits) would take its shots
        level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(origin.offset(-8, -2, -30).getCenter(),
                origin.offset(weapons.size() * SPACING + 8, 20, 30).getCenter())).forEach(net.minecraft.world.entity.Entity::discard);
        for (int i = 0; i < weapons.size(); i++) {
            BlockPos pos = origin.offset(i * SPACING, 0, 0);
            if (weapons.get(i).kind() == BaseKind.LARGE) LargeTurretBaseBlock.placeAt(level, pos, BastionBlocks.LARGE_TURRET_BASE.get());
            else if (weapons.get(i).kind() == BaseKind.FORTRESS) dev.bastion.turret.FortressTurretBaseBlock.placeAt(level, pos, BastionBlocks.FORTRESS_TURRET_BASE.get());
            else level.setBlock(pos, BastionBlocks.TURRET_BASE.get().defaultBlockState().setValue(TurretBaseBlock.FACING, Direction.UP), 3);
            if (!(level.getBlockEntity(pos) instanceof TurretBaseBlockEntity turret)) continue;
            for (TurretTier t : TurretTier.values()) if (t.ordinal() > 0) turret.upgradeTo(t);
            turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapons.get(i)));
            turret.setEnabled(false); // holds its pose for the still shots
        }
    }

    /** Logs what a slot's turret is doing when its fire shot is taken (a turret that never engaged shows here). */
    private static void report(MinecraftServer server, int i) {
        if (server.overworld().getBlockEntity(origin.offset(i * SPACING, 0, 0)) instanceof TurretBaseBlockEntity turret) {
            System.out.printf("[showcase] upgrades slot %d %s: state %s, target %s, yaw %.0f, pods on %s%n", i, weapons().get(i), turret.state(),
                    turret.target(), turret.yaw(), java.util.Arrays.toString(turret.weaponState().podTarget));
        }
    }

    /** Every turret on, with creative ammo, and a husk that lasts (no AI, lots of health) TARGET blocks north of each. */
    private static void arm(MinecraftServer server) {
        ServerLevel level = server.overworld();
        for (int i = 0; i < weapons().size(); i++) {
            BlockPos pos = origin.offset(i * SPACING, 0, 0);
            if (level.getBlockEntity(pos) instanceof TurretBaseBlockEntity turret) {
                turret.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.CREATIVE_AMMO.get()));
                turret.setEnabled(true);
            }
            boolean antiAir = antiAir(i); // it only shoots flyers: a phantom 7 up
            if (weapons().get(i) == BastionItems.SKYGUARD_TURRET.get()) { // one phantom in each pod's sector
                for (int[] at : new int[][]{{6, -4}, {-6, -4}, {0, 7}}) {
                    net.minecraft.world.entity.Mob phantom = EntityType.PHANTOM.spawn(level, BlockPos.containing(centre(i)).offset(at[0], 7, at[1]), MobSpawnType.COMMAND);
                    if (phantom == null) continue;
                    phantom.setNoAi(true);
                    phantom.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                    phantom.setHealth(1000);
                    phantom.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 100000));
                    // the Anti-Airs next to it shoot these too (nearer than their own): Resistance V keeps all three up
                    phantom.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 100000, 4));
                }
                continue;
            }
            if (weapons().get(i) == BastionItems.THUNDERHEAD_TURRET.get()) { // a bunch of husks and a straggler, a phantom over one of the bunch
                BlockPos at = BlockPos.containing(centre(i)).north(12);
                for (int[] o : new int[][]{{0, 0}, {1, 1}, {-1, 1}, {1, -1}, {-1, -1}, {7, 3}}) {
                    net.minecraft.world.entity.Mob husk = EntityType.HUSK.spawn(level, at.offset(o[0], 0, o[1]), MobSpawnType.COMMAND);
                    if (husk == null) continue;
                    husk.setNoAi(true);
                    husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                    husk.setHealth(1000);
                    husk.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 100000, 4));
                }
                net.minecraft.world.entity.Mob phantom = EntityType.PHANTOM.spawn(level, at.above(6), MobSpawnType.COMMAND);
                if (phantom != null) {
                    phantom.setNoAi(true);
                    phantom.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                    phantom.setHealth(1000);
                    phantom.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 100000));
                    phantom.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 100000, 4));
                }
                continue;
            }
            if (weapons().get(i) == BastionItems.CLUSTER_BATTERY_TURRET.get()) { // a crowd, close together, that lasts
                for (int n = 0; n < 24; n++) {
                    net.minecraft.world.entity.Mob husk = EntityType.HUSK.spawn(level, BlockPos.containing(centre(i)).offset(n % 6 - 3, 0, -11 - n / 6 * 2), MobSpawnType.COMMAND);
                    if (husk == null) continue;
                    husk.setNoAi(true);
                    husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                    husk.setHealth(1000);
                    husk.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 100000, 4));
                }
                continue;
            }
            net.minecraft.world.entity.Mob target = (antiAir ? EntityType.PHANTOM : EntityType.HUSK)
                    .spawn(level, BlockPos.containing(centre(i)).north(target(i)).above(antiAir ? 7 : 0), MobSpawnType.COMMAND);
            if (target == null) continue;
            target.setNoAi(true);
            // The Executioner's husk under 30% (200 of 1000: max health caps at 1024), Resistance V keeping it alive the whole
            // scene so every hit executes (an unshielded one died in five hits, before its fire shot)
            boolean execute = weapons().get(i) == BastionItems.EXECUTIONER_TURRET.get();
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            target.setHealth(execute ? 200 : 1000);
            if (execute) target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 100000, 4));
            // Fire Resistance keeps the husks through the blasts, but a flamethrower never aims at a mob fire cannot hurt.
            var weaponData = weapons().get(i).data();
            if (weaponData == null || !dev.bastion.registry.BastionWeaponTypes.flame(weaponData.type())) {
                target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 100000));
            }
        }
    }
}