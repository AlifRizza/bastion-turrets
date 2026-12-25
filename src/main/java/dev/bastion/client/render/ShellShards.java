package dev.bastion.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bastion.Bastion;
import dev.bastion.client.vfx.VfxManager;
import dev.bastion.config.BastionClientConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.util.RenderUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The shell of a Brood capsule after it broke (user 2026-12-25: "pecahannya ga selalu sama, tergantung physics"): the pod's own
 * model, as it lay, cut by random planes into closed pieces, each a rigid body from then on. It falls, strikes the blocks with
 * its corners (an impulse where it touches, with friction), tumbles, comes to rest on a face and shrinks away. Broken edges
 * glow green and cool. Client side only.
 */
public final class ShellShards {
    private static final ResourceLocation MODEL = Bastion.id("geo/entity/turret_brood_capsule.geo.json"), TEXTURE = Bastion.id("textures/entity/turret_brood_capsule.png"),
            GLOW = Bastion.id("textures/vfx/casing.png");
    /** The model's middle, above its foot (blocks). */
    public static final float MIDDLE = 0.375f;
    private static final int MAX = 240, STEPS = 3, SHRINK = 14, HOT = 26;
    private static final float GRAVITY = 0.045f, BOUNCE = 0.3f, FRICTION = 0.55f;
    /** Ticks at rest after which a piece lies still for good. */
    private static final int ASLEEP = 6;
    /** How far off a pod may break into pieces, and from how far they are drawn (they are hand-sized). */
    private static final double MAX_DISTANCE = 64, SEEN = 40;
    private static final List<Shard> SHARDS = new ArrayList<>();

    private ShellShards() {
    }

    /** One flat side of a piece: x, y, z, u, v a corner; {@code cut} where the shell broke. */
    private record Face(float[][] corners, boolean cut) {
    }

    /** The pod whose middle is at {@code middle}, lying as {@code turn} says and moving at {@code motion}, breaks. */
    public static void burst(Vec3 middle, Quaternionf turn, Vec3 motion, long seed) {
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(MODEL);
        if (model == null || Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(middle) > MAX_DISTANCE * MAX_DISTANCE) return;
        RandomSource random = RandomSource.create(seed);
        List<List<List<Face>>> plates = new ArrayList<>(); // each a leaf or the foot: a list of closed boxes
        PoseStack pose = new PoseStack();
        for (GeoBone bone : model.topLevelBones()) gather(pose, bone, plates);
        // What pushes it open is not quite in the middle: one side flies farther.
        Vector3f heart = new Vector3f(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f, random.nextFloat() - 0.5f).mul(0.22f);
        for (List<List<Face>> plate : plates) {
            List<List<List<Face>>> pieces = new ArrayList<>(List.of(plate));
            for (int cuts = low() ? 1 : 2 + random.nextInt(3); cuts > 0; cuts--) {
                List<List<Face>> largest = pieces.stream().max(Comparator.comparingDouble(ShellShards::size)).orElseThrow();
                Vector3f at = middle(largest), normal = new Vector3f(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f, random.nextFloat() - 0.5f);
                Vector3f out = new Vector3f(at).normalize();
                normal.sub(out.mul(normal.dot(out) * 0.8f)); // across the plate, seldom along it
                if (normal.lengthSquared() < 1e-4f) continue;
                float d = normal.normalize().dot(at) + (random.nextFloat() - 0.5f) * 0.12f;
                List<List<Face>> a = new ArrayList<>(), b = new ArrayList<>();
                for (List<Face> box : largest) {
                    List<Face> low = clip(box, normal, d), high = clip(box, new Vector3f(normal).negate(), -d);
                    if (!low.isEmpty()) a.add(low);
                    if (!high.isEmpty()) b.add(high);
                }
                if (a.isEmpty() || b.isEmpty()) continue;
                pieces.remove(largest);
                pieces.add(a);
                pieces.add(b);
            }
            for (List<List<Face>> piece : pieces) {
                if (size(piece) < 0.05) continue;
                while (SHARDS.size() >= (low() ? MAX / 3 : MAX)) SHARDS.remove(0);
                SHARDS.add(new Shard(piece, middle, turn, heart, motion, random));
            }
        }
    }

