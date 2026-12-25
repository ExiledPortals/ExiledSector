package exiledsector.charts.atlas.territory;

import exiledsector.TestCsv;
import exiledsector.charts.officer.AtlasOfficer;
import exiledsector.charts.officer.OfficerRanks;
import exiledsector.charts.officer.OfficerSeats;
import exiledsector.charts.atlas.AtlasCell;
import exiledsector.charts.atlas.AtlasState;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public final class TestTerritories {

    public static final String RANK_ID = "lieutenant";
    public static final String TRAIT_ID = "steady";
    public static final TerritoryContext NO_CONTEXT = new TerritoryContext(null, null, null, null);

    private TestTerritories() {
    }

    public static AtlasOfficer establish(AtlasState state, AtlasCell centre, String factionId) {
        AtlasTerritoryTransfer.dismissOfficer(state, centre);
        state.release(centre);
        int recordId = state.officers().stream().mapToInt(AtlasOfficer::recordId).max().orElse(0) + 1;
        AtlasOfficer officer = AtlasOfficer.waiting(recordId, factionId, RANK_ID, TRAIT_ID, new AtlasOfficer.OfficerSeeds(recordId, recordId + 1L,
                        recordId + 2L, recordId + 3L), null)
                .seatedAt(RANK_ID, lieutenantSeat(state))
                .takingCommand(centre, AtlasTerritoryPlacer.history(AtlasTerritoryPlacer.ARRIVED_HISTORY, centre));
        state.putOfficer(officer);
        state.claim(centre, centre);
        return officer;
    }

    private static int lieutenantSeat(AtlasState state) {
        int places = OfficerRanks.all().get(0).places();
        for (int seat = 0; seat < places; seat++) {
            AtlasOfficer seated = OfficerSeats.seated(state.officers(), RANK_ID, seat);
            if (seated == null) {
                return seat;
            }
            if (!seated.isActive()) {
                state.removeOfficer(seated.recordId());
                return seat;
            }
        }
        return places;
    }

    public static void excludeFromTerritory(String... factionIds) {
        JSONArray rows = new JSONArray();
        try {
            for (String factionId : factionIds) {
                rows.put(new JSONObject().put(TerritoryExclusions.FACTION_COLUMN, factionId));
            }
        } catch (JSONException unreachable) {
            throw new IllegalStateException(unreachable);
        }
        TestCsv.load(TerritoryExclusions.FACTION_COLUMN, TerritoryExclusions.PATH, rows, TerritoryExclusions::load);
    }
}
