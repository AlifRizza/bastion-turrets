package dev.bastion.dev;

import dev.bastion.Bastion;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.FortressTurretBaseBlock;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.weapon.FirePatches;
import dev.bastion.weapon.Firestorm;
import dev.bastion.weapon.WeaponDataLoader;
import dev.bastion.weapon.types.FirestormWeapon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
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
 * -Pshowcase=railhydra: the Railgun and Hydra paths (0.6.7): the four models, an Oblivion Rail-Cannon charging and shooting a giant behind a
 * wall by day and by night, Fractured mobs close up, and a Harbinger's volley by day and by night. Closes itself.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID, value = Dist.CLIENT)
public final class RailHydraShowcase {
    private static final boolean ON = "railhydra".equals(System.getProperty("bastion.showcase"));
    private static final BlockPos ORIGIN = new BlockPos(1500, 150, 0), RAIL = ORIGIN.offset(-9, 0, 0), HYDRA = ORIGIN.offset(-5, 0, 0), OBLIVION = ORIGIN.offset(2, 0, 0), SWARM = ORIGIN.offset(9, 0, 0);
    private static final int RAILS = 130, SWARMS = 640, END = 1000;
    private static final List<LivingEntity> MOBS = new ArrayList<>();
    private static int tick = -1;

    private RailHydraShowcase() {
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
        if (tick == 20) Showcase.server(server, RailHydraShowcase::build);
        if (tick == 22) {
            mc.options.hideGui = true;
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
        }
        if (tick == 30) Showcase.camera(server, o.add(-14, 5.5, 13), o.add(0.5, 1.8, 1));
        if (tick == 100) Showcase.shot(mc, "railhydra_models");
        if (tick == 102) Showcase.camera(server, o.add(14, 5.5, -8), o.add(1, 2.0, 1.5));
        if (tick == 116) Showcase.shot(mc, "railhydra_models_back");
        rail(mc, server, o, tick - RAILS);
        swarm(mc, server, o, tick - SWARMS);
        if (tick == END) mc.stop();
    }

    /** It fires about every 130 ticks from tick 135 of the scene on: near the gun, from the side, at night, then what it leaves on a mob. */
    private static void rail(Minecraft mc, MinecraftServer server, Vec3 o, int t) {
        if (t == 0) {
            Showcase.camera(server, o.add(10.5, 4.6, 12), o.add(2.4, 3.6, 5));
            Showcase.server(server, s -> {
                for (int x = -3; x <= 8; x++) for (int y = 0; y < 7; y++) for (int z = 27; z < 30; z++) s.overworld().setBlock(ORIGIN.offset(x, y, z), (x + y + z) % 3 == 0 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState(), 2);
                mob(s.overworld(), EntityType.RAVAGER, o.add(2, 0, 35), 1024);
                mob(s.overworld(), EntityType.HUSK, o.add(1.9, 0, 24.5), 1000);
                mob(s.overworld(), EntityType.HUSK, o.add(2.4, 0, 22), 1000);
                mob(s.overworld(), EntityType.HUSK, o.add(5.2, 0, 20), 1000);
                ammo(s.overworld(), OBLIVION, true);
            });
        }
        if (t == 158) Showcase.camera(server, o.add(16, 5, 19), o.add(1, 2.4, 21));
        if (t == 300) Showcase.server(server, s -> s.overworld().setDayTime(18000));
        if (t == 424) Showcase.server(server, s -> {
            ammo(s.overworld(), OBLIVION, false);
            wipe();
            mob(s.overworld(), EntityType.HUSK, o.add(3.4, 0, 16), 900);
            mob(s.overworld(), EntityType.RAVAGER, o.add(0.2, 0, 17), 900);
            mob(s.overworld(), EntityType.SPIDER, o.add(6, 0, 16.6), 900);
        });
        if (t == 426) Showcase.camera(server, o.add(3.0, 1.9, 9.6), o.add(2.9, 1.1, 16.5));
        if (t == 434 || t == 454) Showcase.server(server, s -> MOBS.forEach(m -> dev.bastion.turret.Fracture.apply(m, 0.2f, 240)));
        if (t == 448) Showcase.server(server, s -> s.overworld().setDayTime(6000));
        boolean frame = t > 0 && t < 120 && t % 15 == 0 || t >= 120 && t < 156 && t % 2 == 0 || t >= 250 && t < 298 && t % 2 == 0 || t >= 380 && t < 420 && t % 2 == 0 || t == 396 || t == 424 || t == 436 || t == 446 || t == 458 || t == 470;
        if (frame) Showcase.shot(mc, String.format("railhydra_rail_%03d", t));
    }

    private static void swarm(Minecraft mc, MinecraftServer server, Vec3 o, int t) {
        if (t == -20) Showcase.server(server, s -> {
            wipe();
            for (int i = 0; i < 24; i++) mob(s.overworld(), EntityType.HUSK, o.add(-8 + i % 6 * 3.4, 0, 31 + i / 6 * 3), 900);
        });
        if (t == -14) Showcase.camera(server, o.add(14.5, 6.5, 6.5), o.add(9, 2.6, 0.5));
        if (t == 0) Showcase.server(server, s -> ammo(s.overworld(), SWARM, true));
        if (t == 34) Showcase.camera(server, o.add(22, 3, 6), o.add(3, 10.5, 22));
        if (t == 150) Showcase.server(server, s -> s.overworld().setDayTime(18000));
        boolean frame = t >= 0 && t < 34 && t % 3 == 0 || t > 36 && t < 120 && t % 4 == 0 || t > 236 && t < 350 && t % 4 == 0;
        if (frame) Showcase.shot(mc, String.format("railhydra_swarm_%03d", t));
    }

    private static void mob(ServerLevel level, EntityType<? extends Mob> type, Vec3 at, float health) {
        Mob mob = type.create(level);
        mob.moveTo(at.x, at.y, at.z, 180, 0);
        mob.goalSelector.removeAllGoals(g -> true); // it can be thrown, but wants nothing
        mob.targetSelector.removeAllGoals(g -> true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        mob.setHealth(health);
        level.addFreshEntity(mob);
        MOBS.add(mob);
    }

    private static void wipe() {
        MOBS.forEach(LivingEntity::discard);
        MOBS.clear();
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
        for (int x = -24; x <= 26; x++) {
            for (int z = -14; z <= 46; z++) {
                level.setBlock(ORIGIN.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int y = 0; y < 30; y++) level.setBlock(ORIGIN.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        LargeTurretBaseBlock.placeAt(level, RAIL, BastionBlocks.LARGE_TURRET_BASE.get());
        weapon(level, RAIL, BastionItems.RAILGUN_TURRET_MK2.get());
        LargeTurretBaseBlock.placeAt(level, HYDRA, BastionBlocks.LARGE_TURRET_BASE.get());
        weapon(level, HYDRA, BastionItems.MISSILE_LAUNCHER_TURRET_MK2.get());
        FortressTurretBaseBlock.placeAt(level, OBLIVION, BastionBlocks.FORTRESS_TURRET_BASE.get());
        weapon(level, OBLIVION, BastionItems.OBLIVION_TURRET.get());
        FortressTurretBaseBlock.placeAt(level, SWARM, BastionBlocks.FORTRESS_TURRET_BASE.get());
        weapon(level, SWARM, BastionItems.HARBINGER_TURRET.get());
    }

    private static void weapon(ServerLevel level, BlockPos at, Item weapon) {
        ((TurretBaseBlockEntity) level.getBlockEntity(at)).inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
    }
}
