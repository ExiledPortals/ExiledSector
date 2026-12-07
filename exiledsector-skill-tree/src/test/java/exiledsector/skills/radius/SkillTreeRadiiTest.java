package exiledsector.skills.radius;

import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.tags.SkillTags;
import exiledsector.testkit.TestGame;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.when;

class SkillTreeRadiiTest {

    private static final SkillType HULL = TestTrees.type("hull", "Hull", SkillTier.SMALL).build();
    private static final String TYPES = "{ \"skillTypes\": [ { \"id\": \"root_type\", \"name\": \"Root\", \"icon\": \"a.png\", \"tier\": \"ROOT\" },"
            + " { \"id\": \"hull\", \"name\": \"Hull\", \"icon\": \"a.png\" } ] }";
    private static final String NODES = "{ \"nodes\": ["
            + " { \"id\": \"root\", \"type\": \"root_type\", \"x\": 0, \"y\": 0 },"
            + " { \"id\": \"core_hull\", \"type\": \"hull\", \"connectedTo\": [\"root\"], \"x\": 100, \"y\": 0, \"tags\": [\"core\"] },"
            + " { \"id\": \"abyss_hull\", \"type\": \"hull\", \"connectedTo\": [\"root\"], \"x\": 0, \"y\": 100, \"tags\": [\"abyss\"] } ] }";

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() throws Exception {
        TestTrees.standardRadii();
    }

    @Test
    void registeringNodesAndClearingTheTreeRebuildTheRadii() {
        SkillTree.register(node("a", 0f, 0f));
        SkillTree.register(node("b", 100f, 0f));
        assertEquals(Set.of("b"), SkillTree.radii().nodeIdsWithin("a", RadiusSize.LARGE));

        SkillTree.clearNodes();
        SkillTree.register(node("a", 0f, 0f));
        assertEquals(Set.of(), SkillTree.radii().nodeIdsWithin("a", RadiusSize.LARGE));

        SkillTree.register(node("c", 0f, -120f));
        assertEquals(Set.of("c"), SkillTree.radii().nodeIdsWithin("a", RadiusSize.LARGE));
    }

    @Test
    void theCacheIsReusedUntilSomethingChanges() {
        SkillTree.register(node("a", 0f, 0f));

        assertSame(SkillTree.radii(), SkillTree.radii());
    }

    @Test
    void newDistancesFromDataRebuildTheRadii() throws Exception {
        SkillTree.register(node("a", 0f, 0f));
        SkillTree.register(node("b", 400f, 0f));
        assertEquals(Set.of(), SkillTree.radii().nodeIdsWithin("a", RadiusSize.LARGE));

        NodeRadii.register(new JSONObject("{ \"large\": 400, \"extra_large\": 450 }"));

        assertEquals(Set.of("b"), SkillTree.radii().nodeIdsWithin("a", RadiusSize.LARGE));
    }

    @Test
    void reloadingTheTreeAndTogglingVolumesRebuildsTheRadii() throws Exception {
        when(game.settings().loadJSON("data/skilltrees/skill_types.json")).thenReturn(new JSONObject(TYPES));
        when(game.settings().loadJSON("data/skilltrees/ship_skill_tree.json")).thenReturn(new JSONObject(NODES));
        SkillTree.load();
        SkillTree.applyDisabledVolumes(Set.of());
        NodeRadiusCache loaded = SkillTree.radii();
        assertEquals(Set.of("core_hull", "abyss_hull"), loaded.nodeIdsWithin("root", RadiusSize.LARGE));

        SkillTree.applyDisabledVolumes(Set.of(SkillTags.ABYSS_VOLUME));
        assertEquals(Set.of("core_hull"), SkillTree.radii().nodeIdsWithin("root", RadiusSize.LARGE));
        assertEquals(Set.of(), SkillTree.radii().nodeIdsWithin("abyss_hull", RadiusSize.LARGE));

        SkillTree.applyDisabledVolumes(Set.of());
        assertEquals(Set.of("core_hull", "abyss_hull"), SkillTree.radii().nodeIdsWithin("root", RadiusSize.LARGE));

        SkillTree.load();
        assertEquals(Set.of("core_hull", "abyss_hull"), SkillTree.radii().nodeIdsWithin("root", RadiusSize.LARGE));
    }

    private static SkillNode node(String id, float treeX, float treeY) {
        return TestTrees.placedUnregistered(id, HULL, treeX, treeY);
    }
}
