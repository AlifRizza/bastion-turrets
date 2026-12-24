package dev.bastion.client;

import dev.bastion.Bastion;
import dev.bastion.client.overwatch.OverwatchClient;
import dev.bastion.client.overwatch.OverwatchHud;
import dev.bastion.client.particle.VfxParticle;
import dev.bastion.client.particle.VfxParticle.Behavior;
import dev.bastion.client.render.BakedTurretBaseModel;
import dev.bastion.client.render.BroodCapsuleRenderer;
import dev.bastion.client.render.BroodSpiderRenderer;
import dev.bastion.client.render.EmissiveLayer;
import dev.bastion.client.render.HiveDroneRenderer;
import dev.bastion.client.render.RocketRenderer;
import dev.bastion.client.render.SatelliteUplinkRenderer;
import dev.bastion.client.render.TurretBaseRenderer;
import dev.bastion.client.render.WorkstationRenderer;
import dev.bastion.client.screen.ControlHubScreen;
import dev.bastion.client.screen.FeedHubScreen;
import dev.bastion.client.screen.TurretScreen;
import dev.bastion.client.screen.WorkstationScreen;
import dev.bastion.hub.HubConnectorItem;
import dev.bastion.projectile.TurretArrowEntity;
import dev.bastion.registry.BastionBlockEntities;
import dev.bastion.registry.BastionEntities;
import dev.bastion.registry.BastionItems;
import dev.bastion.registry.BastionParticles;
import dev.bastion.registry.BastionMenus;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.SpectralArrowRenderer;
import net.minecraft.client.renderer.entity.TippableArrowRenderer;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.registries.RegistryObject;

