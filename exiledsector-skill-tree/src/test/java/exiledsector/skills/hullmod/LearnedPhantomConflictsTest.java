package exiledsector.skills.hullmod;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LearnedPhantomConflictsTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private final String[] stored = {null};
    private SettingsAPI settings;

    @BeforeEach
    void setUp() throws Exception {
        settings = game.settings();
        when(settings.getHullModSpec(anyString())).thenReturn(mock(HullModSpecAPI.class));
        when(settings.getHullSpec(anyString())).thenReturn(mock(ShipHullSpecAPI.class));
        when(settings.fileExistsInCommon(LearnedPhantomConflicts.COMMON_FILE)).thenAnswer(call -> stored[0] != null);
        when(settings.readTextFileFromCommon(LearnedPhantomConflicts.COMMON_FILE)).thenAnswer(call -> stored[0]);
        doAnswer(call -> {
            stored[0] = call.getArgument(1);
            return null;
        }).when(settings).writeTextFileToCommon(eq(LearnedPhantomConflicts.COMMON_FILE), anyString());
    }

    @Test
    void aLearnedHullModConflictBlocksOnlyShipsCarryingThatHullMod() {
        assertTrue(LearnedPhantomConflicts.learnHullMod("safetyoverrides", "csp_cetanframe"));
        assertFalse(LearnedPhantomConflicts.learnHullMod("safetyoverrides", "csp_cetanframe"));

        assertEquals("csp_cetanframe", LearnedPhantomConflicts.conflictFor("safetyoverrides", "cetan", Set.of("csp_cetanframe")::contains).hullModId());
        assertNull(LearnedPhantomConflicts.conflictFor("safetyoverrides", "wolf", Set.<String>of()::contains));
        assertNull(LearnedPhantomConflicts.conflictFor("fluxbreakers", "cetan", Set.of("csp_cetanframe")::contains));
    }

    @Test
    void aLearnedHullConflictBlocksThatHullWhateverItCarries() {
        LearnedPhantomConflicts.learnHull("safetyoverrides", "gr_nunki");

        assertTrue(LearnedPhantomConflicts.conflictFor("safetyoverrides", "gr_nunki", Set.<String>of()::contains).isWholeHull());
        assertNull(LearnedPhantomConflicts.conflictFor("safetyoverrides", "wolf", Set.<String>of()::contains));
        assertNull(LearnedPhantomConflicts.conflictFor("safetyoverrides", null, Set.<String>of()::contains));
    }

    @Test
    void learnedConflictsSurviveAReloadFromStorage() {
        LearnedPhantomConflicts.learnHullMod("safetyoverrides", "csp_cetanframe");
        LearnedPhantomConflicts.learnHull("safetyoverrides", "gr_nunki");

        LearnedPhantomConflicts.load();

        assertTrue(LearnedPhantomConflicts.conflictFor("safetyoverrides", "gr_nunki", Set.<String>of()::contains).isWholeHull());
        assertEquals("csp_cetanframe", LearnedPhantomConflicts.conflictFor("safetyoverrides", "x", Set.of("csp_cetanframe")::contains).hullModId());
    }

    @Test
    void entriesForModsThatAreNotLoadedAreKeptForWhenTheyComeBack() {
        LearnedPhantomConflicts.learnHullMod("safetyoverrides", "removed_mod");
        when(settings.getHullModSpec("removed_mod")).thenReturn(null);

        LearnedPhantomConflicts.load();

        assertEquals("removed_mod", LearnedPhantomConflicts.conflictFor("safetyoverrides", "x", Set.of("removed_mod")::contains).hullModId());
        assertTrue(stored[0].contains("mod:removed_mod"));
    }

    @Test
    void unreadableStorageLeavesNoConflicts() {
        stored[0] = "{not json";

        LearnedPhantomConflicts.load();

        assertNull(LearnedPhantomConflicts.conflictFor("safetyoverrides", "gr_nunki", Set.<String>of()::contains));
    }
}
