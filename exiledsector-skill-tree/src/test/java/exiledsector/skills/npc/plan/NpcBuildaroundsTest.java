package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.skills.npc.faction.NpcTechLevel;
import exiledsector.skills.npc.officer.NpcOfficerSkills;
import exiledsector.skills.npc.plan.NpcRequiredNode.Conditions;
import exiledsector.skills.npc.plan.NpcRequiredNode.Taking;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.ship.NpcRoleFact;
import exiledsector.skills.tags.RealThemeTags;
import exiledsector.skills.npc.weapon.NpcWeaponProperty;
import exiledsector.skills.npc.weapon.NpcWeaponRule;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcBuildaroundsTest {

    private static final String RULE_JOINING = " or over_ followed by a base range, such as over_700, joined with + when a weapon must match all of them"
            + " and grouped as (a|b) when any one will do";

    @BeforeEach
    void loadTags() throws Exception {
        RealThemeTags.load();
    }

    private static Conditions conditions(Set<HullSize> hullSizes, boolean integrated, boolean ifEligible) {
        Conditions none = NpcRequiredNode.always("any").conditions();
        return new Conditions(hullSizes, integrated, ifEligible, none.arcTarget(), none.chance(), false, null, null);
    }

    private static NpcRequiredNode node(String typeId, Set<HullSize> hullSizes, boolean integrated, boolean ifEligible) {
        return new NpcRequiredNode(typeId, List.of(), conditions(hullSizes, integrated, ifEligible));
    }

    @Test
    void contradictingOrBrokenConditionsAreRefusedInsteadOfReadHalfway() {
        assertNull(NpcRequiredNode.parse("nav_relay (if beam_third, if ballistic_half)"));
        assertNull(NpcRequiredNode.parse("nav_relay (if shield_hull, if phase_hull)"));
        assertNull(NpcRequiredNode.parse("nav_relay (optional) (integrated)"));
        assertNull(NpcRequiredNode.parse("shield_arc (optional, arc 300)"));
        assertEquals(Taking.CONDITIONAL, NpcRequiredNode.parse("nav_relay (if beam_third, if shield_hull)").taking());
    }

    @Test
    void aBuildaroundCarriesItsNodesWithTheirConditionsItsWingsPersonalityWeaponRulesLeanAndTreeFocus() throws Exception {
        assertEquals(List.of(), NpcBuildarounds.register(new JSONArray("[{\"buildaround\": \"pd_carrier\","
                + " \"nodes\": \"defensive_targeting_array; rift_harmonics (integrated); escort_package (if eligible);"
                + " heavy_armor (Destroyer, cruiser); integrated_point_defense_ai\", \"wings\": \"xyphos_wing\", \"personality\": \"reckless\","
                + " \"weapons\": \"point_defense>=0.3; missile<=0.2\", \"lean\": \"disable:4\", \"tree_focus\": \"ballistic:2\"}]")));

        NpcBuildaround pdCarrier = NpcBuildarounds.byId("pd_carrier");

        assertEquals(List.of(NpcRequiredNode.always("defensive_targeting_array"), node("rift_harmonics", Set.of(), true, false),
                node("escort_package", Set.of(), false, true),
                node("heavy_armor", Set.of(HullSize.DESTROYER, HullSize.CRUISER), false, false),
                NpcRequiredNode.always("integrated_point_defense_ai")), pdCarrier.nodes());
        assertEquals(List.of("xyphos_wing"), pdCarrier.wings().wingIds());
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
                        + " that take it, if eligible when only hulls able to take it need it, integrated when it must be integrated, if shield_hull,"
                        + " if armour_hull or if phase_hull when only hulls with that main defence take it, if and a ship fact when only ships holding it take it,"
                        + " arc and a number of degrees when it is taken as often as it takes to bring the shield arc up to that, chance and a share from 0 to 1"
                        + " when only that share of ships take it, and optional when it is taken only once every other node is held, such as"
                        + " rift_harmonics (integrated), escort_package (if eligible), shield_arc (arc 300), nav_relay (chance 0.5) or"
                        + " restriction_breeds_creativity (optional), with node types joined by | when any one of them will do;"
                        + " a node takes one ship fact and one main defence, and optional doesn't go with arc)'",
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
    void nodeTypesJoinedByABarAreAlternativesSharingTheirConditions() {
        NpcRequiredNode targeting = NpcRequiredNode.parse("integrated_targeting_unit | dedicated_targeting_core|integrated_targeting_unit (capital)");

        assertEquals(new NpcRequiredNode("integrated_targeting_unit", List.of("dedicated_targeting_core"),
                conditions(Set.of(HullSize.CAPITAL_SHIP), false, false)), targeting);
        assertEquals(List.of("integrated_targeting_unit", "dedicated_targeting_core"), targeting.typeIds());
        assertEquals(node("dedicated_targeting_core", Set.of(HullSize.CAPITAL_SHIP), false, false),
                targeting.resolvedTo("dedicated_targeting_core"));
        assertNull(NpcRequiredNode.parse("heavy_armor|"));
        assertNull(NpcRequiredNode.parse("|heavy_armor (capital)"));
    }

    @Test
    void hullsLimitABuildaroundToThoseHullSizesAndRootSetsTheTreeItStartsFrom() throws Exception {
        List<String> problems = NpcBuildarounds.register(new JSONArray("["
                + "{\"buildaround\": \"bulwark\", \"nodes\": \"heavy_armor\", \"hulls\": \"capital; cruiser\", \"root\": \"midline\"},"
                + "{\"buildaround\": \"odd\", \"nodes\": \"heavy_armor\", \"hulls\": \"titan\", \"root\": \"hi_tech\"}]"));

        assertEquals(List.of("odd hulls = 'titan (needs one of frigate, destroyer, cruiser, capital)'",
                "odd root = 'hi_tech (needs one of low_tech, midline, high_tech)'"), problems);
        assertEquals(Set.of(HullSize.CRUISER, HullSize.CAPITAL_SHIP), NpcBuildarounds.byId("bulwark").hullSizes());
        assertEquals(NpcTechLevel.MIDLINE, NpcBuildarounds.byId("bulwark").root());
        assertEquals(List.of(true, false), List.of(NpcBuildarounds.byId("bulwark").takesHullSize(HullSize.CAPITAL_SHIP),
                NpcBuildarounds.byId("bulwark").takesHullSize(HullSize.DESTROYER)));
        assertEquals(Set.of(), NpcBuildarounds.byId("odd").hullSizes());
        assertNull(NpcBuildarounds.byId("odd").root());
    }

    @Test
    void aChanceConditionIsTheShareOfShipsTakingTheNodeAndAWingRoleNamesAWingRole() throws Exception {
        assertEquals(0.5f, NpcRequiredNode.parse("nav_relay (chance 0.5)").chance());
        assertEquals(Taking.SOMETIMES, NpcRequiredNode.parse("nav_relay (chance 0.5)").taking());
        assertEquals(Taking.REQUIRED, NpcRequiredNode.parse("nav_relay").taking());
        assertNull(NpcRequiredNode.parse("nav_relay (chance 0)"));
        assertNull(NpcRequiredNode.parse("nav_relay (chance 1.5)"));
        List<String> problems = NpcBuildarounds.register(new JSONArray("["
                + "{\"buildaround\": \"bombers\", \"nodes\": \"nav_relay\", \"wing_role\": \"bomber\"},"
                + "{\"buildaround\": \"gunboats\", \"nodes\": \"nav_relay\", \"wing_role\": \"gunboat\"}]"));

        assertEquals(List.of("gunboats wing_role = 'gunboat (needs one of bomber, fighter, interceptor, assault, support)'"), problems);
        assertEquals(WingRole.BOMBER, NpcBuildarounds.byId("bombers").wings().role());
        assertNull(NpcBuildarounds.byId("gunboats").wings().role());
    }

    @Test
    void oneWingMayFillEveryBayAndThenNoWingRoleIsNeeded() throws Exception {
        List<String> problems = NpcBuildarounds.register(new JSONArray("["
                + "{\"buildaround\": \"daggers\", \"nodes\": \"nav_relay\", \"wings\": \"xyphos_wing; dagger_wing (every bay)\"},"
                + "{\"buildaround\": \"odd\", \"nodes\": \"nav_relay\", \"wing_role\": \"bomber\","
                + " \"wings\": \"dagger_wing(every bay); talon_wing (every bay); perdition_wing (two bays)\"}]"));

        String wingRule = " (needs a wing id, which one wing of the row may follow with (every bay) to fill every bay the others leave)";
        assertEquals(List.of("odd wings = 'talon_wing (every bay)" + wingRule + "'", "odd wings = 'perdition_wing (two bays)" + wingRule + "'",
                "odd wing_role = 'bomber (dagger_wing already fills every bay)'"), problems);
        assertEquals(List.of("xyphos_wing", "dagger_wing"), NpcBuildarounds.byId("daggers").wings().wingIds());
        assertEquals("dagger_wing", NpcBuildarounds.byId("daggers").wings().everyBayWingId());
        assertEquals("dagger_wing", NpcBuildarounds.byId("odd").wings().everyBayWingId());
        assertNull(NpcBuildarounds.byId("odd").wings().role());
    }

    @Test
    void anIfConditionNamesTheShipFactThatDecidesWhetherTheNodeIsTaken() {
        NpcRequiredNode beamNode = NpcRequiredNode.parse("voltage_regulation_system (if beam_third)");

        assertEquals(NpcRoleFact.BEAM_THIRD, beamNode.conditions().shipFact());
        assertEquals(Taking.CONDITIONAL, beamNode.taking());
        assertTrue(beamNode.rolls(fact -> fact == NpcRoleFact.BEAM_THIRD, new Random(1)));
        assertFalse(beamNode.rolls(fact -> fact == NpcRoleFact.BALLISTIC_HALF, new Random(1)));
        assertTrue(NpcRequiredNode.parse("weapon_inhibitor").rolls(fact -> false, new Random(1)));
        assertEquals(Taking.REQUIRED, NpcRequiredNode.parse("militarized_subsystems (if eligible)").taking());
        assertNull(NpcRequiredNode.parse("weapon_inhibitor (if made_up_fact)"));
    }

    @Test
    void anIfConditionOnAKindOfHullIsReadAsItsDefenceLayerAndJoinsOtherConditions() {
        NpcRequiredNode arcNode = NpcRequiredNode.parse("shield_arc (if shield_hull, arc 300)");

        assertEquals(NpcDefenceLayer.SHIELD, arcNode.hullLayer());
        assertEquals(300, arcNode.arcTarget());
        assertTrue(arcNode.neverTurnsHullsAway());
        assertEquals(Taking.REQUIRED, arcNode.taking());
        assertEquals(NpcDefenceLayer.ARMOUR, NpcRequiredNode.parse("heavy_armor (if armour_hull)").hullLayer());
        assertEquals(NpcDefenceLayer.PHASE, NpcRequiredNode.parse("adaptive_phase_coils (if phase_hull)").hullLayer());
        assertNull(NpcRequiredNode.parse("fuel_additive (if phase)").hullLayer());
    }

    @Test
    void anOptionalNodeIsMarkedAndADModCountAndPreferredHullModsAreRead() throws Exception {
        assertEquals(Taking.OPTIONAL, NpcRequiredNode.parse("restriction_breeds_creativity (Optional)").taking());
        assertEquals(Taking.REQUIRED, NpcRequiredNode.parse("restriction_breeds_creativity").taking());
        List<String> problems = NpcBuildarounds.register(new JSONArray("["
                + "{\"buildaround\": \"scarred\", \"nodes\": \"nav_relay\", \"d_mods\": \"5\", \"preferred_hull_mods\": \"rugged; solar_shielding\"},"
                + "{\"buildaround\": \"plain\", \"nodes\": \"nav_relay\"},"
                + "{\"buildaround\": \"wrecked\", \"nodes\": \"nav_relay\", \"d_mods\": \"6\"}]"));

        assertEquals(List.of("wrecked d_mods = '6 (needs a whole number from 0 to 5)'"), problems);
        assertEquals(5, NpcBuildarounds.byId("scarred").dModCount());
        assertEquals(Set.of("rugged", "solar_shielding"), NpcBuildarounds.byId("scarred").preferredHullModIds());
        assertEquals(NpcBuildaround.ANY_D_MODS, NpcBuildarounds.byId("plain").dModCount());
        assertEquals(NpcBuildaround.ANY_D_MODS, NpcBuildarounds.byId("wrecked").dModCount());
    }

    @Test
    void aBuildaroundMayGrantCriticalStrikeChanceAndAurasButNoAurasWithSafetyOverrides() throws Exception {
        List<String> problems = NpcBuildarounds.register(new JSONArray("["
                + "{\"buildaround\": \"gaze\", \"nodes\": \"nav_relay\", \"critical_strike_chance\": \"25\"},"
                + "{\"buildaround\": \"anchor\", \"nodes\": \"nav_relay\", \"aura_count\": \"2\", \"aura_ships\": \"3\", \"auras\": \"unique_vitality:2\"},"
                + "{\"buildaround\": \"one_ship\", \"nodes\": \"nav_relay\", \"aura_count\": \"1\"},"
                + "{\"buildaround\": \"unlucky\", \"nodes\": \"nav_relay\", \"critical_strike_chance\": \"120\", \"aura_count\": \"4\"},"
                + "{\"buildaround\": \"nobody\", \"nodes\": \"nav_relay\", \"aura_count\": \"1\", \"aura_ships\": \"0\"},"
                + "{\"buildaround\": \"overrides\", \"nodes\": \"safety_overrides\", \"aura_count\": \"1\"}]"));

        assertEquals(List.of("unlucky critical_strike_chance = '120.0 (needs a percentage from 0 to 100)'",
                "unlucky aura_count = '4 (needs a whole number from 0 to 3)'",
                "nobody aura_ships = '0 (needs a whole number of 1 or more)'",
                "overrides aura_count = '1 (a ship with Safety Overrides carries no auras)'"), problems);
        assertEquals(25f, NpcBuildarounds.byId("gaze").criticalStrikeChance());
        assertEquals(NpcAuraRule.NONE, NpcBuildarounds.byId("gaze").auraRule());
        assertEquals(new NpcAuraRule(2, 3, Map.of("unique_vitality", 2f)), NpcBuildarounds.byId("anchor").auraRule());
        assertEquals(new NpcAuraRule(1, 1, Map.of()), NpcBuildarounds.byId("one_ship").auraRule());
        assertEquals(0f, NpcBuildarounds.byId("unlucky").criticalStrikeChance());
        assertEquals(new NpcAuraRule(1, 1, Map.of()), NpcBuildarounds.byId("nobody").auraRule());
        assertEquals(NpcAuraRule.NONE, NpcBuildarounds.byId("overrides").auraRule());
    }

    @Test
    void conditionsInBracketsAreHullSizesIfEligibleAndIntegrated() {
        assertEquals(node("escort_package", Set.of(HullSize.FRIGATE), true, true),
                NpcRequiredNode.parse("escort_package (frigate,  If  Eligible , integrated)"));
        assertNull(NpcRequiredNode.parse("rift_harmonics (integrated"));
        assertNull(NpcRequiredNode.parse("rift_harmonics (soon)"));
        assertNull(NpcRequiredNode.parse("(integrated)"));
    }

    @Test
    void anArcConditionNamesTheShieldArcTheNodeIsRepeatedUpTo() {
        assertEquals(300, NpcRequiredNode.parse("shield_arc (arc 300)").arcTarget());
        assertFalse(NpcRequiredNode.parse("shield_arc").hasArcTarget());
        assertNull(NpcRequiredNode.parse("shield_arc (arc wide)"));
        assertNull(NpcRequiredNode.parse("shield_arc (arc 400)"));
    }

    @Test
    void aBuildaroundGuaranteesItsOfficerSkillsAndPicksItsAffinityOnChoiceNodes() throws Exception {
        List<String> problems = NpcBuildarounds.register(new JSONArray("["
                + "{\"buildaround\": \"shield_tank\", \"nodes\": \"hardened_shields\", \"officer_skills\": \"field_modulation\", \"affinity\": \"high_tech\"},"
                + "{\"buildaround\": \"typos\", \"nodes\": \"hardened_shields\", \"officer_skills\": \"field_modulator\", \"affinity\": \"hi_tech\"}]"));

        assertEquals(List.of(
                "typos officer_skills = 'field_modulator (needs one of " + String.join(", ", NpcOfficerSkills.MANAGED_SKILL_IDS) + ")'",
                "typos affinity = 'hi_tech (needs one of low_tech, midline, high_tech)'"), problems);
        assertEquals(List.of("field_modulation"), NpcBuildarounds.byId("shield_tank").officerSkillIds());
        assertEquals(NpcTechLevel.HIGH_TECH, NpcBuildarounds.byId("shield_tank").affinity());
        assertEquals(List.of(), NpcBuildarounds.byId("typos").officerSkillIds());
        assertNull(NpcBuildarounds.byId("typos").affinity());
    }
}
