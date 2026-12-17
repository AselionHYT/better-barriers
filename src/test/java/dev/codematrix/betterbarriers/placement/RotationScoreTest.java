package dev.codematrix.betterbarriers.placement;

import com.hypixel.hytale.math.shape.Box;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class RotationScoreTest {
    private static Box box(final double minX, final double minY, final double minZ,
                           final double maxX, final double maxY, final double maxZ) {
        return new Box(minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static int best(final Box[] rotations, final int faceAxis, final int faceSign, final double[] lookDirection) {
        int best = 0;
        for (int rotation = 1; rotation < rotations.length; rotation++) {
            if (PlacementPreview.score(rotations[rotation], faceAxis, faceSign, lookDirection)
                    > PlacementPreview.score(rotations[best], faceAxis, faceSign, lookDirection)) best = rotation;
        }
        return best;
    }

    private static final Box[] SLAB = {
            box(0, 0, 0, 1, 0.5, 1),
            box(0, 0, 0, 0.5, 1, 1),
            box(0.5, 0, 0, 1, 1, 1),
            box(0, 0, 0, 1, 1, 0.5),
            box(0, 0, 0.5, 1, 1, 1),
            box(0, 0.5, 0, 1, 1, 1),
    };
    private static final double[] LOOK_Z = {0, -0.3, -1};
    private static final double[] LOOK_X = {1, -0.3, 0};

    @Test
    void slabOnTopOfABlockLiesOnTheFloor() {
        assertEquals(0, best(SLAB, 1, 1, LOOK_Z));
    }

    @Test
    void slabUnderACeilingHangsFromIt() {
        assertEquals(5, best(SLAB, 1, -1, LOOK_Z));
    }

    @Test
    void slabAgainstAWallSticksToThatWall() {
        assertEquals(1, best(SLAB, 0, 1, LOOK_X));
        assertEquals(2, best(SLAB, 0, -1, LOOK_X));
        assertEquals(3, best(SLAB, 2, 1, LOOK_Z));
        assertEquals(4, best(SLAB, 2, -1, LOOK_Z));
    }

    @Test
    void paneFacesThePlayer() {
        final Box[] pane = {box(0, 0, 0.4375, 1, 1, 0.5625), box(0.4375, 0, 0, 0.5625, 1, 1)};
        assertEquals(0, best(pane, 1, 1, LOOK_Z));
        assertEquals(1, best(pane, 1, 1, LOOK_X));
    }

    @Test
    void postStandsOnFloorsAndLiesAgainstWalls() {
        final Box[] post = {
                box(0.375, 0, 0.375, 0.625, 1, 0.625),
                box(0, 0.375, 0.375, 1, 0.625, 0.625),
                box(0.375, 0.375, 0, 0.625, 0.625, 1),
        };
        assertEquals(0, best(post, 1, 1, LOOK_Z));
        assertEquals(1, best(post, 0, 1, LOOK_X));
        assertEquals(2, best(post, 2, -1, LOOK_Z));
    }
}
