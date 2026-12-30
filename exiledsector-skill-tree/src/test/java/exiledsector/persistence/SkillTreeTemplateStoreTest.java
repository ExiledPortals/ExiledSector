package exiledsector.persistence;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.NodeReplacements;
import exiledsector.skills.SkillTier;
import exiledsector.skills.TestTrees;
import exiledsector.skills.template.SkillTreeTemplate;
import exiledsector.skills.template.TemplateStep;
import org.json.JSONArray;
import org.json.JSONObject;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkillTreeTemplateStoreTest {

    private static final List<TemplateStep> STEPS = List.of(new TemplateStep("armor_1", null), new TemplateStep("slot_2", "low_tech_affinity"));

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private Map<String, Object> persistentData;
    private InMemoryTemplateFile file;
    private Iterator<String> ids;

    @BeforeEach
    void setUp() {
        persistentData = game.persistentData();
        file = InMemoryTemplateFile.install(game.settings());
        ids = List.of("t1", "t2", "t3").iterator();
    }

    private SkillTreeTemplate save(String name, String root) {
        return SkillTreeTemplateStore.save(name, root, HullSize.CRUISER, STEPS, Map.of("slot_2", "anchor_old"), Set.of(), ids::next);
    }

    private JSONArray fileTemplates() throws Exception {
        return new JSONObject(file.templates()).getJSONArray("templates");
    }

    private static String template(String id, String name, String root, String... steps) throws Exception {
        return new JSONObject().put("v", 1).put("id", id).put("name", name).put("root", root).put("steps", new JSONArray(List.of(steps))).toString();
    }

    @Test
    void anUnreadableEntryIsSkippedButWrittenBackUnchanged() throws Exception {
        file.setTemplates(new JSONObject().put("templates", new JSONArray()
                .put(new JSONObject(template("p1", "Planned", "root_low_tech_1", "armor_1")))
                .put(new JSONObject().put("name", "no id"))).toString());

        SkillTreeTemplateStore.reload();
        assertEquals(List.of("p1"), SkillTreeTemplateStore.all().stream().map(SkillTreeTemplate::id).toList());

        save("Kite", "root_low_tech_1");
        JSONArray written = fileTemplates();
        assertEquals(3, written.length());
        assertEquals("no id", written.getJSONObject(2).getString("name"));
    }

    @Test
    void aFileThatIsNotJsonKeepsTheLoadedTemplatesAndIsBackedUpBeforeBeingRewritten() throws Exception {
        save("Brawler", "root_low_tech_1");
        file.setTemplates("{\"templates\": [ half written");

        SkillTreeTemplateStore.reload();
        assertEquals("Brawler", SkillTreeTemplateStore.find("t1").name());

        save("Kite", "root_low_tech_1");
        assertEquals("{\"templates\": [ half written", file.contentsByFileName.get(SkillTreeTemplateStore.UNREADABLE_BACKUP_FILE));
        assertEquals(2, fileTemplates().length());
    }

    @Test
    void templatesStillInASaveMoveIntoTheFileOnce() throws Exception {
        Map<String, String> savedTemplates = new HashMap<>();
        savedTemplates.put("old", template("old", "From save", "root_low_tech_1", "armor_1"));
        savedTemplates.put("broken", "{not json");
        persistentData.put("exiledSector_skillTreeTemplates", savedTemplates);
        file.setTemplates("[" + template("p1", "Planned", "root_low_tech_1", "armor_1") + "]");

        SkillTreeTemplateStore.moveSavedTemplatesToFile();

        assertFalse(persistentData.containsKey("exiledSector_skillTreeTemplates"));
        assertEquals(Set.of("p1", "old"), Set.copyOf(SkillTreeTemplateStore.all().stream().map(SkillTreeTemplate::id).toList()));
        assertEquals(2, fileTemplates().length());
    }

    @Test
    void renamedNodesLoadUnderTheirNewIdsAndTheFileTakesThemOnTheNextWrite() throws Exception {
        TestTrees.node("armor_new", TestTrees.type("armor_type", "armor_type", SkillTier.SMALL).build());
        NodeReplacements.registerRenames(new JSONArray().put(new JSONObject().put("old", "armor_old").put("new", "armor_new")));
        file.setTemplates("[" + template("p1", "Planned", "root_low_tech_1", "armor_old", "retired_node") + "]");

        SkillTreeTemplateStore.reload();
        assertEquals(List.of(new TemplateStep("armor_new", null), new TemplateStep("retired_node", null)), SkillTreeTemplateStore.find("p1").steps());

        save("Kite", "root_low_tech_1");
        JSONArray writtenSteps = fileTemplates().getJSONObject(0).getJSONArray("steps");
        assertEquals(List.of("armor_new", "retired_node"), List.of(writtenSteps.getString(0), writtenSteps.getString(1)));
    }

    @Test
    void aSavedPlanOnANewShipSurvivesALoadWhileAPlanOnABlankShipNoLongerOwnedIsDropped() {
        save("Brawler", "root_low_tech_1");
        ShipSkillDataManager.get("new-ship-planned");
        ShipSkillDataManager.get("new-ship-auto-allocating").setAutoAllocateTemplate(true);
        ShipSkillDataManager.get("stored-levelled").incrementLevel();
        ShipSkillDataManager.get("sold-blank");
        List.of("new-ship-planned", "new-ship-auto-allocating", "stored-levelled", "sold-blank")
                .forEach(shipId -> SkillTreeTemplateStore.assign(shipId, "t1"));

        ShipSkillDataManager.removeBlankRecords();
        SkillTreeTemplateStore.pruneAssignmentsOfShipsGone(Set.of("new-ship-planned"));

        assertEquals(Map.of("new-ship-planned", "t1", "new-ship-auto-allocating", "t1", "stored-levelled", "t1"),
                persistentData.get("exiledSector_skillTreeTemplateAssignments"));
        assertTrue(ShipSkillDataManager.find("new-ship-auto-allocating").isAutoAllocatingTemplate());
    }

    @Test
    void aFileThatCannotBeReadOnTheFirstLoadKeepsEveryAssignment() {
        SkillTreeTemplateStore.assign("ship-a", "t1");
        file.failReads();

        SkillTreeTemplateStore.reload();
        SkillTreeTemplateStore.pruneAssignments(id -> true);

        assertEquals(Map.of("ship-a", "t1"), persistentData.get("exiledSector_skillTreeTemplateAssignments"));
    }
}
