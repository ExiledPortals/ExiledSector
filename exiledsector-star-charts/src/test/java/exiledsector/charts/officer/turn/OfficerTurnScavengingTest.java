package exiledsector.charts.officer.turn;

import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.officer.ScavengeRoll;
import exiledsector.charts.officer.reward.CarriedItem;
import exiledsector.charts.officer.reward.RewardKind;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static exiledsector.charts.officer.turn.TurnBoard.SEED;
import static exiledsector.charts.officer.turn.TurnBoard.crowdedBoard;
import static exiledsector.charts.officer.turn.TurnBoard.scavengingSetup;
import static exiledsector.charts.officer.turn.TurnBoard.take;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OfficerTurnScavengingTest {
    private static final CarriedItem LOOT = CarriedItem.of(RewardKind.ENGRAM, "engram_a");
    private static final ScavengeRoll LOOT_ROLL = (officer, random) -> LOOT;

    private static TurnRules rules(int fewest, int most, Map<String, IntentWeights> weights) {
        return new TurnRules(4, 6f, 50f, 6.25f, 10f, 1, 3, 2, 0, 50, 6, fewest, most, weights);
    }

    private static TurnResult scavengingTurn(AtlasState state, TurnRules rules, ScavengeRoll roll) {
        return take(state, TurnCause.forced(), scavengingSetup(rules, null, Set.of(), roll));
    }

    @Test
    void noScavengerHasADeclaredIntentOrIsTargeted() {
        AtlasState state = crowdedBoard(SEED);
        int scavenges = 0;
        for (int turn = 0; turn < 20; turn++) {
            TurnResult result = scavengingTurn(state, OfficerTurnTables.DEFAULTS, LOOT_ROLL);
            List<Intent> declared = OfficerTurn.decodeIntents(state.declaredIntents());
            for (int recordId : result.scavengerRecordIds()) {
                assertTrue(declared.stream().noneMatch(intent -> intent.officerRecordId() == recordId
                        || intent.kind().isConflict() && intent.targetRecordId() == recordId));
                scavenges++;
            }
        }
        assertTrue(scavenges > 0);
    }
}
