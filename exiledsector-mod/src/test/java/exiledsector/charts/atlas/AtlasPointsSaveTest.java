package exiledsector.charts.atlas;

import exiledsector.ModTestSaves;
import exiledsector.charts.ChartTables;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AtlasPointsSaveTest {

    private static final Path ATLAS_BEFORE_ALIAS = Path.of("exiledsector-mod/src/test/resources/save_fixture_atlas_before_alias.xml");
    private static final String SAVED_POINTS = "<atlasPoints>5</atlasPoints>";

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() throws Exception {
        ChartTiers.register(ChartTables.csvRows(ChartTiers.PATH));
    }

    private AtlasState loadSavedBeforeTheCaps(int earnedPoints, int allocatedNodes) throws IOException {
        String allocated = IntStream.range(0, allocatedNodes).mapToObj(node -> "<string>node_" + node + "</string>")
                .collect(Collectors.joining("", "<atlasTreeNodeIds class=\"tree-set\">", "</atlasTreeNodeIds>"));
        String written = Files.readString(ATLAS_BEFORE_ALIAS, StandardCharsets.UTF_8)
                .replace(SAVED_POINTS, "<atlasPoints>" + earnedPoints + "</atlasPoints>" + allocated);
        Map<?, ?> saved = (Map<?, ?>) ModTestSaves.withPlugin().fromXML(written);
        game.persistentData().put(AtlasState.PERSISTENT_KEY, saved.get(AtlasState.PERSISTENT_KEY));
        return AtlasState.get(game.sector());
    }

    @Test
    void anOldSaveKeepsEveryPointItAlreadySpentAndHoldsTheRest() throws IOException {
        AtlasState state = loadSavedBeforeTheCaps(50, 40);

        assertEquals(50, state.earnedAtlasPoints());
        assertEquals(40, state.atlasTreeNodeIds().size());
        assertEquals(40, AtlasPoints.available(state));
        assertEquals(10, AtlasPoints.held(state));

        state.clearTier(6);

        assertEquals(50, AtlasPoints.available(state));
    }

    @Test
    void anOldSaveThatSpentLessThanTheCapHoldsOnlyThePointsPastIt() throws IOException {
        AtlasState state = loadSavedBeforeTheCaps(50, 10);

        assertEquals(33, AtlasPoints.available(state));
        assertEquals(17, AtlasPoints.held(state));
        assertEquals(10, state.atlasTreeNodeIds().size());
    }

    @Test
    void pointsAnOldSaveHadSpentStayUsableAfterTheirNodesAreRefunded() throws IOException {
        AtlasState state = loadSavedBeforeTheCaps(50, 40);
        state.setAtlasTreeNodeIds(List.of());

        AtlasState reloaded = AtlasState.get(game.sector());

        assertEquals(40, AtlasPoints.available(reloaded));
    }
}
