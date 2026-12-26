package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.TestCsv;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcBuildPlansTest {

    private static final String ROLE_ROWS = "[{\"role\": \"artillery\", \"focus\": \"long_range:2\"}, {\"role\": \"bastion\", \"focus\": \"tank:2\"}]";
    private static final String JOB_ROWS = "[{\"job\": \"anchor\", \"burst\": \"0.25\"}, {\"job\": \"line\", \"burst\": \"0.25\"}]";
    private static final String BUILD_ROWS = "[{\"build\": \"beam_artillery\", \"main\": \"beam\", \"range\": \"long\", \"role\": \"artillery\","
            + " \"job\": \"anchor\"}, {\"build\": \"ballistic_line\", \"main\": \"ballistic\", \"range\": \"mid\", \"role\": \"bastion\", \"job\": \"line\"}]";
    private static final String BUILDAROUND_ROWS = "[{\"buildaround\": \"gaze\", \"nodes\": \"lions_gaze\", \"weapons\": \"beam>=0.5\"},"
            + " {\"buildaround\": \"tank\", \"nodes\": \"hardened_shields\"}]";
    private static final String GAZE_ROWS = "["
            + "{\"plan\": \"gaze\", \"slot\": \"beam_anchor\", \"share\": \"0.3-0.5\", \"builds\": \"beam_artillery; ballistic_line\","
            + " \"tree_focus\": \"beam:2; long_range:1.5\", \"officer_skills\": \"gunnery_implants:2\", \"buildaround\": \"gaze\"},"
            + "{\"plan\": \"gaze\", \"slot\": \"line_holder\", \"share\": \"rest\", \"builds\": \"ballistic_line\"},"
            + "{\"plan\": \"siege_line\", \"slot\": \"line\", \"share\": \"0.4\", \"builds\": \"ballistic_line\"}]";

    @BeforeEach
    void loadRolesJobsBuildsAndBuildarounds() throws Exception {
        RealThemeTags.load();
        try (TestGame game = TestGame.open()) {
            TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, new JSONArray(ROLE_ROWS));
            TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, new JSONArray(JOB_ROWS));
            NpcRoles.load();
            NpcJobs.load();
        }
        assertEquals(List.of(), NpcShipBuilds.register(new JSONArray(BUILD_ROWS)));
        assertEquals(List.of(), NpcBuildarounds.register(new JSONArray(BUILDAROUND_ROWS)));
    }

    @Test
    void aPlanCarriesItsSlotsInFileOrderWithEveryColumn() throws Exception {
        assertEquals(List.of(), NpcBuildPlans.register(new JSONArray(GAZE_ROWS)));

        NpcBuildPlan gaze = NpcBuildPlans.byId("gaze");
        NpcPlanSlot beamAnchor = gaze.slot("beam_anchor");

        assertEquals(List.of("gaze", "siege_line"), NpcBuildPlans.all().stream().map(NpcBuildPlan::id).toList());
        assertEquals(List.of("beam_anchor", "line_holder"), gaze.slots().stream().map(NpcPlanSlot::id).toList());
        assertEquals(new NpcPlanShare(0.3f, 0.5f, false), beamAnchor.share());
        assertEquals(List.of(NpcShipBuilds.byId("beam_artillery"), NpcShipBuilds.byId("ballistic_line")), beamAnchor.shipBuilds());
        assertEquals(Map.of("beam", 2f, "long_range", 1.5f), beamAnchor.treeFocus());
        assertEquals(Map.of("gunnery_implants", 2f), beamAnchor.officerSkills());
        assertEquals(List.of(new NpcWeightedBuildaround(NpcBuildarounds.byId("gaze"), 1f)), beamAnchor.buildarounds());
        assertEquals(List.of(), gaze.slot("line_holder").buildarounds());
        assertEquals(new NpcPlanShare(0f, 1f, true), gaze.slot("line_holder").share());
        assertEquals(new NpcPlanShare(0.4f, 0.4f, false), NpcBuildPlans.byId("siege_line").slot("line").share());
        assertNull(NpcBuildPlans.byId("unknown"));
    }

    @Test
    void aSlotMayListSeveralBuildaroundsWithWeights() throws Exception {
        assertEquals(List.of(), NpcBuildPlans.register(new JSONArray("[{\"plan\": \"line\", \"slot\": \"shield_line\", \"share\": \"rest\","
                + " \"builds\": \"ballistic_line\", \"buildaround\": \"gaze:1; tank:3\"}]")));

        assertEquals(List.of(new NpcWeightedBuildaround(NpcBuildarounds.byId("gaze"), 1f), new NpcWeightedBuildaround(NpcBuildarounds.byId("tank"), 3f)),
                NpcBuildPlans.byId("line").slot("shield_line").buildarounds());
    }

    @Test
    void unknownIdsAndBadValuesAreNamedAndBrokenSlotsSkipped() throws Exception {
        List<String> problems = NpcBuildPlans.register(new JSONArray("["
                + "{\"plan\": \"typos\", \"slot\": \"first\", \"share\": \"0.6-0.2\", \"builds\": \"beam_artilery; ballistic_line\","
                + " \"tree_focus\": \"not_a_tag:1; beam:1\", \"officer_skills\": \"gunery:1\"},"
                + "{\"plan\": \"typos\", \"slot\": \"first\", \"share\": \"rest\", \"builds\": \"ballistic_line\"},"
                + "{\"plan\": \"typos\", \"slot\": \"no_builds\", \"builds\": \"railgun_boat\"},"
                + "{\"plan\": \"typos\", \"slot\": \"no_buildaround\", \"builds\": \"ballistic_line\", \"buildaround\": \"gazing\"},"
                + "{\"plan\": \"typos\", \"slot\": \"rest_one\", \"share\": \"rest\", \"builds\": \"ballistic_line\"},"
                + "{\"plan\": \"typos\", \"slot\": \"rest_two\", \"share\": \"rest\", \"builds\": \"ballistic_line\"}]"));

        assertEquals(List.of(
                "typos.first builds = 'beam_artilery (not a Ship Build in " + NpcShipBuilds.DATA_PATH + ")'",
                "typos.first share = '0.6-0.2 (needs min-max from 0 to 1, one number or rest)'",
                "typos.first tree_focus = 'not_a_tag (not a ship theme tag or NPC tag)'",
                "typos.first officer_skills = 'gunery:1 (unknown id)'",
                "typos.first skipped: the plan already has a slot with this id",
                "typos.no_builds builds = 'railgun_boat (not a Ship Build in " + NpcShipBuilds.DATA_PATH + ")'",
                "typos.no_builds skipped: it names no known Ship Build from " + NpcShipBuilds.DATA_PATH,
                "typos.no_buildaround skipped: its buildaround 'gazing' is not in " + NpcBuildarounds.DATA_PATH,
                "typos.rest_two skipped: the plan already has a slot with the rest share"), problems);
        assertEquals(List.of("first", "rest_one"), NpcBuildPlans.byId("typos").slots().stream().map(NpcPlanSlot::id).toList());
        assertEquals(List.of(NpcShipBuilds.byId("ballistic_line")), NpcBuildPlans.byId("typos").slot("first").shipBuilds());
    }

    @Test
    void aSlotsMinSpeedKeepsSlowerHullsOut() throws Exception {
        List<String> problems = NpcBuildPlans.register(new JSONArray("["
                + "{\"plan\": \"runners\", \"slot\": \"runner\", \"share\": \"0.2\", \"builds\": \"ballistic_line\", \"min_speed\": \"130\"},"
                + "{\"plan\": \"runners\", \"slot\": \"odd\", \"share\": \"rest\", \"builds\": \"ballistic_line\", \"min_speed\": \"fast\"}]"));
        NpcPlanSlot runner = NpcBuildPlans.byId("runners").slot("runner");
        NpcPlanHull wolf = ballisticFrigate(150f);
        NpcPlanHull lasher = ballisticFrigate(120f);

        assertEquals(List.of("runners.odd min_speed = 'fast (needs a top speed of 0 or more)'"), problems);
        assertEquals(130f, runner.minSpeed());
        assertEquals(0f, NpcBuildPlans.byId("runners").slot("odd").minSpeed());
        assertTrue(runner.admits(wolf));
        assertTrue(runner.allowsHull(wolf));
        assertFalse(runner.admits(lasher));
        assertFalse(runner.allowsHull(lasher));
        assertEquals(0f, runner.score(lasher));
        assertTrue(runner.score(wolf) > 0f);
    }

    private static NpcPlanHull ballisticFrigate(float maxSpeed) {
        return new NpcPlanHull(HullSize.FRIGATE, true, false, new NpcHullFrame(false, false, 0, false, Map.of(WeaponType.BALLISTIC, 2f)), maxSpeed);
    }
}
