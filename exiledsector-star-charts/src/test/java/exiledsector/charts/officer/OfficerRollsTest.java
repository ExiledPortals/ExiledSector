package exiledsector.charts.officer;

import exiledsector.charts.officer.turn.OfficerBoons;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class OfficerRollsTest {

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
}
