package exiledsector.skills.npc.build;

import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.SkillType;
import exiledsector.skills.TreeSearch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class NpcReach implements NpcRouteScores.RouteTree {

    private final TreeSearch treeSearch;
    private final NpcBuildContext context;
    private final Set<String> fitInstalled;
    private final Map<String, SkillType> options;
    private final List<String> reached;
    private final NpcNodeScoring.SearchScores scores;

    NpcReach(TreeSearch treeSearch, NpcBuildContext context, Set<String> fitInstalled, Map<String, SkillType> options,
             NpcNodeScoring.SearchScores scores) {
        this.treeSearch = treeSearch;
        this.scores = scores;
        this.context = context;
        this.fitInstalled = fitInstalled;
        this.options = options;
        List<String> reachedNodeIds = new ArrayList<>();
        for (String nodeId : treeSearch.reached()) {
            if (!treeSearch.isSeed(nodeId) && !treeSearch.isJump(nodeId)) {
                reachedNodeIds.add(nodeId);
            }
        }
        this.reached = List.copyOf(reachedNodeIds);
    }

    List<String> reached() {
        return reached;
    }

    Set<String> fitInstalled() {
        return fitInstalled;
    }

    SkillType option(String nodeId) {
        return options.get(nodeId);
    }

    double score(String nodeId) {
        return scores.score(context.node(nodeId), option(nodeId));
    }

    boolean reaches(String nodeId) {
        return treeSearch.reaches(nodeId) && !treeSearch.isSeed(nodeId) && !treeSearch.isJump(nodeId);
    }

    int nodesTo(String nodeId) {
        return reaches(nodeId) ? treeSearch.distance(nodeId) : Integer.MAX_VALUE;
    }

    double travel(String nodeId) {
        return reaches(nodeId) ? treeSearch.cost(nodeId) : Double.MAX_VALUE;
    }

    @Override
    public String parent(String nodeId) {
        return treeSearch.parent(nodeId);
    }

    @Override
    public boolean placed(String nodeId) {
        return context.shipData().isAllocated(nodeId);
    }

    @Override
    public boolean jump(String nodeId) {
        return treeSearch.isJump(nodeId);
    }

    @Override
    public SkillType effectiveType(String nodeId) {
        return AllocatedNode.planned(context.node(nodeId), option(nodeId)).effectiveType();
    }

    @Override
    public double nodeScore(String nodeId) {
        return score(nodeId);
    }

    int newNodesTo(String targetId) {
        int pathLength = 0;
        String pathNodeId = targetId;
        while (pathNodeId != null && !context.shipData().isAllocated(pathNodeId)) {
            pathLength++;
            pathNodeId = parent(pathNodeId);
        }
        return pathLength;
    }

    List<NpcPathStep> pathTo(String targetId) {
        List<NpcPathStep> pathSteps = new ArrayList<>();
        String pathNodeId = targetId;
        while (pathNodeId != null && !context.shipData().isAllocated(pathNodeId)) {
            pathSteps.add(new NpcPathStep(context.node(pathNodeId), option(pathNodeId), treeSearch.isJump(pathNodeId)));
            pathNodeId = parent(pathNodeId);
        }
        Collections.reverse(pathSteps);
        return pathSteps;
    }
}
