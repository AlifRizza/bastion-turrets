package dev.bastion.dev;

import dev.bastion.Bastion;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.HuntersMark;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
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

import java.util.ArrayList;
import java.util.List;

/**
 * Dev-only look at the Longshot path (-Pshowcase=longshot in a scratch world): the three models, Hunter's Marks on bodies of
 * every size and behind a wall, then the Reaper Marksman hunting through a crowd, by day and by night. Shots:
 * showcase_longshot_*.png.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID, value = Dist.CLIENT)
public final class LongshotShowcase {
    private static final boolean ON = "longshot".equals(System.getProperty("bastion.showcase"));
    private static final BlockPos ORIGIN = new BlockPos(900, 150, 0), MK1 = ORIGIN.offset(-5, 0, 0), MK2 = ORIGIN.offset(-2, 0, 0), REAPER = ORIGIN.offset(2, 0, 0);
    private static final int MODELS = 60, MARKS = 90, FAR = 122, HUNT = 170, NIGHT_MARKS = 285, NIGHT_HUNT = 320, OPEN = 435, END = 495;
    private static final List<LivingEntity> MOBS = new ArrayList<>();
    private static int tick = -1;

    private LongshotShowcase() {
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
        Vec3 o = Vec3.atBottomCenterOf(ORIGIN);
        if (tick == 20) Showcase.server(server, LongshotShowcase::build);
        if (tick == 22) mc.options.hideGui = true;
        if (tick == 30) Showcase.camera(server, o.add(-1.0, 2.4, 5.4), o.add(-0.6, 1.2, 0));
        if (tick == MODELS) Showcase.shot(mc, "longshot_models");
        marks(mc, server, o, MARKS, "marks_day");
        if (tick == FAR) Showcase.camera(server, o.add(2, 9, -24), o.add(2, 1, 12));
        if (tick == FAR + 8) Showcase.server(server, s -> mark(s.overworld()));
        if (tick == FAR + 22) Showcase.shot(mc, "longshot_marks_far");
        hunt(mc, server, o, HUNT, "hunt_day");
        if (tick == NIGHT_MARKS - 14) Showcase.server(server, s -> s.overworld().setDayTime(18000));
        marks(mc, server, o, NIGHT_MARKS, "marks_night");
        hunt(mc, server, o, NIGHT_HUNT, "hunt_night");
        if (tick == OPEN) { // the vanes while it charges
            Showcase.camera(server, o.add(-1.6, 2.8, 6.2), o.add(2.4, 1.7, 2.6));
            Showcase.server(server, s -> {
                s.overworld().setDayTime(6000);
                wipe();
                mob(s.overworld(), EntityType.HUSK, o.add(3, 0, 26), 900);
                ammo(s.overworld(), true);
            });
        }
        if (tick > OPEN + 8 && tick < END - 4 && tick % 4 == 0) Showcase.shot(mc, String.format("longshot_vanes_%02d", tick - OPEN));
        if (tick == END) mc.stop();
    }

    /** Bodies of every size in a row, one behind a wall, marked at {@code from}. */
    private static void marks(Minecraft mc, MinecraftServer server, Vec3 o, int from, String name) {
        if (tick == from - 12) {
            Showcase.camera(server, o.add(1.5, 2.6, 4.5), o.add(1.5, 1.2, 12));
            Showcase.server(server, s -> {
                wipe();
                ServerLevel level = s.overworld();
                mob(level, EntityType.HUSK, o.add(-3, 0, 11), 100);
                mob(level, EntityType.RAVAGER, o.add(0.2, 0, 13), 100);
                mob(level, EntityType.CHICKEN, o.add(2.6, 0, 10), 100);
                mob(level, EntityType.SPIDER, o.add(4.4, 0, 11.5), 100);
                mob(level, EntityType.HUSK, o.add(7.4, 0, 13), 100);
                for (int x = 6; x <= 9; x++) for (int y = 0; y < 3; y++) level.setBlock(ORIGIN.offset(x, y, 11), Blocks.STONE_BRICKS.defaultBlockState(), 3);
            });
        }
        if (tick == from) Showcase.server(server, s -> mark(s.overworld()));
        if (tick >= from && tick < from + 12 && tick % 2 == 0 || tick == from + 18) Showcase.shot(mc, String.format("longshot_%s_%02d", name, tick - from));
    }

    private static void mark(ServerLevel level) {
        for (LivingEntity mob : MOBS) HuntersMark.mark(mob, GlobalPos.of(level.dimension(), MK2), 0.25f, 100);
    }

    /** Eleven husks of different health; the Reaper gets its ammo and hunts through them. */
    private static void hunt(Minecraft mc, MinecraftServer server, Vec3 o, int from, String name) {
        if (tick == from - 8) {
            Showcase.camera(server, o.add(-6.5, 5, 13.5), o.add(3.2, 0.4, 22));
            Showcase.server(server, s -> {
                wipe();
                for (int x = 6; x <= 9; x++) for (int y = 0; y < 3; y++) s.overworld().setBlock(ORIGIN.offset(x, y, 11), Blocks.AIR.defaultBlockState(), 3);
                double[][] at = {{3, 17}, {-3, 20}, {0, 23}, {8, 19}, {5, 21}, {10, 24}, {2, 27}, {-4, 26}, {6, 28}, {9, 29}, {4.5, 24.5}};
                for (int i = 0; i < at.length; i++) mob(s.overworld(), EntityType.HUSK, o.add(at[i][0], 0, at[i][1]), 400 + 60 * ((i * 7) % 11));
                ammo(s.overworld(), true);
            });
        }
        if (tick > from + 20 && tick < from + 62) Showcase.shot(mc, String.format("longshot_%s_%03d", name, tick - from));
        if (tick == from + 100) Showcase.server(server, s -> ammo(s.overworld(), false));
    }

    private static void mob(ServerLevel level, EntityType<? extends Mob> type, Vec3 at, float health) {
        Mob mob = type.create(level);
        mob.moveTo(at.x, at.y, at.z, 180, 0);
        mob.setNoAi(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
        mob.setHealth(health);
        level.addFreshEntity(mob);
        MOBS.add(mob);
    }

    private static void wipe() {
        MOBS.forEach(LivingEntity::discard);
        MOBS.clear();
    }

    private static void ammo(ServerLevel level, boolean on) {
        ((TurretBaseBlockEntity) level.getBlockEntity(REAPER)).inventory().setStackInSlot(TurretInventory.AMMO_START, on ? new ItemStack(BastionItems.CREATIVE_AMMO.get()) : ItemStack.EMPTY);
    }

    private static void build(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        level.setWeatherParameters(6000, 0, false, false);
        level.setDayTime(6000);
        server.getPlayerList().getPlayers().get(0).setGameMode(GameType.CREATIVE);
        for (int x = -16; x <= 22; x++) {
            for (int z = -28; z <= 40; z++) {
                level.setBlock(ORIGIN.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int y = 0; y < 14; y++) level.setBlock(ORIGIN.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        level.setBlock(MK1, BastionBlocks.TURRET_BASE.get().defaultBlockState(), 3);
        weapon(level, MK1, BastionItems.SNIPER_TURRET.get());
        level.setBlock(MK2, BastionBlocks.TURRET_BASE.get().defaultBlockState(), 3);
        weapon(level, MK2, BastionItems.SNIPER_TURRET_MK2.get());
        LargeTurretBaseBlock.placeAt(level, REAPER, BastionBlocks.LARGE_TURRET_BASE.get());
        weapon(level, REAPER, BastionItems.REAPER_TURRET.get());
    }

    private static void weapon(ServerLevel level, BlockPos at, Item weapon) {
        ((TurretBaseBlockEntity) level.getBlockEntity(at)).inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
    }
}
