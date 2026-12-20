package exiledsector.items.lpc;

import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class UnlockedLpcEligibility {

    public static final String EXCLUSIONS_PATH = ExiledSector.configPath("unlocked_lpc_exclusions.csv");
    public static final String WING_COLUMN = "wing";
    static final List<String> NEVER_WRAPPED_TAGS = List.of(Tags.WING_NO_DROP, Tags.WING_NO_SELL, Tags.SWARM_FIGHTER);
    private static final Logger LOG = Logger.getLogger(UnlockedLpcEligibility.class);
    private static final CsvTable<Set<String>> EXCLUDED_WING_IDS =
            new CsvTable<>(EXCLUSIONS_PATH, WING_COLUMN, LOG, Set.of(), (csv, rows) -> parseIds(rows));

    private UnlockedLpcEligibility() {
    }

    public static void load() {
        EXCLUDED_WING_IDS.load();
    }

    public static void register(JSONArray rows) throws JSONException {
        EXCLUDED_WING_IDS.register(rows);
    }

    private static Set<String> parseIds(JSONArray rows) throws JSONException {
        Set<String> wingIds = new HashSet<>();
        CsvRows.forEachIdRow(rows, WING_COLUMN, (wingId, row) -> wingIds.add(wingId));
        return Set.copyOf(wingIds);
    }

    public static boolean excluded(String wingId) {
        return wingId != null && EXCLUDED_WING_IDS.get().contains(wingId);
    }

    public static boolean canWrap(FighterWingSpecAPI spec) {
        if (spec == null || spec.getId() == null || UnlockedLpcSpecs.isUnlockedLpcId(spec.getId()) || excluded(spec.getId())) {
            return false;
        }
        for (String tag : NEVER_WRAPPED_TAGS) {
            if (spec.hasTag(tag)) {
                return false;
            }
        }
        return true;
    }
}
