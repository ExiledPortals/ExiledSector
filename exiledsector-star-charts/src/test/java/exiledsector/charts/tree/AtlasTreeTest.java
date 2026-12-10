package exiledsector.charts.tree;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.charts.ChartTables;
import exiledsector.charts.atlas.AtlasEffects;
import exiledsector.charts.atlas.AtlasGenerator;
import exiledsector.charts.atlas.AtlasModifier;
import exiledsector.charts.atlas.AtlasRuntime;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.testkit.TestGame;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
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
    void theChartLinesAreTheAllocatedNodesLinesSummedPerEffect() {
        assertEquals(List.of(), AtlasTree.chartLines(state));

        state.addAtlasPoints(3);
        AtlasTree.allocatePath(state, data.node("c"));

        assertEquals(List.of(new AppliedEffect(ChartModifier.CHART_ITEM_PERCENT, 20f)), AtlasTree.chartLines(state));
    }

    @Test
    void namedNodesGiveTheirChartLinesWithoutAPathOrPoints() {
        assertEquals(List.of(new AppliedEffect(ChartModifier.CHART_ITEM_PERCENT, 20f)), AtlasTree.chartLinesOf(List.of("b", "d", "not_a_node")));
        assertEquals(List.of(), AtlasTree.chartLinesOf(List.of()));
    }

    @Test
    void atlasLinesAreSummedApartFromTheChartLines() {
        assertEquals(AtlasEffects.NONE, AtlasTree.atlasEffects(state));

        state.addAtlasPoints(3);
        AtlasTree.allocatePath(state, data.node("c"));

        assertEquals(1, AtlasTree.atlasEffects(state).count(AtlasModifier.ATLAS_VISIBILITY_LANES));
        assertTrue(AtlasTree.chartLines(state).stream().allMatch(line -> line.effect() == ChartModifier.CHART_ITEM_PERCENT));
    }

    @Test
    void theAtlasGeneratorIsRebuiltOnlyWhenTheAllocatedAtlasLinesChange() {
        SectorAPI sector = mock(SectorAPI.class);
        when(sector.getPersistentData()).thenReturn(new HashMap<>(Map.of(AtlasState.PERSISTENT_KEY, state)));
        AtlasGenerator before = AtlasRuntime.generator(sector);
        state.addAtlasPoints(3);
        AtlasTree.allocatePath(state, data.node("b"));
        assertSame(before, AtlasRuntime.generator(sector));

        AtlasTree.allocate(state, data.node("c"));
        AtlasGenerator after = AtlasRuntime.generator(sector);
        assertNotSame(before, after);
        assertEquals(1, after.effects().count(AtlasModifier.ATLAS_VISIBILITY_LANES));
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
    void everyAtlasCanSpendEveryEarnedPointOnItsOwnNodes() {
        state.addAtlasPoints(3);
        AtlasTree.allocatePath(state, data.node("c"));

        state.selectAtlasLoadout(1);

        assertFalse(AtlasTree.allocation(state).isAllocated("a"));
        assertEquals(3, AtlasTree.unspentPoints(state, AtlasTree.allocation(state)));
        assertTrue(AtlasTree.allocatePath(state, data.node("c")));
        assertTrue(AtlasTree.refund(state, data.node("c")));
        assertEquals(2, AtlasTree.spentPoints(state, 1));
        assertEquals(3, AtlasTree.spentPoints(state, 0));
        assertEquals(0, AtlasTree.spentPoints(state, 2));
    }

    @Test
    void switchingAtlasSwitchesTheAtlasLinesTheGeneratorUses() {
        SectorAPI sector = mock(SectorAPI.class);
        when(sector.getPersistentData()).thenReturn(new HashMap<>(Map.of(AtlasState.PERSISTENT_KEY, state)));
        state.addAtlasPoints(3);
        AtlasTree.allocatePath(state, data.node("c"));
        assertEquals(1, AtlasRuntime.generator(sector).effects().count(AtlasModifier.ATLAS_VISIBILITY_LANES));

        state.selectAtlasLoadout(2);
        assertEquals(AtlasEffects.NONE, AtlasRuntime.generator(sector).effects());

        state.selectAtlasLoadout(0);
        assertEquals(1, AtlasRuntime.generator(sector).effects().count(AtlasModifier.ATLAS_VISIBILITY_LANES));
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

    @Test
    void atlasSkillPointsStopAtOneHundred() {
        state.addAtlasPoints(150);

        assertEquals(AtlasState.MAX_ATLAS_SKILL_POINTS, state.earnedAtlasPoints());
    }

    @Test
    void onlyThePointsUnderTheCompletedTiersCapCanBeSpent() throws Exception {
        ChartTiers.register(ChartTables.csvRows(ChartTiers.PATH));
        state.addAtlasPoints(40);
        state.clearTier(1);

        assertEquals(33, AtlasTree.unspentPoints(state, AtlasTree.allocation(state)));
    }
}
