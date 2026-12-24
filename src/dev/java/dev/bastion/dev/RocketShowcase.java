package dev.bastion.dev;

import dev.bastion.Bastion;
import dev.bastion.projectile.JavelinMissileEntity;
import dev.bastion.projectile.TurretRocketEntity;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.BaseKind;
import dev.bastion.turret.FortressTurretBaseBlock;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.function.Supplier;

/**
 * -Pshowcase=rockets: every rocket and missile in flight: each weapon in turn close by its muzzle, then from the side by day and
 * by night, a frame every other tick from the launch on. Closes itself.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID, value = Dist.CLIENT)
public final class RocketShowcase {
    private static final boolean ON = "rockets".equals(System.getProperty("bastion.showcase"));
    private static final BlockPos ORIGIN = new BlockPos(3500, 150, 0);
    private static final int START = 60, VIEW = 270, FRAMES = 36;
    private static final String[] VIEWS = {"near", "day", "night"};

    private record Gun(String name, Supplier<? extends Item> item, BaseKind kind) {
    }

    private static final List<Gun> GUNS = List.of(new Gun("salvo", BastionItems.ROCKET_LAUNCHER_TURRET_MK2, BaseKind.STANDARD), new Gun("hydra", BastionItems.MISSILE_LAUNCHER_TURRET, BaseKind.LARGE),
            new Gun("hydra2", BastionItems.MISSILE_LAUNCHER_TURRET_MK2, BaseKind.LARGE), new Gun("cluster", BastionItems.CLUSTER_BATTERY_TURRET, BaseKind.LARGE),
            new Gun("javelin", BastionItems.JAVELIN_TURRET, BaseKind.FORTRESS), new Gun("harbinger", BastionItems.HARBINGER_TURRET, BaseKind.FORTRESS), new Gun("mortar", BastionItems.MORTAR_TURRET, BaseKind.STANDARD));
    private static int tick = -1, launched = -1;

    private RocketShowcase() {
    }

    private static BlockPos at(int gun) {
        return ORIGIN.offset(gun * 14, 0, 0);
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
        if (tick == 20) Showcase.server(server, RocketShowcase::build);
        if (tick == 22) {
            mc.options.hideGui = true;
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
        }
        int t = tick - START, view = Math.floorDiv(t, VIEW), gun = Math.floorDiv(view, 3), into = Math.floorMod(t, VIEW), kind = Math.floorMod(view, 3);
        if (t < 0) return;
        if (gun >= GUNS.size()) {
            mc.stop();
            return;
        }
        Vec3 o = Vec3.atBottomCenterOf(at(gun));
        boolean javelin = GUNS.get(gun).name.equals("javelin");
        if (into == 0) {
            launched = -1;
            if (javelin) Showcase.camera(server, kind == 0 ? o.add(6, 2.5, 5) : o.add(15, 6, 9), kind == 0 ? o.add(0, 6, 0) : o.add(0, 13, 4));
            else Showcase.camera(server, kind == 0 ? o.add(4.6, 3.2, 3) : o.add(17, 5, 15), kind == 0 ? o.add(0, 3, 8) : o.add(0, 5, 14));
            Showcase.server(server, s -> {
                s.overworld().setDayTime(kind == 2 ? 18000 : 6000);
                if (gun > 0) ammo(s.overworld(), at(gun - 1), false);
                ammo(s.overworld(), at(gun), false);
            });
        }
        if (into == 60) Showcase.server(server, s -> ammo(s.overworld(), at(gun), true)); // what still flew has landed by now
        if (into >= 60 && launched < 0) {
            for (Entity e : mc.level.entitiesForRendering()) {
                boolean flies = e instanceof TurretRocketEntity || e instanceof JavelinMissileEntity m && m.phase() == JavelinMissileEntity.CLIMB;
                if (flies && Math.abs(e.getX() - o.x) < 5) launched = tick;
            }
        }
        int since = tick - launched;
        if (javelin && kind > 0 && launched >= 0 && since == FRAMES + 4) Showcase.camera(server, o.add(15, 3, 18), o.add(0, 11, 30));
        if (javelin && kind > 0 && launched >= 0 && since > 60) {
            for (Entity e : mc.level.entitiesForRendering()) if (e instanceof JavelinMissileEntity m && m.phase() == JavelinMissileEntity.DIVE && since % 2 == 0) Showcase.shot(mc, String.format("rockets_dive_%s_%03d", VIEWS[kind], since));
        }
        if (launched >= 0 && since < FRAMES && since % 2 == 0) Showcase.shot(mc, String.format("rockets_%s_%s_%02d", GUNS.get(gun).name, VIEWS[kind], since));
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
        for (int x = -10; x <= GUNS.size() * 14 + 4; x++) for (int z = -8; z <= 40; z++) {
            level.setBlock(ORIGIN.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            for (int y = 0; y < 34; y++) level.setBlock(ORIGIN.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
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
            Vec3 stand = Vec3.atBottomCenterOf(at).add(0, 0, 30);
            husk.moveTo(stand.x, stand.y, stand.z, 180, 0);
            husk.setNoAi(true);
            husk.setPersistenceRequired();
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
            husk.setHealth(1024);
            level.addFreshEntity(husk);
        }
    }
}
