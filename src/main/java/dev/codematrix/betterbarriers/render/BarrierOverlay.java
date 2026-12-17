package dev.codematrix.betterbarriers.render;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.protocol.GameMode;
import com.hypixel.hytale.protocol.ToClientPacket;
import com.hypixel.hytale.protocol.packets.player.ClearDebugShapes;
import com.hypixel.hytale.protocol.packets.player.DisplayDebug;
import com.hypixel.hytale.server.core.HytaleServer;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import dev.codematrix.betterbarriers.block.BarrierTypes;
import dev.codematrix.betterbarriers.geometry.PackedBlockPos;
import dev.codematrix.betterbarriers.placement.PlacementPreview;
import dev.codematrix.betterbarriers.settings.PlayerSettings;
import dev.codematrix.betterbarriers.settings.SettingsStore;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;

public final class BarrierOverlay {
    private static final long TICK_MS = 100;
    private static final int TICKS_PER_OVERLAY = 3;
    private static final int MAX_SHAPES = 4096;

    private static final float OVERLAY_LIFETIME = 30f;
    private static final long RESEND_MS = 20_000;
    private static final float PREVIEW_LIFETIME = 0.3f;

    private static final float FULL_THICKNESS = 0.06f;
    private static final float PARTIAL_THICKNESS = 0.04f;
    private static final float PREVIEW_THICKNESS = 0.035f;

    private record SentOverlay(int signature, long sentAt) {}

    private final HytaleLogger logger;
    private final SettingsStore settingsStore;
    private final Map<UUID, SentOverlay> lastSent = new ConcurrentHashMap<>();
    private final Set<World> queuedWorlds = ConcurrentHashMap.newKeySet();
    @Nullable
    private ScheduledFuture<?> tickTask;
    private long tickCount;

    public BarrierOverlay(final HytaleLogger logger, final SettingsStore settingsStore) {
        this.logger = logger;
        this.settingsStore = settingsStore;
    }

    public void start() {
        tickTask = HytaleServer.get().getTaskScheduler().scheduleAtFixedRate(this::tickAllWorlds, TICK_MS, TICK_MS, TimeUnit.MILLISECONDS);
    }

    public void stop() {
        if (tickTask != null) tickTask.cancel(false);
        for (final var playerId : lastSent.keySet()) {
            final var player = Universe.get().getPlayer(playerId);
            if (player != null) player.getPacketHandler().write(new ClearDebugShapes());
        }
        lastSent.clear();
    }

    public void redrawSoon(final UUID playerId) {
        lastSent.remove(playerId);
    }

    private void tickAllWorlds() {
        try {
            final boolean overlayTick = tickCount++ % TICKS_PER_OVERLAY == 0;
            for (final var world : Universe.get().getWorlds().values()) {
                if (!queuedWorlds.add(world)) continue;
                world.execute(() -> {
                    queuedWorlds.remove(world);
                    try {
                        tickWorld(world, overlayTick);
                    } catch (final RuntimeException e) {
                        logger.atWarning().withCause(e).log("BetterBarriers overlay failed in world %s", world.getName());
                    }
                });
            }
        } catch (final RuntimeException e) {
            logger.atWarning().withCause(e).log("BetterBarriers overlay tick failed");
        }
    }

    private void tickWorld(final World world, final boolean overlayTick) {
        for (final var playerRef : world.getPlayerRefs()) {
            final var ref = playerRef.getReference();
            if (ref == null || !ref.isValid()) continue;
            final var store = ref.getStore();
            final var player = store.getComponent(ref, Player.getComponentType());
            final var playerId = playerRef.getUuid();
            final var settings = settingsStore.get(playerId);
            final boolean visible = player != null && player.getGameMode() == GameMode.Creative
                    && (settings.showOutlines() || settings.showPreview());
            if (!visible) {
                if (lastSent.remove(playerId) != null) playerRef.getPacketHandler().write(new ClearDebugShapes());
                continue;
            }

            final var packets = new ArrayList<ToClientPacket>();
            final var previous = lastSent.get(playerId);
            if (overlayTick || previous == null) {
                // Clear and redraw in one batch, so old and new outlines never show at the same time.
                packets.add(new ClearDebugShapes());
                if (settings.showOutlines()) addOverlay(store, ref, world, settings, packets);
                final int signature = signature(packets);
                final long now = System.currentTimeMillis();
                if (previous == null || previous.signature() != signature || now - previous.sentAt() >= RESEND_MS) {
                    lastSent.put(playerId, new SentOverlay(signature, now));
                } else {
                    packets.clear();
                }
            }
            if (settings.showPreview()) addPreview(store, ref, world, settings, packets);
            if (!packets.isEmpty()) playerRef.getPacketHandler().write(packets.toArray(ToClientPacket[]::new));
        }
    }