/** Client-only wiring: renderers, particle providers, screens and item properties. Never loaded on a dedicated server. */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BastionClient {
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(BastionMenus.TURRET.get(), TurretScreen::new);
            MenuScreens.register(BastionMenus.WORKSTATION.get(), WorkstationScreen::new);
            MenuScreens.register(BastionMenus.FEED_HUB.get(), FeedHubScreen::new);
            MenuScreens.register(BastionMenus.CONTROL_HUB.get(), ControlHubScreen::new);
            // A linked connector shows its lamp lit (models/item/hub_connector.json override).
            ItemProperties.register(BastionItems.HUB_CONNECTOR.get(), Bastion.id("linked"),
                    (stack, level, entity, seed) -> HubConnectorItem.isLinked(stack) ? 1 : 0);
            ItemProperties.register(BastionItems.OVERWATCH_LINK.get(), Bastion.id("linked"),
                    (stack, level, entity, seed) -> HubConnectorItem.isLinked(stack) ? 1 : 0);
        });
    }

    /** Overwatch: switch to the next / previous turret (PLAN "Overwatch Link"), under Controls > Bastion. */
    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(OverwatchClient.NEXT);
        event.register(OverwatchClient.PREVIOUS);
        event.register(OverwatchClient.MODE);
    }

    /** The Overwatch CCTV HUD, over everything; it draws only during a session. */
    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("overwatch", (gui, graphics, partialTick, width, height) -> OverwatchHud.render(graphics, partialTick, width, height));
    }

    @SubscribeEvent
    public static void onRegisterGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register("turret_base", new BakedTurretBaseModel.Loader());
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BastionBlockEntities.TURRET_BASE.get(), context -> new TurretBaseRenderer());
        event.registerBlockEntityRenderer(BastionBlockEntities.WORKSTATION.get(), context -> new WorkstationRenderer());
        event.registerBlockEntityRenderer(BastionBlockEntities.SATELLITE_UPLINK.get(), context -> new SatelliteUplinkRenderer());
        event.registerEntityRenderer(BastionEntities.TURRET_HITBOX.get(), NoopRenderer::new);
        event.registerEntityRenderer(BastionEntities.TURRET_ROCKET.get(), RocketRenderer::new);
        event.registerEntityRenderer(BastionEntities.TURRET_MISSILE.get(), context -> new RocketRenderer<>(context, "turret_missile"));
        event.registerEntityRenderer(BastionEntities.TURRET_CLUSTER_ROCKET.get(), context -> new RocketRenderer<>(context, "turret_cluster_rocket"));
        event.registerEntityRenderer(BastionEntities.TURRET_MICRO_MISSILE.get(), context -> new RocketRenderer<>(context, "turret_missile", 0.62f));
        event.registerEntityRenderer(BastionEntities.TURRET_FIRESTORM_SHELL.get(), context -> new RocketRenderer<>(context, "turret_firestorm_shell"));
        event.registerEntityRenderer(BastionEntities.TURRET_MORTAR_SHELL.get(), context -> new RocketRenderer<>(context, "turret_mortar_shell"));
        event.registerEntityRenderer(BastionEntities.TURRET_BROOD_CAPSULE.get(), BroodCapsuleRenderer::new);
        event.registerEntityRenderer(BastionEntities.BROOD_SPIDER.get(), BroodSpiderRenderer::new);
        event.registerEntityRenderer(BastionEntities.HIVE_DRONE.get(), HiveDroneRenderer::new);
        event.registerEntityRenderer(BastionEntities.TURRET_JAVELIN.get(), context -> new RocketRenderer<>(context, "turret_javelin", EmissiveLayer.MODEL_GLOW));
        // The vanilla arrow (PLAN early-game exception), plain or tipped; one made from a spectral arrow looks like one.
        event.registerEntityRenderer(BastionEntities.TURRET_ARROW.get(), context -> new TippableArrowRenderer(context) {
            @Override
            public ResourceLocation getTextureLocation(Arrow arrow) {
                return arrow instanceof TurretArrowEntity turret && turret.spectral() ? SpectralArrowRenderer.SPECTRAL_ARROW_LOCATION
                        : super.getTextureLocation(arrow);
            }
        });
    }

    /** How each particle moves and looks (PLAN 5.4); sprites come from assets/bastion/particles/<type>.json. */
    @SubscribeEvent
    public static void onRegisterParticles(RegisterParticleProvidersEvent event) {
        particle(event, BastionParticles.SPARK, Behavior.billboard(true).stretched(0.5f, true).physics(0.9f, 0.96f, true));
        particle(event, BastionParticles.EMBER, Behavior.billboard(true).physics(-0.02f, 0.96f, false));
        particle(event, BastionParticles.SMOKE_PUFF, Behavior.billboard(false).physics(-0.01f, 0.92f, false).spinning(0.02f));
        particle(event, BastionParticles.HEAT_HAZE, Behavior.billboard(false).physics(-0.02f, 0.94f, false).spinning(0.01f));
        particle(event, BastionParticles.SHOCKWAVE_RING, Behavior.billboard(true).flat(0));
        particle(event, BastionParticles.MUZZLE_FLASH, Behavior.billboard(true).withFrames());
        particle(event, BastionParticles.DEBRIS, Behavior.billboard(false).physics(1f, 0.98f, true).spinning(0.3f));
        particle(event, BastionParticles.MUZZLE_RING, Behavior.billboard(true).flat(1));
        particle(event, BastionParticles.IMPACT_SPLASH, Behavior.billboard(true).withFrames().flat(0));
        particle(event, BastionParticles.SMOKE_WISP, Behavior.billboard(false).physics(-0.012f, 0.95f, false));
        particle(event, BastionParticles.FIREBALL, Behavior.billboard(true).withFrames().physics(-0.012f, 0.86f, false).spinning(0.03f).burning());
        particle(event, BastionParticles.BLAST_SMOKE, Behavior.billboard(false).physics(-0.016f, 0.93f, false).spinning(0.012f));
        particle(event, BastionParticles.FLAME, Behavior.billboard(true).stretched(0.35f, false).physics(-0.01f, 0.87f, false).burning());
        particle(event, BastionParticles.DUST_RING, Behavior.billboard(false).flat(0));
        particle(event, BastionParticles.FLAME_JET, Behavior.billboard(true).withFrames().physics(-0.02f, 0.9f, false).spinning(0.05f)
                .burning().colliding());
        particle(event, BastionParticles.WIND_STREAK, Behavior.billboard(false).stretched(1.5f, false).physics(0, 0.7f, false));
    }

    private static void particle(RegisterParticleProvidersEvent event, RegistryObject<ParticleType<BastionParticles.Options>> type, Behavior behavior) {
        event.registerSpriteSet(type.get(), sprites -> new VfxParticle.Provider(sprites, behavior));
    }
}
