package dev.codematrix.betterbarriers.placement;

import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import dev.codematrix.betterbarriers.geometry.PackedBlockPos;

import javax.annotation.Nullable;

final class BlockReader {
    private final ChunkStore chunkStore;
    private long cachedSectionKey = Long.MIN_VALUE;
    @Nullable
    private BlockSection cachedSection;

    BlockReader(final ChunkStore chunkStore) {
        this.chunkStore = chunkStore;
    }

    int blockId(final int x, final int y, final int z) {
        final var section = section(x, y, z);
        return section == null ? 0 : section.get(ChunkUtil.indexBlock(x & 31, y & 31, z & 31));
    }

    int rotationIndex(final int x, final int y, final int z) {
        final var section = section(x, y, z);
        return section == null ? 0 : section.getRotationIndex(ChunkUtil.indexBlock(x & 31, y & 31, z & 31));
    }

    @Nullable
    private BlockSection section(final int x, final int y, final int z) {
        final int sectionX = x >> 5;
        final int sectionY = y >> 5;
        final int sectionZ = z >> 5;
        final long sectionKey = PackedBlockPos.pack(sectionX, sectionY, sectionZ);
        if (sectionKey == cachedSectionKey) return cachedSection;
        cachedSectionKey = sectionKey;
        final var sectionRef = chunkStore.getChunkSectionReference(sectionX, sectionY, sectionZ);
        cachedSection = sectionRef == null || !sectionRef.isValid()
                ? null
                : chunkStore.getStore().getComponent(sectionRef, BlockSection.getComponentType());
        return cachedSection;
    }
}
