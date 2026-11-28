package exiledsector.charts.officer;

import exiledsector.charts.officer.turn.OfficerBoons;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class OfficerRollsTest {

    private static final FlagshipCatalogue CATALOGUE = (factionId, rankOrder, rankCount, random) -> new FlagshipCatalogue.Flagship("eagle", "eagle_Assault");

    @Test
    void missingRollsFallBackToRollingNothing() {
        OfficerRolls rolls = new OfficerRolls(null, null, null, null, null);

        assertEquals(OfficerRolls.NONE, rolls);
        assertSame(FlagshipCatalogue.NONE, rolls.catalogue());
        assertSame(StartingItemRoll.NONE, rolls.startingItems());
        assertSame(ScavengeRoll.NONE, rolls.scavenges());
        assertSame(OfficerBoons.NONE, rolls.boons());
        assertSame(TrophyRefit.NONE, rolls.refits());
    }

    @Test
    void aCatalogueAloneRollsFlagshipsAndNothingElse() {
        OfficerRolls rolls = OfficerRolls.of(CATALOGUE);

        assertSame(CATALOGUE, rolls.catalogue());
        assertEquals(new OfficerRolls(CATALOGUE, null, null, null, null), rolls);
    }
}
