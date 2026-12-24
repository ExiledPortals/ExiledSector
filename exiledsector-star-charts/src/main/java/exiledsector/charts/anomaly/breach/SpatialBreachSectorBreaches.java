package exiledsector.charts.anomaly.breach;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import exiledsector.ExiledSector;
import exiledsector.Seeds;
import exiledsector.charts.anomaly.AnomalyContentSite;
import exiledsector.charts.anomaly.SectorAnomalyHost;
import exiledsector.charts.anomaly.sector.SectorAnomalies;
import exiledsector.charts.anomaly.sector.SectorAnomaly;
import exiledsector.charts.anomaly.sector.SectorEligibility;
import exiledsector.charts.anomaly.sector.SectorFeatures;
import exiledsector.charts.anomaly.sector.SectorSites;
import org.apache.log4j.Logger;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

public final class SpatialBreachSectorBreaches implements SectorAnomaly {

    public static final SpatialBreachSectorBreaches INSTANCE = new SpatialBreachSectorBreaches(SpatialBreach.INSTANCE::generate);
    static final String REPLACEMENT_SEED_SUFFIX = "|spatial_breach_replacement";
    private static final Logger LOG = Logger.getLogger(SpatialBreachSectorBreaches.class);

    private final Consumer<AnomalyContentSite> breachPlacer;

    SpatialBreachSectorBreaches(Consumer<AnomalyContentSite> breachPlacer) {
        this.breachPlacer = breachPlacer;
    }

    @Override
    public String anomalyId() {
        return SpatialBreach.ANOMALY_ID;
    }

    @Override
    public int featureCount(List<StarSystemAPI> systems) {
        return SectorFeatures.inactiveGates(systems);
    }

    @Override
    public List<StarSystemAPI> place(List<StarSystemAPI> available, int count, Random random) {
        List<StarSystemAPI> hosts = new ArrayList<>();
        for (StarSystemAPI system : farthestFirst(available)) {
            if (hosts.size() >= count) {
                break;
            }
            if (SectorSites.place(system, anomalyId(), random.nextLong(), breachPlacer)) {
                hosts.add(system);
            }
        }
        return hosts;
    }

    static List<StarSystemAPI> farthestFirst(List<StarSystemAPI> systems) {
        return systems.stream().sorted(Comparator.comparingDouble(SpatialBreachSectorBreaches::distanceFromCore).reversed()).toList();
    }

    static double distanceFromCore(StarSystemAPI system) {
        Vector2f location = system.getLocation();
        return location == null ? 0d : location.length();
    }

    static List<StarSystemAPI> replacementCandidates(List<StarSystemAPI> systems) {
        return farthestFirst(SectorEligibility.eligible(systems).stream()
                .filter(system -> !system.isEnteredByPlayer() && !SectorAnomalyHost.hosts(system, SpatialBreach.ANOMALY_ID)).toList());
    }

    void collapsed(SectorAPI sector, StarSystemAPI collapsedIn) {
        try {
            SectorAnomalyHost.removeAnomaly(collapsedIn, anomalyId());
            if (sector == null || !SectorAnomalies.generating().contains(this)) {
                return;
            }
            for (StarSystemAPI candidate : replacementCandidates(sector.getStarSystems())) {
                Random random = Seeds.forSector(sector, candidate.getId() + REPLACEMENT_SEED_SUFFIX);
                if (SectorSites.place(candidate, anomalyId(), random.nextLong(), breachPlacer)) {
                    LOG.info(ExiledSector.LOG_PREFIX + "A Spatial Breach collapsed in " + collapsedIn.getId() + " and formed again in " + candidate.getId());
                    return;
                }
            }
            LOG.info(ExiledSector.LOG_PREFIX + "A Spatial Breach collapsed in " + collapsedIn.getId() + " and no unentered system was left for another");
        } catch (RuntimeException | LinkageError e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Placing a new Spatial Breach after one collapsed in " + collapsedIn.getId() + " failed", e);
        }
    }
}
