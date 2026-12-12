package dev.bastion.dev;

import dev.bastion.Bastion;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.BaseKind;
import dev.bastion.turret.FortressTurretBaseBlock;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Dev-only flicker check (-Pshowcase=models in a scratch world, 2026-11-21): every weapon on its base at T3 (switched
 * off, so it holds its pose), the five stations and the three satellite uplinks in one row over the spawn, each shot
 * close (a normal view) and from 24 blocks with a narrow field of view (where z-fighting shows first). Shots:
 * run/screenshots/showcase_models_near_<n>.png and showcase_models_far_<n>.png, n = the slot.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID, value = Dist.CLIENT)
public final class ModelsShowcase {
    private static final boolean ON = "models".equals(System.getProperty("bastion.showcase"));
    private static final int SPACING = 7, TICKS = 24;
    private static volatile BlockPos origin = BlockPos.ZERO;
    private static int tick = -1, fov;

    /** One thing to show: how far its middle is above the floor, how far to stand back, and how to build it. */
    private record Slot(String name, double height, double reach, BiConsumer<ServerLevel, BlockPos> build) {
    }

    /** Built on first use: the class loads (event subscriber) before the item registry is filled. */
    private static List<Slot> slots;

    private static List<Slot> slots() {
        if (slots != null) return slots;
        List<Slot> out = new ArrayList<>();
        WeaponModuleItem[] weapons = {BastionItems.GUN_TURRET.get(), BastionItems.MACHINE_GUN_TURRET.get(), BastionItems.SHOTGUN_TURRET.get(),
                BastionItems.SNIPER_TURRET.get(), BastionItems.ROCKET_LAUNCHER_TURRET.get(), BastionItems.FLAMETHROWER_TURRET.get(),
                BastionItems.LASER_RIFLE_TURRET.get(), BastionItems.REPULSOR_TURRET.get(), BastionItems.ION_RIFLE_TURRET.get(),
                BastionItems.PLASMA_REPEATER_TURRET.get(), BastionItems.MISSILE_LAUNCHER_TURRET.get(), BastionItems.TESLA_TURRET.get(),
                BastionItems.RAILGUN_TURRET.get(), BastionItems.MORTAR_TURRET.get(), BastionItems.REPULSOR_DOME_TURRET.get(),
                BastionItems.PLASMA_CANNON_TURRET.get(), BastionItems.JAVELIN_TURRET.get(), BastionItems.BROOD_CANNON_TURRET.get(),
                BastionItems.HIVE_CARRIER_TURRET.get(), BastionItems.COBBLESTONE_TURRET.get(), BastionItems.SNOWBALL_REPEATER.get(),
                BastionItems.POTATO_SHOTGUN.get(), BastionItems.ARROW_LAUNCHER.get()};
        for (WeaponModuleItem weapon : weapons) {
            BaseKind kind = weapon.kind();
            double reach = kind == BaseKind.FORTRESS ? 7.5 : kind == BaseKind.LARGE ? 5.0 : 3.4;
            double height = kind == BaseKind.FORTRESS ? 2.0 : kind == BaseKind.LARGE ? 1.6 : 1.2;
            out.add(new Slot(weapon.toString(), height, reach, (level, pos) -> turret(level, pos, weapon)));
        }
        for (var station : List.of(BastionBlocks.PART_WORKSTATION, BastionBlocks.PART_ASSEMBLER, BastionBlocks.MODULE_WORKSTATION,
                BastionBlocks.AMMO_WORKSTATION, BastionBlocks.CHARGING_STATION)) {
            out.add(new Slot(station.getId().getPath(), 1.0, 4.5, (level, pos) -> station.get().placeAt(level, pos, Direction.NORTH)));
        }
        for (var uplink : List.of(BastionBlocks.SATELLITE_UPLINK_T1, BastionBlocks.SATELLITE_UPLINK_T2, BastionBlocks.SATELLITE_UPLINK_T3)) {
            out.add(new Slot(uplink.getId().getPath(), 1.0, 4.0, (level, pos) -> uplink.get().placeAt(level, pos)));
        }
        return slots = out;
    }

    private ModelsShowcase() {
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
        if (tick == 20) Showcase.server(server, ModelsShowcase::build);
        if (tick == 30) {
            mc.options.hideGui = true;
            fov = mc.options.fov().get();
        }
        int start = 60;
        for (int i = 0; i < slots().size(); i++) {
            Slot slot = slots().get(i);
            Vec3 at = Vec3.atBottomCenterOf(origin.offset(i * SPACING, 0, 0)).add(0, slot.height(), 0);
            int near = start + i * 2 * TICKS, far = near + TICKS;
            if (tick == near) {
                mc.options.fov().set(fov);
                Showcase.camera(server, at.add(slot.reach() * 0.7, slot.reach() * 0.45, -slot.reach() * 0.7), at);
            }
            if (tick == near + TICKS - 2) Showcase.shot(mc, String.format("models_near_%02d", i));
            if (tick == far) {
                mc.options.fov().set(30); // the narrowest the game takes (12 was refused)
                Showcase.camera(server, at.add(-17, 8, -15), at);
            }
            if (tick == far + TICKS - 2) Showcase.shot(mc, String.format("models_far_%02d", i));
        }
        if (tick == start + slots().size() * 2 * TICKS + 5) {
            mc.options.fov().set(fov);
            mc.stop();
        }
    }

    /** A stone floor over the spawn, open to a fixed noon sky, and every slot SPACING blocks apart along +x. */
    private static void build(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        level.setWeatherParameters(6000, 0, false, false);
        level.setDayTime(6000);
        BlockPos spawn = level.getSharedSpawnPos();
        origin = new BlockPos(spawn.getX() - 80, 200, spawn.getZ());
        for (int x = -8; x <= slots().size() * SPACING + 8; x++) {
            for (int z = -8; z <= 8; z++) {
                level.setBlock(origin.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState(), 2);
                for (int y = 0; y < 8; y++) level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        for (int i = 0; i < slots().size(); i++) slots().get(i).build().accept(level, origin.offset(i * SPACING, 0, 0));
    }

    private static void turret(ServerLevel level, BlockPos pos, WeaponModuleItem weapon) {
        switch (weapon.kind()) {
            case FORTRESS -> FortressTurretBaseBlock.placeAt(level, pos, BastionBlocks.FORTRESS_TURRET_BASE.get());
            case LARGE -> LargeTurretBaseBlock.placeAt(level, pos, BastionBlocks.LARGE_TURRET_BASE.get());
            case MAKESHIFT -> Showcase.placeMakeshift(level, pos, Direction.UP, null);
            default -> level.setBlock(pos, BastionBlocks.TURRET_BASE.get().defaultBlockState().setValue(TurretBaseBlock.FACING, Direction.UP), 3);
        }
        if (!(level.getBlockEntity(pos) instanceof TurretBaseBlockEntity turret)) return;
        for (TurretTier t : TurretTier.values()) if (t.ordinal() > 0) turret.upgradeTo(t);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
        turret.setEnabled(false); // holds its pose: no scanning sweep between the before and after shots
    }
}
