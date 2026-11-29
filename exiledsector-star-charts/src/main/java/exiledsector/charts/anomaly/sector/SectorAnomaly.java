package exiledsector.charts.anomaly.sector;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;

import java.util.List;
import java.util.Random;

public interface SectorAnomaly {

    String SETTING_FIELD_PREFIX = "exiledSector_sectorAnomaly_";
    String SETTING_KEY_PREFIX = "settings.starCharts.sectorAnomaly.";

    String anomalyId();

    int featureCount(List<StarSystemAPI> systems);

    default int capacity(List<StarSystemAPI> available) {
        return available.size();
    }

    List<StarSystemAPI> place(List<StarSystemAPI> available, int count, Random random);

    default void clearFrom(StarSystemAPI system) {
    }

    default void onGameLoad(SectorAPI sector, List<StarSystemAPI> hosts) {
    }

    default String settingFieldId() {
        return SETTING_FIELD_PREFIX + anomalyId();
    }

    default String settingKeyBase() {
        return SETTING_KEY_PREFIX + anomalyId();
    }
}
