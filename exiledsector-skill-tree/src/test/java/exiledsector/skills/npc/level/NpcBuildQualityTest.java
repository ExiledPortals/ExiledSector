package exiledsector.skills.npc.level;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
    void lowQualityBuildsCutAtHalfStrengthAndOtherBuildsAtFullStrength() {
        assertEquals(0.6f, NpcBuildQuality.LOW.cutToFraction(OFF_FOCUS_FRACTION), TOLERANCE);
        assertEquals(0.65f, NpcBuildQuality.LOW.cutToFraction(OFF_LAYER_FRACTION), TOLERANCE);
        assertEquals(OFF_LAYER_FRACTION, NpcBuildQuality.ELITE.cutToFraction(OFF_LAYER_FRACTION), TOLERANCE);
        assertEquals(OFF_FOCUS_FRACTION, NpcBuildQuality.FACTION.cutToFraction(OFF_FOCUS_FRACTION), TOLERANCE);
        assertEquals(OFF_FOCUS_FRACTION, NpcBuildQuality.ELITE.cutToFraction(OFF_FOCUS_FRACTION), TOLERANCE);
    }

    @Test
    void powerIsIgnoredByLowBuildsFollowedHalfwayByFactionBuildsAndFullyByEliteBuilds() {
        assertEquals(List.of(1f, 1f), List.of(NpcBuildQuality.LOW.powerMultiplier(0.6f), NpcBuildQuality.LOW.powerMultiplier(1.6f)));
        assertEquals(0.8f, NpcBuildQuality.FACTION.powerMultiplier(0.6f), TOLERANCE);
        assertEquals(1.3f, NpcBuildQuality.FACTION.powerMultiplier(1.6f), TOLERANCE);
        assertEquals(0.6f, NpcBuildQuality.ELITE.powerMultiplier(0.6f), TOLERANCE);
        assertEquals(1.6f, NpcBuildQuality.ELITE.powerMultiplier(1.6f), TOLERANCE);
    }

    @Test
    void higherQualityBuildsSharpenGoalWeightsMore() {
        assertEquals(8d, NpcBuildQuality.LOW.sharpened(4d), TOLERANCE);
        assertEquals(16d, NpcBuildQuality.FACTION.sharpened(4d), TOLERANCE);
        assertEquals(32d, NpcBuildQuality.ELITE.sharpened(4d), TOLERANCE);
        assertEquals(0d, NpcBuildQuality.ELITE.sharpened(-1d));
    }

    @Test
    void onlyEliteBuildsRefuseOffFocusNodesAndOnlyLowBuildsIgnoreTheFocus() {
        assertEquals(List.of(true, true, false), List.of(NpcBuildQuality.LOW.takesOffFocusNodes(), NpcBuildQuality.FACTION.takesOffFocusNodes(),
                NpcBuildQuality.ELITE.takesOffFocusNodes()));
        assertFalse(NpcBuildQuality.LOW.followsFocus());
        assertTrue(NpcBuildQuality.FACTION.followsFocus() && NpcBuildQuality.ELITE.followsFocus());
    }
}
