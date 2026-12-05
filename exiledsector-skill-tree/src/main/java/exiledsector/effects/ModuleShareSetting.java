package exiledsector.effects;

import exiledsector.ModSettings;

public final class ModuleShareSetting {

    public static final String FIELD_ID = "exiledSector_moduleTreeShare";
    public static final String STATION_FIELD_ID = "exiledSector_stationModuleTreeShare";
    public static final int DEFAULT_PERCENT = 100;
    public static final int DEFAULT_STATION_PERCENT = 100;
    public static final int MAX_PERCENT = ModSettings.MAX_PERCENT;

    private ModuleShareSetting() {
    }

    public static int percent() {
        return ModSettings.percentOr(FIELD_ID, DEFAULT_PERCENT);
    }

    public static int stationPercent() {
        return ModSettings.percentOr(STATION_FIELD_ID, DEFAULT_STATION_PERCENT);
    }

    public static int percentFor(boolean station) {
        return station ? stationPercent() : percent();
    }

    public static float share() {
        return percent() / 100f;
    }

    public static float shareFor(boolean station) {
        return percentFor(station) / 100f;
    }
}
