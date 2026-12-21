package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.TestCsv;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.skills.tags.RealThemeTags;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcBuildPlansTest {

    private static final String ROLE_ROWS = "[{\"role\": \"artillery\", \"focus\": \"long_range:2\"}, {\"role\": \"bastion\", \"focus\": \"tank:2\"}]";
    private static final String JOB_ROWS = "[{\"job\": \"anchor\", \"burst\": \"0.25\"}, {\"job\": \"line\", \"burst\": \"0.25\"}]";
    private static final String GAZE_ROWS = "["
            + "{\"plan\": \"gaze\", \"slot\": \"beam_anchor\", \"hulls\": \"cruiser; capital; shield; no_bays\", \"share\": \"0.3-0.5\","
            + " \"main\": \"beam\", \"complement\": \"missile\", \"range\": \"long\", \"role\": \"artillery\", \"job\": \"anchor\","
            + " \"pressure\": \"beam\", \"spike\": \"missile\", \"finisher\": \"\", \"tree_focus\": \"beam:2; long_range:1.5\","
            + " \"officer_skills\": \"gunnery_implants:2\", \"safety_overrides\": \"\", \"converted_hangar\": \"0.25\"},"
            + "{\"plan\": \"gaze\", \"slot\": \"line_holder\", \"hulls\": \"\", \"share\": \"rest\", \"main\": \"ballistic\", \"range\": \"mid\","
            + " \"role\": \"bastion\", \"job\": \"line\", \"safety_overrides\": \"0.5\"},"
            + "{\"plan\": \"hegemony_default\", \"slot\": \"line\", \"share\": \"0.4\", \"main\": \"ballistic\", \"range\": \"mid\","
            + " \"role\": \"bastion\", \"job\": \"line\"}]";

    @BeforeEach
    void loadRolesJobsAndTags() throws Exception {
        RealThemeTags.load();
        try (TestGame game = TestGame.open()) {
            TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, new JSONArray(ROLE_ROWS));
            TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, new JSONArray(JOB_ROWS));
            NpcRoles.load();
            NpcJobs.load();
        }
    }

    @Test
    void aPlanCarriesItsSlotsInFileOrderWithEveryColumn() throws Exception {
        assertEquals(List.of(), NpcBuildPlans.register(new JSONArray(GAZE_ROWS)));

        NpcBuildPlan gaze = NpcBuildPlans.byId("gaze");
        NpcPlanSlot beamAnchor = gaze.slot("beam_anchor");

        assertEquals(List.of("gaze", "hegemony_default"), NpcBuildPlans.all().stream().map(NpcBuildPlan::id).toList());
        assertEquals(List.of("beam_anchor", "line_holder"), gaze.slots().stream().map(NpcPlanSlot::id).toList());
        assertEquals(Set.of(HullSize.CRUISER, HullSize.CAPITAL_SHIP), beamAnchor.hulls().hullSizes());
        assertEquals(Set.of(NpcPlanHullFact.SHIELD), beamAnchor.hulls().requiredFacts());
        assertEquals(Set.of(NpcPlanHullFact.BAYS), beamAnchor.hulls().excludedFacts());
        assertEquals(new NpcPlanShare(0.3f, 0.5f, false), beamAnchor.share());
        assertEquals(NpcWeaponFamily.BEAM, beamAnchor.mainGroup());
        assertEquals(Set.of(NpcWeaponFamily.MISSILE), beamAnchor.complementGroups());
        assertEquals(NpcPlanRange.LONG, beamAnchor.range());
        assertEquals("artillery", beamAnchor.roleId());
        assertEquals("anchor", beamAnchor.jobId());
        assertEquals(Set.of(NpcWeaponFamily.BEAM), beamAnchor.pressureGroups());
        assertEquals(Set.of(NpcWeaponFamily.MISSILE), beamAnchor.spikeGroups());
        assertEquals(Set.of(), beamAnchor.finisherGroups());
        assertEquals(Map.of("beam", 2f, "long_range", 1.5f), beamAnchor.treeFocus());
        assertEquals(Map.of("gunnery_implants", 2f), beamAnchor.officerSkills());
        assertEquals(0f, beamAnchor.safetyOverridesChance());
        assertEquals(0.25f, beamAnchor.convertedHangarChance());
        assertEquals(new NpcPlanShare(0f, 1f, true), gaze.slot("line_holder").share());
        assertEquals(0.5f, gaze.slot("line_holder").safetyOverridesChance());
        assertEquals(new NpcPlanShare(0.4f, 0.4f, false), NpcBuildPlans.byId("hegemony_default").slot("line").share());
        assertNull(NpcBuildPlans.byId("unknown"));
    }

    @Test
    void unknownIdsAndBadValuesAreNamedAndBrokenSlotsSkipped() throws Exception {
        List<String> problems = NpcBuildPlans.register(new JSONArray("["
                + "{\"plan\": \"typos\", \"slot\": \"first\", \"hulls\": \"cruser; no_sheild\", \"share\": \"0.6-0.2\", \"main\": \"ballistic\","
                + " \"complement\": \"misile\", \"range\": \"far\", \"role\": \"artilery\", \"job\": \"anchr\", \"pressure\": \"beam\","
                + " \"spike\": \"lasers\", \"tree_focus\": \"not_a_tag:1; beam:1\", \"officer_skills\": \"gunery:1\", \"safety_overrides\": \"2\"},"
                + "{\"plan\": \"typos\", \"slot\": \"first\", \"share\": \"rest\", \"main\": \"ballistic\", \"range\": \"mid\", \"role\": \"bastion\","
                + " \"job\": \"line\"},"
                + "{\"plan\": \"typos\", \"slot\": \"no_main\", \"main\": \"railguns\"},"
                + "{\"plan\": \"typos\", \"slot\": \"rest_one\", \"share\": \"rest\", \"main\": \"ballistic\", \"range\": \"mid\", \"role\": \"bastion\","
                + " \"job\": \"line\"},"
                + "{\"plan\": \"typos\", \"slot\": \"rest_two\", \"share\": \"rest\", \"main\": \"ballistic\", \"range\": \"mid\", \"role\": \"bastion\","
                + " \"job\": \"line\"}]"));

        assertEquals(List.of(
                "typos.first hulls = 'cruser (not a hull size or a hull fact)'",
                "typos.first hulls = 'no_sheild (not a hull size or a hull fact)'",
                "typos.first share = '0.6-0.2 (needs min-max from 0 to 1, one number or rest)'",
                "typos.first complement = 'misile (not one of ballistic, non_beam_energy, beam, missile, strikecraft)'",
                "typos.first range = 'far (needs close, mid or long)'",
                "typos.first role = 'artilery (unknown id)'",
                "typos.first job = 'anchr (unknown id)'",
                "typos.first spike = 'lasers (not one of ballistic, non_beam_energy, beam, missile, strikecraft)'",
                "typos.first tree_focus = 'not_a_tag (not a ship theme tag or NPC tag)'",
                "typos.first officer_skills = 'gunery:1 (unknown id)'",
                "typos.first safety_overrides = '2.0 (needs 0 to 1)'",
                "typos.first skipped: the plan already has a slot with this id",
                "typos.no_main skipped: its main group 'railguns' is not one of ballistic, non_beam_energy, beam, missile, strikecraft",
                "typos.rest_two skipped: the plan already has a slot with the rest share"), problems);
        assertEquals(List.of("first", "rest_one"), NpcBuildPlans.byId("typos").slots().stream().map(NpcPlanSlot::id).toList());
        assertEquals(Map.of("beam", 1f), NpcBuildPlans.byId("typos").slot("first").treeFocus());
    }

    @Test
    void aSlotAdmitsHullsOfItsSizesAndFactsThatCanMountItsMainGroup() throws Exception {
        NpcBuildPlans.register(new JSONArray("["
                + "{\"plan\": \"fleet\", \"slot\": \"beam_cruiser\", \"hulls\": \"cruiser; no_bays\", \"share\": \"rest\", \"main\": \"beam\"},"
                + "{\"plan\": \"fleet\", \"slot\": \"shielded_carrier\", \"hulls\": \"shield\", \"main\": \"strikecraft\"},"
                + "{\"plan\": \"fleet\", \"slot\": \"missile_boat\", \"hulls\": \"missile_slots\", \"main\": \"ballistic\"}]"));
        NpcBuildPlan fleet = NpcBuildPlans.byId("fleet");
        NpcPlanHull energyCruiser = hull(HullSize.CRUISER, 0, true, Map.of(WeaponType.ENERGY, 4f, WeaponType.BALLISTIC, 4f));
        NpcPlanHull ballisticCruiser = hull(HullSize.CRUISER, 0, true, Map.of(WeaponType.ENERGY, 1f, WeaponType.BALLISTIC, 6f));
        NpcPlanHull energyCarrier = hull(HullSize.CRUISER, 2, true, Map.of(WeaponType.ENERGY, 4f));
        NpcPlanHull unshieldedCarrier = hull(HullSize.DESTROYER, 1, false, Map.of(WeaponType.MISSILE, 2f));
        NpcPlanHull compositeHull = hull(HullSize.FRIGATE, 0, false, Map.of(WeaponType.COMPOSITE, 2f));

        assertTrue(fleet.slot("beam_cruiser").admits(energyCruiser));
        assertFalse(fleet.slot("beam_cruiser").admits(ballisticCruiser));
        assertFalse(fleet.slot("beam_cruiser").admits(energyCarrier));
        assertTrue(fleet.slot("shielded_carrier").admits(energyCarrier));
        assertFalse(fleet.slot("shielded_carrier").admits(unshieldedCarrier));
        assertFalse(fleet.slot("shielded_carrier").admits(energyCruiser));
        assertTrue(fleet.slot("missile_boat").admits(compositeHull));
        assertFalse(fleet.slot("missile_boat").admits(unshieldedCarrier));
    }

    private static NpcPlanHull hull(HullSize hullSize, int fighterBays, boolean shielded, Map<WeaponType, Float> slotWeightByType) {
        return new NpcPlanHull(hullSize, shielded, false, new NpcHullFrame(false, false, fighterBays, false, slotWeightByType));
    }
}
