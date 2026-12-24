package exiledsector.charts.content;

import com.fs.starfarer.api.Global;
import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.compat.CompatTarget;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.anomaly.RunFactionDress;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public final class ModdedChartFactions {

    static final String CONFIG_FOLDER = "data/config/exerelinFactionConfig/";
    static final String MOD_FACTIONS_PATH = CONFIG_FOLDER + "mod_factions.csv";
    static final String FACTION_COLUMN = "faction";
    static final String PLAYABLE_KEY = "playableFaction";
    private static final Logger LOG = Logger.getLogger(ModdedChartFactions.class);

    private ModdedChartFactions() {
    }

    public static List<String> detect(Set<String> listedFactions) {
        Set<String> ownFactions = ownFactions();
        try {
            JSONArray rows = Global.getSettings().getMergedSpreadsheetData(FACTION_COLUMN, MOD_FACTIONS_PATH);
            Set<String> found = new TreeSet<>();
            ModCsv.forEach(rows, (index, row) -> {
                String factionId = ModCsv.text(row, FACTION_COLUMN);
                if (!factionId.isEmpty() && !listedFactions.contains(factionId) && !ownFactions.contains(factionId) && isPlayable(factionId)) {
                    found.add(factionId);
                }
            });
            LOG.info(ExiledSector.LOG_PREFIX + "The atlas found " + found.size() + " modded faction(s): " + String.join(", ", found));
            return List.copyOf(found);
        } catch (IOException | JSONException | RuntimeException e) {
            return List.of();
        }
    }

    static Set<String> ownFactions() {
        Set<String> own = new HashSet<>(RunFactionDress.SKIRMISH_FACTION_IDS);
        ChartAnomalies.all().forEach(anomaly -> own.addAll(anomaly.runFactionIds()));
        return own;
    }

    static boolean isPlayable(String factionId) {
        if (!CompatTarget.specExists(() -> Global.getSettings().getFactionSpec(factionId))) {
            return false;
        }
        try {
            return Global.getSettings().getMergedJSON(CONFIG_FOLDER + factionId + ".json").optBoolean(PLAYABLE_KEY, true);
        } catch (IOException | JSONException | RuntimeException e) {
            return false;
        }
    }
}
