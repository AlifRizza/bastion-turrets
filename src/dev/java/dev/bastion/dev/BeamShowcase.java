package dev.bastion.dev;

import dev.bastion.Bastion;
import dev.bastion.client.ClientTurret;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.BaseKind;
import dev.bastion.turret.FortressTurretBaseBlock;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.turret.targeting.TargetFilter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.function.Supplier;

/**
 * -Pshowcase=beams: what flies between a gun and its target, both ends in view: each weapon in turn from behind its shoulder, then
 * from beside its target, a frame every tick after a shot; at last the Railgun's GUI. Closes itself.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID, value = Dist.CLIENT)
public final class BeamShowcase {
    private static final boolean ON = "beams".equals(System.getProperty("bastion.showcase"));
    private static final BlockPos ORIGIN = new BlockPos(2500, 150, 0);
    private static final int START = 60, VIEW = 150, FRAMES = 22;

    private record Gun(String name, Supplier<? extends Item> item, BaseKind kind) {
    }

    private static final List<Gun> GUNS = List.of(new Gun("laser", BastionItems.LASER_RIFLE_TURRET, BaseKind.STANDARD), new Gun("railgun", BastionItems.RAILGUN_TURRET, BaseKind.LARGE),
            new Gun("longshot", BastionItems.SNIPER_TURRET, BaseKind.STANDARD), new Gun("ion", BastionItems.ION_RIFLE_TURRET, BaseKind.STANDARD), new Gun("gatling", BastionItems.MACHINE_GUN_TURRET, BaseKind.STANDARD),
            new Gun("scythe", BastionItems.LASER_SCYTHE_TURRET, BaseKind.LARGE), new Gun("reaper", BastionItems.REAPER_TURRET, BaseKind.LARGE), new Gun("oblivion", BastionItems.OBLIVION_TURRET, BaseKind.FORTRESS));
    private static int tick = -1;

    private BeamShowcase() {
    }

    private static BlockPos at(int gun) {
        return ORIGIN.offset(gun * 12, 0, 0);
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
        if (tick == 20) Showcase.server(server, BeamShowcase::build);
        if (tick == 22) {
            mc.options.hideGui = true;
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
        }
        int t = tick - START, view = Math.floorDiv(t, VIEW), gun = Math.floorDiv(view, 2), into = Math.floorMod(t, VIEW);
        if (t >= 0 && gun < GUNS.size()) {
            Vec3 o = Vec3.atBottomCenterOf(at(gun));
            boolean behind = view % 2 == 0;
            if (into == 0) {
                Showcase.camera(server, behind ? o.add(3.4, 3.4, -2.6) : o.add(5.5, 2.4, 19), behind ? o.add(0, 1.5, 9) : o.add(0, 1.4, 23));
                if (behind) Showcase.server(server, s -> {
                    s.overworld().setDayTime(6000);
                    if (gun > 0) ammo(s.overworld(), at(gun - 1), false);
                    ammo(s.overworld(), at(gun), true);
                });
            }
            for (ClientTurret client : ClientTurret.all()) {
                long since = mc.level.getGameTime() - client.lastShotTick;
                if (client.pos.equals(at(gun)) && into > 12 && since >= 0 && since < FRAMES) Showcase.shot(mc, String.format("beams_%s_%s_%02d", GUNS.get(gun).name, behind ? "gun" : "target", since));
            }
        }
        int gui = t - VIEW * 2 * GUNS.size();
        if (gui == 0) Showcase.camera(server, Vec3.atBottomCenterOf(at(1)).add(2, 1, -2), Vec3.atCenterOf(at(1)));
        if (gui == 10) open(server, 0);
        if (gui == 20) mc.options.hideGui = false;
        if (gui == 24) Showcase.shot(mc, "beams_gui_0");
        if (gui == 26) mc.player.closeContainer();
        if (gui == 30) open(server, 300);
        if (gui == 40) Showcase.shot(mc, "beams_gui_300");
        if (gui == 50) mc.stop();
    }

    private static void open(MinecraftServer server, int minHealth) {
        Showcase.server(server, s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().get(0);
            TurretBaseBlockEntity turret = (TurretBaseBlockEntity) s.overworld().getBlockEntity(at(1));
            TargetFilter filter = turret.filter().copy();
            filter.minHealth = minHealth;
            turret.setFilter(filter);
            s.overworld().getBlockState(at(1)).use(s.overworld(), player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at(1)), Direction.UP, at(1), false));
        });
    }

    private static void ammo(ServerLevel level, BlockPos at, boolean on) {
        ((TurretBaseBlockEntity) level.getBlockEntity(at)).inventory().setStackInSlot(TurretInventory.AMMO_START, on ? new ItemStack(BastionItems.CREATIVE_AMMO.get()) : ItemStack.EMPTY);
    }

    private static void build(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        level.setWeatherParameters(6000, 0, false, false);
        level.setDayTime(6000);
        server.getPlayerList().getPlayers().get(0).setGameMode(GameType.CREATIVE);
        for (int x = -10; x <= GUNS.size() * 12 + 4; x++) for (int z = -8; z <= 34; z++) {
            level.setBlock(ORIGIN.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            for (int y = 0; y < 9; y++) level.setBlock(ORIGIN.offset(x, y, z), z >= 30 && y < 4 ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        }
        for (int i = 0; i < GUNS.size(); i++) {
            BlockPos at = at(i);
            switch (GUNS.get(i).kind) {
                case FORTRESS -> FortressTurretBaseBlock.placeAt(level, at, BastionBlocks.FORTRESS_TURRET_BASE.get());
                case LARGE -> LargeTurretBaseBlock.placeAt(level, at, BastionBlocks.LARGE_TURRET_BASE.get());
                default -> level.setBlockAndUpdate(at, BastionBlocks.TURRET_BASE.get().defaultBlockState());
            }
            ((TurretBaseBlockEntity) level.getBlockEntity(at)).inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(GUNS.get(i).item.get()));
            Husk husk = EntityType.HUSK.create(level);
            Vec3 stand = Vec3.atBottomCenterOf(at).add(0, 0, 24);
            husk.moveTo(stand.x, stand.y, stand.z, 180, 0);
            husk.setNoAi(true);
            husk.setPersistenceRequired();
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
            husk.setHealth(1024);
            level.addFreshEntity(husk);
        }
    }
}
