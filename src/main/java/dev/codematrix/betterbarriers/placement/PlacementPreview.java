package dev.codematrix.betterbarriers.placement;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.shape.Box;
import com.hypixel.hytale.server.core.asset.type.blockhitbox.BlockBoundingBoxes;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.RotationTuple;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.util.TargetUtil;
import dev.codematrix.betterbarriers.block.BarrierTypes;

import javax.annotation.Nullable;

// The client picks the rotation (including R) and sends it only when placing, so this shows the default one.
public final class PlacementPreview {
    private static final double REACH = 10;
    private static final double EPSILON = 1e-6;

    public record Placement(int x, int y, int z, int rotationIndex, Box[] boxes) {}

    private record Hit(int x, int y, int z, int faceAxis, int faceSign) {}

    private PlacementPreview() {
    }

    @Nullable
    public static Placement compute(final Store<EntityStore> store, final Ref<EntityStore> ref, final World world) {
        final var heldItem = InventoryComponent.getItemInHand(store, ref);
        if (heldItem == null || heldItem.isEmpty()) return null;
        final var blockKey = heldItem.getBlockKey();
        if (!BarrierTypes.isBarrierKey(blockKey)) return null;
        final var blockType = BlockType.getAssetMap().getAsset(blockKey);
        if (blockType == null) return null;
        final var hitbox = BlockBoundingBoxes.getAssetMap().getAsset(blockType.getHitboxTypeIndex());
        if (hitbox == null) return null;

        final var look = TargetUtil.getLook(ref, store);
        final var eye = look.getPosition();
        final var lookDirection = look.getDirection();
        final double[] origin = {eye.x, eye.y, eye.z};
        final double[] direction = {lookDirection.x, lookDirection.y, lookDirection.z};
        final var blocks = new BlockReader(world.getChunkStore());
        final var hit = raycast(blocks, origin, direction);
        if (hit == null) return null;

        final int[] target = {hit.x(), hit.y(), hit.z()};
        target[hit.faceAxis()] += hit.faceSign();
        if (blocks.blockId(target[0], target[1], target[2]) != 0) return null;

        int bestRotation = RotationTuple.NONE_INDEX;
        double bestScore = score(hitbox.get(bestRotation).getBoundingBox(), hit.faceAxis(), hit.faceSign(), direction);
        for (final var rotation : blockType.getVariantRotation().getRotations()) {
            final double rotationScore = score(hitbox.get(rotation.index()).getBoundingBox(), hit.faceAxis(), hit.faceSign(), direction);
            if (rotationScore > bestScore) {
                bestScore = rotationScore;
                bestRotation = rotation.index();
            }
        }
        return new Placement(target[0], target[1], target[2], bestRotation, BarrierTypes.boxesOf(hitbox, bestRotation));
    }

    // Prefers shapes that rest on the clicked face, are thin across it and face the player.
    static double score(final Box box, final int faceAxis, final int faceSign, final double[] lookDirection) {
        final int lookAxis = Math.abs(lookDirection[0]) >= Math.abs(lookDirection[2]) ? 0 : 2;
        final boolean touchesFace = faceSign > 0 ? box.min.get(faceAxis) <= EPSILON : box.max.get(faceAxis) >= 1 - EPSILON;
        double score = 0;
        if (touchesFace) score += 2;
        if (size(box, faceAxis) < 1 - EPSILON) score += 1;
        if (size(box, lookAxis) < 1 - EPSILON && size(box, 2 - lookAxis) >= 1 - EPSILON) score += 0.5;
        return score;
    }

    private static double size(final Box box, final int axis) {
        return box.max.get(axis) - box.min.get(axis);
    }

