package exiledsector.charts.anomaly.debris;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import exiledsector.charts.anomaly.AnomalyContentSite;
import exiledsector.charts.anomaly.sector.SectorAnomaly;
import exiledsector.charts.anomaly.sector.SectorFeatures;
import exiledsector.charts.anomaly.sector.SectorSites;
import exiledsector.charts.generation.ChartGenContext;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public final class AnomalousDebrisSectorFields implements SectorAnomaly {

    public static final AnomalousDebrisSectorFields INSTANCE = new AnomalousDebrisSectorFields(DormantFleets::create);

    @FunctionalInterface
    interface DormantFleetMaker {
        CampaignFleetAPI make(String runId, int tier, ChartGenContext context, long seed);
    }

    private final DormantFleetMaker fleetMaker;

    AnomalousDebrisSectorFields(DormantFleetMaker fleetMaker) {
        this.fleetMaker = fleetMaker;
    }

    @Override
    public String anomalyId() {
        return AnomalousDebris.ANOMALY_ID;
    }

    @Override
    public int featureCount(List<StarSystemAPI> systems) {
        return SectorFeatures.remnantSystems(systems);
    }

    @Override
    public List<StarSystemAPI> place(List<StarSystemAPI> available, int count, Random random) {
        List<StarSystemAPI> shuffled = new ArrayList<>(available);
        Collections.shuffle(shuffled, random);
        List<StarSystemAPI> hosts = new ArrayList<>();
        for (StarSystemAPI system : shuffled) {
            if (hosts.size() >= count) {
                break;
            }
            if (SectorSites.place(system, anomalyId(), random.nextLong(), this::placeField)) {
                hosts.add(system);
            }
        }
        return hosts;
    }

    void placeField(AnomalyContentSite site) {
        List<AnomalousDebris.Field> fields = AnomalousDebris.pickFields(site, 1, site.random(AnomalousDebris.LAYOUT_SALT));
        if (fields.isEmpty()) {
            throw new IllegalStateException("no clear spot for anomalous debris");
        }
        long seed = site.random(AnomalousDebris.FLEET_SALT).nextLong();
        AnomalousDebris.placeField(site, DebrisTuning.of(site.context()), fields.get(0), fleetMaker.make(site.runId(), site.tier(), site.context(), seed), seed);
    }

    @Override
    public void onGameLoad(SectorAPI sector, List<StarSystemAPI> hosts) {
        DormantFleets.dressFaction(sector.getFaction(DormantFleets.FACTION_ID), sector.getAllFactions());
    }
}
