package exiledsector.skills.skilleffect.logistics;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FleetContributionsTest {

    private static final String KEY = "contribution";

    private static FleetMemberAPI member(float contribution, boolean mothballed) {
        return FleetContributors.member(KEY, contribution, mothballed);
    }

    @Test
    void activeShipsAddTheirContributionsAndMothballedShipsAddNothing() {
        assertEquals(-3f, FleetContributions.sum(List.of(member(4f, false), member(-7f, false), member(100f, true)), KEY), 0.001f);
        assertEquals(0f, FleetContributions.sum(List.of(), KEY));
    }

    @Test
    void theLargestPositiveContributionIgnoresNegativesAndMothballedShips() {
        assertEquals(4f, FleetContributions.largestPositive(List.of(member(4f, false), member(-7f, false), member(100f, true)), KEY), 0.001f);
        assertEquals(0f, FleetContributions.largestPositive(List.of(member(-7f, false)), KEY));
    }

    @Test
    void theLargestMagnitudeContributionKeepsItsSign() {
        assertEquals(-7f, FleetContributions.largestMagnitude(List.of(member(4f, false), member(-7f, false), member(-100f, true)), KEY), 0.001f);
        assertEquals(0f, FleetContributions.largestMagnitude(List.of(), KEY));
    }
}
