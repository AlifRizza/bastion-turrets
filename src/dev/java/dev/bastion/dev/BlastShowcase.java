package dev.bastion.dev;

import dev.bastion.Bastion;
import dev.bastion.client.ClientPacketHandler;
import dev.bastion.network.TurretImpactEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Dev-only look at the blasts alone (-Pshowcase=blasts in a scratch world): a Salvo Pod Mk2 rocket beside the 24 bomblets of a
 * Cluster Battery, always at the same spots and ticks, at night and by day, so that runs with different mods
 * (-PwithRenderMods, -PwithImmediatelyFast) can be laid side by side: showcase_blasts_night_KK.png, _day_KK.png, KK = ticks
 * since the rocket.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID, value = Dist.CLIENT)
public final class BlastShowcase {
    private static final boolean ON = "blasts".equals(System.getProperty("bastion.showcase"));
    private static final BlockPos ORIGIN = new BlockPos(0, 150, 0);
    private static final int NIGHT = 100, DAY = 260, BOMBLETS = 24;
    private static int tick = -1;

    private BlastShowcase() {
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
        Vec3 middle = Vec3.atBottomCenterOf(ORIGIN);
        if (tick == 20) Showcase.server(server, BlastShowcase::build);
        if (tick == 22) mc.options.hideGui = true;
        if (tick == 40) Showcase.camera(server, middle.add(-3, 13, -21), middle.add(-1, 0, 0));
        if (tick == DAY - 60) Showcase.server(server, s -> s.overworld().setDayTime(6000));
        volley(mc, middle, tick - NIGHT, "night");
        volley(mc, middle, tick - DAY, "day");
        if (tick == DAY + 80) mc.stop();
    }

    private static void volley(Minecraft mc, Vec3 middle, int t, String name) {
        if (t == 0) blast(middle.add(-12, 0, 0), TurretImpactEvent.ROCKET_BLAST, 4.5f / 3.5f);
        for (int i = 0; i < BOMBLETS; i++) { // evenly over a circle of 9 blocks, three a tick
            double out = 9 * Math.sqrt((i + 0.5) / BOMBLETS), turn = i * 2.39996;
            if (t == i / 3) blast(middle.add(6 + out * Math.cos(turn), 0, out * Math.sin(turn)), TurretImpactEvent.BOMBLET_BLAST, 1);
        }
        if (t >= 2 && t <= 50 && t % 4 == 2) Showcase.shot(mc, String.format("blasts_%s_%02d", name, t));
    }

    private static void blast(Vec3 at, int kind, float scale) {
        ClientPacketHandler.turretImpact(new TurretImpactEvent(at, kind, scale, new Vec3(0, 1, 0), -1));
    }

    private static void build(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        level.setWeatherParameters(6000, 0, false, false);
        level.setDayTime(18000);
        server.getPlayerList().getPlayers().get(0).setGameMode(GameType.CREATIVE);
        for (int x = -30; x <= 30; x++) {
            for (int z = -24; z <= 30; z++) {
                level.setBlock(ORIGIN.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int y = 0; y < 16; y++) level.setBlock(ORIGIN.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }
}
