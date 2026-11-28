package exiledsector.ui.stardust;

import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.layout.SkillNodeDecoration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static exiledsector.ui.infestation.InfestationHash.TWO_PI;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StardustLayoutTest {

    @Test
    void onlyStargazerNodesOutsideTheRootsGetAStardustCloud() {
        SkillNode stargazerSmall = node("stardust_regeneration_3", SkillTier.SMALL, "stargazer");
        SkillNode stargazerNotable = node("dream_eater_1", SkillTier.NOTABLE, "stargazer");
        SkillNode nightcrossSmall = node("armor_12", SkillTier.SMALL, "nightcross");
        SkillNode untagged = node("flux_3", SkillTier.SMALL);
        SkillNode stargazerRoot = node("root_stargazer", SkillTier.ROOT, "stargazer");

        Set<String> clouded = StardustLayout.cloudsOf(List.of(stargazerSmall, stargazerNotable, nightcrossSmall, untagged, stargazerRoot)).keySet();

        assertEquals(Set.of("stardust_regeneration_3", "dream_eater_1"), clouded);
        assertFalse(StardustLayout.isStargazer(null));
    }

    @Test
    void smallNodesGetFiveOrSixMotesAndLargerNodesSevenOrEight() {
        for (int step = 0; step < 100; step++) {
            float share = step / 100f;
            int small = StardustLayout.moteCount(SkillTier.SMALL, share);
            int notable = StardustLayout.moteCount(SkillTier.NOTABLE, share);
            assertTrue(small >= 5 && small <= 6, "small " + small);
            assertTrue(notable >= 7 && notable <= 8, "notable " + notable);
        }
        assertEquals(5, StardustLayout.moteCount(SkillTier.SMALL, 0f));
        assertEquals(8, StardustLayout.moteCount(SkillTier.KEYSTONE, 0.999f));
    }

    @Test
    void theSameNodeAlwaysGetsTheSameMotes() {
        SkillNode stargazer = node("stardust_regeneration_3", SkillTier.SMALL, "stargazer");

        assertEquals(StardustLayout.motesFor(stargazer), StardustLayout.motesFor(node("stardust_regeneration_3", SkillTier.SMALL, "stargazer")));
    }

    @Test
    void motesStartSpreadAroundTheNodeWithinTheirRanges() {
        for (String nodeId : List.of("stardust_regeneration_3", "dream_eater_1", "stardust_regeneration_1", "stargazer_wormhole_1")) {
            List<StardustMote> motes = StardustLayout.motesFor(node(nodeId, SkillTier.NOTABLE, "stargazer"));
            float previousPhase = -1f;
            for (StardustMote mote : motes) {
                assertTrue(mote.orbitPhase() > previousPhase && mote.orbitPhase() < TWO_PI, nodeId + " phase " + mote.orbitPhase());
                previousPhase = mote.orbitPhase();
                assertTrue(mote.orbitShare() >= StardustLayout.MIN_ORBIT_SHARE && mote.orbitShare() <= StardustLayout.MAX_ORBIT_SHARE);
                assertTrue(mote.sizeShare() >= StardustLayout.MIN_SIZE_SHARE && mote.sizeShare() <= StardustLayout.MAX_SIZE_SHARE);
                assertTrue(mote.tintIndex() >= 0 && mote.tintIndex() < StardustPalette.size());
                assertTrue(mote.orbitSeconds() > 0f && mote.flashSeconds() > 0f);
            }
        }
    }

    private static SkillNode node(String nodeId, SkillTier tier, String... tags) {
        SkillType type = new SkillType.Builder(nodeId + "_type", nodeId, "a.png", tier).build();
        return new SkillNode(nodeId, type, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of(tags));
    }
}
