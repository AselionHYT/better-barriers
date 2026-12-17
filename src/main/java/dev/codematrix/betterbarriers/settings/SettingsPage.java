package dev.codematrix.betterbarriers.settings;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import java.util.Objects;

public final class SettingsPage extends InteractiveCustomUIPage<SettingsPage.FormData> {
    private static final String ACTION_SAVE = "Save";
    private static final String ACTION_RESET = "Reset";

    private final SettingsStore settingsStore;

    public SettingsPage(final PlayerRef playerRef, final SettingsStore settingsStore) {
        super(playerRef, CustomPageLifetime.CanDismiss, FormData.CODEC);
        this.settingsStore = settingsStore;
    }

    @Override
    public void build(@Nonnull final Ref<EntityStore> ref, @Nonnull final UICommandBuilder commands,
                      @Nonnull final UIEventBuilder events, @Nonnull final Store<EntityStore> store) {
        commands.append("Pages/BetterBarriers_Settings.ui");
        fillForm(commands, settingsStore.get(playerRef.getUuid()));
        events.addEventBinding(CustomUIEventBindingType.Activating, "#SaveButton", new EventData()
                .append("Action", ACTION_SAVE)
                .append("@ShowOutlines", "#ShowOutlines #CheckBox.Value")
                .append("@ShowPreview", "#ShowPreview #CheckBox.Value")
                .append("@FullColor", "#FullColor.Color")
                .append("@PartialColor", "#PartialColor.Color")
                .append("@PreviewColor", "#PreviewColor.Color")
                .append("@Thickness", "#Thickness.Value")
                .append("@ViewDistance", "#ViewDistance.Value"), false);
        events.addEventBinding(CustomUIEventBindingType.Activating, "#ResetButton", EventData.of("Action", ACTION_RESET), false);
    }

    @Override
    public void handleDataEvent(@Nonnull final Ref<EntityStore> ref, @Nonnull final Store<EntityStore> store,
                                @Nonnull final FormData form) {
        if (ACTION_RESET.equals(form.action)) {
            final var commands = new UICommandBuilder();
            fillForm(commands, PlayerSettings.DEFAULTS);
            sendUpdate(commands);
            return;
        }
        if (!ACTION_SAVE.equals(form.action)) return;

        final var defaults = PlayerSettings.DEFAULTS;
        final var chosen = new PlayerSettings(
                Objects.requireNonNullElse(form.showOutlines, defaults.showOutlines()),
                Objects.requireNonNullElse(form.showPreview, defaults.showPreview()),
                PlayerSettings.parseHex(form.fullColor, defaults.fullColor()),
                PlayerSettings.parseHex(form.partialColor, defaults.partialColor()),
                PlayerSettings.parseHex(form.previewColor, defaults.previewColor()),
                Objects.requireNonNullElse(form.thickness, defaults.thickness()),
                Objects.requireNonNullElse(form.viewDistance, defaults.viewDistance()));
        settingsStore.save(playerRef.getUuid(), chosen);
        playerRef.sendMessage(Message.translation("betterbarriers.settings.saved"));
        close();
    }

    private static void fillForm(final UICommandBuilder commands, final PlayerSettings settings) {
        commands.set("#ShowOutlines #CheckBox.Value", settings.showOutlines());
        commands.set("#ShowPreview #CheckBox.Value", settings.showPreview());
        commands.set("#FullColor.Color", PlayerSettings.toHex(settings.fullColor()));
        commands.set("#PartialColor.Color", PlayerSettings.toHex(settings.partialColor()));
        commands.set("#PreviewColor.Color", PlayerSettings.toHex(settings.previewColor()));
        commands.set("#Thickness.Value", settings.thickness());
        commands.set("#ViewDistance.Value", settings.viewDistance());
    }

    // Filled by the codec, so the fields cannot be final.
    static final class FormData {
        static final BuilderCodec<FormData> CODEC = BuilderCodec.builder(FormData.class, FormData::new)
                .append(new KeyedCodec<>("Action", Codec.STRING), (form, value) -> form.action = value, form -> form.action).add()
                .append(new KeyedCodec<>("@ShowOutlines", Codec.BOOLEAN), (form, value) -> form.showOutlines = value, form -> form.showOutlines).add()
                .append(new KeyedCodec<>("@ShowPreview", Codec.BOOLEAN), (form, value) -> form.showPreview = value, form -> form.showPreview).add()
                .append(new KeyedCodec<>("@FullColor", Codec.STRING), (form, value) -> form.fullColor = value, form -> form.fullColor).add()
                .append(new KeyedCodec<>("@PartialColor", Codec.STRING), (form, value) -> form.partialColor = value, form -> form.partialColor).add()
                .append(new KeyedCodec<>("@PreviewColor", Codec.STRING), (form, value) -> form.previewColor = value, form -> form.previewColor).add()
                .append(new KeyedCodec<>("@Thickness", Codec.INTEGER), (form, value) -> form.thickness = value, form -> form.thickness).add()
                .append(new KeyedCodec<>("@ViewDistance", Codec.INTEGER), (form, value) -> form.viewDistance = value, form -> form.viewDistance).add()
                .build();

        String action;
        Boolean showOutlines;
        Boolean showPreview;
        String fullColor;
        String partialColor;
        String previewColor;
        Integer thickness;
        Integer viewDistance;
    }
}
