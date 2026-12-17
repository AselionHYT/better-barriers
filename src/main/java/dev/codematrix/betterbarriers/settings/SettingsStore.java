package dev.codematrix.betterbarriers.settings;

import com.hypixel.hytale.logger.HytaleLogger;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SettingsStore {
    private final Path directory;
    private final HytaleLogger logger;
    private final Map<UUID, PlayerSettings> loaded = new ConcurrentHashMap<>();

    public SettingsStore(final Path directory, final HytaleLogger logger) {
        this.directory = directory;
        this.logger = logger;
    }

    public PlayerSettings get(final UUID playerId) {
        return loaded.computeIfAbsent(playerId, this::load);
    }

    void save(final UUID playerId, final PlayerSettings settings) {
        loaded.put(playerId, settings);
        final var file = fileOf(playerId);
        try {
            Files.createDirectories(directory);
            try (final Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                settings.toProperties().store(writer, null);
            }
        } catch (final IOException e) {
            logger.atWarning().withCause(e).log("Could not save BetterBarriers settings to %s", file);
        }
    }

    private PlayerSettings load(final UUID playerId) {
        final var file = fileOf(playerId);
        if (!Files.exists(file)) return PlayerSettings.DEFAULTS;
        final var properties = new Properties();
        try (final Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (final IOException e) {
            logger.atWarning().withCause(e).log("Could not read BetterBarriers settings from %s", file);
        }
        return PlayerSettings.fromProperties(properties);
    }

    private Path fileOf(final UUID playerId) {
        return directory.resolve(playerId + ".properties");
    }
}
