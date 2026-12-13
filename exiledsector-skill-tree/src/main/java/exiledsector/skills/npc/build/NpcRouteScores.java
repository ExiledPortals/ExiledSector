package exiledsector.skills.npc.build;

import exiledsector.skills.SkillType;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.function.ToDoubleFunction;

final class NpcRouteScores {

    interface RouteTree {

        String parent(String nodeId);

        boolean placed(String nodeId);

        boolean jump(String nodeId);

        SkillType effectiveType(String nodeId);

        double nodeScore(String nodeId);
    }

    private record RoutePoint(double routeScore, NpcAffinityValue.RouteAffinity affinity) {
    }

    private final RouteTree routeTree;
    private final NpcAffinityValue affinityValue;
    private final ToDoubleFunction<SkillType> scaledNodeWorth;
    private final Map<String, RoutePoint> pointByNodeId = new HashMap<>();
    private final RoutePoint start;

    NpcRouteScores(RouteTree routeTree, NpcAffinityValue affinityValue, ToDoubleFunction<SkillType> scaledNodeWorth) {
        this.routeTree = routeTree;
        this.affinityValue = affinityValue;
        this.scaledNodeWorth = scaledNodeWorth;
        this.start = new RoutePoint(0d, affinityValue.held());
    }

    double routeScore(String targetId) {
        return pointFor(targetId).routeScore();
    }

    private RoutePoint pointFor(String targetId) {
        Deque<String> unscored = new ArrayDeque<>();
        String routeNodeId = targetId;
        RoutePoint known = start;
        while (routeNodeId != null && !routeTree.placed(routeNodeId)) {
            RoutePoint memoised = pointByNodeId.get(routeNodeId);
            if (memoised != null) {
                known = memoised;
                break;
            }
            unscored.push(routeNodeId);
            routeNodeId = routeTree.parent(routeNodeId);
        }
        while (!unscored.isEmpty()) {
            String nodeId = unscored.pop();
            known = extend(known, nodeId);
            pointByNodeId.put(nodeId, known);
        }
        return known;
    }

    private RoutePoint extend(RoutePoint before, String nodeId) {
        if (routeTree.jump(nodeId)) {
            return before;
        }
        SkillType effectiveType = routeTree.effectiveType(nodeId);
        if (!affinityValue.isAffinityTravel(effectiveType)) {
            return new RoutePoint(before.routeScore() + routeTree.nodeScore(nodeId), before.affinity());
        }
        if (!affinityValue.readsSteps()) {
            return new RoutePoint(before.routeScore() + NpcAffinityValue.PLAIN_TRAVEL_SCORE, before.affinity());
        }
        NpcAffinityValue.RouteAffinity after = affinityValue.extend(before.affinity(), effectiveType);
        return new RoutePoint(before.routeScore() + affinityValue.score(before.affinity(), after, scaledNodeWorth), after);
    }
}
