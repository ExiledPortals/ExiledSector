package exiledsector.skills.integration;

import exiledsector.ModSettings;

public final class IntegrationHoldSetting {

    public static final String FIELD_ID = "exiledSector_integrationHoldSeconds";
    public static final float DEFAULT_SECONDS = 3f;
    public static final float MIN_SECONDS = 1f;
    public static final float MAX_SECONDS = 10f;

    private static volatile float seconds = DEFAULT_SECONDS;

    private IntegrationHoldSetting() {
    }

    public static void reloadSettings() {
        seconds = clamp(ModSettings.floatOr(FIELD_ID, DEFAULT_SECONDS));
    }

    static float clamp(float value) {
        return Float.isNaN(value) ? DEFAULT_SECONDS : Math.max(MIN_SECONDS, value);
    }

    public static float seconds() {
        return seconds;
    }
}
