package exiledsector.skills.npc;

import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.skills.tags.ThemeTagScope;
import exiledsector.skills.tags.ThemeTags;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

public final class NpcRoles {

    static final String DATA_PATH = "data/config/exiledSector/npc_roles.csv";
    private static final String ROLE_COLUMN = "role";
    private static final String FOCUS_COLUMN = "focus";
    private static final String FIT_COLUMN = "fit";
    private static final String PAYOFFS_COLUMN = "payoffs";
    private static final String COMPLEMENTS_COLUMN = "complements";
    private static final String INTENTS_COLUMN = "intents";
    private static final Logger LOG = Logger.getLogger(NpcRoles.class);
    private static final AtomicReference<List<NpcRole>> ROLES = new AtomicReference<>(List.of());

    private NpcRoles() {
    }

    public static void load() {
        ModCsv.load(ROLE_COLUMN, DATA_PATH, LOG, NpcRoles::register);
    }

    public static void register(JSONArray rows) throws JSONException {
        List<NpcRole> roles = new ArrayList<>();
        ModCsv.forEach(rows, (index, row) -> {
            String roleId = ModCsv.text(row, ROLE_COLUMN);
            if (roleId.isEmpty()) {
                return;
            }
            roles.add(new NpcRole(roleId, parseFocus(roleId, ModCsv.text(row, FOCUS_COLUMN)), parseFit(roleId, ModCsv.text(row, FIT_COLUMN)),
                    CsvRows.entries(ModCsv.text(row, PAYOFFS_COLUMN)), CsvRows.entries(ModCsv.text(row, COMPLEMENTS_COLUMN)),
                    CsvRows.entries(ModCsv.text(row, INTENTS_COLUMN))));
        });
        ROLES.set(List.copyOf(roles));
    }

    public static void clear() {
        ROLES.set(List.of());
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
        for (String entry : CsvRows.entries(focusText)) {
            String[] parts = entry.split(CsvRows.WEIGHT_SEPARATOR);
            String tag = parts[0].trim();
            float weight = parts.length == 2 ? CsvRows.numberOrNaN(parts[1].trim()) : Float.NaN;
            boolean knownTag = ThemeTags.allows(tag, ThemeTagScope.SHIP) || NpcNodeTags.isNpcTag(tag);
            if (!knownTag || Float.isNaN(weight) || weight == 0f || weight < -1f) {
                LOG.warn("Ignoring focus '" + entry.trim() + "' for role " + roleId + " in " + DATA_PATH
                        + ": expected tag:weight with a ship theme tag or an NPC tag from " + NpcNodeTags.VOCABULARY
                        + " and a positive weight, or a weight from -1 to 0 for tags the role avoids");
                continue;
            }
            weightByTag.put(tag, weight);
        }
        return weightByTag;
    }

    static Map<NpcRoleFact, Float> parseFit(String roleId, String fitText) {
        Map<NpcRoleFact, Float> weightByFact = new EnumMap<>(NpcRoleFact.class);
        for (String entry : CsvRows.entries(fitText)) {
            String[] parts = entry.split(CsvRows.WEIGHT_SEPARATOR);
            NpcRoleFact fact = NpcRoleFact.byId(parts[0].trim());
            float weight = parts.length == 2 ? CsvRows.numberOrNaN(parts[1].trim()) : Float.NaN;
            if (fact == null || Float.isNaN(weight)) {
                LOG.warn("Ignoring fit '" + entry.trim() + "' for role " + roleId + " in " + DATA_PATH
                        + ": expected fact:weight with a fact from " + List.of(NpcRoleFact.values()).stream().map(NpcRoleFact::id).toList());
                continue;
            }
            weightByFact.put(fact, weight);
        }
        return weightByFact;
    }
}
