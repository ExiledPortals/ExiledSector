package exiledsector.items.anchor;

import exiledsector.items.HullItemRows;
import exiledsector.items.ItemDataChecks;
import exiledsector.items.ItemDataIntegrity.Violation;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.layout.SkillNodeDecoration;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WormholeAnchorDataRulesTest {

    @Test
    void theIntegrityCheckReportsBadExitsVolumesIdsAndUnlocks() throws Exception {
        SkillType wormhole = new SkillType.Builder("wormhole_exit_type", "Wormhole Exit", "", SkillTier.WORMHOLE_EXIT).build();
        SkillType notable = new SkillType.Builder("notable_type", "Notable", "", SkillTier.NOTABLE).build();
        Map<String, SkillNode> tree = Map.of(
                "hegemony_2", node("hegemony_2", wormhole, "hegemony"),
                "pirate_notable", node("pirate_notable", notable, "pirate"),
                "luddic_2", node("luddic_2", wormhole, "luddic"),
                "stargazer_wormhole_1", node("stargazer_wormhole_1", wormhole, "stargazer"));
        JSONArray rows = new JSONArray()
                .put(AnchorRows.row("good", "hegemony", "hegemony_2"))
                .put(AnchorRows.row("good", "kesteven", "missing_exit"))
                .put(AnchorRows.row("second_hegemony", "hegemony", "hegemony_2"))
                .put(AnchorRows.row("wrong_volume", "tritachyon", "luddic_2"))
                .put(AnchorRows.row("not_a_wormhole", "pirate", "pirate_notable"))
                .put(AnchorRows.row("core_anchor", "core", ""))
                .put(AnchorRows.row("taken", "luddic", "luddic_2"))
                .put(AnchorRows.row("odd_unlock", "abyss", "luddic_2").put("unlock", "made_up"))
                .put(AnchorRows.row("chart_unlock", "stargazer", "stargazer_wormhole_1").put("unlock", "cleared_chart_tier_3")
                        .put("color", "orange"))
                .put(new JSONObject().put("volume", "enigma"));

        List<String> messages = WormholeAnchorDataRules.checkWormholeAnchors(rows, tree, Set.of("taken")).stream()
                .map(violation -> "line " + violation.line() + ": " + violation.message()).toList();

        assertEquals(List.of(
                "line 3: id good is already used on line 2",
                "line 3: good exits at missing_exit, which is not in the skill tree",
                "line 4: second_hegemony leads to hegemony, which already has an anchor on line 2",
                "line 5: wrong_volume exits at luddic_2, which is in luddic rather than tritachyon",
                "line 6: not_a_wormhole exits at pirate_notable, which is a NOTABLE node rather than a wormhole exit",
                "line 7: core_anchor has volume \"core\"; expected a tree volume other than core",
                "line 7: core_anchor has no exit node",
                "line 8: id taken is already used by a subroutine, hull item or star chart",
                "line 9: odd_unlock exits at luddic_2, which is in luddic rather than abyss",
                "line 9: odd_unlock has the unknown unlock \"made_up\"; use an item unlock id, cleared_chart_tier_N or leave it blank",
                "line 10: chart_unlock has the color \"orange\"; expected #RRGGBB or blank",
                "line 11: the row has no id"), messages);
    }

    @Test
    void aModifierMayNotRollOnAnchors() throws Exception {
        JSONArray modifiers = new JSONArray().put(HullItemRows.modifierRow("HULL_MULT", "prefix", "wormhole_anchor", "HULL_MULT:1:2", "Sturdy"));

        List<String> messages = ItemDataChecks.check(modifiers, new JSONArray(), new JSONArray(), new JSONArray()).stream()
                .map(Violation::message).toList();

        assertTrue(messages.contains("HULL_MULT rolls on wormhole_anchor, but wormhole anchors do not roll modifiers"), messages.toString());
    }

    private static SkillNode node(String id, SkillType type, String volume) {
        return new SkillNode(id, type, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of(volume));
    }
}