    private static boolean low() {
        return VfxManager.quality() == BastionClientConfig.VfxQuality.LOW;
    }

    /** Every plate of the model in blocks round its middle, its petals as far open as the hatch clip leaves them. */
    private static void gather(PoseStack pose, GeoBone bone, List<List<List<Face>>> plates) {
        if (bone.getName().startsWith("glow")) return;
        pose.pushPose();
        float stood = bone.getRotX(); // one model for every pod: it stands as in the one drawn last
        if (bone.getName().startsWith("leaf")) bone.setRotX(-26 * Mth.DEG_TO_RAD);
        RenderUtils.prepMatrixForBone(pose, bone);
        bone.setRotX(stood);
        List<List<Face>> plate = new ArrayList<>();
        for (GeoCube cube : bone.getCubes()) {
            pose.pushPose();
            RenderUtils.translateToPivotPoint(pose, cube);
            RenderUtils.rotateMatrixAroundCube(pose, cube);
            RenderUtils.translateAwayFromPivotPoint(pose, cube);
            Matrix4f matrix = pose.last().pose();
            List<Face> box = new ArrayList<>();
            for (GeoQuad quad : cube.quads()) {
                if (quad == null) continue;
                float[][] corners = new float[4][];
                for (int i = 0; i < 4; i++) {
                    GeoVertex vertex = quad.vertices()[i];
                    Vector3f p = matrix.transformPosition(new Vector3f(vertex.position()));
                    corners[i] = new float[]{p.x, p.y - MIDDLE, p.z, vertex.texU(), vertex.texV()};
                }
                box.add(new Face(corners, false));
            }
            plate.add(box);
            pose.popPose();
        }
        if (!plate.isEmpty()) plates.add(plate);
        for (GeoBone child : bone.getChildBones()) gather(pose, child, plates);
        pose.popPose();
    }

    /** The part of a closed convex box on the side n.p <= d, closed again where it was cut. */
    private static List<Face> clip(List<Face> box, Vector3f n, float d) {
        List<Face> left = new ArrayList<>();
        List<float[]> rim = new ArrayList<>();
        for (Face face : box) {
            List<float[]> kept = new ArrayList<>();
            for (int i = 0; i < face.corners.length; i++) {
                float[] a = face.corners[i], b = face.corners[(i + 1) % face.corners.length];
                float da = n.x * a[0] + n.y * a[1] + n.z * a[2] - d, db = n.x * b[0] + n.y * b[1] + n.z * b[2] - d;
                if (da <= 0) kept.add(a);
                if (da < 0 && db > 0 || da > 0 && db < 0) {
                    float t = da / (da - db);
                    float[] c = new float[5];
                    for (int k = 0; k < 5; k++) c[k] = a[k] + t * (b[k] - a[k]);
                    kept.add(c);
                    rim.add(c);
                }
            }
            if (kept.size() >= 3) left.add(new Face(kept.toArray(float[][]::new), face.cut));
        }
        if (rim.size() < 3) return left;
        float[] c = new float[3];
        for (float[] p : rim) for (int k = 0; k < 3; k++) c[k] += p[k] / rim.size();
        Vector3f u = new Vector3f(rim.get(0)[0] - c[0], rim.get(0)[1] - c[1], rim.get(0)[2] - c[2]), w = new Vector3f(n).cross(u);
        rim.sort(Comparator.comparingDouble(p -> Math.atan2(w.x * (p[0] - c[0]) + w.y * (p[1] - c[1]) + w.z * (p[2] - c[2]), u.x * (p[0] - c[0]) + u.y * (p[1] - c[1]) + u.z * (p[2] - c[2]))));
        List<float[]> once = new ArrayList<>(); // every corner came from the two sides that meet there
        for (float[] p : rim) if (once.isEmpty() || apart(p, once.get(once.size() - 1)) && apart(p, once.get(0))) once.add(new float[]{p[0], p[1], p[2], rim.get(0)[3], rim.get(0)[4]}); // one tone
        if (once.size() >= 3) left.add(new Face(once.toArray(float[][]::new), true));
        return left;
    }

