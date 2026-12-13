package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.AffinityScaling;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class NpcRouteScoresTest {

    private static final double SCALED_NODE_WORTH = 2d;
    private static final double STEP_SCORE = NpcAffinityValue.PLAIN_TRAVEL_SCORE + SCALED_NODE_WORTH * NpcAffinityValue.SCALED_NODE_SHARE_PER_STEP;
    private static final SkillType ONE_LOW_TECH_STEP = type("low_tech_affinity", SkillTier.SMALL)
            .effects(List.of(new SkillTypeEffect(SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT, AffinityScaling.LARGE_STEP))).build();
    private static final SkillType SCALED_ARMOUR = type("armour_per_low_tech", SkillTier.NOTABLE)
            .effects(List.of(new SkillTypeEffect(SpecialSkillEffect.ARMOR_PERCENT_PER_LOW_TECH_AFFINITY, 5f))).build();
    private static final SkillType PLAIN = type("plain", SkillTier.SMALL).build();

    private static final class ChainTree implements NpcRouteScores.RouteTree {

        private final Map<String, String> parentById = new HashMap<>();
        private final Map<String, SkillType> typeById = new HashMap<>();
        private final Map<String, Double> scoreById = new HashMap<>();
        private final Set<String> placedIds = new HashSet<>();
        private final Set<String> jumpIds = new HashSet<>();
        private String last;

        ChainTree placedStart(String nodeId) {
            placedIds.add(nodeId);
            last = nodeId;
            return this;
        }

        ChainTree then(String nodeId, SkillType type, double nodeScore) {
            parentById.put(nodeId, last);
            typeById.put(nodeId, type);
            scoreById.put(nodeId, nodeScore);
            last = nodeId;
            return this;
        }

        ChainTree jumpThen(String nodeId) {
            jumpIds.add(nodeId);
            return then(nodeId, PLAIN, 100d);
        }

        @Override
        public String parent(String nodeId) {
            return parentById.get(nodeId);
        }

        @Override
        public boolean placed(String nodeId) {
            return placedIds.contains(nodeId);
        }

        @Override
        public boolean jump(String nodeId) {
            return jumpIds.contains(nodeId);
        }

        @Override
        public SkillType effectiveType(String nodeId) {
            return typeById.get(nodeId);
        }

        @Override
        public double nodeScore(String nodeId) {
            return scoreById.get(nodeId);
        }
    }

    private static NpcAffinityValue holdingScaledArmour() {
        NpcAffinityValue affinityValue = new NpcAffinityValue(HullSize.CRUISER);
        affinityValue.record(SCALED_ARMOUR);
        return affinityValue;
    }

    @Test
    void aRouteAddsEachNodesScoreUpToThePlacedTreeAndJumpsAddNothing() {
        ChainTree tree = new ChainTree().placedStart("root").then("a", PLAIN, 1.5d).jumpThen("jump").then("b", PLAIN, 0.25d)
                .then("affinity", ONE_LOW_TECH_STEP, 9d);
        NpcRouteScores routeScores = new NpcRouteScores(tree, holdingScaledArmour(), type -> SCALED_NODE_WORTH);

        assertEquals(1.5d, routeScores.routeScore("a"), 1e-9);
        assertEquals(1.5d, routeScores.routeScore("jump"), 1e-9);
        assertEquals(1.75d + STEP_SCORE, routeScores.routeScore("affinity"), 1e-9);
    }

    @Test
    void routeAffinityCarriesAlongTheRouteSoEveryWholeStepScores() {
        ChainTree tree = new ChainTree().placedStart("root").then("first", ONE_LOW_TECH_STEP, 0d).then("second", ONE_LOW_TECH_STEP, 0d);
        NpcRouteScores routeScores = new NpcRouteScores(tree, holdingScaledArmour(), type -> SCALED_NODE_WORTH);

        assertEquals(2 * STEP_SCORE, routeScores.routeScore("second"), 1e-9);
    }

    @Test
    void aSixtyNodeRouteExtendsTheAffinityTotalsOncePerNodeHoweverOftenItIsScored() {
        int routeLength = 60;
        ChainTree tree = new ChainTree().placedStart("root");
        for (int i = 1; i <= routeLength; i++) {
            tree.then("n" + i, ONE_LOW_TECH_STEP, 0d);
        }
        NpcAffinityValue affinityValue = spy(holdingScaledArmour());
        NpcRouteScores routeScores = new NpcRouteScores(tree, affinityValue, type -> SCALED_NODE_WORTH);

        for (int pass = 0; pass < 3; pass++) {
            for (int i = routeLength; i >= 1; i--) {
                routeScores.routeScore("n" + i);
            }
        }

        verify(affinityValue, times(routeLength)).extend(any(), any());
        assertEquals(routeLength * STEP_SCORE, routeScores.routeScore("n" + routeLength), 1e-6);
    }
}
