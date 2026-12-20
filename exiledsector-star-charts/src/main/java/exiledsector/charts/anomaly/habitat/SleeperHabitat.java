package exiledsector.charts.anomaly.habitat;

import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.AnomalyContentSite;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.anomaly.ContentPlacer;
import exiledsector.charts.anomaly.OrbitSearch;
import exiledsector.charts.anomaly.RunParticipant;
import exiledsector.charts.content.ChartSites;
import exiledsector.i18n.Translation;

import java.util.Random;

public final class SleeperHabitat implements ContentPlacer, RunParticipant {

    public static final String ANOMALY_ID = "sleeper_habitat";
    public static final String HABITAT_TAG = ChartIds.PREFIX + "sleeper_habitat";
    public static final SleeperHabitat INSTANCE = new SleeperHabitat();
    static final String ENTITY_TYPE = ChartIds.PREFIX + "sleeper_habitat";
    static final String ID_PREFIX = ChartIds.PREFIX + "sleeper_habitat_";
    static final long PLACEMENT_SALT = 0x534c45455045L;
    static final long POD_SALT = 0x504f4453L;
    static final float ORBIT_MIN = 2500f;
    static final float ORBIT_BAND_WIDTH = 2000f;
    static final int ORBIT_BANDS = 6;

    private SleeperHabitat() {
    }

    @Override
    public String id() {
        return ANOMALY_ID;
    }

    @Override
    public void generate(AnomalyContentSite site) {
        place(site);
    }

    static SectorEntityToken place(AnomalyContentSite site) {
        Random random = site.random(PLACEMENT_SALT);
        ChartSites.Orbit orbit = AnomalyContentSite.requireClearOrbit(
                site.clearOrbit(OrbitSearch.bands(site.centre(), ORBIT_MIN, ORBIT_BAND_WIDTH, ORBIT_BANDS), random), "sleeper habitat");
        SectorEntityToken habitat = site.addEntity(ID_PREFIX + site.runId(), Translation.gameText("chart.anomaly.sleeper_habitat.name"), ENTITY_TYPE,
                Factions.NEUTRAL, orbit);
        habitat.addTag(HABITAT_TAG);
        SleeperPods.record(site.state(ANOMALY_ID), site.random(POD_SALT));
        return habitat;
    }

    static boolean holds(SectorEntityToken entity) {
        return entity != null && entity.hasTag(HABITAT_TAG);
    }

    @Override
    public InteractionDialogPlugin dialogFor(AnomalyRun run, SectorEntityToken target) {
        return holds(target) && run.holds(target) ? new SleeperHabitatDialog(run) : null;
    }

    @Override
    public String intelText(AnomalyRun run) {
        return SleeperPods.woken(run.state(ANOMALY_ID)) < 0 ? Translation.gameText("chart.anomaly.sleeper_habitat.intel") : null;
    }
}
