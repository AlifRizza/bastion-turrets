package dev.bastion.client.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Function;

/**
 * Bastion render types, PLAN 5.1. Extends RenderType only to reach its protected state shards.
 * BEAM arrives with the post-MVP beam weapons; SOFT_PARTICLE is a particle render type (VfxParticle).
 */
public final class BastionRenderTypes extends RenderType {
    /** Additive (SRC_ALPHA, ONE), no depth write, fullbright: projectile glow, tracers, muzzle flash, holograms. */
    private static final Function<ResourceLocation, RenderType> ADDITIVE_GLOW = Util.memoize(texture -> create("bastion_additive_glow",
            DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS, 1024, false, true,
            CompositeState.builder()
                    .setShaderState(POSITION_COLOR_TEX_LIGHTMAP_SHADER)
                    .setTextureState(new TextureStateShard(texture, true, false)) // smooth glow gradients
                    .setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setOutputState(PARTICLES_TARGET)
                    .createCompositeState(false)));

    /** Like ADDITIVE_GLOW but alpha-blended: a coloured halo that still shows against a bright daytime sky (lightning). */
    private static final Function<ResourceLocation, RenderType> TRANSLUCENT_GLOW = Util.memoize(texture -> create("bastion_translucent_glow",
            DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS, 1024, false, true,
            CompositeState.builder()
                    .setShaderState(POSITION_COLOR_TEX_LIGHTMAP_SHADER)
                    .setTextureState(new TextureStateShard(texture, true, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setOutputState(PARTICLES_TARGET)
                    .createCompositeState(false)));

    /** Vanilla's NO_DEPTH_TEST leaves the depth test as it finds it, and it is on while the level is drawn: this one turns it off. */
    private static final DepthTestStateShard THROUGH = new DepthTestStateShard("bastion_through", 519) {
        @Override
        public void setupRenderState() {
            com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
        }

        @Override
        public void clearRenderState() {
            com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
        }
    };

    /** Like TRANSLUCENT_GLOW, through blocks and bodies (Hunter's Mark behind a wall). */
    private static final Function<ResourceLocation, RenderType> THROUGH_WALLS = Util.memoize(texture -> create("bastion_through_walls",
            DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS, 1024, false, true,
            CompositeState.builder()
                    .setShaderState(POSITION_COLOR_TEX_LIGHTMAP_SHADER)
                    .setTextureState(new TextureStateShard(texture, true, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setDepthTestState(THROUGH)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setOutputState(PARTICLES_TARGET)
                    .createCompositeState(false)));

    /**
     * Like TRANSLUCENT_GLOW but lit by the world: vanilla's position_color_tex_lightmap shader never reads the light it is
     * given, the text shader (same vertex format) multiplies by it and adds fog. Smoke trails, sling shots.
     */
    private static final Function<ResourceLocation, RenderType> TRANSLUCENT_LIT = Util.memoize(texture -> create("bastion_translucent_lit",
            DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS, 1024, false, true,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_TEXT_SHADER)
                    .setTextureState(new TextureStateShard(texture, true, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setOutputState(PARTICLES_TARGET)
                    .createCompositeState(false)));

    /**
     * Soft smoke and fire, lit by the world, with fog (BlastWaves). The shaders above throw away everything under a tenth of
     * full opacity, which cuts a hard edge where a cloud should fade out; the block shaders (vertex format BLOCK) do not. Not sorted: BlastWaves does it.
     */
    private static final Function<ResourceLocation, RenderType> SMOOTH_LIT = Util.memoize(texture -> create("bastion_smooth_lit",
            DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, 4096, false, false, smooth(texture, RENDERTYPE_TRANSLUCENT_SHADER, TRANSLUCENT_TRANSPARENCY)));

    /** The same without that edge, additive and without fog (fog would add its own colour). */
    private static final Function<ResourceLocation, RenderType> SMOOTH_GLOW = Util.memoize(texture -> create("bastion_smooth_glow",
            DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, 4096, false, false, smooth(texture, RENDERTYPE_TRANSLUCENT_MOVING_BLOCK_SHADER, LIGHTNING_TRANSPARENCY)));

    /** SMOOTH_GLOW seen through blocks and bodies (OverwatchArc behind a hill). */
    private static final Function<ResourceLocation, RenderType> SMOOTH_THROUGH = Util.memoize(texture -> create("bastion_smooth_through",
            DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, 4096, false, false, smooth(texture, RENDERTYPE_TRANSLUCENT_MOVING_BLOCK_SHADER, LIGHTNING_TRANSPARENCY, THROUGH)));

    private static CompositeState smooth(ResourceLocation texture, ShaderStateShard shader, TransparencyStateShard transparency) {
        return smooth(texture, shader, transparency, LEQUAL_DEPTH_TEST);
    }

    private static CompositeState smooth(ResourceLocation texture, ShaderStateShard shader, TransparencyStateShard transparency, DepthTestStateShard depth) {
        return CompositeState.builder()
                .setDepthTestState(depth)
                .setShaderState(shader)
                .setTextureState(new TextureStateShard(texture, true, false))
                .setTransparencyState(transparency)
                .setLightmapState(LIGHTMAP)
                .setCullState(NO_CULL)
                .setWriteMaskState(COLOR_WRITE)
                .setOutputState(PARTICLES_TARGET)
                .createCompositeState(false);
    }

    private static final RenderType GHOST_BOX = create("bastion_ghost_box", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS,
            256, false, true, CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    /**
     * GeckoLib emissive layer: vanilla entity_translucent_emissive without the per-frame quad sort. The glow lies on the
     * model's own faces, so the order never shows, while sorting every turret's glow each frame was a top render cost.
     * Pulled a hair towards the camera (decal offset): a base's faces are also in the chunk mesh (BakedTurretBaseModel),
     * whose float rounding differs from this pass, so sloped glow faces (the Fortress's buttress strips) z-fought it.
     */
    private static final Function<ResourceLocation, RenderType> MODEL_GLOW = Util.memoize(texture -> create("bastion_model_glow",
            DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, true, false,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                    .setTextureState(new TextureStateShard(texture, false, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setOverlayState(OVERLAY)
                    .setLayeringState(POLYGON_OFFSET_LAYERING)
                    .createCompositeState(false)));

    /**
     * Light shining out of a mob, drawn over its own model a second time (SuperheatEffects): the colour is added, the alpha
     * darkens the mob underneath (premultiplied), and only on the very pixels the model drew (equal depth, as the
     * enchantment glint does it), so holes in its texture stay holes.
     */
    private static final TransparencyStateShard PREMULTIPLIED = new TransparencyStateShard("bastion_premultiplied", () -> {
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
    }, () -> {
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
    });

    private static final Function<ResourceLocation, RenderType> MODEL_HEAT = Util.memoize(texture -> heat(texture, EQUAL_DEPTH_TEST, NO_LAYERING));
    /** For a model that is not drawn twice at the same spot (an angry Enderman trembles): on its faces or a hair in front. */
    private static final Function<ResourceLocation, RenderType> LOOSE_MODEL_HEAT = Util.memoize(texture -> heat(texture, LEQUAL_DEPTH_TEST, POLYGON_OFFSET_LAYERING));

    private static RenderType heat(ResourceLocation texture, DepthTestStateShard depth, LayeringStateShard layering) {
        return create("bastion_model_heat", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 4096, false, false,
                CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new TextureStateShard(texture, true, false))
                        .setTransparencyState(PREMULTIPLIED)
                        .setDepthTestState(depth)
                        .setLayeringState(layering)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setOverlayState(OVERLAY)
                        .createCompositeState(false));
    }

    private BastionRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize,
                               boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
        super(name, format, mode, bufferSize, crumbling, sort, setup, clear);
    }

    /** Vertex order: position, colour, uv, light (use LightTexture.FULL_BRIGHT). */
    public static RenderType additiveGlow(ResourceLocation texture) {
        return ADDITIVE_GLOW.apply(texture);
    }

    /** Vertex order as {@link #additiveGlow}; fullbright whatever light is passed. */
    public static RenderType translucentGlow(ResourceLocation texture) {
        return TRANSLUCENT_GLOW.apply(texture);
    }

    /** Vertex order as {@link #additiveGlow}; seen through blocks and bodies. */
    public static RenderType throughWalls(ResourceLocation texture) {
        return THROUGH_WALLS.apply(texture);
    }

    /** Vertex order as {@link #additiveGlow}; pass the world's light where the quad is (dark at night). */
    public static RenderType translucentLit(ResourceLocation texture) {
        return TRANSLUCENT_LIT.apply(texture);
    }

    /** Vertex order: position, colour, uv, light, normal. Soft edges; pass the world's light, or FULL_BRIGHT for fire. */
    public static RenderType smoothLit(ResourceLocation texture) {
        return SMOOTH_LIT.apply(texture);
    }

    /** Vertex order as {@link #smoothLit}; additive, use LightTexture.FULL_BRIGHT. */
    public static RenderType smoothGlow(ResourceLocation texture) {
        return SMOOTH_GLOW.apply(texture);
    }

    /** Vertex order as {@link #smoothLit}; additive, seen through blocks and bodies. */
    public static RenderType smoothThrough(ResourceLocation texture) {
        return SMOOTH_THROUGH.apply(texture);
    }

    /** Vertex order: position, colour, uv, overlay, light, normal (a model's own). */
    public static RenderType modelHeat(ResourceLocation texture, boolean loose) {
        return (loose ? LOOSE_MODEL_HEAT : MODEL_HEAT).apply(texture);
    }

    /** Placement hologram boxes: flat colour, translucent, both sides, no depth write. */
    public static RenderType ghostBox() {
        return GHOST_BOX;
    }

    /** Emissive panels and lights on models (GeckoLib emissive layer): translucent, fullbright. */
    public static RenderType translucentEmissive(ResourceLocation texture) {
        return MODEL_GLOW.apply(texture);
    }
}
