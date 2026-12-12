package dev.bastion.dev;

import dev.bastion.Bastion;
import dev.bastion.registry.BastionBlocks;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.LargeTurretBaseBlock;
import dev.bastion.turret.TurretBaseBlockEntity;
import dev.bastion.turret.TurretInventory;
import dev.bastion.turret.TurretTier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.BlockPos;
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

/**
 * Dev-only reference shots of the Anti-Air Turret (-Pshowcase=refs in a scratch world, user 2026-11-21: images for a video
 * generator): a switched-off T3 Anti-Air on its Large Base (pods at rest, 35 up) on lime concrete inside lime walls, from six
 * sides with a narrow field of view (run/screenshots/showcase_refs_<angle>.png); tools/make_refs.py keys the lime to white.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID, value = Dist.CLIENT)
public final class RefsShowcase {
    private static final boolean ON = "refs".equals(System.getProperty("bastion.showcase"));
    /** Camera angles around the turret; 0 is straight in front of the barrels. */
    private static final int[] ANGLES = {0, 35, 90, 145, 180, 325};
    private static volatile BlockPos origin = BlockPos.ZERO;
    private static int tick = -1, fov;

    private RefsShowcase() {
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
        Vec3 aim = Vec3.atBottomCenterOf(origin).add(0.5, 1.35, 0.5); // the middle of the 2x2 base, half the turret up
        if (tick == 20) Showcase.server(server, RefsShowcase::build);
        if (tick == 30) {
            mc.options.hideGui = true;
            fov = mc.options.fov().get();
            mc.options.fov().set(30);
        }
        for (int i = 0; i < ANGLES.length; i++) {
            int at = 50 + i * 30;
            double angle = Math.toRadians(ANGLES[i]);
            if (tick == at) Showcase.camera(server, aim.add(Math.sin(angle) * 9.5, 2.6, Math.cos(angle) * 9.5), aim);
            if (tick == at + 25) Showcase.shot(mc, "refs_" + ANGLES[i]);
        }
        if (tick == 50 + ANGLES.length * 30 + 10) {
            mc.options.fov().set(fov);
            mc.stop();
        }
    }

    /** Above the spawn: a lime floor and a ring of lime walls, open to the noon sun, around the turret. */
    private static void build(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        level.setWeatherParameters(6000, 0, false, false);
        level.setDayTime(6000);
        BlockPos spawn = level.getSharedSpawnPos();
        origin = new BlockPos(spawn.getX() + 200, 200, spawn.getZ()); // well away from the other scenes over the spawn
        for (int x = -16; x <= 17; x++) {
            for (int z = -16; z <= 17; z++) {
                level.setBlock(origin.offset(x, -1, z), Blocks.LIME_CONCRETE.defaultBlockState(), 2);
                for (int y = 0; y < 16; y++) {
                    boolean wall = Math.max(Math.abs(x - 0.5), Math.abs(z - 0.5)) == 16.5;
                    level.setBlock(origin.offset(x, y, z), wall ? Blocks.LIME_CONCRETE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        LargeTurretBaseBlock.placeAt(level, origin, BastionBlocks.LARGE_TURRET_BASE.get());
        if (!(level.getBlockEntity(origin) instanceof TurretBaseBlockEntity turret)) return;
        for (TurretTier t : TurretTier.values()) if (t.ordinal() > 0) turret.upgradeTo(t);
        turret.inventory().setStackInSlot(TurretInventory.WEAPON, new ItemStack(BastionItems.ANTI_AIR_TURRET.get()));
        turret.setEnabled(false); // no sweep: the pods hold their rest elevation
    }
}
