package exiledsector.ui;

import com.fs.starfarer.api.ui.PositionAPI;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ExoshipNodes;
import exiledsector.skills.ResearchStationNodes;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.ui.node.TreeAllocationSession;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

final class TutorialTreeNodes {

    private static final float ON_SCREEN_MARGIN = 120f;

    private final String memberId;
    private final SkillTreeTutorialScreen screen;
    private final TreeAllocationSession session;

    TutorialTreeNodes(String memberId, SkillTreeTutorialScreen screen, TreeAllocationSession session) {
        this.memberId = memberId;
        this.screen = screen;
        this.session = session;
    }

    List<SkillNode> frontier() {
        Set<SkillNode> found = new LinkedHashSet<>();
        for (String allocatedId : allocatedNodeIds()) {
            for (SkillNode neighbour : SkillTree.topology().drawnNeighbours(allocatedId)) {
                if (isReachable(neighbour) && neighbour.getType().getTier() != SkillTier.SOCKET && !session.isAllocated(neighbour)) {
                    found.add(neighbour);
                }
            }
        }
        return new ArrayList<>(found);
    }

    List<ScreenRect> onScreenBounds(List<SkillNode> nodes) {
        List<ScreenRect> found = new ArrayList<>();
        for (SkillNode node : nodes) {
            ScreenRect nodeBounds = screen.nodeBounds(node);
            if (nodeBounds != null && isOnScreen(nodeBounds)) {
                found.add(nodeBounds);
            }
        }
        return found;
    }

    SkillNode nearest(Predicate<SkillNode> wanted) {
        Set<String> visited = new HashSet<>(allocatedNodeIds());
        for (String allocatedId : visited) {
            SkillNode allocated = SkillTree.get(allocatedId);
            if (allocated != null && wanted.test(allocated)) {
                return allocated;
            }
        }
        Deque<String> queue = new ArrayDeque<>(visited);
        while (!queue.isEmpty()) {
            for (SkillNode neighbour : SkillTree.topology().drawnNeighbours(queue.poll())) {
                if (!visited.add(neighbour.getId()) || !isReachable(neighbour)) {
                    continue;
                }
                if (wanted.test(neighbour)) {
                    return neighbour;
                }
                queue.add(neighbour.getId());
            }
        }
        return null;
    }

    boolean isOnScreen(ScreenRect bounds) {
        PositionAPI canvas = screen.canvasPosition();
        return new ScreenRect(canvas.getX(), canvas.getY(), canvas.getWidth(), canvas.getHeight()).inflated(-ON_SCREEN_MARGIN)
                .contains(bounds.centreX(), bounds.centreY());
    }

    private boolean isReachable(SkillNode node) {
        return node.getType().getTier() != SkillTier.ROOT && !session.isHidden(node) && !session.isConcealed(node) && !session.isLocked(node)
                && !ExoshipNodes.isExoship(node) && !ResearchStationNodes.isStationNode(node);
    }

    private Set<String> allocatedNodeIds() {
        return ShipSkillDataManager.get(memberId).getAllocatedNodeIds();
    }
}