    @Nullable
    private static Hit raycast(final BlockReader blocks, final double[] origin, final double[] direction) {
        final int[] block = {(int) Math.floor(origin[0]), (int) Math.floor(origin[1]), (int) Math.floor(origin[2])};
        final int[] step = new int[3];
        final double[] distanceToBoundary = new double[3];
        final double[] distanceBetweenBoundaries = new double[3];
        for (int axis = 0; axis < 3; axis++) {
            step[axis] = direction[axis] > 0 ? 1 : direction[axis] < 0 ? -1 : 0;
            if (step[axis] == 0) {
                distanceToBoundary[axis] = Double.POSITIVE_INFINITY;
                distanceBetweenBoundaries[axis] = Double.POSITIVE_INFINITY;
                continue;
            }
            final double boundary = step[axis] > 0 ? block[axis] + 1 : block[axis];
            distanceToBoundary[axis] = (boundary - origin[axis]) / direction[axis];
            distanceBetweenBoundaries[axis] = Math.abs(1 / direction[axis]);
        }

        int enteredAxis = -1;
        double travelled = 0;
        while (travelled <= REACH) {
            final int blockId = blocks.blockId(block[0], block[1], block[2]);
            if (blockId != 0) {
                final var hit = hitInBlock(blocks, blockId, block, origin, direction, enteredAxis, step);
                if (hit != null) return hit;
            }
            final int nextAxis = distanceToBoundary[0] < distanceToBoundary[1]
                    ? (distanceToBoundary[0] < distanceToBoundary[2] ? 0 : 2)
                    : (distanceToBoundary[1] < distanceToBoundary[2] ? 1 : 2);
            travelled = distanceToBoundary[nextAxis];
            distanceToBoundary[nextAxis] += distanceBetweenBoundaries[nextAxis];
            block[nextAxis] += step[nextAxis];
            enteredAxis = nextAxis;
        }
        return null;
    }

    @Nullable
    private static Hit hitInBlock(final BlockReader blocks, final int blockId, final int[] block, final double[] origin,
                                  final double[] direction, final int enteredAxis, final int[] step) {
        final var blockType = BlockType.getAssetMap().getAsset(blockId);
        final var hitbox = blockType == null ? null : BlockBoundingBoxes.getAssetMap().getAsset(blockType.getHitboxTypeIndex());
        if (hitbox == null) {
            return enteredAxis < 0 ? null : new Hit(block[0], block[1], block[2], enteredAxis, -step[enteredAxis]);
        }

        double nearestEntry = Double.POSITIVE_INFINITY;
        int nearestAxis = -1;
        for (final var box : BarrierTypes.boxesOf(hitbox, blocks.rotationIndex(block[0], block[1], block[2]))) {
            final double[] boxMin = {block[0] + box.min.x, block[1] + box.min.y, block[2] + box.min.z};
            final double[] boxMax = {block[0] + box.max.x, block[1] + box.max.y, block[2] + box.max.z};
            double entry = Double.NEGATIVE_INFINITY;
            double exit = Double.POSITIVE_INFINITY;
            int entryAxis = -1;
            boolean missed = false;
            for (int axis = 0; axis < 3 && !missed; axis++) {
                if (Math.abs(direction[axis]) < 1e-12) {
                    missed = origin[axis] < boxMin[axis] || origin[axis] > boxMax[axis];
                    continue;
                }
                final double toMin = (boxMin[axis] - origin[axis]) / direction[axis];
                final double toMax = (boxMax[axis] - origin[axis]) / direction[axis];
                final double near = Math.min(toMin, toMax);
                if (near > entry) {
                    entry = near;
                    entryAxis = axis;
                }
                exit = Math.min(exit, Math.max(toMin, toMax));
                missed = entry > exit;
            }
            if (missed || entry < 0 || entryAxis < 0 || entry > REACH) continue;
            if (entry < nearestEntry) {
                nearestEntry = entry;
                nearestAxis = entryAxis;
            }
        }
        if (nearestAxis < 0) return null;
        return new Hit(block[0], block[1], block[2], nearestAxis, direction[nearestAxis] > 0 ? -1 : 1);
    }
}
