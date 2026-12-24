package dev.bastion.dev;

import dev.bastion.Bastion;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.FortressTurretBaseBlock;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.weapon.Implosion;
import dev.bastion.weapon.WeaponDataLoader;
import dev.bastion.weapon.types.PlasmaCannonWeapon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.BlockPos;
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
 * Dev-only look at the Plasma Cannon path (-Pshowcase=cannon in a scratch world): the three models side by side, the Mk1's
 * implosion on a crowd by day and by night, what the searing looks like after it, then a Supernova Cannon firing at a crowd,
 * by night and by day. Shots: showcase_cannon_*.png.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID, value = Dist.CLIENT)
public final class CannonShowcase {
    private static final boolean ON = "cannon".equals(System.getProperty("bastion.showcase"));
    private static final BlockPos ORIGIN = new BlockPos(600, 150, 0);
    private static final int MODELS = 70, DAY = 110, NIGHT = 190, NOVA_NIGHT = 260, NOVA_DAY = 480, END = 700;
    private static final List<LivingEntity> MOBS = new ArrayList<>();
    private static int tick = -1;

    private CannonShowcase() {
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
        if (tick == 20) Showcase.server(server, CannonShowcase::build);
        if (tick == 22) mc.options.hideGui = true;
        if (tick == 24) Showcase.server(server, s -> models(s.overworld()));
        if (tick == 30) Showcase.camera(server, middle.add(-6.5, 3.4, -2.6), middle.add(-3.6, 1.4, -8));
        if (tick == MODELS) Showcase.shot(mc, "cannon_models_front");
        if (tick == MODELS + 4) Showcase.camera(server, middle.add(9.6, 4.4, -3.6), middle.add(5.6, 2.2, -8));
        if (tick == MODELS + 14) Showcase.shot(mc, "cannon_models_nova");
        if (tick == MODELS + 16) Showcase.camera(server, middle.add(-1.5, 3.6, 12 - 9), middle.add(0, 0.6, 12));
        implosion(mc, server, middle, DAY, "day");
        if (tick == NIGHT - 20) Showcase.server(server, s -> s.overworld().setDayTime(18000));
        implosion(mc, server, middle, NIGHT, "night");
        nova(mc, server, middle, NOVA_NIGHT, "night");
        if (tick == NOVA_DAY - 20) Showcase.server(server, s -> s.overworld().setDayTime(6000));
        nova(mc, server, middle, NOVA_DAY, "day");
        if (tick == END) mc.stop();
    }

    /** The Mk1's implosion without its turret, twelve blocks in front of the row of models. */
    private static void implosion(Minecraft mc, MinecraftServer server, Vec3 middle, int from, String name) {
        Vec3 at = middle.add(0, 0, 12);
        if (tick == from - 14) {
            Showcase.camera(server, at.add(-3, 3.4, -6.6), at.add(0, 0.9, 0));
            Showcase.server(server, s -> crowd(s.overworld(), at, 14, 3.9, 400));
        }
        if (tick == from) Showcase.server(server, s -> Implosion.open(s.overworld(), at.add(0, 1, 0), Vec3.ZERO,
                PlasmaCannonWeapon.rule(WeaponDataLoader.get(Bastion.id("plasma_cannon")), 1, false), e -> e instanceof Mob,
                BastionDamageTypes.of(s.overworld(), BastionDamageTypes.TURRET_PLASMA), null));
        if (tick >= from && tick < from + 26 && tick % 2 == 0) Showcase.shot(mc, String.format("cannon_mk1_%s_%02d", name, tick - from));
        if (tick == from + 42 || tick == from + 46) Showcase.shot(mc, String.format("cannon_searing_%s_%02d", name, tick - from));
        if (tick == from + 50) Showcase.server(server, s -> wipe());
    }

    private static void nova(Minecraft mc, MinecraftServer server, Vec3 middle, int from, String name) {
        Vec3 at = middle.add(5.5, 0, 14);
        if (tick == from) {
            Showcase.camera(server, at.add(-13.5, 5.6, 3), at.add(0, 2, 0));
            Showcase.server(server, s -> {
                crowd(s.overworld(), at, 46, 8, 400);
                arm(s.overworld(), ORIGIN.offset(5, 0, -8));
            });
        }
        if (tick > from + 20 && tick < from + 200 && tick % 3 == 0) Showcase.shot(mc, String.format("cannon_nova_%s_%03d", name, tick - from));
        if (tick == from + 200) Showcase.server(server, s -> {
            wipe();
            ((TurretBaseBlockEntity) s.overworld().getBlockEntity(ORIGIN.offset(5, 0, -8))).inventory().setStackInSlot(TurretInventory.AMMO_START, ItemStack.EMPTY);
        });
    }

    private static void arm(ServerLevel level, BlockPos pos) {
        ((TurretBaseBlockEntity) level.getBlockEntity(pos)).inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.CREATIVE_AMMO.get()));
    }

    /** Awake (a mob without AI is not moved by its own speed) but with nothing it wants. */
    private static void crowd(ServerLevel level, Vec3 at, int count, double spread, double health) {
        wipe();
        for (int i = 0; i < count; i++) {
            Mob mob = (Mob) (i % 5 == 3 ? EntityType.CREEPER : i % 5 == 4 ? EntityType.SPIDER : EntityType.HUSK).create(level);
            double r = spread * Math.sqrt((i + 0.5) / count), a = i * 2.4;
            mob.moveTo(at.x + Math.cos(a) * r, at.y, at.z + Math.sin(a) * r, i * 40, 0);
            mob.goalSelector.removeAllGoals(g -> true);
            mob.targetSelector.removeAllGoals(g -> true);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
            mob.setHealth((float) health);
            mob.setPersistenceRequired();
            level.addFreshEntity(mob);
            MOBS.add(mob);
        }
    }

    private static void wipe() {
        MOBS.forEach(LivingEntity::discard);
        MOBS.clear();
    }

    private static void models(ServerLevel level) {
        large(level, ORIGIN.offset(-7, 0, -8), BastionItems.PLASMA_CANNON_TURRET.get());
        large(level, ORIGIN.offset(-2, 0, -8), BastionItems.PLASMA_CANNON_TURRET_MK2.get());
        BlockPos core = ORIGIN.offset(5, 0, -8);
        FortressTurretBaseBlock.placeAt(level, core, BastionBlocks.FORTRESS_TURRET_BASE.get());
        ((TurretBaseBlockEntity) level.getBlockEntity(core)).inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.SUPERNOVA_CANNON_TURRET.get()));
    }

    private static void large(ServerLevel level, BlockPos pos, Item weapon) {
        LargeTurretBaseBlock.placeAt(level, pos, BastionBlocks.LARGE_TURRET_BASE.get());
        ((TurretBaseBlockEntity) level.getBlockEntity(pos)).inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(weapon));
    }

    private static void build(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        level.setWeatherParameters(6000, 0, false, false);
        level.setDayTime(6000);
        server.getPlayerList().getPlayers().get(0).setGameMode(GameType.CREATIVE);
        for (int x = -30; x <= 30; x++) {
            for (int z = -24; z <= 32; z++) {
                level.setBlock(ORIGIN.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int y = 0; y < 18; y++) level.setBlock(ORIGIN.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }
}
