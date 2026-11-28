package exiledsector.ui.stardust;

import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.layout.SkillNodeDecoration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class StardustMotionTest {

    private static final float NEAREST_SHARE = StardustLayout.MIN_ORBIT_SHARE - StardustLayout.MAX_DRIFT_SHARE;
    private static final float FARTHEST_SHARE = StardustLayout.MAX_ORBIT_SHARE + StardustLayout.MAX_DRIFT_SHARE;

    @Test
    void motesDriftOutsideTheRingButStayCloseToTheNode() {
        float[] offset = new float[2];
        for (StardustMote mote : sampleMotes()) {
            for (int step = 0; step < 2000; step++) {
                StardustMotion.place(mote, step * 0.137f, offset);
                float distance = (float) Math.hypot(offset[0], offset[1]);
                assertTrue(distance > 1f, "inside the ring: " + distance);
                assertTrue(distance >= NEAREST_SHARE - 1e-4f && distance <= FARTHEST_SHARE + 1e-4f, "distance " + distance);
            }
        }
    }

    @Test
    void motesMoveSmoothlyFromFrameToFrame() {
        float[] before = new float[2];
        float[] after = new float[2];
        float frameSeconds = 1f / 60f;
        for (StardustMote mote : sampleMotes()) {
            for (int step = 0; step < 600; step++) {
                float atSeconds = step * 0.5f;
                StardustMotion.place(mote, atSeconds, before);
                StardustMotion.place(mote, atSeconds + frameSeconds, after);
                float moved = (float) Math.hypot(after[0] - before[0], after[1] - before[1]);
                assertTrue(moved < 0.05f, "jumped " + moved);
            }
        }
    }

    @Test
    void motesAlwaysTwinkleWithinTheirBrightnessRange() {
        for (StardustMote mote : sampleMotes()) {
            for (int step = 0; step < 500; step++) {
                float twinkle = StardustMotion.twinkle(mote, step * 0.071f);
                assertTrue(twinkle >= StardustMotion.DIMMEST_TWINKLE - 1e-4f && twinkle <= StardustMotion.BRIGHTEST_TWINKLE + 1e-4f);
            }
        }
    }

    @Test
    void flashesAreFaintBlipsThatAreUsuallyOff() {
        int samples = 0;
        int flashing = 0;
        for (StardustMote mote : sampleMotes()) {
            for (int step = 0; step < 4000; step++) {
                float flash = StardustMotion.flash(mote, step * 0.05f);
                assertTrue(flash >= 0f && flash <= 1f);
                samples++;
                if (flash > 0f) {
                    flashing++;
                }
            }
        }
        assertTrue(flashing > 0, "never flashed");
        assertTrue(flashing < samples * 0.1f, "flashing " + flashing + " of " + samples);
    }

    private static List<StardustMote> sampleMotes() {
        List<StardustMote> motes = new ArrayList<>();
        for (String nodeId : List.of("stardust_regeneration_3", "dream_eater_1", "stardust_regeneration_1", "stargazer_wormhole_1", "armor_40")) {
            SkillType type = new SkillType.Builder(nodeId + "_type", nodeId, "a.png", SkillTier.NOTABLE).build();
            motes.addAll(StardustLayout.motesFor(new SkillNode(nodeId, type, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of("stargazer"))));
        }
        return motes;
    }
}
