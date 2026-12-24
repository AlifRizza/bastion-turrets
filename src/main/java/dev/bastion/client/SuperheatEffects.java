package dev.bastion.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import dev.bastion.Bastion;
import dev.bastion.client.render.ArcRenderer;
import dev.bastion.client.render.BastionRenderTypes;
import dev.bastion.client.vfx.VfxManager;
import dev.bastion.client.vfx.VfxParams;
import dev.bastion.client.vfx.VfxPresets;
import dev.bastion.config.BastionClientConfig;
import dev.bastion.network.MeltdownBurst;
import dev.bastion.registry.BastionSounds;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Superheated and Plasma Meltdown (spec 2026-12-23, 6.4). A hot mob is drawn a second time as plasma shining out of cracks
 * all over its own model, whatever mod it comes from; the cracks spread and widen with every stack, a molten one is
 * white-hot and drips. A Meltdown draws in for a moment, then throws strings of plasma out to its reach, and an arc jumps
 * to each mob it heats. Who is hot comes from the server (turret.Superheat); the time is counted down here.
 */
public final class SuperheatEffects {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int MAX_MOBS = 48, MAX_BURSTS = 48, MOLTEN = 4, FULL = 8;
    /** Ticks a change of stacks takes to show, and the glow to die down at the end. */
    private static final int EASE = 5, COOL = 12;
    private static final double SEEN = 72, HEARD = 40; // HEARD: the sound's attenuation_distance
    /** A burst: drawn in, then out; at most so many of them are heard in SOUND_WINDOW ticks. */
    private static final int DRAW_IN = 2, LIFE = 13, STRINGS = 18, SOUNDS = 4, SOUND_WINDOW = 10;
    private static final int GREEN = 0x3DFF6E, HOT = 0xD6FFE2;
    private static final ResourceLocation[] CRACKS = new ResourceLocation[5];
    private static final ResourceLocation GLOW = Bastion.id("textures/vfx/blast_glow.png"), STRING = Bastion.id("textures/vfx/arc.png");

    static {
        for (int i = 0; i < CRACKS.length; i++) CRACKS[i] = Bastion.id("textures/vfx/superheat_" + i + ".png");
    }

    private static final class Glow {
        int stacks, ticks, age;
        boolean molten;
        float shown, before; // heat as drawn, 0 to FULL
        float flare, flared;  // 1 as a stack lands, dying down (now and last tick)
        Entity entity;        // whose it is, once seen: a respawned player comes back under the same id
    }

    private static final class Burst {
        final Vec3 at;
        final float radius;
        final Vec3[] ways = new Vec3[STRINGS];
        final float[] reach = new float[STRINGS];
        int age;

        Burst(Vec3 at, float radius, RandomSource random) {
            this.at = at;
            this.radius = radius;
            for (int i = 0; i < STRINGS; i++) { // evenly over the sphere, a little more upwards than down
                double y = 1 - 1.7 * (i + 0.5) / STRINGS, turn = i * 2.39996 + random.nextDouble() * 0.7, flat = Math.sqrt(Math.max(0, 1 - y * y));
                ways[i] = new Vec3(flat * Math.cos(turn), y, flat * Math.sin(turn));
                reach[i] = 0.62f + 0.38f * random.nextFloat();
            }
        }
    }

    private static final Map<Integer, Glow> GLOWING = new HashMap<>();
    private static final List<Burst> BURSTS = new ArrayList<>();
    /** Mobs whose renderer could not take the second pass: they only steam. */
    private static final Set<EntityType<?>> REFUSED = new HashSet<>();
    private static int sounds, soundTimer;

    private SuperheatEffects() {
    }

    public static void set(int entityId, int stacks, int ticks, boolean molten) {
        Glow glow = GLOWING.computeIfAbsent(entityId, id -> new Glow());
        if (molten || stacks > glow.stacks) glow.flare = 1;
        glow.stacks = stacks;
        glow.ticks = ticks;
        glow.entity = null; // the server means whoever has this id now
        if (molten) glow.shown = glow.before = FULL;
        glow.molten = molten;
    }

