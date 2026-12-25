package exiledsector.charts.atlas.territory;

import exiledsector.charts.atlas.AtlasCell;
import exiledsector.charts.atlas.AtlasGenerator;
import exiledsector.charts.atlas.AtlasState;

final class TerritorylessClaimRepair {

    private TerritorylessClaimRepair() {
    }

    static void repair(AtlasGenerator generator, AtlasState state) {
        for (AtlasCell cell : state.claims().keySet()) {
            if (state.isClaimed(cell) && generator.isTerritoryless(cell)) {
                AtlasTerritoryTransfer.vacate(generator, state, cell);
            }
        }
    }
}
