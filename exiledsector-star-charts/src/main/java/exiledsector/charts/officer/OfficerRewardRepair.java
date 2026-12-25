package exiledsector.charts.officer;

import exiledsector.Seeds;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.atlas.territory.TerritoryContext;

import java.util.Random;

public final class OfficerRewardRepair {

    private static final long REFILL_SALT = 0x4f52455246494cL;

    private OfficerRewardRepair() {
    }

    public static boolean repair(AtlasState state, TerritoryContext context) {
        boolean changed = false;
        for (AtlasOfficer officer : state.officers()) {
            if (officer.carried().isEmpty()) {
                Random random = Seeds.derived(state.seed(), refillSalt(state, officer));
                AtlasOfficer dealt = OfficerStartingItems.dealt(officer, context.rolls().startingItems(), random);
                state.putOfficer(dealt);
                changed |= dealt != officer;
            }
        }
        return changed;
    }

    static long refillSalt(AtlasState state, AtlasOfficer officer) {
        return (REFILL_SALT ^ officer.recordId()) + state.officerTurn() * Seeds.GOLDEN_GAMMA + ((long) officer.defeats() << 32);
    }
}
