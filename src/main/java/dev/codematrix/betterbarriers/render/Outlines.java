package dev.codematrix.betterbarriers.render;

import com.hypixel.hytale.math.shape.Box;
import com.hypixel.hytale.protocol.DebugFlags;
import com.hypixel.hytale.protocol.DebugShape;
import com.hypixel.hytale.protocol.ToClientPacket;
import com.hypixel.hytale.protocol.packets.player.DisplayDebug;
import it.unimi.dsi.fastutil.longs.LongArrays;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import org.joml.Vector3f;

import java.util.List;

import static dev.codematrix.betterbarriers.geometry.PackedBlockPos.offset;
import static dev.codematrix.betterbarriers.geometry.PackedBlockPos.pack;
import static dev.codematrix.betterbarriers.geometry.PackedBlockPos.x;
import static dev.codematrix.betterbarriers.geometry.PackedBlockPos.y;
import static dev.codematrix.betterbarriers.geometry.PackedBlockPos.z;

public final class Outlines {
    private static final int[] GROW_ORDER = {0, 2, 1};

    private Outlines() {
    }

    private static DisplayDebug bar(final double[] start, final int axis, final double length, final float thickness,
                                    final Vector3f color, final float lifetime) {
        final float[] scale = {thickness, thickness, thickness};
        final double[] center = start.clone();
        scale[axis] = (float) length + thickness;
        center[axis] += length / 2;
        final float[] matrix = {
                scale[0], 0f, 0f, 0f,
                0f, scale[1], 0f, 0f,
                0f, 0f, scale[2], 0f,
                (float) center[0], (float) center[1], (float) center[2], 1f
        };
        return new DisplayDebug(DebugShape.Cube, matrix, color, lifetime, DebugFlags.NoWireframe, null, 1f, null);
    }

    public static void boxEdges(final double[] min, final double[] max, final float thickness, final Vector3f color,
                                final float lifetime, final List<ToClientPacket> out, final int limit) {
        for (int axis = 0; axis < 3; axis++) {
            final int firstSide = (axis + 1) % 3;
            final int secondSide = (axis + 2) % 3;
            for (int corner = 0; corner < 4 && out.size() < limit; corner++) {
                final double[] start = new double[3];
                start[axis] = min[axis];
                start[firstSide] = (corner & 1) == 0 ? min[firstSide] : max[firstSide];
                start[secondSide] = (corner & 2) == 0 ? min[secondSide] : max[secondSide];
                out.add(bar(start, axis, max[axis] - min[axis], thickness, color, lifetime));
            }
        }
    }

    // Outer edges of a group of full blocks: edges inside flat surfaces are dropped, straight runs merged.
    public static void contour(final LongOpenHashSet blocks, final float thickness, final Vector3f color,
                               final float lifetime, final List<ToClientPacket> out, final int limit) {
        final LongOpenHashSet[] edgeStarts = {new LongOpenHashSet(), new LongOpenHashSet(), new LongOpenHashSet()};
        for (final var iterator = blocks.iterator(); iterator.hasNext(); ) {
            final long block = iterator.nextLong();
            for (int faceAxis = 0; faceAxis < 3; faceAxis++) {
                for (int faceSign = -1; faceSign <= 1; faceSign += 2) {
                    if (blocks.contains(offset(block, faceAxis, faceSign))) continue;
                    for (int sideAxis = 0; sideAxis < 3; sideAxis++) {
                        if (sideAxis == faceAxis) continue;
                        for (int sideSign = -1; sideSign <= 1; sideSign += 2) {
                            final long neighbour = offset(block, sideAxis, sideSign);
                            if (blocks.contains(neighbour) && !blocks.contains(offset(neighbour, faceAxis, faceSign))) continue;
                            long edgeStart = block;
                            if (faceSign > 0) edgeStart = offset(edgeStart, faceAxis, 1);
                            if (sideSign > 0) edgeStart = offset(edgeStart, sideAxis, 1);
                            edgeStarts[3 - faceAxis - sideAxis].add(edgeStart);
                        }
                    }
                }
            }
        }
        for (int axis = 0; axis < 3; axis++) {
            final var edges = edgeStarts[axis];
            for (final var iterator = edges.iterator(); iterator.hasNext() && out.size() < limit; ) {
                final long runStart = iterator.nextLong();
                if (edges.contains(offset(runStart, axis, -1))) continue;
                int length = 1;
                while (edges.contains(offset(runStart, axis, length))) length++;
                final double[] start = {x(runStart), y(runStart), z(runStart)};
                out.add(bar(start, axis, length, thickness, color, lifetime));
            }
        }
    }

    // Joins neighbouring blocks of the same shape, but only along axes the shape fills completely.
    public static void joinedBoxes(final LongOpenHashSet blocks, final Box localBox, final float thickness,
                                   final Vector3f color, final float lifetime, final List<ToClientPacket> out,
                                   final int limit) {
        final double[] localMin = {localBox.min.x, localBox.min.y, localBox.min.z};
        final double[] localMax = {localBox.max.x, localBox.max.y, localBox.max.z};
        final boolean[] fillsAxis = new boolean[3];
        for (int axis = 0; axis < 3; axis++) fillsAxis[axis] = localMin[axis] <= 0 && localMax[axis] >= 1;

        final var covered = new LongOpenHashSet();
        for (final long origin : sortedByYZX(blocks)) {
            if (out.size() >= limit) break;
            if (covered.contains(origin)) continue;

            final int[] size = {1, 1, 1};
            for (final int axis : GROW_ORDER) {
                if (!fillsAxis[axis]) continue;
                while (canGrow(blocks, covered, origin, size, axis)) size[axis]++;
            }

            final int[] originCoordinates = {x(origin), y(origin), z(origin)};
            for (int dx = 0; dx < size[0]; dx++)
                for (int dy = 0; dy < size[1]; dy++)
                    for (int dz = 0; dz < size[2]; dz++)
                        covered.add(pack(originCoordinates[0] + dx, originCoordinates[1] + dy, originCoordinates[2] + dz));

            final double[] min = new double[3];
            final double[] max = new double[3];
            for (int axis = 0; axis < 3; axis++) {
                min[axis] = originCoordinates[axis] + localMin[axis];
                max[axis] = originCoordinates[axis] + (fillsAxis[axis] ? size[axis] : localMax[axis]);
            }
            boxEdges(min, max, thickness, color, lifetime, out, limit);
        }
    }

    private static boolean canGrow(final LongOpenHashSet blocks, final LongOpenHashSet covered, final long origin,
                                   final int[] size, final int axis) {
        final int[] from = {x(origin), y(origin), z(origin)};
        final int[] to = {from[0] + size[0], from[1] + size[1], from[2] + size[2]};
        from[axis] = to[axis];
        to[axis] = from[axis] + 1;
        for (int x = from[0]; x < to[0]; x++)
            for (int y = from[1]; y < to[1]; y++)
                for (int z = from[2]; z < to[2]; z++) {
                    final long block = pack(x, y, z);
                    if (!blocks.contains(block) || covered.contains(block)) return false;
                }
        return true;
    }

    private static long[] sortedByYZX(final LongOpenHashSet blocks) {
        final long[] sorted = blocks.toLongArray();
        LongArrays.quickSort(sorted, (final var first, final var second) -> {
            int order = Integer.compare(y(first), y(second));
            if (order == 0) order = Integer.compare(z(first), z(second));
            return order != 0 ? order : Integer.compare(x(first), x(second));
        });
        return sorted;
    }
}
