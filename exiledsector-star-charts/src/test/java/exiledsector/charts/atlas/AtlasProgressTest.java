package exiledsector.charts.atlas;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.charts.ChartIds;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.run.ChartRun;
import exiledsector.items.ItemUnlock;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AtlasProgressTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void completingARunRecordsItsClearedTierOnceTheSystemIsCleared() {
        SectorAPI sector = game.sector();
        AtlasState state = new AtlasState(TestBorders.SEED);
        game.persistentData().put(AtlasState.PERSISTENT_KEY, state);
        AtlasCell cell = new AtlasCell(2, 0);
        ChartRun run = new ChartRun("progressRun", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordContent(new ChartContent(5, "hegemony", "boss", 4, 6));
        run.recordAtlasNode(new AtlasRunNode(cell.pack(), "hegemony", List.of(), List.of()));

        AtlasProgress.completed(sector, run, null);

        assertTrue(state.isCompleted(cell));
        assertEquals(5, ItemUnlock.highestClearedChartTier(sector));
    }

    @Test
    void aCompletedRunRevealsWithTheAtlasItWasOpenedWithNotTheOneSelectedNow() {
        SectorAPI sector = game.sector();
        AtlasState state = new AtlasState(TestBorders.SEED);
        game.persistentData().put(AtlasState.PERSISTENT_KEY, state);
        AtlasCell cell = new AtlasCell(2, 0);
        AtlasEffects openedWith = AtlasEffects.of(List.of(new AtlasEffects.Line(AtlasModifier.ATLAS_VISIBILITY_LANES, 1f)));
        ChartRun run = new ChartRun("lockedRun", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordContent(new ChartContent(5, "hegemony", "boss", 4, 6));
        run.recordAtlasNode(new AtlasRunNode(cell.pack(), "hegemony", List.of(), List.of()));
        run.recordAtlasMapEffects(openedWith);

        AtlasProgress.completed(sector, run, null);

        assertEquals(openedWith, run.atlasMapEffects());
        assertEquals(openedWith, state.completedWith(cell));
        assertEquals(AtlasEffects.NONE, AtlasRuntime.generator(sector).effects());
    }
}
