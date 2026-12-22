package exiledsector.skills.npc.plan;

import java.util.List;
import java.util.Map;

public record NpcPlanSlot(String id, NpcPlanShare share, List<NpcShipBuild> shipBuilds, Map<String, Float> treeFocus, Map<String, Float> officerSkills,
                          NpcBuildaround buildaround) {

    public NpcPlanSlot {
        shipBuilds = List.copyOf(shipBuilds);
        treeFocus = Map.copyOf(treeFocus);
        officerSkills = Map.copyOf(officerSkills);
    }

    public boolean admits(NpcPlanHull hull) {
        return shipBuilds.stream().anyMatch(shipBuild -> shipBuild.admits(hull));
    }

    public float score(NpcPlanHull hull) {
        float bestScore = 0f;
        for (NpcShipBuild shipBuild : shipBuilds) {
            bestScore = Math.max(bestScore, shipBuild.score(hull));
        }
        return bestScore;
    }

    public NpcShipBuild shipBuildFor(NpcPlanHull hull) {
        NpcShipBuild bestBuild = shipBuilds.get(0);
        float bestScore = 0f;
        for (NpcShipBuild shipBuild : shipBuilds) {
            float buildScore = shipBuild.score(hull);
            if (buildScore > bestScore) {
                bestBuild = shipBuild;
                bestScore = buildScore;
            }
        }
        return bestBuild;
    }

    public NpcShipBuild shipBuild(String buildId) {
        for (NpcShipBuild shipBuild : shipBuilds) {
            if (shipBuild.id().equals(buildId)) {
                return shipBuild;
            }
        }
        return null;
    }

    public NpcSlotBuild with(NpcShipBuild shipBuild) {
        return new NpcSlotBuild(this, shipBuild);
    }
}
