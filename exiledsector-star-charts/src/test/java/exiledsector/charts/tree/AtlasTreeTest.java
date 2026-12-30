package exiledsector.charts.tree;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.charts.atlas.AtlasEffects;
import exiledsector.charts.atlas.AtlasModifier;
import exiledsector.charts.atlas.AtlasRuntime;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.run.ChartRun;
import exiledsector.testkit.TestGame;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AtlasTreeTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private AtlasTreeData data;
    private AtlasState state;

    @BeforeEach
    void setUp() throws Exception {
        JSONObject types = new JSONObject(AtlasTreeFixtures.TYPES);
        JSONObject tree = new JSONObject(AtlasTreeFixtures.TREE);
        SettingsAPI settings = game.settings();
        when(settings.loadJSON(AtlasTreeData.TYPES_PATH)).thenReturn(types);
        when(settings.loadJSON(AtlasTreeData.TREE_PATH)).thenReturn(tree);
        AtlasTreeData.load();
        data = AtlasTreeData.get();
        state = new AtlasState(1L);
    }

    @Test
    void allocatingSpendsAnAtlasSkillPointAndNeedsOne() {
        assertFalse(AtlasTree.allocate(state, data.node("a")));

        state.addAtlasPoints(1);

        assertTrue(AtlasTree.allocate(state, data.node("a")));
        assertEquals(Set.of("a"), state.atlasTreeNodeIds());
        assertEquals(0, AtlasTree.unspentPoints(state, AtlasTree.allocation(state)));
        assertFalse(AtlasTree.allocate(state, data.node("b")));
    }

    @Test
    void aPathIsAllocatedOnlyWhenEveryNodeOnItCanBePaidFor() {
        state.addAtlasPoints(2);
        assertFalse(AtlasTree.allocatePath(state, data.node("c")));

        state.addAtlasPoints(1);

        assertTrue(AtlasTree.allocatePath(state, data.node("c")));
        assertEquals(Set.of("a", "b", "c"), state.atlasTreeNodeIds());
    }

    @Test
    void refundingGivesThePointBackButNeverStrandsANode() {
        state.addAtlasPoints(3);
        AtlasTree.allocatePath(state, data.node("c"));

        assertFalse(AtlasTree.refund(state, data.node("a")));
        assertTrue(AtlasTree.refund(state, data.node("c")));

        assertEquals(Set.of("a", "b"), state.atlasTreeNodeIds());
        assertEquals(1, AtlasTree.unspentPoints(state, AtlasTree.allocation(state)));
    }

    @Test
    void aRunOpenedBeforeAtlasesExistedRevealsWithTheFirstAtlas() {
        SectorAPI sector = mock(SectorAPI.class);
        when(sector.getPersistentData()).thenReturn(new HashMap<>(Map.of(AtlasState.PERSISTENT_KEY, state)));
        state.addAtlasPoints(3);
        AtlasTree.allocatePath(state, data.node("c"));
        state.selectAtlasLoadout(1);
        ChartRun oldRun = new ChartRun("oldRun", "hyperspace", 0f, 0f, 1);
        ChartRun lockedRun = new ChartRun("lockedRun", "hyperspace", 0f, 0f, 1);
        lockedRun.recordAtlasMapEffects(AtlasEffects.NONE);

        assertEquals(1, AtlasRuntime.generatorFor(sector, oldRun).effects().count(AtlasModifier.ATLAS_VISIBILITY_LANES));
        assertEquals(AtlasEffects.NONE, AtlasRuntime.generatorFor(sector, lockedRun).effects());
        assertEquals(1, AtlasTree.atlasEffects(state, 0).count(AtlasModifier.ATLAS_VISIBILITY_LANES));
        assertEquals(AtlasEffects.NONE, AtlasTree.atlasEffects(state));
    }
}
