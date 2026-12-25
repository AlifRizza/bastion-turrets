package dev.bastion.dev;

import dev.bastion.Bastion;
import dev.bastion.projectile.BroodCapsuleEntity;
import dev.bastion.turret.targeting.TargetFilter;
import dev.bastion.unit.BroodSpiderEntity;
import dev.bastion.unit.SpiderStats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** -Pshowcase=pod: Brood capsules thrown by hand: the same throw twice (no two shells break alike), down a stair, by night, into water. Closes itself. */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID, value = Dist.CLIENT)
public final class PodShowcase {
    private static final boolean ON = "pod".equals(System.getProperty("bastion.showcase"));
    private static final BlockPos ORIGIN = new BlockPos(4600, 150, 0);
    private static final int START = 50, VIEW = 130;

    /** Thrown from {@code from} with {@code speed}; seen from {@code eye}. */
    private record View(String name, Vec3 from, Vec3 speed, Vec3 eye, Vec3 look, boolean night) {
    }

    private static final View[] VIEWS = {
            new View("flat", new Vec3(-4, 5, 0), new Vec3(0.24, -0.6, 0), new Vec3(1, 1.9, -3.4), new Vec3(0.8, 0.3, 0), false),
            new View("again", new Vec3(-4, 5, 0), new Vec3(0.24, -0.6, 0), new Vec3(1, 1.9, -3.4), new Vec3(0.8, 0.3, 0), false),
            new View("stair", new Vec3(-5.5, 7, 12.5), new Vec3(0.2, -0.4, 0), new Vec3(1.5, 4, 5.5), new Vec3(-0.5, 1.2, 12.5), false),
            new View("night", new Vec3(-4, 5, 0), new Vec3(0.24, -0.6, 0), new Vec3(1, 1.9, -3.4), new Vec3(0.8, 0.3, 0), true),
            new View("water", new Vec3(-2, 5, -14), new Vec3(0.1, -0.6, 0), new Vec3(0, 3, -9.5), new Vec3(-0.5, 0, -14), false)};
    private static int tick = -1;

    private PodShowcase() {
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
        if (tick == 10) Showcase.server(server, PodShowcase::build);
        if (tick == 12) mc.options.hideGui = true;
        int t = tick - START, at = Math.floorDiv(t, VIEW), into = Math.floorMod(t, VIEW);
        if (t < 0) return;
        if (at >= VIEWS.length) {
            mc.stop();
            return;
        }
        View view = VIEWS[at];
        Vec3 o = Vec3.atBottomCenterOf(ORIGIN);
        if (into == 0) {
            Showcase.camera(server, o.add(view.eye), o.add(view.look));
            Showcase.server(server, s -> {
                s.overworld().setDayTime(view.night ? 18000 : 6000);
                s.overworld().getEntitiesOfClass(BroodSpiderEntity.class, new AABB(ORIGIN).inflate(60)).forEach(Entity::discard);
            });
        }
        if (into == 24) Showcase.server(server, s -> {
            TargetFilter none = new TargetFilter();
            for (TargetFilter.Category category : TargetFilter.Category.values()) none.setCategory(category, false);
            BroodCapsuleEntity pod = new BroodCapsuleEntity(s.overworld(), ORIGIN, none, null, new SpiderStats(16, 0.27f, 8, 20, 16, 15, 4, 200, 5, 8, 60), 3, 12, 20, 0.05f);
            pod.setPos(o.add(view.from));
            pod.launch(view.speed);
            s.overworld().addFreshEntity(pod);
        });
        if (into >= 26 && into % 2 == 0) Showcase.shot(mc, String.format("pod_%s_%03d", view.name, into));
    }

    private static void build(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        level.setWeatherParameters(6000, 0, false, false);
        server.getPlayerList().getPlayers().get(0).setGameMode(GameType.CREATIVE);
        for (int x = -14; x <= 14; x++) for (int z = -20; z <= 20; z++) {
            boolean pool = z < -11 && z > -17 && Math.abs(x) < 6;
            level.setBlock(ORIGIN.offset(x, -3, z), Blocks.DIRT.defaultBlockState(), 2);
            level.setBlock(ORIGIN.offset(x, -2, z), (pool ? Blocks.WATER : Blocks.DIRT).defaultBlockState(), 2);
            level.setBlock(ORIGIN.offset(x, -1, z), (pool ? Blocks.WATER : Blocks.GRASS_BLOCK).defaultBlockState(), 2);
            for (int y = 0; y < 12; y++) level.setBlock(ORIGIN.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        }
        for (int step = 0; step < 4; step++) for (int z = 10; z <= 14; z++) { // down towards +x
            for (int y = 0; y < 3 - step; y++) level.setBlock(ORIGIN.offset(-4 + step, y, z), Blocks.STONE_BRICKS.defaultBlockState(), 2);
            level.setBlock(ORIGIN.offset(-4 + step, 3 - step, z), Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST), 2);
        }
    }
}
