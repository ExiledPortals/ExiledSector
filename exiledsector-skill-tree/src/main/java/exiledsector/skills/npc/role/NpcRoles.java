package exiledsector.skills.npc.role;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvRows.WeightedEntry;
import exiledsector.data.CsvTable;
import exiledsector.data.EnumKeys;
import exiledsector.skills.npc.scoring.NpcFocus;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.ship.NpcRoleFact;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class NpcRoles {

    public static final String DATA_PATH = ExiledSector.configPath("npc_roles.csv");
    private static final String ROLE_COLUMN = "role";
    private static final String FOCUS_COLUMN = "focus";
    private static final String FIT_COLUMN = "fit";
    private static final String PAYOFFS_COLUMN = "payoffs";
    private static final String COMPLEMENTS_COLUMN = "complements";
    private static final String INTENTS_COLUMN = "intents";
    private static final String JOB_COLUMN = "job";
    private static final String CRITICAL_STRIKE_PAYOFFS_COLUMN = "critical_strike_payoffs";
    private static final Logger LOG = Logger.getLogger(NpcRoles.class);
    private static final CsvTable<List<NpcRole>> ROLES = new CsvTable<>(DATA_PATH, ROLE_COLUMN, LOG, List.of(), (csv, rows) -> parseTable(rows));

    private NpcRoles() {
    }

    public static void load() {
        ROLES.load();
    }

    private static List<NpcRole> parseTable(JSONArray rows) throws JSONException {
        List<NpcRole> roles = new ArrayList<>();
        CsvRows.forEachIdRow(rows, ROLE_COLUMN, (roleId, row) ->
                roles.add(new NpcRole(roleId, parseFocus(roleId, ModCsv.text(row, FOCUS_COLUMN)), parseFit(roleId, ModCsv.text(row, FIT_COLUMN)),
                        CsvRows.entries(ModCsv.text(row, PAYOFFS_COLUMN)), CsvRows.entries(ModCsv.text(row, COMPLEMENTS_COLUMN)),
                        CsvRows.entries(ModCsv.text(row, INTENTS_COLUMN)), jobOf(ModCsv.text(row, JOB_COLUMN)),
                        ModCsv.isTrue(row, CRITICAL_STRIKE_PAYOFFS_COLUMN))));
        return List.copyOf(roles);
    }

    private static String jobOf(String jobText) {
        return jobText == null || jobText.isBlank() ? null : jobText.trim();
    }

    public static List<NpcRole> all() {
        return ROLES.get();
    }

    public static NpcRole byId(String roleId) {
        for (NpcRole role : ROLES.get()) {
            if (role.id().equals(roleId)) {
                return role;
            }
        }
        return null;
    }

    public static List<String> rolesForIntent(String intent) {
        List<String> roleIds = new ArrayList<>();
        for (NpcRole role : ROLES.get()) {
            if (role.officerIntents().contains(intent)) {
                roleIds.add(role.id());
            }
        }
        return roleIds;
    }

    static Map<String, Float> parseFocus(String roleId, String focusText) {
        Map<String, Float> weightByTag = new LinkedHashMap<>();
        for (WeightedEntry entry : CsvRows.weightedEntries(focusText, Float.NaN)) {
            float weight = entry.weight();
            if (!NpcFocus.isFocusTag(entry.key()) || Float.isNaN(weight) || weight == 0f || weight < -1f) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Ignoring focus '" + entry.text() + "' for role " + roleId + " in " + DATA_PATH
                        + ": expected tag:weight with a ship theme tag or an NPC tag from " + NpcNodeTags.VOCABULARY
                        + " and a positive weight, or a weight from -1 to 0 for tags the role avoids");
                continue;
            }
            weightByTag.put(entry.key(), weight);
        }
        return weightByTag;
    }

    static Map<NpcRoleFact, Float> parseFit(String roleId, String fitText) {
        Map<NpcRoleFact, Float> weightByFact = new EnumMap<>(NpcRoleFact.class);
        for (WeightedEntry entry : CsvRows.weightedEntries(fitText, Float.NaN)) {
            NpcRoleFact fact = NpcRoleFact.byId(entry.key());
            if (fact == null || Float.isNaN(entry.weight())) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Ignoring fit '" + entry.text() + "' for role " + roleId + " in " + DATA_PATH
                        + ": expected fact:weight with a fact from " + EnumKeys.keys(NpcRoleFact.class));
                continue;
            }
            weightByFact.put(fact, entry.weight());
        }
        return weightByFact;
    }
}
