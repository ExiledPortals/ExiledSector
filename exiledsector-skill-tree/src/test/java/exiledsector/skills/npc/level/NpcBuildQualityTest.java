package exiledsector.skills.npc.level;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcBuildQualityTest {

    private static final float TOLERANCE = 0.0001f;
    private static final float OFF_FOCUS_FRACTION = 0.2f;
    private static final float OFF_LAYER_FRACTION = 0.3f;

    @Test
    void theEliteBuildChanceGrowsWithTheSquareOfTheEliteShare() {
        assertEquals(List.of(0f, 0.0625f, 0.25f, 1f, 1f),
                List.of(NpcBuildQuality.eliteChance(0f), NpcBuildQuality.eliteChance(0.25f), NpcBuildQuality.eliteChance(0.5f),
                        NpcBuildQuality.eliteChance(1f), NpcBuildQuality.eliteChance(3f)));
    }

    @Test
    void qualitiesReadByNameAndTheOldEliteNameReadsAsUncapped() {
        assertEquals(List.of(NpcBuildQuality.LOW, NpcBuildQuality.FACTION, NpcBuildQuality.UNCAPPED, NpcBuildQuality.UNCAPPED),
                List.of(NpcBuildQuality.named("LOW"), NpcBuildQuality.named("FACTION"), NpcBuildQuality.named("UNCAPPED"), NpcBuildQuality.named("ELITE")));
        assertNull(NpcBuildQuality.named("SUPREME"));
    }

    @Test
    void lowQualityBuildsCutAtHalfStrengthAndOtherBuildsAtFullStrength() {
        assertEquals(0.6f, NpcBuildQuality.LOW.cutToFraction(OFF_FOCUS_FRACTION), TOLERANCE);
        assertEquals(0.65f, NpcBuildQuality.LOW.cutToFraction(OFF_LAYER_FRACTION), TOLERANCE);
        assertEquals(OFF_LAYER_FRACTION, NpcBuildQuality.UNCAPPED.cutToFraction(OFF_LAYER_FRACTION), TOLERANCE);
        assertEquals(OFF_FOCUS_FRACTION, NpcBuildQuality.FACTION.cutToFraction(OFF_FOCUS_FRACTION), TOLERANCE);
        assertEquals(OFF_FOCUS_FRACTION, NpcBuildQuality.UNCAPPED.cutToFraction(OFF_FOCUS_FRACTION), TOLERANCE);
    }

    @Test
    void powerIsIgnoredByLowBuildsFollowedHalfwayByFactionBuildsAndMostByUncappedBuilds() {
        assertEquals(List.of(1f, 1f), List.of(NpcBuildQuality.LOW.powerMultiplier(0.6f), NpcBuildQuality.LOW.powerMultiplier(1.6f)));
        assertEquals(0.8f, NpcBuildQuality.FACTION.powerMultiplier(0.6f), TOLERANCE);
        assertEquals(1.3f, NpcBuildQuality.FACTION.powerMultiplier(1.6f), TOLERANCE);
        assertEquals(0.4f, NpcBuildQuality.UNCAPPED.powerMultiplier(0.6f), TOLERANCE);
        assertEquals(1.9f, NpcBuildQuality.UNCAPPED.powerMultiplier(1.6f), TOLERANCE);
    }

    @Test
    void higherQualityBuildsSharpenGoalWeightsMore() {
        assertEquals(4d, NpcBuildQuality.LOW.sharpened(4d), TOLERANCE);
        assertEquals(16d, NpcBuildQuality.FACTION.sharpened(4d), TOLERANCE);
        assertEquals(32d, NpcBuildQuality.UNCAPPED.sharpened(4d), TOLERANCE);
        assertEquals(0d, NpcBuildQuality.UNCAPPED.sharpened(-1d));
    }

    @Test
    void onlyUncappedBuildsRefuseOffFocusNodesAndOnlyLowBuildsIgnoreTheFocus() {
        assertEquals(List.of(true, true, false), List.of(NpcBuildQuality.LOW.takesOffFocusNodes(), NpcBuildQuality.FACTION.takesOffFocusNodes(),
                NpcBuildQuality.UNCAPPED.takesOffFocusNodes()));
        assertFalse(NpcBuildQuality.LOW.followsFocus());
        assertTrue(NpcBuildQuality.FACTION.followsFocus() && NpcBuildQuality.UNCAPPED.followsFocus());
    }
}
