package exiledsector.charts.phasing;

import exiledsector.ExiledSector;
import exiledsector.TestCsv;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.officer.OfficerRanks;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DisplacementTheoremTest {

    private static final int ROLLS = 2000;

    private static int drops(String rankId, int tier) {
        Random random = new Random(7L);
        int dropped = 0;
        for (int roll = 0; roll < ROLLS; roll++) {
            if (DisplacementTheorem.drops(rankId, tier, random)) {
                dropped++;
            }
        }
        return dropped;
    }

    private static JSONObject rank(String rankId) throws JSONException {
        return new JSONObject().put("id", rankId).put("boss_size", "0").put("fleet_strength", "0").put("actions", "1").put("places", "1");
    }

    @Test
    void onlyTheTopRankCounts() throws Exception {
        assertTrue(DisplacementTheorem.isTopRank("admiral"));
        assertFalse(DisplacementTheorem.isTopRank("commodore"));
        assertFalse(DisplacementTheorem.isTopRank(null));
        JSONArray ranks = new JSONArray().put(rank("ensign")).put(rank("grand_admiral"));
        TestCsv.load("id", ExiledSector.configPath("atlas_officer_ranks.csv"), ranks, OfficerRanks::load);
        assertTrue(DisplacementTheorem.isTopRank("grand_admiral"));
        assertFalse(DisplacementTheorem.isTopRank("admiral"));
    }

    @Test
    void admiralsDropItFromTheHighestDropTierUpAtItsDropChance() {
        float highest = drops("admiral", ChartTiers.HIGHEST_DROP_TIER) / (float) ROLLS;
        float corrupted = drops("admiral", ChartTiers.HIGHEST_TIER) / (float) ROLLS;
        assertEquals(DisplacementTheorem.DROP_CHANCE, highest, 0.05f);
        assertEquals(DisplacementTheorem.DROP_CHANCE, corrupted, 0.05f);
    }

    @Test
    void lowerTiersAndLowerRanksNeverDropIt() {
        assertEquals(0, drops("admiral", ChartTiers.HIGHEST_DROP_TIER - 1));
        assertEquals(0, drops("commodore", ChartTiers.HIGHEST_TIER));
    }
}
