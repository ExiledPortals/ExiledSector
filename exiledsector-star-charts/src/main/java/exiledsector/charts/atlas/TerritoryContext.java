package exiledsector.charts.atlas;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.util.Misc;
import exiledsector.charts.officer.AtlasOfficer;
import exiledsector.charts.officer.OfficerFleets;
import exiledsector.charts.officer.OfficerRolls;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;

import java.util.Set;

public record TerritoryContext(String excludedFactionId, AtlasCell openRunCell, Set<Integer> openRunOfficerIds, OfficerRolls rolls) {

    public static final TerritoryContext NONE = new TerritoryContext(null, null, Set.of(), OfficerRolls.NONE);

    public TerritoryContext {
        openRunOfficerIds = openRunOfficerIds == null ? Set.of() : Set.copyOf(openRunOfficerIds);
        rolls = rolls == null ? OfficerRolls.NONE : rolls;
    }

    public static TerritoryContext current() {
        return new TerritoryContext(commissionFactionId(), openRunCellOrNull(), openRunOfficerIdsOrNone(), OfficerRolls.forSector(Global.getSector()));
    }

    public TerritoryContext withoutOpenRun() {
        return new TerritoryContext(excludedFactionId, null, Set.of(), rolls);
    }

    public TerritoryContext withOpenRun(AtlasCell cell, Set<Integer> officerRecordIds) {
        return new TerritoryContext(excludedFactionId, cell, officerRecordIds, rolls);
    }

    public boolean takesPartInOpenRun(AtlasState state, AtlasOfficer officer) {
        if (openRunOfficerIds.contains(officer.recordId())) {
            return true;
        }
        return openRunCell != null && officer.isActive()
                && (officer.commandCentre().equals(openRunCell) || officer.commandCentre().equals(state.commandCentreOf(openRunCell)));
    }

    private static String commissionFactionId() {
        try {
            return Misc.getCommissionFactionId();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Set<Integer> openRunOfficerIdsOrNone() {
        try {
            ChartRun run = ChartRuns.currentOrNull();
            return run == null ? Set.of() : OfficerFleets.fightingRecordIdsOf(run.atlasNode());
        } catch (RuntimeException e) {
            return Set.of();
        }
    }

    private static AtlasCell openRunCellOrNull() {
        try {
            return AtlasAnomalies.openRunCell();
        } catch (RuntimeException e) {
            return null;
        }
    }
}
