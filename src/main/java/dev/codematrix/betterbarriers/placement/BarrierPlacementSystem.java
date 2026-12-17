package dev.codematrix.betterbarriers.placement;

import com.hypixel.hytale.component.Archetype;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.server.core.event.events.ecs.PlaceBlockEvent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import dev.codematrix.betterbarriers.block.BarrierTypes;
import dev.codematrix.betterbarriers.render.BarrierOverlay;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

public final class BarrierPlacementSystem extends EntityEventSystem<EntityStore, PlaceBlockEvent> {
    private final BarrierOverlay overlay;

    public BarrierPlacementSystem(final BarrierOverlay overlay) {
        super(PlaceBlockEvent.class);
        this.overlay = overlay;
    }

    @Override
    public void handle(final int index, @Nonnull final ArchetypeChunk<EntityStore> chunk, @Nonnull final Store<EntityStore> store,
                       @Nonnull final CommandBuffer<EntityStore> commandBuffer, @Nonnull final PlaceBlockEvent event) {
        final var heldItem = event.getItemInHand();
        if (heldItem == null || heldItem.isEmpty() || !BarrierTypes.isBarrierKey(heldItem.getBlockKey())) return;
        final var ref = chunk.getReferenceTo(index);
        if (ref == null || !ref.isValid()) return;
        final var player = store.getComponent(ref, PlayerRef.getComponentType());
        if (player != null) overlay.redrawSoon(player.getUuid());
    }

    @Nullable
    @Override
    public Query<EntityStore> getQuery() {
        return Archetype.empty();
    }
}
