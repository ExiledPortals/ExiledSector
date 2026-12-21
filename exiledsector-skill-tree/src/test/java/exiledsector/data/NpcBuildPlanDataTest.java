package exiledsector.data;

import exiledsector.TestCsv;
import exiledsector.skills.npc.modpool.GameContent;
import exiledsector.skills.npc.plan.NpcBuildPlan;
import exiledsector.skills.npc.plan.NpcBuildPlans;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.theme.NpcFleetTheme;
import exiledsector.skills.npc.theme.NpcFleetThemes;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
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
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class NpcBuildPlanDataTest {

    private List<String> loadProblems;

    @BeforeEach
    void loadRealPlans() throws Exception {
        RealThemeTags.load();
        try (TestGame game = TestGame.open()) {
            TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, csvRows(NpcRoles.DATA_PATH));
            TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, csvRows(NpcJobs.DATA_PATH));
            TestCsv.serve(game.settings(), NpcFleetThemes.THEME_COLUMN, NpcFleetThemes.DATA_PATH, csvRows(NpcFleetThemes.DATA_PATH));
            NpcRoles.load();
            NpcJobs.load();
            NpcFleetThemes.load();
        }
        loadProblems = NpcBuildPlans.register(csvRows(NpcBuildPlans.DATA_PATH));
    }

    @Test
    void everyPlanRowLoadsWithKnownRolesJobsGroupsTagsAndSkills() throws Exception {
        JSONArray rows = csvRows(NpcBuildPlans.DATA_PATH);
        int loadedSlots = NpcBuildPlans.all().stream().mapToInt(plan -> plan.slots().size()).sum();

        assertEquals(List.of(), loadProblems, NpcBuildPlans.DATA_PATH + " has rows the loader rejects or values it drops");
        assertEquals(rows.length(), loadedSlots);
    }

    @Test
    void everyThemeHasAPlanAndEveryOtherPlanIsAFactionDefault() throws Exception {
        Set<String> themeIds = NpcFleetThemes.all().stream().map(NpcFleetTheme::id).collect(Collectors.toCollection(TreeSet::new));
        Set<String> planIds = NpcBuildPlans.all().stream().map(NpcBuildPlan::id).collect(Collectors.toCollection(TreeSet::new));
        List<String> violations = new ArrayList<>();
        for (String themeId : themeIds) {
            if (!planIds.contains(themeId)) {
                violations.add(themeId + " has no plan in " + NpcBuildPlans.DATA_PATH);
            }
        }
        for (String planId : planIds) {
            if (!themeIds.contains(planId) && !planId.endsWith(NpcBuildPlans.DEFAULT_PLAN_SUFFIX)) {
                violations.add(planId + " is neither a theme in " + NpcFleetThemes.DATA_PATH + " nor <faction>" + NpcBuildPlans.DEFAULT_PLAN_SUFFIX);
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everyFactionDefaultPlanNamesAVanillaFaction() throws Exception {
        assumeTrue(VanillaWeaponData.available());
        Set<String> vanillaFactionIds = GameContent.vanilla().factions().stream().map(faction -> faction.optString("id")).collect(Collectors.toSet());
        List<String> violations = new ArrayList<>();
        for (NpcBuildPlan plan : NpcBuildPlans.all()) {
            String planId = plan.id();
            if (!planId.endsWith(NpcBuildPlans.DEFAULT_PLAN_SUFFIX)) {
                continue;
            }
            String factionId = planId.substring(0, planId.length() - NpcBuildPlans.DEFAULT_PLAN_SUFFIX.length());
            if (!vanillaFactionIds.contains(factionId)) {
                violations.add(planId + " names " + factionId + ", which is not a vanilla faction");
            }
        }
        assertEquals(List.of(), violations);
    }
}
