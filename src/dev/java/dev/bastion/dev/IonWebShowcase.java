package dev.bastion.dev;

import dev.bastion.Bastion;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.turret.TurretState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Set;

/**
 * -Pshowcase=ionweb: the Phased Ion Resonator's whole cycle (charge, shot, web, blasts) at its crowd by day and night, close
 * by the tower, from afar and on weak mobs that die in it; then the Ion Projector Mk2 and its field's jump. Closes itself.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID, value = Dist.CLIENT)
public final class IonWebShowcase {
    private static final boolean ON = "ionweb".equals(System.getProperty("bastion.showcase"));
    private static final BlockPos ORIGIN = new BlockPos(4200, 150, 0), MK2 = ORIGIN.offset(40, 0, 0);
    private static final int START = 60, VIEW = 300;
    private static final Set<Integer> FRAMES = Set.of(3, 9, 15, 19, 20, 21, 22, 23, 24, 26, 30, 42, 60, 80, 94, 98, 100, 102, 103, 104, 105, 106, 108, 110, 112, 116, 120);

    private record View(String name, Vec3 eye, Vec3 look, boolean night, boolean weak, boolean mk2) {
    }

    private static final View[] VIEWS = {new View("day", new Vec3(8, 5.5, 8), new Vec3(0, 0.8, 16), false, false, false), new View("night", new Vec3(8, 5.5, 8), new Vec3(0, 0.8, 16), true, false, false),
            new View("tower", new Vec3(3.6, 2.8, 4.2), new Vec3(0, 1.9, 0), false, false, false), new View("towernight", new Vec3(3.6, 2.8, 4.2), new Vec3(0, 1.9, 0), true, false, false),
            new View("far", new Vec3(-20, 9, -4), new Vec3(0, 1, 11), true, false, false), new View("weak", new Vec3(8, 5.5, 8), new Vec3(0, 0.8, 16), true, true, false),
            new View("mk2day", new Vec3(6.5, 4, 8.5), new Vec3(0, 0.8, 13.5), false, false, true), new View("mk2night", new Vec3(6.5, 4, 8.5), new Vec3(0, 0.8, 13.5), true, false, true)};
    private static int tick = -1, charged = -1;

    private IonWebShowcase() {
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
        if (tick == 20) Showcase.server(server, IonWebShowcase::build);
        if (tick == 22) {
            mc.options.hideGui = true;
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
        }
        int t = tick - START, at = Math.floorDiv(t, VIEW), into = Math.floorMod(t, VIEW);
        if (t < 0) return;
        if (at >= VIEWS.length) {
            mc.stop();
            return;
        }
        View view = VIEWS[at];
        BlockPos gun = view.mk2 ? MK2 : ORIGIN;
        Vec3 o = view.mk2 ? Vec3.atBottomCenterOf(gun) : Vec3.atLowerCornerWithOffset(gun, 1, 0, 1);
        if (into == 0) {
            charged = -1;
            Showcase.camera(server, o.add(view.eye), o.add(view.look));
            Showcase.server(server, s -> {
                s.overworld().setDayTime(view.night ? 18000 : 6000);
                ammo(s.overworld(), ORIGIN, false);
                ammo(s.overworld(), MK2, false);
            });
        }
        if (into == 110) Showcase.server(server, s -> crowd(s.overworld(), o, view));
        if (into == 130) Showcase.server(server, s -> ammo(s.overworld(), gun, true)); // the last view's web is long gone
        if (into < 130) return;
        TurretState state = mc.level.getBlockEntity(gun) instanceof TurretBaseBlockEntity turret ? turret.clientState() : TurretState.IDLE;
        if (view.mk2) {
            if (into >= 170 && into < 192) Showcase.shot(mc, String.format("ionweb_%s_%02d", view.name, into - 170));
            return;
        }
        if (charged < 0 && state == TurretState.CHARGING) charged = tick;
        if (charged >= 0 && FRAMES.contains(tick - charged)) Showcase.shot(mc, String.format("ionweb_%s_%03d", view.name, tick - charged));
    }

    private static void ammo(ServerLevel level, BlockPos at, boolean on) {
        ((TurretBaseBlockEntity) level.getBlockEntity(at)).inventory().setStackInSlot(TurretInventory.AMMO_START, on ? new ItemStack(BastionItems.CREATIVE_AMMO.get()) : ItemStack.EMPTY);
    }

    /** A crowd of thirty-odd behind the one in front, for the web to close round. */
    private static void crowd(ServerLevel level, Vec3 o, View view) {
        level.getEntitiesOfClass(Husk.class, new AABB(o, o).inflate(60, 20, 60)).forEach(net.minecraft.world.entity.Entity::discard);
        double[][] spots = view.mk2 ? new double[][]{{0, 10}, {1.8, 12.4}, {-2.2, 11.6}, {0.4, 13.4}, {2.6, 15.6}, {-1, 16.6}, {1, 17.2}, {-3, 15.4}}
                : java.util.stream.IntStream.range(0, 36).mapToObj(i -> i == 0 ? new double[]{0, 10} // 35 more in five uneven rows
                        : new double[]{-5.4 + (i - 1) % 7 * 1.8 + 0.6 * Math.sin(i * 2.4), 12 + (i - 1) / 7 * 1.7 + 0.5 * Math.cos(i * 1.7)}).toArray(double[][]::new);
        for (double[] spot : spots) {
            Husk husk = EntityType.HUSK.create(level);
            husk.moveTo(o.x + spot[0], o.y, o.z + spot[1], 180, 0);
            husk.setYHeadRot(180);
            husk.setNoAi(true);
            husk.setPersistenceRequired();
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(view.weak ? 24 : 1024);
            husk.setHealth(view.weak ? 24 : 1024);
            level.addFreshEntity(husk);
        }
    }

    private static void build(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        level.setWeatherParameters(6000, 0, false, false);
        server.getPlayerList().getPlayers().get(0).setGameMode(GameType.CREATIVE);
        for (BlockPos base : new BlockPos[]{ORIGIN, MK2}) {
            for (int x = -16; x <= 16; x++) for (int z = -8; z <= 30; z++) {
                level.setBlock(base.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int y = 0; y < 16; y++) level.setBlock(base.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        LargeTurretBaseBlock.placeAt(level, ORIGIN, BastionBlocks.LARGE_TURRET_BASE.get());
        level.setBlockAndUpdate(MK2, BastionBlocks.TURRET_BASE.get().defaultBlockState());
        ((TurretBaseBlockEntity) level.getBlockEntity(ORIGIN)).inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.ION_RESONATOR_TURRET.get()));
        ((TurretBaseBlockEntity) level.getBlockEntity(MK2)).inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.ION_RIFLE_TURRET_MK2.get()));
    }
}
