package dev.bastion.weapon;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/** A ray that goes on through blocks until it has crossed so many blocks' worth of solid matter (Oblivion Rail-Cannon); it changes none of them. */
public final class ThroughWalls {
    private static final double GRAZE = 1e-3;

    private ThroughWalls() {
    }

    /** Whom the ray met, nearest first; every spot where it went into a wall or came out of one, in order; and where it ended. */
    public record Result(List<Hitscan.Hit> hits, List<Vec3> holes, Vec3 end) {
    }

    public static Result trace(Level level, Vec3 from, Vec3 direction, double range, double maxSolid, Predicate<Entity> canHit) {
        List<Vec3> holes = new ArrayList<>();
        double length = path(level, from, direction, range, maxSolid, holes);
        Vec3 end = from.add(direction.scale(length));
        return new Result(Hitscan.along(level, from, end, canHit), List.copyOf(holes), end);
    }

    /** Whether a ray gets from {@code from} to {@code to} through at most {@code maxSolid} blocks of solid matter. */
    public static boolean reaches(Level level, Vec3 from, Vec3 to, double maxSolid) {
        Vec3 way = to.subtract(from);
        double distance = way.length();
        return distance < GRAZE || path(level, from, way.scale(1 / distance), distance, maxSolid, null) >= distance - GRAZE;
    }

    /** How far the ray gets: to its range, to where its last solid block is used up, or to a chunk that is not loaded (it never loads one). */
    private static double path(Level level, Vec3 from, Vec3 direction, double range, double maxSolid, List<Vec3> holes) {
        List<double[]> solid = new ArrayList<>();
        double[] length = {range};
        BlockGetter.traverseBlocks(from, from.add(direction.scale(range)), level, (l, pos) -> {
            if (!l.hasChunkAt(pos)) {
                double[] span = cross(new AABB(pos), from, direction, range);
                length[0] = span != null ? span[0] : Math.max(0, Vec3.atCenterOf(pos).subtract(from).dot(direction) - 1); // null: it only grazes that block
                return true;
            }
            VoxelShape shape = l.getBlockState(pos).getCollisionShape(l, pos);
            if (!shape.isEmpty()) for (AABB box : shape.toAabbs()) {
                double[] span = cross(box.move(pos), from, direction, range);
                if (span != null) solid.add(span);
            }
            return null;
        }, l -> null);
        solid.sort(Comparator.comparingDouble(s -> s[0]));
        double left = maxSolid;
        for (int i = 0; i < solid.size(); ) {
            double in = solid.get(i)[0], out = solid.get(i)[1];
            for (i++; i < solid.size() && solid.get(i)[0] <= out + GRAZE; i++) out = Math.max(out, solid.get(i)[1]); // blocks side by side are one wall
            if (in > 0 && holes != null) holes.add(from.add(direction.scale(in)));
            if (out - in > left + GRAZE) return Math.min(length[0], in + left);
            left -= out - in;
            if (holes != null && out < length[0] - GRAZE) holes.add(from.add(direction.scale(out)));
        }
        return length[0];
    }

    /** The stretch of the ray inside {@code box} as distances from its start, or null when it misses or only grazes it. */
    private static double[] cross(AABB box, Vec3 from, Vec3 direction, double range) {
        double in = 0, out = range;
        double[] start = {from.x, from.y, from.z}, way = {direction.x, direction.y, direction.z}, min = {box.minX, box.minY, box.minZ}, max = {box.maxX, box.maxY, box.maxZ};
        for (int axis = 0; axis < 3; axis++) {
            if (Math.abs(way[axis]) < 1e-9) {
                if (start[axis] < min[axis] || start[axis] >= max[axis]) return null; // along the seam between two blocks it is in the one, never in neither
                continue;
            }
            double a = (min[axis] - start[axis]) / way[axis], b = (max[axis] - start[axis]) / way[axis];
            in = Math.max(in, Math.min(a, b));
            out = Math.min(out, Math.max(a, b));
        }
        return out - in < GRAZE ? null : new double[]{in, out};
    }
}
