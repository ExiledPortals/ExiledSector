package exiledsector.persistence;

import exiledsector.ExiledSectorModPlugin;
import exiledsector.ModTestSaves;
import exiledsector.testkit.SavedClassGuard;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModSavedClassesTest {

    private static final Map<String, String> NEVER_SAVED = Map.of(
            "exiledsector.harness.HarnessRun", "added as a transient sector script");

    @Test
    void everyClassTheModModuleSavesStillLoadsUnderEveryNameAReleaseSavedItUnder() {
        SavedClassGuard guard = new SavedClassGuard(ExiledSectorModPlugin.class, NEVER_SAVED);
        assertEquals(List.of(), guard.problems(SavedClassGuard.withCoreRecords(List.of()), ModTestSaves.withPlugin()));
    }
}
