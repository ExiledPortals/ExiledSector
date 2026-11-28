package exiledsector.charts.anomaly.shipyard;

import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import exiledsector.i18n.Translation;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.AbyssOrbits;
import exiledsector.charts.anomaly.AnomalyContentSite;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.anomaly.ContentPlacer;
import exiledsector.charts.anomaly.CoredLineup;
import exiledsector.charts.anomaly.CoredLineup.CoredShip;
import exiledsector.charts.anomaly.GuardedStation;
import exiledsector.charts.anomaly.LootShaper;
import exiledsector.charts.anomaly.RunParticipant;
import exiledsector.charts.anomaly.VanillaDefenders;
import exiledsector.charts.content.ChartSites;

import java.util.List;

public final class AbyssalShipyard implements ContentPlacer, RunParticipant, LootShaper {

    public static final String ANOMALY_ID = "abyssal_shipyard";
    public static final AbyssalShipyard INSTANCE = new AbyssalShipyard();
    static final String ENTITY_TYPE = ChartIds.PREFIX + "abyssal_shipyard";
    static final String SHIPYARD_TAG = ChartIds.PREFIX + "abyssal_shipyard";
    static final String CHRONOS_CORE = "rat_chronos_core";
    static final String COSMOS_CORE = "rat_cosmos_core";
    static final CoredLineup GUARD_LINEUP = new CoredLineup("rat_abyssals", FleetTypes.PATROL_LARGE, new CoredShip("rat_morkoth_Anchor", CHRONOS_CORE),
            List.of(new CoredShip("rat_aboleth_m_Attack", CHRONOS_CORE), new CoredShip("rat_aboleth_Attack", COSMOS_CORE),
                    new CoredShip("rat_chuul_Attack", COSMOS_CORE), new CoredShip("rat_chuul_Strike", COSMOS_CORE), new CoredShip("rat_chuul_Support", null),
                    new CoredShip("rat_makara_Attack", null), new CoredShip("rat_makara_Attack", null), new CoredShip("rat_merrow_Support", null),
                    new CoredShip("rat_merrow_Support", null)),
            3, 2);
    static final long GUARD_SALT = 0x5348495059L;
    public static final GuardedStation STATION = new GuardedStation(ANOMALY_ID, ENTITY_TYPE, SHIPYARD_TAG, ChartIds.PREFIX + "abyssal_shipyard_",
            "chart.anomaly.abyssal_shipyard.name", GUARD_SALT, GUARD_LINEUP.guards("chart.anomaly.abyssal_shipyard.guards.name"));
    static final String SALVAGED_KEY = "$" + ChartIds.PREFIX + "shipyardSalvaged";
    static final float MIN_ORBIT_GAP = 1500f;
    static final float MAX_ORBIT_GAP = 2500f;
    static final long PLACEMENT_SALT = 0x53485059524fL;

    private AbyssalShipyard() {
    }

    @Override
    public String id() {
        return ANOMALY_ID;
    }

    @Override
    public List<String> lootScopes() {
        return List.of(ShipyardDialog.LOOT_SCOPE);
    }

    @Override
    public void generate(AnomalyContentSite site) {
        ChartSites.Orbit orbit = AbyssOrbits.nearPhotosphere(site, MIN_ORBIT_GAP, MAX_ORBIT_GAP, site.random(PLACEMENT_SALT));
        STATION.place(site, orbit);
    }

    static boolean salvaged(SectorEntityToken shipyard) {
        return shipyard.getMemoryWithoutUpdate().getBoolean(SALVAGED_KEY);
    }

    @Override
    public InteractionDialogPlugin dialogFor(AnomalyRun run, SectorEntityToken target) {
        return STATION.holds(target) && run.holds(target) ? new ShipyardDialog() : null;
    }

    @Override
    public String intelText(AnomalyRun run) {
        SectorEntityToken shipyard = STATION.in(run.system());
        if (shipyard == null || salvaged(shipyard)) {
            return null;
        }
        return Translation.gameText(VanillaDefenders.guarded(shipyard) ? "chart.anomaly.abyssal_shipyard.intel.guarded"
                : "chart.anomaly.abyssal_shipyard.intel.open");
    }
}
