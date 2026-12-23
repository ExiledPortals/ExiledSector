package exiledsector.ui.refit.filter;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NameMatchTest {

    @Test
    void aBlankSearchMatchesEverything() {
        assertTrue(NameMatch.matches("  ", "Heavy Blaster", List.of()));
    }

    @Test
    void partOfTheNameMatchesInAnyCase() {
        assertTrue(NameMatch.matches("BLAST", "Heavy Blaster", List.of()));
    }

    @Test
    void wordInitialsMatch() {
        assertTrue(NameMatch.matches("hb", "Heavy Blaster", List.of()));
    }

    @Test
    void lettersScatteredInsideWordsDoNotMatch() {
        assertFalse(NameMatch.matches("lse", "Heavy Blaster", List.of()));
    }

    @Test
    void lettersMissingFromTheNameNeverMatch() {
        assertEquals(NameMatch.NO_MATCH, NameMatch.score("xyz", "Heavy Blaster"));
    }

    @Test
    void theMakerOrModCanMatchInstead() {
        assertTrue(NameMatch.matches("midline", "Heavy Mauler", List.of("Midline")));
    }

    @Test
    void aPrefixBeatsAMatchInsideTheName() {
        assertTrue(NameMatch.score("ion", "Ion Cannon") > NameMatch.score("ion", "Heavy Ion Beam"));
    }

    @Test
    void aContainedMatchBeatsScatteredLetters() {
        assertTrue(NameMatch.score("lance", "Tachyon Lance") > NameMatch.score("lance", "Light Assault Gun Nanoforge Cannon Ex"));
    }
}
