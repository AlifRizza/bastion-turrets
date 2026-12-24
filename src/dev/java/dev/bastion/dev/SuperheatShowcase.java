package dev.bastion.dev;

import dev.bastion.Bastion;
import dev.bastion.damage.BastionDamageTypes;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.Superheat;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.turret.TurretTier;
import dev.bastion.weapon.Meltdown;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
 * Dev-only look at Superheated and the Plasma Meltdown (-Pshowcase=superheat in a scratch world): a row of mobs with 1, 3, 5
 * and 8 stacks and a molten one, by night and by day (-PstressMob=mod:mob puts that mob in the row), then a chain of Meltdowns
 * and a Hyperion at work on a crowd. Shots: showcase_superheat_*.png.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID, value = Dist.CLIENT)
public final class SuperheatShowcase {
    private static final boolean ON = "superheat".equals(System.getProperty("bastion.showcase"));
    private static final BlockPos ORIGIN = new BlockPos(600, 150, 0); // out of reach of the turrets that stand in showcase_fx
    private static final int NIGHT = 100, DAY = 180, CHAIN = 260, HYPERION = 340, END = 640;
    private static final int[] STACKS = {0, 1, 3, 5, 8, -1};
    private static final List<LivingEntity> MOBS = new ArrayList<>();
    private static int tick = -1;

    private SuperheatShowcase() {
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
        if (tick == 20) Showcase.server(server, SuperheatShowcase::build);
        if (tick == 22) mc.options.hideGui = true;
        if (tick == 40) Showcase.camera(server, middle.add(0, 2.4, -6.5), middle.add(0, 1, 0));
        if (tick == 50) Showcase.server(server, s -> row(s.overworld()));
        if (tick >= 60 && tick < CHAIN - 5 && tick % 10 == 0) Showcase.server(server, s -> heat());
        if (tick == NIGHT || tick == NIGHT + 7) Showcase.shot(mc, "superheat_row_night_" + (tick - NIGHT));
        if (tick == NIGHT + 20) Showcase.server(server, s -> s.overworld().setDayTime(6000));
        if (tick == DAY || tick == DAY + 7) Showcase.shot(mc, "superheat_row_day_" + (tick - DAY));
        if (tick == CHAIN - 4) {
            Showcase.server(server, s -> chain(s.overworld(), 0));
            Showcase.camera(server, middle.add(-1, 6, -9), middle.add(0, 0.6, 1));
        }
        if (tick == CHAIN + 4) Showcase.server(server, s -> set(s.overworld()));
        if (tick >= CHAIN + 6 && tick < CHAIN + 46 && tick % 2 == 0) Showcase.shot(mc, String.format("superheat_chain_%02d", tick - CHAIN - 6));
        if (tick == HYPERION - 20) Showcase.server(server, s -> hyperion(s.overworld()));
        if (tick == HYPERION - 15) Showcase.camera(server, middle.add(-8.5, 4.6, -5.5), middle.add(1.5, 0.8, 4.5));
        if (tick >= HYPERION && tick < END - 20 && tick % 10 == 0) Showcase.shot(mc, String.format("superheat_hyperion_%03d", tick - HYPERION));
        if (tick == HYPERION + 150) Showcase.camera(server, middle.add(-5.6, 3.4, 2.2), middle.add(-1.4, 2.4, -2.2));
        if (tick == END) mc.stop();
    }

    private static LivingEntity mob(ServerLevel level, EntityType<?> type, double x, double z) {
        Mob mob = (Mob) type.create(level);
        mob.setNoAi(true);
        mob.moveTo(ORIGIN.getX() + 0.5 + x, ORIGIN.getY(), ORIGIN.getZ() + 0.5 + z, 180, 0);
        mob.setYHeadRot(180);
        mob.setYBodyRot(180);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        MOBS.add(mob);
        return mob;
    }

    private static void tough(LivingEntity mob) {
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100000);
        mob.setHealth(100000);
    }

    private static void row(ServerLevel level) {
        ResourceLocation other = ResourceLocation.tryParse(System.getProperty("bastion.stressMob", "minecraft:husk"));
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(other);
        for (int i = 0; i < STACKS.length; i++) {
            tough(mob(level, i == 3 ? EntityType.SKELETON : type, (i - 2.5) * 1.7, 0));
            LivingEntity back = mob(level, i % 3 == 0 ? EntityType.CREEPER : i % 3 == 1 ? EntityType.SPIDER : EntityType.ZOMBIE, (i - 2.5) * 2.1, 2.6);
            tough(back);
            if (back.getType() == EntityType.ZOMBIE) back.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        }
    }

    private static void heat() {
        for (int i = 0; i < MOBS.size(); i++) {
            int stacks = STACKS[i / 2];
            if (stacks > 0) Superheat.add(MOBS.get(i), stacks, stacks, true);
            else if (stacks < 0) Superheat.melt(MOBS.get(i), 40);
        }
    }

    private static void wipe() {
        MOBS.forEach(LivingEntity::discard);
        MOBS.clear();
    }

    private static void chain(ServerLevel level, int unused) {
        wipe();
        for (int i = 0; i < 14; i++) tough(mob(level, i % 4 == 3 ? EntityType.CREEPER : EntityType.HUSK, (i % 7 - 3) * 1.8 + i / 7 * 0.7, i / 7 * 1.9));
    }

    private static void set(ServerLevel level) {
        MOBS.forEach(m -> Superheat.add(m, 5, 8, true));
        Superheat.add(MOBS.get(0), 3, 8, true);
        Meltdown.check(MOBS.get(0), new Meltdown.Rule(8, 2.5, 4, 3, 2, 3, 40, 8, 0x3DFF6E), e -> e instanceof Mob, BastionDamageTypes.of(level, BastionDamageTypes.TURRET_PLASMA));
    }

    private static void hyperion(ServerLevel level) {
        wipe();
        BlockPos at = ORIGIN.offset(-2, 0, -3);
        LargeTurretBaseBlock.placeAt(level, at, BastionBlocks.LARGE_TURRET_BASE.get());
        TurretBaseBlockEntity base = (TurretBaseBlockEntity) level.getBlockEntity(at);
        base.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.HYPERION_ARRAY_TURRET.get()));
        base.inventory().setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.CREATIVE_AMMO.get()));
        Showcase.place(level, ORIGIN.offset(-6, 0, -3), Direction.UP, BastionItems.PLASMA_REPEATER_TURRET_MK2.get(), TurretTier.T1);
        tough(mob(level, EntityType.HUSK, 0, 15)); // keeps them firing until they vent
        for (int i = 0; i < 40; i++) {
            LivingEntity husk = mob(level, EntityType.HUSK, 1 + i % 8 * 1.3 - 3, 7 + i / 8 * 1.4);
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(i % 2 == 0 ? 20 : 100);
            husk.setHealth(husk.getMaxHealth());
        }
    }

    private static void build(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        level.setWeatherParameters(6000, 0, false, false);
        level.setDayTime(18000);
        server.getPlayerList().getPlayers().get(0).setGameMode(GameType.CREATIVE);
        for (int x = -30; x <= 30; x++) {
            for (int z = -24; z <= 30; z++) {
                level.setBlock(ORIGIN.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int y = 0; y < 16; y++) level.setBlock(ORIGIN.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }
}
