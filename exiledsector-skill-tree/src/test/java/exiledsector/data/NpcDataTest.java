package exiledsector.data;

import exiledsector.skills.SkillTree;
import exiledsector.skills.npc.build.NpcCohesionData;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcDataTest {
    private static final Set<String> OFFICER_INTENTS = Set.of("expand", "push", "challenge", "defend", "hold");

    @BeforeAll
    static void loadTreeAndCohesionTables() throws Exception {
        RealSkillData.load();
        NpcCohesionData.load();
    }

    private static long entryCount(String listText) {
        return CsvRows.entries(listText).size();
    }

    /*
     * @sps npc-data.role-references
     * @what Check loaded NPC roles against CSV row and entry counts, nonempty fits, known payoff types, complement roles and permitted officer intents.
     * @params none
     * @pre The class fixture has loaded the skill tree and NPC cohesion tables.
     * @sideEffects Reads the shipped role CSV and the loaded role and skill registries.
     * @throws Exception - The role table cannot be read or decoded.
     * @throws AssertionError - One or more accumulated role checks failed.
     */
    @Test
    void everyRoleParsesFullyAndNamesRealPayoffsComplementsAndIntents() throws Exception {
        JSONArray rows = NpcCohesionData.rows(NpcRoles.DATA_PATH);
        List<String> violations = new ArrayList<>();
        if (rows.length() != NpcRoles.all().size()) {
            violations.add(rows.length() + " role rows load as " + NpcRoles.all().size() + " roles");
        }
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            String roleId = row.optString("role", "");
            NpcRole role = NpcRoles.byId(roleId);
            if (role == null) {
                violations.add(roleId + ": doesn't load");
                continue;
            }
            if (role.focus().size() != entryCount(row.optString("focus", ""))) {
                violations.add(roleId + ": invalid focus");
            }
            if (role.fit().size() != entryCount(row.optString("fit", "")) || role.fit().isEmpty()) {
                violations.add(roleId + ": invalid or empty fit");
            }
            role.payoffTypeIds().stream().filter(typeId -> SkillTree.getType(typeId) == null).forEach(typeId -> violations.add(roleId + ": payoff " + typeId));
            role.complementRoleIds().stream().filter(complement -> NpcRoles.byId(complement) == null)
                    .forEach(complement -> violations.add(roleId + ": complement " + complement));
            role.officerIntents().stream().filter(intent -> !OFFICER_INTENTS.contains(intent)).forEach(intent -> violations.add(roleId + ": intent " + intent));
        }
        assertEquals(List.of(), violations);
    }
}
