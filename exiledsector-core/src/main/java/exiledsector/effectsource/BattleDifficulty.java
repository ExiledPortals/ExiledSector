package exiledsector.effectsource;

import com.fs.starfarer.api.impl.campaign.FleetEncounterContext;
import exiledsector.CurrentDialog;

final class BattleDifficulty {

    private BattleDifficulty() {
    }

    static float current() {
        FleetEncounterContext encounterContext = CurrentDialog.encounterContextOrNull();
        if (encounterContext != null && encounterContext.isComputedDifficulty()) {
            return encounterContext.getDifficulty();
        }
        return 1f;
    }
}
