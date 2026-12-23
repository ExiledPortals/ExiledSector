package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import exiledsector.skills.tags.RealThemeTags;
import exiledsector.skills.npc.weapon.NpcWeaponProperty;
import exiledsector.skills.npc.weapon.NpcWeaponRule;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NpcBuildaroundsTest {

    private static final String RULE_JOINING = ", joined with + when a weapon must match all of them and grouped as (a|b) when any one will do";

    @BeforeEach
    void loadTags() throws Exception {
        RealThemeTags.load();
    }

    @Test
    void aBuildaroundCarriesItsNodesWithTheirConditionsItsWingsPersonalityWeaponRulesLeanAndTreeFocus() throws Exception {
        assertEquals(List.of(), NpcBuildarounds.register(new JSONArray("[{\"buildaround\": \"pd_carrier\","
                + " \"nodes\": \"defensive_targeting_array; rift_harmonics (integrated); escort_package (if eligible);"
                + " heavy_armor (Destroyer, cruiser); integrated_point_defense_ai\", \"wings\": \"xyphos_wing\", \"personality\": \"reckless\","
                + " \"weapons\": \"point_defense>=0.3; missile<=0.2\", \"lean\": \"disable:4\", \"tree_focus\": \"ballistic:2\"}]")));

        NpcBuildaround pdCarrier = NpcBuildarounds.byId("pd_carrier");

        assertEquals(List.of(NpcRequiredNode.always("defensive_targeting_array"), new NpcRequiredNode("rift_harmonics", Set.of(), true, false),
                new NpcRequiredNode("escort_package", Set.of(), false, true),
                new NpcRequiredNode("heavy_armor", Set.of(HullSize.DESTROYER, HullSize.CRUISER), false, false),
                NpcRequiredNode.always("integrated_point_defense_ai")), pdCarrier.nodes());
        assertEquals(List.of("xyphos_wing"), pdCarrier.wingIds());
        assertEquals(Personalities.RECKLESS, pdCarrier.personalityId());
        assertEquals(List.of(NpcWeaponRule.parse("point_defense>=0.3"), NpcWeaponRule.parse("missile<=0.2")), pdCarrier.weaponRules().rules());
        assertEquals(Map.of("disable", 4f), pdCarrier.weaponLean());
        assertEquals(Map.of("ballistic", 2f), pdCarrier.treeFocus());
    }

    @Test
    void badNodesPersonalitiesAndRulesAreNamedAndBuildaroundsWithoutNodesSkipped() throws Exception {
        List<String> problems = NpcBuildarounds.register(new JSONArray("["
                + "{\"buildaround\": \"typos\", \"nodes\": \"safety_overrides; escort_package (corvette)\", \"personality\": \"brave\","
                + " \"weapons\": \"lasers>=0.5; beam>=2\"},"
                + "{\"buildaround\": \"empty\", \"nodes\": \"\"}]"));

        assertEquals(List.of(
                "typos nodes = 'escort_package (corvette) (needs a node type, optionally followed in brackets by the hull sizes"
                        + " that take it, if eligible when only hulls able to take it need it, and integrated when it must be integrated, such as"
                        + " rift_harmonics (integrated) or escort_package (if eligible))'",
                "typos personality = 'brave (needs one of aggressive, cautious, reckless, steady, timid)'",
                "typos weapons = 'lasers>=0.5 (needs property>=share or property<=share with a share from 0 to 1, property one of "
                        + String.join(", ", NpcWeaponProperty.ids()) + RULE_JOINING + ")'",
                "typos weapons = 'beam>=2 (needs property>=share or property<=share with a share from 0 to 1, property one of "
                        + String.join(", ", NpcWeaponProperty.ids()) + RULE_JOINING + ")'",
                "empty skipped: it names no node type"), problems);
        assertEquals(List.of("safety_overrides"), NpcBuildarounds.byId("typos").nodeTypeIds());
        assertNull(NpcBuildarounds.byId("typos").personalityId());
        assertNull(NpcBuildarounds.byId("empty"));
    }

    @Test
    void conditionsInBracketsAreHullSizesIfEligibleAndIntegrated() {
        assertEquals(new NpcRequiredNode("escort_package", Set.of(HullSize.FRIGATE), true, true),
                NpcRequiredNode.parse("escort_package (frigate,  If  Eligible , integrated)"));
        assertNull(NpcRequiredNode.parse("rift_harmonics (integrated"));
        assertNull(NpcRequiredNode.parse("rift_harmonics (soon)"));
        assertNull(NpcRequiredNode.parse("(integrated)"));
    }
}
