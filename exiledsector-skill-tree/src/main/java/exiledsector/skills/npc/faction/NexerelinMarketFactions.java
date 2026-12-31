package exiledsector.skills.npc.faction;

import com.fs.starfarer.api.Global;
import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

public final class NexerelinMarketFactions {

    public static final String FACTION_LIST_PATH = "data/config/exerelinFactionConfig/mod_factions.csv";
    public static final String FACTION_COLUMN = "faction";
    private static final String CONFIG_FOLDER = "data/config/exerelinFactionConfig/";
    private static final String PLAYABLE_KEY = "playableFaction";
    private static final Logger LOG = Logger.getLogger(NexerelinMarketFactions.class);
    private static volatile Set<String> marketFactionIds = Set.of();

    private NexerelinMarketFactions() {
    }

    public static void load() {
        Set<String> loadedIds = new HashSet<>();
        try {
            JSONArray listedFactions = Global.getSettings().getMergedSpreadsheetData(FACTION_COLUMN, FACTION_LIST_PATH);
            ModCsv.forEach(listedFactions, (rowIndex, row) -> {
                String factionId = ModCsv.text(row, FACTION_COLUMN);
                if (!factionId.isEmpty() && isPlayable(configOf(factionId))) {
                    loadedIds.add(factionId);
                }
            });
        } catch (IOException | JSONException | RuntimeException e) {
            LOG.warn(ExiledSector.LOG_PREFIX + "Could not read " + FACTION_LIST_PATH + ", so only factions marked in " + NpcFactionTech.DATA_PATH
                    + " roll elite plans by tech", e);
        }
        marketFactionIds = Set.copyOf(loadedIds);
    }

    private static JSONObject configOf(String factionId) {
        try {
            return Global.getSettings().getMergedJSON(configPath(factionId));
        } catch (IOException | JSONException | RuntimeException e) {
            return null;
        }
    }

    public static String configPath(String factionId) {
        return CONFIG_FOLDER + factionId + ".json";
    }

    public static boolean isPlayable(JSONObject nexerelinConfig) {
        return nexerelinConfig == null || nexerelinConfig.optBoolean(PLAYABLE_KEY, true);
    }

    public static boolean contains(String factionId) {
        return factionId != null && marketFactionIds.contains(factionId);
    }
}
