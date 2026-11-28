package exiledsector.charts.officer;

import exiledsector.charts.ChartTables;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.officer.reward.StartingItemOdds;
import exiledsector.i18n.Translation;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OfficerRanksTest {

    @AfterEach
    void restoreDefaults() {
        OfficerRanks.useForTests(List.of());
    }

    private static JSONObject row(String rankId, int places) throws JSONException {
        return new JSONObject().put("id", rankId).put("boss_size", "10").put("fleet_strength", "5").put("actions", "1")
                .put("places", Integer.toString(places));
    }

    @Test
    void theShippedRankTableLoadsCleanlyAndMatchesTheDefaults() throws Exception {
        assertEquals(List.of(), OfficerRanks.register(ChartTables.csvRows(OfficerRanks.PATH)));
        assertEquals(OfficerRanks.DEFAULTS, OfficerRanks.all());
        for (OfficerRank rank : OfficerRanks.DEFAULTS) {
            assertEquals(OfficerRanks.DEFAULT_STARTING_ODDS.get(rank.id()), OfficerRanks.startingOdds(rank.id()), rank.id());
        }
    }

    @Test
    void theRewardTierRunsFromTheLowestForLieutenantsToTheHighestForAdmirals() {
        assertEquals(ChartTiers.LOWEST_TIER, OfficerRanks.rewardTier("lieutenant"));
        assertEquals(ChartTiers.HIGHEST_DROP_TIER, OfficerRanks.rewardTier("admiral"));
        int previousTier = 0;
        for (OfficerRank rank : OfficerRanks.all()) {
            int tier = OfficerRanks.rewardTier(rank.id());
            assertTrue(tier > previousTier, rank.id());
            previousTier = tier;
        }
    }

    @Test
    void startingOddsRiseFromLieutenantToAdmiralAndAnUnknownRankUsesTheLowest() {
        assertEquals(new StartingItemOdds(2f, 70f, 25f, 5f), OfficerRanks.startingOdds("lieutenant"));
        assertEquals(new StartingItemOdds(15f, 10f, 45f, 45f), OfficerRanks.startingOdds("admiral"));
        assertEquals(OfficerRanks.startingOdds("lieutenant"), OfficerRanks.startingOdds("grand_marshal"));
    }

    @Test
    void everyRankHasATranslatedName() {
        for (OfficerRank rank : OfficerRanks.DEFAULTS) {
            assertEquals(Translation.text("chart.officer.rank." + rank.id()), rank.displayName());
        }
    }

    @Test
    void aRepeatedRankIsSkippedAndReported() throws Exception {
        JSONArray rows = new JSONArray().put(row("ensign", 4)).put(row("ensign", 9)).put(row("marshal", 1));

        List<String> problems = OfficerRanks.register(rows);

        assertFalse(problems.isEmpty());
        assertEquals(List.of("ensign", "marshal"), OfficerRanks.all().stream().map(OfficerRank::id).toList());
        assertEquals(4, OfficerRanks.rank("ensign").places());
    }

    @Test
    void ranksAreOrderedLowestFirstAndAnUnknownRankFallsBackToTheLowest() {
        assertEquals("lieutenant", OfficerRanks.lowest().id());
        assertEquals(4, OfficerRanks.order("admiral"));
        assertEquals(0, OfficerRanks.order("grand_marshal"));
        assertEquals(OfficerRanks.lowest(), OfficerRanks.rank("grand_marshal"));
    }

    @Test
    void anyRankListCanBeOrderedTheSameWay() {
        List<OfficerRank> ranks = List.of(new OfficerRank("ensign", 0, 0, 1, 2), new OfficerRank("marshal", 0, 0, 1, 1));

        assertEquals(1, OfficerRanks.order(ranks, "marshal"));
        assertEquals(0, OfficerRanks.order(ranks, "ensign"));
        assertEquals(0, OfficerRanks.order(ranks, "admiral"));
    }
}
