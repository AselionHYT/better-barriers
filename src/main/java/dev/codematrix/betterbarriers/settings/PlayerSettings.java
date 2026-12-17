package dev.codematrix.betterbarriers.settings;

import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.Properties;

public record PlayerSettings(boolean showOutlines, boolean showPreview, int fullColor, int partialColor,
                             int previewColor, int thickness, int viewDistance) {
    public static final int MIN_THICKNESS = 1;
    public static final int MAX_THICKNESS = 10;
    public static final int MIN_VIEW_DISTANCE = 16;
    public static final int MAX_VIEW_DISTANCE = 64;
    private static final int DEFAULT_THICKNESS = 5;

    public static final PlayerSettings DEFAULTS =
            new PlayerSettings(true, true, 0xFF1A1A, 0xFF8C1A, 0xFFFFFF, DEFAULT_THICKNESS, 48);

    public PlayerSettings {
        thickness = Math.clamp(thickness, MIN_THICKNESS, MAX_THICKNESS);
        viewDistance = Math.clamp(viewDistance, MIN_VIEW_DISTANCE, MAX_VIEW_DISTANCE);
    }

    public float thicknessScale() {
        return thickness / (float) DEFAULT_THICKNESS;
    }

    public static Vector3f toColor(final int rgb) {
        return new Vector3f(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f);
    }

    static String toHex(final int rgb) {
        return String.format("#%06X", rgb & 0xFFFFFF);
    }

    static int parseHex(@Nullable final String hex, final int fallback) {
        if (hex == null || hex.length() < 7 || hex.charAt(0) != '#') return fallback;
        try {
            return Integer.parseInt(hex.substring(1, 7), 16);
        } catch (final NumberFormatException e) {
            return fallback;
        }
    }

    Properties toProperties() {
        final var properties = new Properties();
        properties.setProperty("showOutlines", Boolean.toString(showOutlines));
        properties.setProperty("showPreview", Boolean.toString(showPreview));
        properties.setProperty("fullColor", toHex(fullColor));
        properties.setProperty("partialColor", toHex(partialColor));
        properties.setProperty("previewColor", toHex(previewColor));
        properties.setProperty("thickness", Integer.toString(thickness));
        properties.setProperty("viewDistance", Integer.toString(viewDistance));
        return properties;
    }

    static PlayerSettings fromProperties(final Properties properties) {
        return new PlayerSettings(
                parseBoolean(properties.getProperty("showOutlines"), DEFAULTS.showOutlines),
                parseBoolean(properties.getProperty("showPreview"), DEFAULTS.showPreview),
                parseHex(properties.getProperty("fullColor"), DEFAULTS.fullColor),
                parseHex(properties.getProperty("partialColor"), DEFAULTS.partialColor),
                parseHex(properties.getProperty("previewColor"), DEFAULTS.previewColor),
                parseInt(properties.getProperty("thickness"), DEFAULTS.thickness),
                parseInt(properties.getProperty("viewDistance"), DEFAULTS.viewDistance));
    }

    private static boolean parseBoolean(@Nullable final String value, final boolean fallback) {
        return value == null ? fallback : Boolean.parseBoolean(value.trim());
    }

    private static int parseInt(@Nullable final String value, final int fallback) {
        if (value == null) return fallback;
        try {
            return Integer.parseInt(value.trim());
        } catch (final NumberFormatException e) {
            return fallback;
        }
    }
}
