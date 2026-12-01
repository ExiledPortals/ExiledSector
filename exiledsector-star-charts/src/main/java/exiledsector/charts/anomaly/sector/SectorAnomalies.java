package exiledsector.charts.anomaly.sector;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import exiledsector.ModSettings;
import exiledsector.charts.StarChartSettings;
import exiledsector.charts.anomaly.SectorAnomalyHost;
import exiledsector.charts.anomaly.breach.SpatialBreachSectorBreaches;
import exiledsector.charts.anomaly.debris.AnomalousDebrisSectorFields;
import exiledsector.charts.anomaly.excavation.ExcavationSectorSites;
import exiledsector.ui.SettingsPage;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

public final class SectorAnomalies {

    public static final boolean DEFAULT_ON = false;
    static final String HEADER_ID = "exiledSector_sectorAnomaliesHeader";
    static final String HEADER_KEY = "settings.starCharts.sectorAnomaly.header";
    static final List<SectorAnomaly> BUILT_IN = List.of(ExcavationSectorSites.INSTANCE, AnomalousDebrisSectorFields.INSTANCE,
            SpatialBreachSectorBreaches.INSTANCE);
    static final long SEED_SALT = 0x534543414e4f4dL;
    private static final Logger LOG = Logger.getLogger(SectorAnomalies.class);
    private static final Map<String, Boolean> TOGGLES = new ConcurrentHashMap<>();
    private static volatile List<SectorAnomaly> anomalies = BUILT_IN;

    private SectorAnomalies() {
    }

    public static List<SectorAnomaly> all() {
        return anomalies;
    }

    public static SectorAnomaly byId(String anomalyId) {
        return anomalies.stream().filter(anomaly -> anomaly.anomalyId().equals(anomalyId)).findFirst().orElse(null);
    }

    public static boolean enabled(SectorAnomaly anomaly) {
        return TOGGLES.getOrDefault(anomaly.anomalyId(), DEFAULT_ON);
    }

    public static List<SectorAnomaly> generating() {
        return StarChartSettings.enabled() ? anomalies.stream().filter(SectorAnomalies::enabled).toList() : List.of();
    }

    public static void registerSettings(String tab) {
        SettingsPage page = new SettingsPage(tab);
        page.header(HEADER_ID, HEADER_KEY);
        for (SectorAnomaly anomaly : anomalies) {
            page.booleanSetting(anomaly.settingFieldId(), anomaly.settingKeyBase(), DEFAULT_ON);
        }
    }

    public static void reloadSettings() {
        for (SectorAnomaly anomaly : anomalies) {
            TOGGLES.put(anomaly.anomalyId(), ModSettings.booleanOr(anomaly.settingFieldId(), DEFAULT_ON));
        }
    }

    public static Map<String, List<StarSystemAPI>> generate(List<StarSystemAPI> systems, long seed) {
        List<SectorAnomaly> placing = generating();
        Map<String, List<StarSystemAPI>> hosts = new LinkedHashMap<>();
        if (placing.isEmpty()) {
            return hosts;
        }
        List<StarSystemAPI> available = new ArrayList<>(SectorEligibility.eligible(systems));
        Random random = new Random(seed);
        for (SectorAnomaly anomaly : placing) {
            int featureCount = anomaly.featureCount(systems);
            int capacity = anomaly.capacity(available);
            int wanted = Math.min(featureCount, capacity);
            List<StarSystemAPI> placed = wanted <= 0 ? List.of() : anomaly.place(List.copyOf(available), wanted, new Random(random.nextLong()));
            available.removeAll(placed);
            hosts.put(anomaly.anomalyId(), placed);
            LOG.info("[ExiledSector] Sector anomaly " + anomaly.anomalyId() + ": " + featureCount + " counted, room for " + capacity + ", placed in "
                    + placed.size() + " system(s)");
        }
        return hosts;
    }

    static long seedOf(SectorAPI sector) {
        String seedText = sector == null ? null : sector.getSeedString();
        return (seedText == null ? 0L : seedText.hashCode()) ^ SEED_SALT;
    }

    public static void onGameLoad(SectorAPI sector, boolean newGame) {
        if (newGame) {
            try {
                generate(sector.getStarSystems(), seedOf(sector));
            } catch (RuntimeException | LinkageError e) {
                LOG.error("[ExiledSector] Placing the sector anomalies failed; this game starts without some of them", e);
            }
        }
        boolean domainOn = StarChartSettings.enabled();
        Map<SectorAnomaly, List<StarSystemAPI>> kept = new LinkedHashMap<>();
        for (StarSystemAPI system : sector.getStarSystems()) {
            if (!SectorAnomalyHost.isHost(system)) {
                continue;
            }
            for (String anomalyId : SectorAnomalyHost.anomalyIds(system)) {
                SectorAnomaly anomaly = byId(anomalyId);
                if (!domainOn || anomaly == null || !enabled(anomaly)) {
                    remove(system, anomalyId, anomaly);
                } else {
                    kept.computeIfAbsent(anomaly, keptAnomaly -> new ArrayList<>()).add(system);
                }
            }
        }
        kept.forEach((anomaly, hosts) -> {
            try {
                anomaly.onGameLoad(sector, List.copyOf(hosts));
            } catch (RuntimeException | LinkageError e) {
                LOG.error("[ExiledSector] Sector anomaly " + anomaly.anomalyId() + " could not prepare its loaded content", e);
            }
        });
    }

    static void remove(StarSystemAPI system, String anomalyId, SectorAnomaly anomaly) {
        for (SectorEntityToken entity : new ArrayList<>(system.getEntitiesWithTag(SectorAnomalyHost.anomalyTag(anomalyId)))) {
            system.removeEntity(entity);
        }
        if (anomaly != null) {
            anomaly.clearFrom(system);
        }
        SectorAnomalyHost.removeAnomaly(system, anomalyId);
        LOG.info("[ExiledSector] Removed the switched-off sector anomaly " + anomalyId + " from " + system.getId());
    }

    public static void useForTests(List<SectorAnomaly> testAnomalies) {
        anomalies = List.copyOf(testAnomalies);
        TOGGLES.clear();
        enableAllForTests();
    }

    public static void enableAllForTests() {
        anomalies.forEach(anomaly -> TOGGLES.put(anomaly.anomalyId(), true));
    }

    public static void setEnabledForTests(String anomalyId, boolean on) {
        TOGGLES.put(anomalyId, on);
    }

    public static void resetForTests() {
        anomalies = BUILT_IN;
        TOGGLES.clear();
    }
}