    public static void meltdown(MeltdownBurst burst) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        if (BURSTS.size() >= MAX_BURSTS) BURSTS.remove(0);
        Vec3 at = burst.at();
        BURSTS.add(new Burst(at, burst.radius(), level.random));
        for (int id : burst.infected()) {
            Entity target = level.getEntity(id);
            if (target == null) continue;
            ArcRenderer.spawn(() -> at, () -> target.getBoundingBox().getCenter(), 0xFF000000 | burst.color(), 0.16f, 7, 2, 2, 0.22f, level.random.nextLong());
        }
        VfxManager.play(VfxPresets.MELTDOWN, at, new Vec3(0, 1, 0), VfxParams.of().color(0xFF000000 | burst.color()).seed(level.random.nextLong()));
        Entity ears = Minecraft.getInstance().getCameraEntity();
        if (ears != null && ears.position().distanceToSqr(at) < HEARD * HEARD && sounds++ < SOUNDS) {
            level.playLocalSound(at.x, at.y, at.z, BastionSounds.MELTDOWN_BURST.get(), SoundSource.HOSTILE, 1.1f, 0.92f + level.random.nextFloat() * 0.18f, false);
        }
    }

    public static void tick(ClientLevel level) {
        if (++soundTimer >= SOUND_WINDOW) soundTimer = sounds = 0;
        BURSTS.removeIf(burst -> ++burst.age >= LIFE);
        Minecraft mc = Minecraft.getInstance();
        GLOWING.entrySet().removeIf(entry -> {
            Glow glow = entry.getValue();
            Entity entity = level.getEntity(entry.getKey());
            glow.age++;
            glow.before = glow.shown;
            glow.flared = glow.flare;
            glow.flare *= 0.72f;
            float want = (glow.molten ? FULL : glow.stacks) * Mth.clamp(glow.ticks / (float) COOL, 0, 1);
            glow.shown += Mth.clamp(want - glow.shown, -1f, FULL / (float) EASE);
            if (entity != null && !entity.isInvisible() && !(entity == mc.player && mc.options.getCameraType().isFirstPerson())) steam(level.random, entity, glow);
            if (glow.entity == null) glow.entity = entity;
            return --glow.ticks <= 0 || entity != null && entity != glow.entity || entity == null && glow.age > 40 || entity != null && entity.isRemoved();
        });
    }

    /** Hot air off a mob that is well heated, drops off a molten one. */
    private static void steam(RandomSource random, Entity entity, Glow glow) {
        AABB box = entity.getBoundingBox();
        Vec3 at = new Vec3(Mth.lerp(random.nextDouble(), box.minX, box.maxX), Mth.lerp(0.3 + 0.7 * random.nextDouble(), box.minY, box.maxY), Mth.lerp(random.nextDouble(), box.minZ, box.maxZ));
        VfxParams params = VfxParams.of().color(0xFF000000 | GREEN).seed(random.nextLong());
        if (glow.molten && random.nextInt(3) == 0) VfxManager.play(VfxPresets.MOLTEN_DROP, at, new Vec3(0, -1, 0), params);
        else if (glow.shown > 2 && random.nextInt(26 - 2 * Math.round(glow.shown)) == 0) VfxManager.play(VfxPresets.SUPERHEAT_STEAM, at, new Vec3(0, 1, 0), params);
    }

    public static void clear() {
        GLOWING.clear();
        BURSTS.clear();
    }

    // --- cracks -----------------------------------------------------------------------------------

    /** Every hot mob in sight again, as cracks. Before the other effects: they lie on the bodies. */
    public static void renderMobs(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick, ClientLevel level) {
        if (GLOWING.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        Vec3 cam = camera.getPosition();
        Vector3f look = camera.getLookVector();
        record Seen(Entity entity, Glow glow, double distance) {
        }
        List<Seen> seen = new ArrayList<>();
        GLOWING.forEach((id, glow) -> {
            Entity entity = level.getEntity(id);
            if (entity == null || entity.isInvisible()) return;
            if (entity == camera.getEntity() && !camera.isDetached()) return;
            Vec3 to = entity.getBoundingBox().getCenter().subtract(cam);
            double distance = to.length(), size = entity.getBoundingBox().getSize();
            if (distance > SEEN + size || to.x * look.x() + to.y * look.y() + to.z * look.z() < -size) return;
            seen.add(new Seen(entity, glow, distance));
        });
        seen.sort(Comparator.comparingDouble(Seen::distance));
        int most = VfxManager.quality() == BastionClientConfig.VfxQuality.LOW ? MAX_MOBS / 3 : MAX_MOBS;
        List<Seen> drawn = seen.size() > most ? seen.subList(0, most) : seen;
        for (int sheet = 0; sheet < CRACKS.length; sheet++) { // sheet by sheet: one draw call each
            Cracks cracks = new Cracks(buffers, CRACKS[sheet], poseStack.last().normal().transform(new Vector3f(0, 1, 0)));
            for (Seen s : drawn) {
                if (sheet(s.glow, partialTick) != sheet || REFUSED.contains(s.entity.getType())) continue;
                cracks.light = light(s.glow, partialTick);
                cracks.char_ = Math.min(1, Mth.lerp(partialTick, s.glow.before, s.glow.shown));
                cracks.shaking = s.entity instanceof EnderMan enderman && enderman.isCreepy();
                cracks.quads.clear();
                cracks.corner = 0;
                PoseStack own = new PoseStack(); // its own: whatever the renderer leaves pushed goes with it
                own.last().pose().set(poseStack.last().pose());
                own.last().normal().set(poseStack.last().normal());
                try {
                    model(mc, s.entity, own, cracks, cam, partialTick);
                } catch (RuntimeException e) { // another mod's renderer that wants the game's own buffers
                    REFUSED.add(s.entity.getType());
                    LOG.warn("Superheated glow left out for {}: its renderer does not take a second pass", EntityType.getKey(s.entity.getType()), e);
                }
            }
        }
        VertexConsumer glow = buffers.getBuffer(BastionRenderTypes.smoothGlow(GLOW));
        for (Seen s : drawn) halo(glow, poseStack.last().pose(), cam, camera.getLeftVector(), camera.getUpVector(), s.entity, s.glow, partialTick);
    }

    /** Which cracks a mob shows: more and wider ones every two stacks or so, the last sheet when molten; -1 = none yet. */
    private static int sheet(Glow glow, float partialTick) {
        float heat = Mth.lerp(partialTick, glow.before, glow.shown);
        if (heat < 0.15f) return -1;
        return glow.molten ? MOLTEN : Mth.clamp(Math.round((heat - 1) / (FULL - 1) * (MOLTEN - 1)), 0, MOLTEN - 1);
    }

    /** They breathe, and flare up as a stack lands; the last ticks fade. */
    private static float light(Glow glow, float partialTick) {
        float heat = Mth.lerp(partialTick, glow.before, glow.shown), pulse = (glow.molten ? 0.96f + 0.04f * Mth.sin((glow.age + partialTick) * 0.9f) : 0.8f + 0.1f * Mth.sin((glow.age + partialTick) * 0.35f));
        return Math.min(1, heat / (glow.molten ? FULL : 1)) * Math.min(1, pulse + 0.35f * Mth.lerp(partialTick, glow.flared, glow.flare));
    }

    /** A shine round the bodies of well heated mobs, strongest round a molten one: they are read from afar and by day. */
    private static void halo(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Vector3f left, Vector3f up, Entity entity, Glow glow, float partialTick) {
        float heat = Mth.lerp(partialTick, glow.before, glow.shown) / FULL, alpha = (glow.molten ? 0.62f : 0.30f * heat * heat) * light(glow, partialTick) * Math.min(1, heat * 2);
        if (alpha < 0.02f) return;
        AABB box = entity.getBoundingBox().move(entity.getPosition(partialTick).subtract(entity.position()));
        float size = 0.62f * (float) (box.getYsize() + box.getXsize());
        billboard(buffer, pose, box.getCenter().subtract(cam), left, up, size, glow.molten ? mix(HOT, GREEN, 0.45f) : GREEN, alpha);
    }

    /** As the game itself draws it (EntityRenderDispatcher), without its shadow, fire and hitbox. */
    private static <T extends Entity> void model(Minecraft mc, T entity, PoseStack poseStack, MultiBufferSource buffers, Vec3 cam, float partialTick) {
        EntityRenderer<? super T> renderer = mc.getEntityRenderDispatcher().getRenderer(entity);
        Vec3 offset = renderer.getRenderOffset(entity, partialTick);
        double x = Mth.lerp(partialTick, entity.xOld, entity.getX()) - cam.x, y = Mth.lerp(partialTick, entity.yOld, entity.getY()) - cam.y,
                z = Mth.lerp(partialTick, entity.zOld, entity.getZ()) - cam.z;
        poseStack.translate(x + offset.x, y + offset.y, z + offset.z);
        renderer.render(entity, Mth.lerp(partialTick, entity.yRotO, entity.getYRot()), partialTick, poseStack, buffers, LightTexture.FULL_BRIGHT);
    }

    /**
     * Takes a mob's model from its renderer and hands on the same faces with cracks for a texture. The cracks are laid on each
     * face at the same size whatever the mob's texture is like (one tile a block), shifted by where the face lies in that
     * texture, so they stick to it as it moves. A face that comes again (glowing eyes, overlays) is left out: it would shine twice.
     */
    private static final class Cracks implements MultiBufferSource, VertexConsumer {
        private final MultiBufferSource buffers;
        private final RenderType type, loose;
        private final float[][] at = new float[4][3];
        private final Set<Long> quads = new HashSet<>();
        private float u, v, light, char_;
        private final Vector3f up;
        private int corner;
        /** An angry Enderman trembles: every pass is drawn a little elsewhere. */
        private boolean shaking;

        /** {@code up}: the world's up as the shader sees it, every face's normal: light of its own takes no shade. */
        Cracks(MultiBufferSource buffers, ResourceLocation sheet, Vector3f up) {
            this.buffers = buffers;
            this.up = up;
            this.type = BastionRenderTypes.modelHeat(sheet, false);
            this.loose = BastionRenderTypes.modelHeat(sheet, true);
        }

        @Override
        public VertexConsumer getBuffer(RenderType asked) {
            corner = 0;
            return asked.format() == DefaultVertexFormat.NEW_ENTITY && asked.mode() == VertexFormat.Mode.QUADS ? this : new Nothing(); // a new one each time: vanilla refuses to pair a consumer with itself (enchanted items)
        }

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            at[corner][0] = (float) x;
            at[corner][1] = (float) y;
            at[corner][2] = (float) z;
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            if (corner == 0) {
                this.u = u;
                this.v = v;
            }
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            return this;
        }

        @Override
        public void endVertex() {
            if (++corner < 4) return;
            corner = 0;
            long key = 0;
            for (float[] p : at) for (float f : p) key = key * 31 + Float.floatToIntBits(f);
            if (!quads.add(key)) return;
            VertexConsumer out = buffers.getBuffer(shaking ? loose : type);
            float u0 = u * 7.3f, v0 = v * 5.1f, w = length(at[0], at[1]), h = length(at[1], at[2]);
            for (int i = 0; i < 4; i++) {
                out.vertex(at[i][0], at[i][1], at[i][2], light, light, light, char_, u0 + (i == 1 || i == 2 ? w : 0), v0 + (i >= 2 ? h : 0),
                        OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT, up.x(), up.y(), up.z());
            }
        }

        private static float length(float[] a, float[] b) {
            return Mth.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
        }

        @Override
        public void defaultColor(int red, int green, int blue, int alpha) {
        }

        @Override
        public void unsetDefaultColor() {
        }
    }

    /** Swallows what is not part of a model: names, shimmer, lines. */
    private static final class Nothing implements VertexConsumer {
        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            return this;
        }

        @Override
        public void endVertex() {
        }

        @Override
        public void defaultColor(int red, int green, int blue, int alpha) {
        }

        @Override
        public void unsetDefaultColor() {
        }
    }

    // --- Meltdown ---------------------------------------------------------------------------------

    public static void renderBursts(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick) {
        if (BURSTS.isEmpty()) return;
        Matrix4f pose = poseStack.last().pose();
        Vec3 cam = camera.getPosition();
        Vector3f left = camera.getLeftVector(), up = camera.getUpVector();
        VertexConsumer deep = buffers.getBuffer(BastionRenderTypes.translucentGlow(STRING)); // so that they read against a bright day
        for (Burst b : BURSTS) strings(deep, pose, cam, b, partialTick, 0.30f, 0x0C7A34, 0.85f);
        VertexConsumer bright = buffers.getBuffer(BastionRenderTypes.additiveGlow(STRING));
        for (Burst b : BURSTS) strings(bright, pose, cam, b, partialTick, 0.17f, mix(HOT, GREEN, out(b, partialTick)), 1);
        VertexConsumer glow = buffers.getBuffer(BastionRenderTypes.smoothGlow(GLOW));
        for (Burst b : BURSTS) {
            float t = b.age + partialTick, k = out(b, partialTick), left1 = 1 - k;
            Vec3 at = b.at.subtract(cam);
            if (t < DRAW_IN) { // everything runs together first
                float in = t / DRAW_IN;
                billboard(glow, pose, at, left, up, Mth.lerp(in, b.radius * 0.9f, 0.5f), GREEN, 0.7f * in);
                billboard(glow, pose, at, left, up, 0.55f * in, HOT, in);
                continue;
            }
            billboard(glow, pose, at, left, up, b.radius * (0.75f + 0.5f * k), GREEN, 0.95f * left1 * left1);
            billboard(glow, pose, at, left, up, 1.1f * left1, HOT, left1 * left1);
            for (int i = 0; i < STRINGS; i++) billboard(glow, pose, head(b, i, k).subtract(cam), left, up, 0.42f * left1, mix(HOT, GREEN, k), left1);
        }
    }

    /** 0 while it draws in and as it breaks out, 1 when it is over. */
    private static float out(Burst b, float partialTick) {
        return Mth.clamp((b.age + partialTick - DRAW_IN) / (LIFE - DRAW_IN), 0, 1);
    }

    /** A string of plasma from its tail to its head: thrown out fast, then held back and pulled down. */
    private static void strings(VertexConsumer buffer, Matrix4f pose, Vec3 cam, Burst b, float partialTick, float width, int rgb, float alpha) {
        float k = out(b, partialTick);
        if (k <= 0) return;
        float fade = alpha * Mth.clamp((1 - k) / 0.45f, 0, 1);
        for (int i = 0; i < STRINGS; i++) {
            Vec3 head = head(b, i, k), mid = head(b, i, Math.max(0, k - 0.10f)), tail = head(b, i, Math.max(0, k - 0.22f));
            if (head.distanceToSqr(tail) > 1e-4) ArcRenderer.strip(buffer, pose, cam, List.of(tail, mid, head), width * (1.1f - 0.7f * k), rgb, fade);
        }
    }

    private static Vec3 head(Burst b, int i, float k) {
        float far = 1 - (1 - k) * (1 - k) * (1 - k) * (1 - k);
        return b.at.add(b.ways[i].scale(b.radius * b.reach[i] * far)).add(0, -0.7 * k * k, 0);
    }

    private static void billboard(VertexConsumer buffer, Matrix4f pose, Vec3 at, Vector3f left, Vector3f up, float size, int rgb, float alpha) {
        for (int i = 0; i < 4; i++) {
            float l = i == 0 || i == 3 ? -size : size, u = i < 2 ? -size : size;
            buffer.vertex(pose, (float) at.x + left.x() * l + up.x() * u, (float) at.y + left.y() * l + up.y() * u, (float) at.z + left.z() * l + up.z() * u)
                    .color((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, Mth.clamp(alpha, 0, 1))
                    .uv(l < 0 ? 0 : 1, u < 0 ? 1 : 0).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
        }
    }

    private static int mix(int from, int to, float t) {
        int r = Math.round(Mth.lerp(t, from >> 16 & 255, to >> 16 & 255)), g = Math.round(Mth.lerp(t, from >> 8 & 255, to >> 8 & 255));
        return r << 16 | g << 8 | Math.round(Mth.lerp(t, from & 255, to & 255));
    }
}