    private static boolean apart(float[] a, float[] b) {
        return Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]) > 1e-4f;
    }

    private static Vector3f middle(List<List<Face>> piece) {
        Vector3f sum = new Vector3f();
        int n = 0;
        for (List<Face> box : piece) for (Face face : box) for (float[] p : face.corners) {
            sum.add(p[0], p[1], p[2]);
            n++;
        }
        return sum.div(Math.max(1, n));
    }

    /** From its middle to its farthest corner. */
    private static double size(List<List<Face>> piece) {
        Vector3f at = middle(piece);
        double far = 0;
        for (List<Face> box : piece) for (Face face : box) for (float[] p : face.corners) far = Math.max(far, at.distance(p[0], p[1], p[2]));
        return far;
    }

    public static void tick(ClientLevel level) {
        SHARDS.removeIf(shard -> shard.tick(level));
    }

    public static void clear() {
        SHARDS.clear();
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffers, Camera camera, float partialTick, ClientLevel level) {
        if (SHARDS.isEmpty()) return;
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        Vec3 cam = camera.getPosition(), look = new Vec3(camera.getLookVector());
        List<Shard> seen = SHARDS.stream().filter(shard -> shard.at.distanceToSqr(cam) < SEEN * SEEN && shard.at.subtract(cam).dot(look) > -1).toList();
        for (Shard shard : seen) shard.draw(buffer, poseStack, cam, partialTick, level, false);
        if (seen.stream().noneMatch(shard -> shard.age < HOT)) return;
        VertexConsumer glow = buffers.getBuffer(BastionRenderTypes.additiveGlow(GLOW)); // the fresh edges
        for (Shard shard : seen) if (shard.age < HOT) shard.draw(glow, poseStack, cam, partialTick, level, true);
    }

    private static final class Shard {
        final List<Face> faces = new ArrayList<>();
        /** The corners it can strike with. */
        final List<Vector3f> corners = new ArrayList<>();
        final Quaternionf turn, turnBefore;
        final Vector3f velocity, spin;
        /** One over its moment of inertia (its mass is 1; as if it weighed the same every way round). */
        final float ease;
        final int life;
        Vec3 at, before;
        int age, still;

        Shard(List<List<Face>> piece, Vec3 podMiddle, Quaternionf podTurn, Vector3f heart, Vec3 motion, RandomSource random) {
            Vector3f own = middle(piece);
            List<Vector3f> all = new ArrayList<>();
            for (List<Face> box : piece) for (Face face : box) {
                float[][] moved = new float[face.corners.length][];
                for (int i = 0; i < moved.length; i++) {
                    float[] p = face.corners[i];
                    moved[i] = new float[]{p[0] - own.x, p[1] - own.y, p[2] - own.z, p[3], p[4]};
                    all.add(new Vector3f(moved[i][0], moved[i][1], moved[i][2]));
                }
                faces.add(new Face(moved, face.cut));
            }
            for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                if (x == 0 && y == 0 && z == 0) continue;
                Vector3f way = new Vector3f(x, y, z);
                Vector3f far = all.stream().max(Comparator.comparingDouble(way::dot)).orElseThrow();
                if (corners.stream().noneMatch(c -> c.distanceSquared(far) < 1e-4f)) corners.add(far);
            }
            float inertia = 0;
            for (Vector3f c : corners) inertia += c.lengthSquared() / corners.size();
            ease = 1 / Math.max(0.0015f, inertia * 0.6f);
            turn = new Quaternionf(podTurn);
            turnBefore = new Quaternionf(turn);
            Vector3f out = turn.transform(new Vector3f(own).sub(heart)), off = turn.transform(new Vector3f(own));
            at = before = podMiddle.add(off.x, off.y, off.z);
            float push = (0.13f + random.nextFloat() * 0.14f) / Math.max(0.6f, (float) size(piece) * 5); // small ones fly, the foot hardly moves
            velocity = out.normalize().mul(push).add((float) motion.x * 0.7f, 0.09f + random.nextFloat() * 0.13f, (float) motion.z * 0.7f);
            spin = new Vector3f(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f, random.nextFloat() - 0.5f).mul(0.9f);
            life = (120 + random.nextInt(60)) / (low() ? 2 : 1);
        }

        /** @return true when it is gone */
        boolean tick(ClientLevel level) {
            before = at;
            turnBefore.set(turn);
            if (still < ASLEEP) {
                for (int i = 0; i < STEPS; i++) step(level, 1f / STEPS);
                still = velocity.lengthSquared() + spin.lengthSquared() / ease < 0.0012f ? still + 1 : 0;
            }
            return ++age >= life;
        }

        private void step(ClientLevel level, float dt) {
            velocity.y -= GRAVITY * dt;
            BlockPos pos = BlockPos.containing(at);
            FluidState fluid = level.getFluidState(pos);
            boolean afloat = !fluid.isEmpty() && at.y < pos.getY() + fluid.getHeight(level, pos) + 0.04;
            if (afloat) velocity.y += GRAVITY * dt * 2; // it drifts on the surface
            velocity.mul(afloat ? 0.93f : 0.995f);
            spin.mul(afloat ? 0.93f : 0.985f);
            at = at.add(velocity.x * dt, velocity.y * dt, velocity.z * dt);
            float angle = spin.length() * dt;
            if (angle > 1e-5f) new Quaternionf().fromAxisAngleRad(new Vector3f(spin).normalize(), angle).mul(turn, turn).normalize();
            Vector3f lift = new Vector3f();
            for (Vector3f corner : corners) {
                Vector3f arm = turn.transform(new Vector3f(corner)), normal = new Vector3f();
                float depth = depth(level, at.x + arm.x, at.y + arm.y, at.z + arm.z, normal);
                if (depth <= 0) continue;
                for (int k = 0; k < 3; k++) if (Math.abs(normal.get(k)) * depth > Math.abs(lift.get(k))) lift.setComponent(k, normal.get(k) * depth);
                strike(arm, normal);
            }
            at = at.add(lift.x * 0.7, lift.y * 0.7, lift.z * 0.7);
        }

        /** The corner at {@code arm} meets a surface: pushed back out of it, held along it. */
        private void strike(Vector3f arm, Vector3f normal) {
            Vector3f speed = new Vector3f(spin).cross(arm).add(velocity);
            float into = speed.dot(normal);
            if (into >= 0) return;
            Vector3f lever = new Vector3f(arm).cross(normal);
            float push = -(1 + (into < -0.06f ? BOUNCE : 0)) * into / (1 + lever.lengthSquared() * ease);
            apply(arm, new Vector3f(normal).mul(push));
            Vector3f along = speed.sub(new Vector3f(normal).mul(into));
            float slide = along.length();
            if (slide < 1e-5f) return;
            along.div(slide);
            Vector3f across = new Vector3f(arm).cross(along);
            apply(arm, along.mul(-Math.min(FRICTION * push, slide / (1 + across.lengthSquared() * ease))));
        }

        private void apply(Vector3f arm, Vector3f impulse) {
            velocity.add(impulse);
            spin.add(new Vector3f(arm).cross(impulse).mul(ease));
        }

        /** @param hot only its fresh edges, as light */
        void draw(VertexConsumer buffer, PoseStack poseStack, Vec3 cam, float partialTick, ClientLevel level, boolean hot) {
            float size = Mth.clamp((life - age - partialTick) / SHRINK, 0, 1), heat = Mth.clamp(1 - (age + partialTick) / HOT, 0, 1);
            Vec3 p = before.lerp(at, partialTick).subtract(cam);
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(at.x, at.y + 0.1, at.z));
            poseStack.pushPose();
            poseStack.translate(p.x, p.y, p.z);
            poseStack.mulPose(new Quaternionf(turnBefore).slerp(turn, partialTick));
            poseStack.scale(size, size, size);
            Matrix4f pose = poseStack.last().pose();
            Matrix3f normals = poseStack.last().normal();
            for (Face face : faces) {
                if (hot && !face.cut) continue;
                float[][] c = face.corners;
                Vector3f n = new Vector3f(c[1][0] - c[0][0], c[1][1] - c[0][1], c[1][2] - c[0][2]).cross(c[2][0] - c[0][0], c[2][1] - c[0][1], c[2][2] - c[0][2]);
                if (n.lengthSquared() < 1e-12f) continue;
                n.normalize();
                if (!face.cut && n.dot(c[0][0], c[0][1], c[0][2]) < 0) n.negate();
                float shade = face.cut ? 0.55f : 1; // the raw inside of the shell
                for (int i = 1; i + 1 < c.length; i += 2) { // a fan of quads
                    float[][] quad = {c[0], c[i], c[i + 1], c[Math.min(i + 2, c.length - 1)]};
                    for (float[] q : quad) {
                        if (hot) {
                            buffer.vertex(pose, q[0] + n.x * 0.002f, q[1] + n.y * 0.002f, q[2] + n.z * 0.002f).color(0.62f, 1f, 0.42f, 0.75f * heat * heat).uv(0.5f, 0.5f).uv2(LightTexture.FULL_BRIGHT).endVertex();
                            continue;
                        }
                        buffer.vertex(pose, q[0], q[1], q[2]).color(shade, shade, shade, 1).uv(q[3], q[4]).overlayCoords(OverlayTexture.NO_OVERLAY)
                                .uv2(light).normal(normals, n.x, n.y, n.z).endVertex();
                    }
                }
            }
            poseStack.popPose();
        }
    }

    /** How deep a point is in a block, and the way out: the nearest face that does not lead into the next block. 0 in the open. */
    private static float depth(ClientLevel level, double x, double y, double z, Vector3f normal) {
        BlockPos pos = BlockPos.containing(x, y, z);
        for (AABB box : level.getBlockState(pos).getCollisionShape(level, pos).toAabbs()) {
            double lx = x - pos.getX(), ly = y - pos.getY(), lz = z - pos.getZ();
            if (!box.contains(lx, ly, lz)) continue;
            double[] out = {box.maxY - ly, lx - box.minX, box.maxX - lx, lz - box.minZ, box.maxZ - lz, ly - box.minY};
            int[][] way = {{0, 1, 0}, {-1, 0, 0}, {1, 0, 0}, {0, 0, -1}, {0, 0, 1}, {0, -1, 0}};
            double least = Double.MAX_VALUE;
            for (int i = 0; i < 6; i++) {
                double d = out[i] + 1e-3;
                if (d < least && !solid(level, x + way[i][0] * d, y + way[i][1] * d, z + way[i][2] * d)) {
                    least = d;
                    normal.set(way[i][0], way[i][1], way[i][2]);
                }
            }
            return least == Double.MAX_VALUE ? 0 : (float) least;
        }
        return 0;
    }

    private static boolean solid(ClientLevel level, double x, double y, double z) {
        BlockPos pos = BlockPos.containing(x, y, z);
        for (AABB box : level.getBlockState(pos).getCollisionShape(level, pos).toAabbs()) if (box.contains(x - pos.getX(), y - pos.getY(), z - pos.getZ())) return true;
        return false;
    }
}
