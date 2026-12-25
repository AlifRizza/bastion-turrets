package dev.bastion.dev;

import dev.bastion.Bastion;
import dev.bastion.client.ThunderEffects;
import dev.bastion.client.overwatch.OverwatchClient;
import dev.bastion.network.TurretImpactEvent;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.FortressTurretBaseBlock;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretTier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * -Pshowcase=storm: the Thunderhead's strikes and Static Fields (sent by hand) near, from afar and by night, on a floor with a
 * step in it; then the Overwatch arc of the weapons that lob: by day and night, over a hill, and where they cannot fire. Closes itself.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID, value = Dist.CLIENT)
public final class StormShowcase {
    private static final boolean ON = "storm".equals(System.getProperty("bastion.showcase"));
    private static final BlockPos STORM = new BlockPos(5200, 150, 0), RANGE = new BlockPos(5200, 150, 200);
    private static final BlockPos MORTAR = RANGE, CLUSTER = RANGE.east(12), BOW = RANGE.west(8), FIRE = RANGE.west(18);
    private static final int START = 60, COLOR = 0x86A8FF;
    private static final int[] FRAMES = {1, 2, 4, 6, 8, 11, 15, 20, 24, 28, 36, 60, 118};

    private record Storm(String name, Vec3 eye, Vec3 look, boolean night, int strikes) {
    }

    private record Aim(String name, BlockPos turret, Vec3 at, boolean night) {
    }

    private static final Storm[] STORMS = {
            new Storm("near", new Vec3(0, 5, -12), new Vec3(0, 0.5, 0), false, 1), new Storm("low", new Vec3(-9, 1.7, -5), new Vec3(0, 0.6, 0), false, 1),
            new Storm("far", new Vec3(-10, 12, -46), new Vec3(0, 17, 0), false, 5), new Storm("night", new Vec3(0, 6, -15), new Vec3(0, 2, 0), true, 5),
            new Storm("nightfar", new Vec3(-10, 12, -46), new Vec3(0, 17, 0), true, 5)};
    private static final Aim[] AIMS = {
            new Aim("mortar", MORTAR, new Vec3(0, 0, 20), false), new Aim("mortar_night", MORTAR, new Vec3(0, 0, 20), true), new Aim("mortar_hill", MORTAR, new Vec3(-2, 0, 34), false),
            new Aim("mortar_close", MORTAR, new Vec3(0, 0, 4), false), new Aim("cluster", CLUSTER, new Vec3(12, 0, 32), false), new Aim("cluster_night", CLUSTER, new Vec3(12, 0, 32), true),
            new Aim("bow", BOW, new Vec3(-8, 0, 16), false), new Aim("firestorm", FIRE, new Vec3(-16, 0, 26), true)};
    private static int tick = -1;

