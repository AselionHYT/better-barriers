package dev.codematrix.betterbarriers.command;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import dev.codematrix.betterbarriers.settings.SettingsPage;
import dev.codematrix.betterbarriers.settings.SettingsStore;

import javax.annotation.Nonnull;

public final class BetterBarriersCommand extends AbstractPlayerCommand {
    private final SettingsStore settingsStore;

    public BetterBarriersCommand(final SettingsStore settingsStore) {
        super("betterbarriers", "Opens your BetterBarriers settings");
        this.settingsStore = settingsStore;
        requireNoPermission();
    }

    @Override
    protected void execute(@Nonnull final CommandContext context, @Nonnull final Store<EntityStore> store,
                           @Nonnull final Ref<EntityStore> ref, @Nonnull final PlayerRef playerRef,
                           @Nonnull final World world) {
        final var player = store.getComponent(ref, Player.getComponentType());
        if (player == null) return;
        player.getPageManager().openCustomPage(ref, store, new SettingsPage(playerRef, settingsStore));
    }
}
