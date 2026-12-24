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
 * -Pshowcase=firestorm: the Mortar path by day and by night: the three models, burning ground (radius 2 and 3) from its first
 * tick to its last, a fire tornado walking through a crowd of every size, and the Firestorm's own shot. Closes itself.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID, value = Dist.CLIENT)
public final class FirestormShowcase {
    private static final boolean ON = "firestorm".equals(System.getProperty("bastion.showcase"));
    private static final BlockPos ORIGIN = new BlockPos(1300, 150, 0), MK1 = ORIGIN.offset(-8, 0, 0), MK2 = ORIGIN.offset(-4, 0, 0), STORM = ORIGIN.offset(2, 0, 0);
    private static final int MODELS = 100, FIRES = 130, WALK = 300, NIGHT_FIRES = 460, NIGHT_WALK = 630, SHOT = 780, END = 1000;
    private static final List<LivingEntity> MOBS = new ArrayList<>();
    private static int tick = -1;

    private FirestormShowcase() {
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
        if (tick == 20) Showcase.server(server, FirestormShowcase::build);
        if (tick == 22) {
            mc.options.hideGui = true;
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF); // at this height they would be drawn over the effects
        }
        if (tick == 30) Showcase.camera(server, o.add(-4.5, 3.4, 6.2), o.add(-2.4, 1.9, 0));
        if (tick == MODELS) Showcase.shot(mc, "firestorm_models");
        if (tick == MODELS + 2) Showcase.camera(server, o.add(6.6, 4.2, -4.6), o.add(1.6, 2.4, 0.8));
        if (tick == MODELS + 14) Showcase.shot(mc, "firestorm_models_back");
        fires(mc, server, o, FIRES, "fires_day");
        walk(mc, server, o, WALK, "walk_day");
        if (tick == NIGHT_FIRES - 14) Showcase.server(server, s -> s.overworld().setDayTime(18000));
        fires(mc, server, o, NIGHT_FIRES, "fires_night");
        walk(mc, server, o, NIGHT_WALK, "walk_night");
        if (tick == SHOT) { // the turret itself: furnace, shot, shell, storm
            Showcase.camera(server, o.add(10.5, 4.5, 4.5), o.add(1.8, 3.2, 0.5));
            Showcase.server(server, s -> {
                s.overworld().setDayTime(6000);
                wipe();
                for (int i = 0; i < 14; i++) mob(s.overworld(), EntityType.HUSK, o.add(-3 + i % 5 * 1.4, 0, 30 + i / 5 * 1.4), 300);
                ammo(s.overworld(), STORM, true);
            });
        }
        if (tick > SHOT + 10 && tick < SHOT + 110 && tick % 3 == 0) Showcase.shot(mc, String.format("firestorm_shot_%03d", tick - SHOT));
        if (tick == SHOT + 110) Showcase.camera(server, o.add(16, 9, 18), o.add(0, 2.5, 31));
        if (tick >= SHOT + 114 && tick < END - 6 && tick % 4 == 0) Showcase.shot(mc, String.format("firestorm_land_%03d", tick - SHOT));
        if (tick == END) mc.stop();
    }

    /** Two burning rounds, a Mk1's and a Mk2's, with a husk in one, seen from eye height, then from above. */
    private static void fires(Minecraft mc, MinecraftServer server, Vec3 o, int from, String name) {
        Vec3 one = o.add(-4, 0, 18), two = o.add(3, 0, 19);
        if (tick == from - 10) {
            Showcase.camera(server, o.add(-1, 2.0, 11), o.add(-0.5, 0.7, 19));
            Showcase.server(server, s -> {
                wipe();
                mob(s.overworld(), EntityType.HUSK, two.add(0.3, 0, 0.4), 900);
            });
        }
        if (tick == from) Showcase.server(server, s -> {
            FirePatches.start(s.overworld(), one, new FirePatches.Patch(2, 100, 60, 3, false), null);
            FirePatches.start(s.overworld(), two, new FirePatches.Patch(3, 140, 60, 4, false), null);
        });
        if (tick == from + 44) Showcase.camera(server, o.add(0, 9.5, 11.5), o.add(0, 0, 18.6));
        if (tick >= from && tick < from + 146 && (tick < from + 16 ? tick % 2 == 0 : tick % 8 == 0)) Showcase.shot(mc, String.format("firestorm_%s_%03d", name, tick - from));
    }

    /** A storm among mobs of every size, walking towards the camera's right. */
    private static void walk(Minecraft mc, MinecraftServer server, Vec3 o, int from, String name) {
        if (tick == from - 10) {
            Showcase.camera(server, o.add(1, 3.2, 9.5), o.add(0.5, 4.6, 24));
            Showcase.server(server, s -> {
                wipe();
                ServerLevel level = s.overworld();
                for (int i = 0; i < 9; i++) mob(level, EntityType.HUSK, o.add(-6.5 + i % 3 * 1.3, 0, 22 + i / 3 * 1.3), 900);
                for (int i = 0; i < 6; i++) mob(level, EntityType.SPIDER, o.add(3 + i % 2 * 1.8, 0, 21 + i / 2 * 1.8), 900);
                mob(level, EntityType.HOGLIN, o.add(-1.5, 0, 24), 900);
                mob(level, EntityType.RAVAGER, o.add(8.5, 0, 24), 900);
            });
        }
        if (tick == from) Showcase.server(server, s -> FirestormWeapon.land(s.overworld(), o.add(-6, 0, 23), WeaponDataLoader.get(Bastion.id("firestorm")), 0.05f, FirestormShowcase::foe, FirestormShowcase::foe, -1));
        if (tick >= from && tick < from + 134 && (tick < from + 20 ? tick % 2 == 0 : tick % 4 == 0)) Showcase.shot(mc, String.format("firestorm_%s_%03d", name, tick - from));
    }

    private static boolean foe(Entity entity) {
        return entity instanceof Enemy && entity.isAlive();
    }

    private static void mob(ServerLevel level, EntityType<? extends Mob> type, Vec3 at, float health) {
        Mob mob = type.create(level);
        mob.moveTo(at.x, at.y, at.z, 180, 0);
        mob.goalSelector.removeAllGoals(g -> true); // it can be thrown, but wants nothing
        mob.targetSelector.removeAllGoals(g -> true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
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
                for (int y = 0; y < 14; y++) level.setBlock(ORIGIN.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        LargeTurretBaseBlock.placeAt(level, MK1, BastionBlocks.LARGE_TURRET_BASE.get());
        weapon(level, MK1, BastionItems.MORTAR_TURRET.get());
        LargeTurretBaseBlock.placeAt(level, MK2, BastionBlocks.LARGE_TURRET_BASE.get());
        weapon(level, MK2, BastionItems.MORTAR_TURRET_MK2.get());
        FortressTurretBaseBlock.placeAt(level, STORM, BastionBlocks.FORTRESS_TURRET_BASE.get());
        weapon(level, STORM, BastionItems.FIRESTORM_TURRET.get());
    }

    private static void weapon(ServerLevel level, BlockPos at, Item weapon) {
        ((TurretBaseBlockEntity) level.getBlockEntity(at)).inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
    }
}
