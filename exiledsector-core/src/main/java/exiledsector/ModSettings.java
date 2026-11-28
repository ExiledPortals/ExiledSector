package exiledsector;

import lunalib.lunaSettings.LunaSettings;

import java.util.function.Supplier;

public final class ModSettings {

    public static final int MAX_PERCENT = 100;

    private ModSettings() {
    }

    public static int intOr(String fieldId, int defaultValue) {
        Integer value = LunaSettings.getInt(ExiledSector.MOD_ID, fieldId);
        return value != null ? value : defaultValue;
    }

    public static int percentOr(String fieldId, int defaultPercent) {
        return Math.max(0, Math.min(MAX_PERCENT, intOr(fieldId, defaultPercent)));
    }

    public static float floatOr(String fieldId, float defaultValue) {
        Float value = LunaSettings.getFloat(ExiledSector.MOD_ID, fieldId);
        return value != null ? value : defaultValue;
    }

    public static String stringOr(String fieldId, String defaultValue) {
        String value = LunaSettings.getString(ExiledSector.MOD_ID, fieldId);
        return value != null ? value : defaultValue;
    }

    public static boolean booleanOr(String fieldId, boolean defaultValue) {
        return otherModBooleanOr(ExiledSector.MOD_ID, fieldId, defaultValue);
    }

    public static int otherModIntOr(String modId, String fieldId, int defaultValue) {
        return valueOr(() -> LunaSettings.getInt(modId, fieldId), defaultValue);
    }

    public static String otherModStringOr(String modId, String fieldId, String defaultValue) {
        return valueOr(() -> LunaSettings.getString(modId, fieldId), defaultValue);
    }

    public static boolean otherModBooleanOr(String modId, String fieldId, boolean defaultValue) {
        return valueOr(() -> LunaSettings.getBoolean(modId, fieldId), defaultValue);
    }

    private static <T> T valueOr(Supplier<T> settingRead, T defaultValue) {
        try {
            T value = settingRead.get();
            return value != null ? value : defaultValue;
        } catch (RuntimeException | LinkageError e) {
            return defaultValue;
        }
    }
}
