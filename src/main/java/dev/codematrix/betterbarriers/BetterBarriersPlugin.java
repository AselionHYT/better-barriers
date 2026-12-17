package dev.codematrix.betterbarriers;

import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import dev.codematrix.betterbarriers.placement.BarrierPlacementSystem;
import dev.codematrix.betterbarriers.render.BarrierOverlay;

public final class BetterBarriersPlugin extends JavaPlugin {
    private BarrierOverlay overlay;

    public BetterBarriersPlugin(final JavaPluginInit init) {
        super(init);
    }

    @Override
    protected void setup() {
        overlay = new BarrierOverlay(getLogger());
        getEntityStoreRegistry().registerSystem(new BarrierPlacementSystem(overlay));
    }

    @Override
    protected void start() {
        overlay.start();
    }

    @Override
    protected void shutdown() {
        overlay.stop();
    }
}
