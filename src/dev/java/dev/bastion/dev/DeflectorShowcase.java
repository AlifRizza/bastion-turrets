package dev.bastion.dev;

import dev.bastion.Bastion;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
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
 * Dev-only look at the Repulsor path (-Pshowcase=deflector in a scratch world): the Mk1 and the Mk2 side by side, the Mk2's push,
 * then arrows sent back by the Mk2 and by the Dome, by day and by night. Shots: showcase_deflector_*.png.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID, value = Dist.CLIENT)
public final class DeflectorShowcase {
    private static final boolean ON = "deflector".equals(System.getProperty("bastion.showcase"));
    private static final BlockPos ORIGIN = new BlockPos(900, 150, 0), MK1 = ORIGIN.offset(-3, 0, 0), MK2 = ORIGIN, DOME = ORIGIN.offset(24, 0, 0);
    private static final int MODELS = 70, PUSH = 90, DAY = 170, DOME_DAY = 230, NIGHT = 310, DOME_NIGHT = 370, END = 430;
    private static final List<LivingEntity> MOBS = new ArrayList<>();
    private static int tick = -1;

    private DeflectorShowcase() {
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
        Vec3 mk2 = Vec3.atBottomCenterOf(MK2), dome = new Vec3(DOME.getX() + 1, DOME.getY(), DOME.getZ() + 1);
        if (tick == 20) Showcase.server(server, DeflectorShowcase::build);
        if (tick == 22) mc.options.hideGui = true;
        if (tick == 30) Showcase.camera(server, mk2.add(0.6, 1.9, 3.4), mk2.add(-1.5, 0.8, 0));
        if (tick == 34) Showcase.server(server, s -> husk(s.overworld(), mk2.add(0, 0, 9), false)); // out of reach: both only look at... nothing
        if (tick == MODELS) Showcase.shot(mc, "deflector_models");
        if (tick == PUSH) {
            Showcase.camera(server, mk2.add(-7.5, 3.4, 4), mk2.add(0, 1, 4));
            Showcase.server(server, s -> {
                for (int i = 0; i < 6; i++) husk(s.overworld(), mk2.add(-2.5 + i, 0, 3.4 + (i % 3)), true);
            });
        }
        if (tick > PUSH + 4 && tick < PUSH + 60 && tick % 3 == 0) Showcase.shot(mc, String.format("deflector_push_%02d", tick - PUSH));
        volley(mc, server, mk2, 5, 1, DAY, "mk2_day");
        volley(mc, server, dome, 9, 7, DOME_DAY, "dome_day");
        if (tick == NIGHT - 14) Showcase.server(server, s -> s.overworld().setDayTime(18000));
        volley(mc, server, mk2, 5, 1, NIGHT, "mk2_night");
        volley(mc, server, dome, 9, 7, DOME_NIGHT, "dome_night");
        if (tick == END) mc.stop();
    }

    /** {@code count} arrows from a husk 14 blocks past the field's edge, twice, seen from beside where they meet it. */
    private static void volley(Minecraft mc, MinecraftServer server, Vec3 turret, double radius, int count, int from, String name) {
        Vec3 shooter = turret.add(0, 0, radius + 8);
        if (tick == from - 12) {
            Showcase.camera(server, turret.add(-6.5, 3.2, radius + 1.5), turret.add(0, 1.2, radius - 1.2));
            Showcase.server(server, s -> {
                wipe();
                husk(s.overworld(), shooter, false);
            });
        }
        if (tick == from || tick == from + 24) Showcase.server(server, s -> {
            if (tick >= from + 24) { // the second time a fireball: it must fly home as smoothly
                var fireball = new net.minecraft.world.entity.projectile.LargeFireball(s.overworld(), MOBS.get(0), 0, 0, -1, 0);
                fireball.setPos(shooter.add(0, 1.6, -1));
                s.overworld().addFreshEntity(fireball);
                return;
            }
            for (int i = 0; i < count; i++) {
                Arrow arrow = new Arrow(s.overworld(), MOBS.get(0));
                arrow.setPos(shooter.add((i - (count - 1) / 2.0) * 0.9, 1.5 + (i % 3) * 0.8, -0.8));
                arrow.setDeltaMovement(turret.add(0, 1.4 + (i % 3) * 0.5, 0).subtract(arrow.position()).normalize().scale(1.8));
                s.overworld().addFreshEntity(arrow);
            }
        });
        if (tick > from + 2 && tick < from + 24 || count > 1 && tick > from + 30 && tick < from + 56) Showcase.shot(mc, String.format("deflector_%s_%02d", name, tick - from));
    }

    private static void husk(ServerLevel level, Vec3 at, boolean pushed) {
        Mob mob = EntityType.HUSK.create(level);
        mob.moveTo(at.x, at.y, at.z, 180, 0);
        if (pushed) mob.removeFreeWill(); // a mob with no AI at all would not fly
        else mob.setNoAi(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        mob.setHealth(500);
        level.addFreshEntity(mob);
        MOBS.add(mob);
    }

    private static void wipe() {
        MOBS.forEach(LivingEntity::discard);
        MOBS.clear();
    }

    private static void build(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        level.setWeatherParameters(6000, 0, false, false);
        level.setDayTime(6000);
        server.getPlayerList().getPlayers().get(0).setGameMode(GameType.CREATIVE);
        for (int x = -14; x <= 40; x++) {
            for (int z = -12; z <= 24; z++) {
                level.setBlock(ORIGIN.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int y = 0; y < 14; y++) level.setBlock(ORIGIN.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        level.setBlock(MK1, BastionBlocks.TURRET_BASE.get().defaultBlockState(), 3);
        arm(level, MK1, BastionItems.REPULSOR_TURRET.get());
        level.setBlock(MK2, BastionBlocks.TURRET_BASE.get().defaultBlockState(), 3);
        arm(level, MK2, BastionItems.REPULSOR_TURRET_MK2.get());
        LargeTurretBaseBlock.placeAt(level, DOME, BastionBlocks.LARGE_TURRET_BASE.get());
        arm(level, DOME, BastionItems.REPULSOR_DOME_TURRET.get());
    }

    private static void arm(ServerLevel level, BlockPos at, Item weapon) {
        TurretInventory inventory = ((TurretBaseBlockEntity) level.getBlockEntity(at)).inventory();
        inventory.setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
        inventory.setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.CREATIVE_AMMO.get()));
    }
}