    private StormShowcase() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (!ON || event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.player == null || server == null || mc.level == null) return;
        mc.options.pauseOnLostFocus = false;
        if (mc.screen instanceof PauseScreen) mc.setScreen(null);
        tick++;
        if (tick == 10) Showcase.server(server, StormShowcase::build);
        if (tick == 12) mc.options.hideGui = true;
        int t = tick - START;
        if (t < 0) return;
        int storm = t / 150, into = t % 150;
        if (storm < STORMS.length) {
            storm(mc, server, STORMS[storm], into);
            return;
        }
        t -= STORMS.length * 150;
        int aim = t / 60;
        into = t % 60;
        if (aim >= AIMS.length) {
            mc.stop();
            return;
        }
        Aim a = AIMS[aim];
        if (into == 0) {
            Vec3 target = Vec3.atBottomCenterOf(RANGE).add(a.at), pivot = Vec3.atCenterOf(a.turret).add(0, 4.5, 0);
            Showcase.server(server, s -> s.overworld().setDayTime(a.night ? 18000 : 6000));
            Showcase.camera(server, pivot.add(0, 3, 0), target);
        }
        if (into == 25) OverwatchClient.begin(a.turret, a.turret, 1.25f);
        if (into == 45) Showcase.shot(mc, "storm_aim_" + a.name);
        if (into == 52) Showcase.shot(mc, "storm_aim_" + a.name + "_2");
        if (into == 55) OverwatchClient.end();
    }

    private static void storm(Minecraft mc, MinecraftServer server, Storm view, int into) {
        Vec3 o = Vec3.atBottomCenterOf(STORM);
        if (into == 0) {
            Showcase.camera(server, o.add(view.eye), o.add(view.look));
            Showcase.server(server, s -> s.overworld().setDayTime(view.night ? 18000 : 6000));
        }
        int t = into - 25;
        Vec3[] spots = {Vec3.ZERO, new Vec3(5, 0, 3), new Vec3(-6, 0, 2), new Vec3(2, 0, 8), new Vec3(-3, 0, -5)};
        if (t >= 0 && t % 4 == 0 && t / 4 < view.strikes) {
            Vec3 at = o.add(spots[t / 4]);
            ThunderEffects.impact(mc.level, new TurretImpactEvent(at, TurretImpactEvent.STATIC_FIELD, 5, new Vec3(5, 0, 0), COLOR));
            ThunderEffects.impact(mc.level, new TurretImpactEvent(at, TurretImpactEvent.THUNDER_STRIKE, 3, new Vec3(0, 36, 0), COLOR));
        }
        for (int frame : FRAMES) if (t == frame) Showcase.shot(mc, String.format("storm_%s_%03d", view.name, frame));
    }

    private static void build(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        for (int x = -34; x <= 34; x++) for (int z = -24; z <= 34; z++) level.setBlock(STORM.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        for (int x = 3; x <= 9; x++) for (int z = -3; z <= 9; z++) level.setBlock(STORM.offset(x, 0, z), Blocks.STONE_BRICKS.defaultBlockState(), 2); // a step across the field
        for (int[] p : new int[][]{{-2, 1}, {1, -2}, {5, 2}, {-5, 4}, {0, 4}}) {
            Mob husk = EntityType.HUSK.spawn(level, STORM.offset(p[0], p[0] >= 3 ? 1 : 0, p[1]), MobSpawnType.COMMAND);
            if (husk != null) husk.setNoAi(true);
        }
        for (int x = -34; x <= 34; x++) for (int z = -10; z <= 60; z++) level.setBlock(RANGE.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        for (int x = -12; x <= 4; x++) for (int z = 24; z <= 30; z++) for (int y = 0; y < 5 - Math.abs(z - 27); y++) level.setBlock(RANGE.offset(x, y, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2); // a ridge
        for (int x = 1; x <= 4; x++) for (int z = 18; z <= 22; z++) level.setBlock(RANGE.offset(x, 0, z), Blocks.STONE_BRICKS.defaultBlockState(), 2);
        LargeTurretBaseBlock.placeAt(level, MORTAR, BastionBlocks.LARGE_TURRET_BASE.get());
        FortressTurretBaseBlock.placeAt(level, CLUSTER, BastionBlocks.FORTRESS_TURRET_BASE.get());
        FortressTurretBaseBlock.placeAt(level, FIRE, BastionBlocks.FORTRESS_TURRET_BASE.get());
        Showcase.placeMakeshift(level, BOW, Direction.UP, BastionItems.ARROW_LAUNCHER.get());
        Showcase.arm((TurretBaseBlockEntity) level.getBlockEntity(MORTAR), BastionItems.MORTAR_TURRET_MK2.get());
        Showcase.arm((TurretBaseBlockEntity) level.getBlockEntity(CLUSTER), BastionItems.CLUSTER_BATTERY_TURRET.get());
        Showcase.arm((TurretBaseBlockEntity) level.getBlockEntity(FIRE), BastionItems.FIRESTORM_TURRET.get());
    }
}
