package exiledsector.charts.atlas;

import exiledsector.charts.officer.AtlasOfficer;
import exiledsector.charts.officer.FlagshipCatalogue;
import exiledsector.charts.officer.OfficerBoardGenerator;
import exiledsector.charts.officer.OfficerRank;
import exiledsector.charts.officer.OfficerRolls;
import exiledsector.charts.officer.ScavengeRoll;
import exiledsector.charts.officer.StartingItemRoll;
import exiledsector.charts.officer.TrophyRefit;
import exiledsector.charts.officer.reward.CarriedItem;
import exiledsector.charts.officer.reward.RewardKind;
import exiledsector.charts.officer.turn.OfficerBoons;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OfficerRewardRepairTest {

    private static final List<OfficerRank> RANKS = List.of(
            new OfficerRank("lieutenant", 10, 0, 1, 2),
            new OfficerRank("admiral", 60, 50, 3, 1));
    private static final CarriedItem KERNELS = new CarriedItem(RewardKind.CRAFTING_ITEM, "kernel", null, 2);
    private static final CarriedItem WARDS = new CarriedItem(RewardKind.CRAFTING_ITEM, "ward", null, 1);
    private static final TerritoryContext CONTEXT = new TerritoryContext(null, null, Set.of(),
            new OfficerRolls(FlagshipCatalogue.NONE, (officer, random) -> WARDS, ScavengeRoll.NONE, OfficerBoons.NONE, TrophyRefit.NONE));
    private static final TerritoryContext ROLLING_CONTEXT = new TerritoryContext(null, null, Set.of(),
            new OfficerRolls(FlagshipCatalogue.NONE, (officer, random) -> new CarriedItem(RewardKind.CRAFTING_ITEM, Long.toString(random.nextLong()), null, 1),
                    ScavengeRoll.NONE, OfficerBoons.NONE, TrophyRefit.NONE));

    private static List<AtlasOfficer> board(AtlasState state) {
        OfficerBoardGenerator.generate(TestBorders.SEED, RANKS, Map.of("hegemony", 1f), FlagshipCatalogue.NONE, StartingItemRoll.NONE)
                .forEach(state::putOfficer);
        return state.officers();
    }

    @Test
    void onlyOfficersCarryingNothingAreDealtAReward() {
        AtlasState state = new AtlasState(TestBorders.SEED);
        List<AtlasOfficer> officers = board(state);
        int emptyId = officers.get(0).recordId();
        int carryingId = officers.get(1).recordId();
        state.putOfficer(state.officer(carryingId).withCarried(List.of(KERNELS)));

        assertTrue(OfficerRewardRepair.repair(state, CONTEXT));

        assertEquals(List.of(WARDS), state.officer(emptyId).carried());
        assertEquals(List.of(KERNELS), state.officer(carryingId).carried());
        assertFalse(OfficerRewardRepair.repair(state, CONTEXT));
    }

    @Test
    void anOfficerRefilledAgainAfterAnotherDefeatIsDealtAFreshRoll() {
        AtlasState state = new AtlasState(TestBorders.SEED);
        int officerId = board(state).get(0).recordId();

        String firstRefill = refilledItemId(state, officerId);
        state.putOfficer(state.officer(officerId).withCarried(List.of()).withDefeats(state.officer(officerId).defeats() + 1));
        state.advanceOfficerTurn();
        String secondRefill = refilledItemId(state, officerId);

        assertNotEquals(firstRefill, secondRefill);
    }

    @Test
    void theSameRefillRollsTheSameItem() {
        AtlasState first = new AtlasState(TestBorders.SEED);
        AtlasState second = new AtlasState(TestBorders.SEED);
        int officerId = board(first).get(0).recordId();
        board(second);

        assertEquals(refilledItemId(first, officerId), refilledItemId(second, officerId));
    }

    private static String refilledItemId(AtlasState state, int officerId) {
        OfficerRewardRepair.repair(state, ROLLING_CONTEXT);
        return state.officer(officerId).carried().get(0).id();
    }
}
