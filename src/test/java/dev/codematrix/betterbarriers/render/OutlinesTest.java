package dev.codematrix.betterbarriers.render;

import com.hypixel.hytale.math.shape.Box;
import com.hypixel.hytale.protocol.ToClientPacket;
import com.hypixel.hytale.protocol.packets.player.DisplayDebug;
import dev.codematrix.betterbarriers.geometry.PackedBlockPos;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

final class OutlinesTest {
    private static final Vector3f RED = new Vector3f(1, 0, 0);

    private static LongOpenHashSet cuboid(final int minX, final int minY, final int minZ,
                                          final int sizeX, final int sizeY, final int sizeZ) {
        final var blocks = new LongOpenHashSet();
        for (int x = 0; x < sizeX; x++)
            for (int y = 0; y < sizeY; y++)
                for (int z = 0; z < sizeZ; z++)
                    blocks.add(PackedBlockPos.pack(minX + x, minY + y, minZ + z));
        return blocks;
    }

    private static List<ToClientPacket> contour(final LongOpenHashSet blocks) {
        final var bars = new ArrayList<ToClientPacket>();
        Outlines.contour(blocks, 0.06f, RED, 1f, bars, 4096);
        return bars;
    }

    private static List<ToClientPacket> joined(final LongOpenHashSet blocks, final Box localBox) {
        final var bars = new ArrayList<ToClientPacket>();
        Outlines.joinedBoxes(blocks, localBox, 0.04f, RED, 1f, bars, 4096);
        return bars;
    }

    private static float longest(final List<ToClientPacket> bars, final int axis) {
        float max = 0;
        for (final var bar : bars) {
            final float[] matrix = ((DisplayDebug) bar).matrix;
            assertNotNull(matrix);
            max = Math.max(max, matrix[axis * 5]);
        }
        return max;
    }

    @Test
    void singleBlockIsTwelveEdges() {
        assertEquals(12, contour(cuboid(0, 0, 0, 1, 1, 1)).size());
    }

    @Test
    void wallIsOneFrame() {
        final var bars = contour(cuboid(2, 150, 0, 20, 10, 1));
        assertEquals(12, bars.size());
        assertEquals(20.06f, longest(bars, 0), 1e-3f);
        assertEquals(10.06f, longest(bars, 1), 1e-3f);
    }

    @Test
    void negativeCoordinatesWork() {
        assertEquals(12, contour(cuboid(-40, -5, -3, 3, 2, 2)).size());
    }

    @Test
    void separateBlocksKeepTheirOwnFrames() {
        final var blocks = cuboid(0, 0, 0, 1, 1, 1);
        blocks.addAll(cuboid(5, 0, 0, 1, 1, 1));
        assertEquals(24, contour(blocks).size());
    }

    @Test
    void rowOfFloorSlabsIsOneFrame() {
        final var bars = joined(cuboid(0, 0, 0, 5, 1, 1), new Box(0, 0, 0, 1, 0.5, 1));
        assertEquals(12, bars.size());
        assertEquals(5.04f, longest(bars, 0), 1e-3f);
        assertEquals(0.54f, longest(bars, 1), 1e-3f);
    }

    @Test
    void floorOfSlabsIsOneFrame() {
        assertEquals(12, joined(cuboid(0, 0, 0, 4, 1, 3), new Box(0, 0, 0, 1, 0.5, 1)).size());
    }

    @Test
    void stackedSlabsStaySeparate() {
        assertEquals(24, joined(cuboid(0, 0, 0, 1, 2, 1), new Box(0, 0, 0, 1, 0.5, 1)).size());
    }

    @Test
    void postsJoinUpwardsOnly() {
        final var post = new Box(0.375, 0, 0.375, 0.625, 1, 0.625);
        assertEquals(12, joined(cuboid(0, 0, 0, 1, 3, 1), post).size());
        assertEquals(36, joined(cuboid(0, 0, 0, 3, 1, 1), post).size());
    }
}
