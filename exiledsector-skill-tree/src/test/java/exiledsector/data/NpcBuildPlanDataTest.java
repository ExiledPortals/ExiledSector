package exiledsector.data;

import exiledsector.TestCsv;
import exiledsector.skills.npc.plan.NpcBuildPlan;
import exiledsector.skills.npc.plan.NpcBuildPlans;
import exiledsector.skills.npc.plan.NpcBuildarounds;
import exiledsector.skills.npc.plan.NpcShipBuilds;
import exiledsector.skills.npc.plan.NpcSlots;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.skills.npc.elitefleet.NpcElitePlans;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.skills.tags.RealThemeTags;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static exiledsector.ProjectFiles.csvRows;
import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcBuildPlanDataTest {

    private List<String> loadProblems;

    @BeforeEach
    void loadRealPlans() throws Exception {
        RealThemeTags.load();
        try (TestGame game = TestGame.open()) {
            TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, csvRows(NpcRoles.DATA_PATH));
            TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, csvRows(NpcJobs.DATA_PATH));
            TestCsv.serve(game.settings(), NpcElitePlans.PLAN_COLUMN, NpcElitePlans.DATA_PATH, csvRows(NpcElitePlans.DATA_PATH));
            NpcRoles.load();
            NpcJobs.load();
            NpcElitePlans.load();
        }
        loadProblems = new ArrayList<>();
        loadProblems.addAll(NpcShipBuilds.register(csvRows(NpcShipBuilds.DATA_PATH)));
        loadProblems.addAll(NpcBuildarounds.register(csvRows(NpcBuildarounds.DATA_PATH)));
        loadProblems.addAll(NpcSlots.register(csvRows(NpcSlots.DATA_PATH)));
        loadProblems.addAll(NpcBuildPlans.register(csvRows(NpcBuildPlans.DATA_PATH)));
    }

    @Test
    void everyShipBuildBuildaroundAndPlanRowLoadsWithKnownRolesJobsGroupsTagsAndSkills() throws Exception {
        JSONArray rows = csvRows(NpcBuildPlans.DATA_PATH);
        int loadedSlots = NpcBuildPlans.all().stream().mapToInt(plan -> plan.slots().size()).sum();

        assertEquals(List.of(), loadProblems, "the Ship Builds, buildarounds or build plans have rows the loaders reject or values they drop");
        assertEquals(rows.length(), loadedSlots);
    }

    @Test
    void everyBuildPlanIsAnElitePlan() throws Exception {
        Set<String> elitePlanIds = NpcElitePlans.all().stream().map(NpcElitePlan::id).collect(Collectors.toCollection(TreeSet::new));
        List<String> violations = new ArrayList<>();
        for (NpcBuildPlan plan : NpcBuildPlans.all()) {
            if (!elitePlanIds.contains(plan.id())) {
                violations.add(plan.id() + " is not an elite plan in " + NpcElitePlans.DATA_PATH);
            }
        }
        assertEquals(List.of(), violations);
    }
}