    private static void addPreview(final Store<EntityStore> store, final Ref<EntityStore> ref, final World world,
                                   final PlayerSettings settings, final List<ToClientPacket> packets) {
        final var placement = PlacementPreview.compute(store, ref, world);
        if (placement == null) return;
        final float thickness = PREVIEW_THICKNESS * settings.thicknessScale();
        final var color = PlayerSettings.toColor(settings.previewColor());
        for (final var box : placement.boxes()) {
            final double[] min = {placement.x() + box.min.x, placement.y() + box.min.y, placement.z() + box.min.z};
            final double[] max = {placement.x() + box.max.x, placement.y() + box.max.y, placement.z() + box.max.z};
            Outlines.boxEdges(min, max, thickness, color, PREVIEW_LIFETIME, packets, Integer.MAX_VALUE);
        }
    }

    private static int signature(final List<ToClientPacket> packets) {
        int hash = packets.size();
        for (final var packet : packets) {
            if (!(packet instanceof final DisplayDebug shape)) continue;
            hash = 31 * hash + Arrays.hashCode(shape.matrix);
            hash = 31 * hash + shape.color.hashCode();
        }
        return hash;
    }

    private static void addOverlay(final Store<EntityStore> store, final Ref<EntityStore> ref, final World world,
                                   final PlayerSettings settings, final List<ToClientPacket> packets) {
        final var types = BarrierTypes.get();
        final var transform = store.getComponent(ref, TransformComponent.getComponentType());
        if (transform == null || types.blockIds().isEmpty()) return;
        final var position = transform.getPosition();

        // Snapped to an 8-block grid so walking does not trigger a redraw on every step.
        final int centerX = snapToGrid(position.x());
        final int centerY = snapToGrid(position.y());
        final int centerZ = snapToGrid(position.z());
        final int radius = settings.viewDistance();

        final var fullBlocks = new LongOpenHashSet();
        final var partialBlocksByShape = new Long2ObjectOpenHashMap<LongOpenHashSet>();

        final var chunkStore = world.getChunkStore();
        for (int sectionX = ChunkUtil.chunkCoordinate(centerX - radius); sectionX <= ChunkUtil.chunkCoordinate(centerX + radius); sectionX++) {
            for (int sectionY = ChunkUtil.chunkCoordinate(centerY - radius); sectionY <= ChunkUtil.chunkCoordinate(centerY + radius); sectionY++) {
                for (int sectionZ = ChunkUtil.chunkCoordinate(centerZ - radius); sectionZ <= ChunkUtil.chunkCoordinate(centerZ + radius); sectionZ++) {
                    final var sectionRef = chunkStore.getChunkSectionReference(sectionX, sectionY, sectionZ);
                    if (sectionRef == null || !sectionRef.isValid()) continue;
                    final var section = chunkStore.getStore().getComponent(sectionRef, BlockSection.getComponentType());
                    if (section == null || !types.anyIn(section)) continue;

                    final int baseX = sectionX << 5;
                    final int baseY = sectionY << 5;
                    final int baseZ = sectionZ << 5;
                    section.find(types.blockIds(), (IntConsumer) (final var index) -> {
                        final int x = baseX + ChunkUtil.xFromIndex(index);
                        final int y = baseY + ChunkUtil.yFromIndex(index);
                        final int z = baseZ + ChunkUtil.zFromIndex(index);
                        if (Math.abs(x - centerX) > radius || Math.abs(y - centerY) > radius || Math.abs(z - centerZ) > radius) return;

                        final int blockId = section.get(index);
                        final int rotationIndex = section.getRotationIndex(index);
                        final long block = PackedBlockPos.pack(x, y, z);
                        if (types.partialBoxes(blockId, rotationIndex) == null) {
                            fullBlocks.add(block);
                        } else {
                            partialBlocksByShape.computeIfAbsent(shapeKey(blockId, rotationIndex), key -> new LongOpenHashSet()).add(block);
                        }
                    });
                }
            }
        }

        final float thicknessScale = settings.thicknessScale();
        final var partialColor = PlayerSettings.toColor(settings.partialColor());
        Outlines.contour(fullBlocks, FULL_THICKNESS * thicknessScale, PlayerSettings.toColor(settings.fullColor()),
                OVERLAY_LIFETIME, packets, MAX_SHAPES);
        for (final var entry : partialBlocksByShape.long2ObjectEntrySet()) {
            final long shapeKey = entry.getLongKey();
            final var boxes = types.partialBoxes((int) (shapeKey >>> 16), (int) (shapeKey & 0xFFFF));
            if (boxes == null) continue;
            for (final var box : boxes) {
                Outlines.joinedBoxes(entry.getValue(), box, PARTIAL_THICKNESS * thicknessScale, partialColor,
                        OVERLAY_LIFETIME, packets, MAX_SHAPES);
            }
        }
    }

    private static long shapeKey(final int blockId, final int rotationIndex) {
        return ((long) blockId << 16) | rotationIndex;
    }

    private static int snapToGrid(final double coordinate) {
        return (((int) Math.floor(coordinate)) >> 3 << 3) + 4;
    }
}
