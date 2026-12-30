package exiledsector.charts.tree;

import exiledsector.charts.tree.AtlasTreeBodies.Link;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertTrue;

class AtlasWheelRollsTest {

    private static final int SEEDS = 8;
    private static final float LANE_CLEARANCE = 20f;

    private static AtlasTreeBodies shipped() throws Exception {
        return ShippedAtlasTree.load().bodies();
    }

    @Test
    void rolledLanesKeepClearOfLanesTheyShareNoNodeWith() throws Exception {
        AtlasTreeBodies data = shipped();
        List<String> overlaps = new ArrayList<>();
        for (int seed = 0; seed < SEEDS; seed++) {
            AtlasTreeBodies bodies = data.withRolledWheels(new Random(seed));
            for (int index = 0; index < bodies.links().size(); index++) {
                Link link = bodies.links().get(index);
                if (link.path() == data.links().get(index).path()) {
                    continue;
                }
                for (Link other : bodies.links()) {
                    boolean sharesNode = other.first() == link.first() || other.first() == link.second()
                            || other.second() == link.first() || other.second() == link.second();
                    if (!sharesNode && pathsWithin(link.path(), other.path(), LANE_CLEARANCE)) {
                        overlaps.add("seed " + seed + ": " + bodies.bodies().get(link.first()).nodeId() + "-" + bodies.bodies().get(link.second()).nodeId()
                                + " runs over " + bodies.bodies().get(other.first()).nodeId() + "-" + bodies.bodies().get(other.second()).nodeId());
                    }
                }
            }
        }

        assertTrue(overlaps.isEmpty(), String.join("\n", overlaps));
    }

    private static boolean pathsWithin(AtlasLinkPath first, AtlasLinkPath second, float clearance) {
        if (first.minX() - clearance > second.maxX() || second.minX() - clearance > first.maxX()
                || first.minY() - clearance > second.maxY() || second.minY() - clearance > first.maxY()) {
            return false;
        }
        for (int point = 0; point < first.size(); point++) {
            for (int segment = 0; segment + 1 < second.size(); segment++) {
                if (AtlasWheelRolls.toSegment(first.x(point), first.y(point), second.x(segment), second.y(segment), second.x(segment + 1), second.y(segment + 1)) < clearance) {
                    return true;
                }
            }
        }
        return false;
    }
}
