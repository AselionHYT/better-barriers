package dev.codematrix.betterbarriers.block;

import com.hypixel.hytale.math.shape.Box;
import com.hypixel.hytale.server.core.asset.type.blockhitbox.BlockBoundingBoxes;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;

import javax.annotation.Nullable;

public record BarrierTypes(int assetCount, IntArrayList blockIds, Int2ObjectOpenHashMap<BlockBoundingBoxes> hitboxes) {
    private static final String BLOCK_PREFIX = "BetterBarriers_";
    private static final String VANILLA_BARRIER = "Barrier";

    private static volatile BarrierTypes current;

    public static BarrierTypes get() {
        final int assetCount = BlockType.getAssetMap().getNextIndex();
        BarrierTypes types = current;
        if (types == null || types.assetCount != assetCount) {
            types = scan();
            current = types;
        }
        return types;
    }

    public static boolean isBarrierKey(@Nullable final String blockKey) {
        return blockKey != null && (blockKey.startsWith(BLOCK_PREFIX) || blockKey.equals(VANILLA_BARRIER));
    }

    private static BarrierTypes scan() {
        final var blockTypes = BlockType.getAssetMap();
        final var blockIds = new IntArrayList();
        final var hitboxes = new Int2ObjectOpenHashMap<BlockBoundingBoxes>();
        for (final var entry : blockTypes.getAssetMap().entrySet()) {
            if (!isBarrierKey(entry.getKey())) continue;
            final int blockId = blockTypes.getIndex(entry.getKey());
            if (blockId == Integer.MIN_VALUE) continue;
            blockIds.add(blockId);
            final var hitbox = BlockBoundingBoxes.getAssetMap().getAsset(entry.getValue().getHitboxTypeIndex());
            if (hitbox != null) hitboxes.put(blockId, hitbox);
        }
        return new BarrierTypes(blockTypes.getNextIndex(), blockIds, hitboxes);
    }

    public boolean anyIn(final BlockSection section) {
        for (int i = 0; i < blockIds.size(); i++) {
            if (section.contains(blockIds.getInt(i))) return true;
        }
        return false;
    }

    // Null when the block fills the whole cell.
    @Nullable
    public Box[] partialBoxes(final int blockId, final int rotationIndex) {
        final var hitbox = hitboxes.get(blockId);
        if (hitbox == null) return null;
        final var boxes = boxesOf(hitbox, rotationIndex);
        return boxes.length == 1 && isFullCube(boxes[0]) ? null : boxes;
    }

    public static Box[] boxesOf(final BlockBoundingBoxes hitbox, final int rotationIndex) {
        final var variant = hitbox.get(rotationIndex);
        return variant.hasDetailBoxes() ? variant.getDetailBoxes() : new Box[]{variant.getBoundingBox()};
    }

    private static boolean isFullCube(final Box box) {
        return box.min.x == 0 && box.min.y == 0 && box.min.z == 0 && box.max.x == 1 && box.max.y == 1 && box.max.z == 1;
    }
}
