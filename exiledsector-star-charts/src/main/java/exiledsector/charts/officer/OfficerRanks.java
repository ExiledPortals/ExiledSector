package exiledsector.charts.officer;

import exiledsector.ExiledSector;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.officer.reward.StartingItemOdds;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class OfficerRanks {

    static final String PATH = ExiledSector.configPath("atlas_officer_ranks.csv");
    static final String ID_COLUMN = "id";
    static final List<OfficerRank> DEFAULTS = List.of(
            new OfficerRank("lieutenant", 0, 0, 1, 16),
            new OfficerRank("commander", 5, 5, 1, 8),
            new OfficerRank("captain", 10, 10, 2, 4),
            new OfficerRank("commodore", 15, 15, 2, 2),
            new OfficerRank("admiral", 20, 20, 3, 1));
    static final StartingItemOdds LIEUTENANT_STARTING_ODDS = new StartingItemOdds(2f, 70f, 25f, 5f);
    static final Map<String, StartingItemOdds> DEFAULT_STARTING_ODDS = Map.of(
            "lieutenant", LIEUTENANT_STARTING_ODDS,
            "commander", new StartingItemOdds(5.25f, 55f, 30f, 15f),
            "captain", new StartingItemOdds(8.5f, 40f, 35f, 25f),
            "commodore", new StartingItemOdds(11.75f, 25f, 40f, 35f),
            "admiral", new StartingItemOdds(15f, 10f, 45f, 45f));
    private static final Logger LOG = Logger.getLogger(OfficerRanks.class);
    private static final Ranks DEFAULT_RANKS = new Ranks(DEFAULTS, DEFAULT_STARTING_ODDS);
    private static final CsvTable<Ranks> RANKS = new CsvTable<>(PATH, ID_COLUMN, LOG, DEFAULT_RANKS, OfficerRanks::parseTable);

    private record Ranks(List<OfficerRank> ranks, Map<String, StartingItemOdds> startingOdds) {
    }

    private OfficerRanks() {
    }

    public static void load() {
        RANKS.load();
    }

    static List<String> register(JSONArray rows) throws JSONException {
        return RANKS.register(rows);
    }

    private static Ranks parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        List<OfficerRank> loaded = new ArrayList<>();
        Map<String, StartingItemOdds> loadedOdds = new LinkedHashMap<>();
        CsvRows.forEachIdRow(rows, ID_COLUMN, (rankId, row) -> {
            if (loaded.stream().anyMatch(rank -> rank.id().equals(rankId))) {
                csv.skipRow(rankId, "a rank with this id is already listed");
                return;
            }
            loaded.add(new OfficerRank(rankId, csv.integer(row, "boss_size", 0, rankId), csv.integer(row, "fleet_strength", 0, rankId),
                    Math.max(1, csv.integer(row, "actions", 1, rankId)), Math.max(0, csv.integer(row, "places", 0, rankId))));
            loadedOdds.put(rankId, StartingItemOdds.fromRow(row, csv, rankId));
        });
        return loaded.isEmpty() ? DEFAULT_RANKS : new Ranks(List.copyOf(loaded), Map.copyOf(loadedOdds));
    }

    public static List<OfficerRank> all() {
        return RANKS.get().ranks();
    }

    public static OfficerRank lowest() {
        return all().get(0);
    }

    public static OfficerRank rank(String rankId) {
        List<OfficerRank> loadedRanks = all();
        return loadedRanks.get(order(loadedRanks, rankId));
    }

    public static StartingItemOdds startingOdds(String rankId) {
        Map<String, StartingItemOdds> loadedOdds = RANKS.get().startingOdds();
        StartingItemOdds odds = loadedOdds.get(rankId);
        return odds != null ? odds : loadedOdds.getOrDefault(lowest().id(), LIEUTENANT_STARTING_ODDS);
    }

    public static int rewardTier(String rankId) {
        int rankCount = all().size();
        if (rankCount <= 1) {
            return ChartTiers.LOWEST_TIER;
        }
        float rankShare = order(rankId) / (float) (rankCount - 1);
        return ChartTiers.LOWEST_TIER + Math.round(rankShare * (ChartTiers.HIGHEST_DROP_TIER - ChartTiers.LOWEST_TIER));
    }

    public static int order(String rankId) {
        return order(all(), rankId);
    }

    public static int order(List<OfficerRank> rankList, String rankId) {
        for (int index = 0; index < rankList.size(); index++) {
            if (rankList.get(index).id().equals(rankId)) {
                return index;
            }
        }
        return 0;
    }

    public static void useForTests(List<OfficerRank> testRanks) {
        RANKS.set(testRanks.isEmpty() ? DEFAULT_RANKS : new Ranks(List.copyOf(testRanks), DEFAULT_STARTING_ODDS));
    }
}
