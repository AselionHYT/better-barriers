package dev.codematrix.betterbarriers.geometry;

// A block position packed into one long, 21 bits per axis.
public final class PackedBlockPos {
    private PackedBlockPos() {
    }

    public static long pack(final int x, final int y, final int z) {
        return ((long) (x & 0x1FFFFF) << 42) | ((long) (y & 0x1FFFFF) << 21) | (z & 0x1FFFFF);
    }

    public static int x(final long packed) {
        return (int) (packed << 1 >> 43);
    }

    public static int y(final long packed) {
        return (int) (packed << 22 >> 43);
    }

    public static int z(final long packed) {
        return (int) (packed << 43 >> 43);
    }

    public static long offset(final long packed, final int axis, final int distance) {
        final int[] coordinates = {x(packed), y(packed), z(packed)};
        coordinates[axis] += distance;
        return pack(coordinates[0], coordinates[1], coordinates[2]);
    }
}
