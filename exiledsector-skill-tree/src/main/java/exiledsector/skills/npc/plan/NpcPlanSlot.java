package exiledsector.skills.npc.plan;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;

public record NpcPlanSlot(String id, NpcPlanShare share, List<NpcShipBuild> shipBuilds, Map<String, Float> treeFocus, Map<String, Float> officerSkills,
                          List<NpcWeightedBuildaround> buildarounds, float minSpeed) {

    static final float PREFERRED_HULL_MULT = 1.5f;

    public NpcPlanSlot {
        shipBuilds = List.copyOf(shipBuilds);
        treeFocus = Map.copyOf(treeFocus);
        officerSkills = Map.copyOf(officerSkills);
        buildarounds = buildarounds == null ? List.of() : List.copyOf(buildarounds);
    }

    public NpcPlanSlot(String id, NpcPlanShare share, List<NpcShipBuild> shipBuilds, Map<String, Float> treeFocus, Map<String, Float> officerSkills,
                       NpcBuildaround buildaround) {
        this(id, share, shipBuilds, treeFocus, officerSkills, buildaround == null ? List.of() : List.of(new NpcWeightedBuildaround(buildaround, 1f)), 0f);
    }

    public boolean admits(NpcPlanHull hull) {
        return fastEnough(hull) && shipBuilds.stream().anyMatch(shipBuild -> shipBuild.admits(hull));
    }

    public boolean allowsHull(NpcPlanHull hull) {
        return fastEnough(hull) && shipBuilds.stream().anyMatch(shipBuild -> shipBuild.allowsHull(hull));
    }

    public float score(NpcPlanHull hull) {
        if (!fastEnough(hull)) {
            return 0f;
        }
        float bestScore = 0f;
        for (NpcShipBuild shipBuild : shipBuilds) {
            bestScore = Math.max(bestScore, shipBuild.score(hull));
        }
        return bestScore;
    }

    public float preferenceMult(NpcPlanHull hull, Predicate<NpcBuildaround> meetsBuildaround) {
        return buildarounds.stream().anyMatch(weighted -> weighted.weight() > 0f && weighted.buildaround().prefers(hull)
                && meetsBuildaround.test(weighted.buildaround())) ? PREFERRED_HULL_MULT : 1f;
    }

    public boolean fastEnough(NpcPlanHull hull) {
        return hull.maxSpeed() >= minSpeed;
    }

    public NpcShipBuild shipBuildFor(NpcPlanHull hull) {
        NpcShipBuild bestBuild = shipBuilds.stream().filter(shipBuild -> shipBuild.allowsHull(hull)).findFirst().orElse(shipBuilds.get(0));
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

    public boolean hasBuildarounds() {
        return !buildarounds.isEmpty();
    }

    public NpcBuildaround buildaround(String buildaroundId) {
        for (NpcWeightedBuildaround weighted : buildarounds) {
            if (weighted.buildaround().id().equals(buildaroundId)) {
                return weighted.buildaround();
            }
        }
        return null;
    }

    public boolean takes(Predicate<NpcBuildaround> meetsBuildaround) {
        return buildarounds.isEmpty() || buildarounds.stream().anyMatch(weighted -> meetsBuildaround.test(weighted.buildaround()));
    }

    public NpcBuildaround rollBuildaround(NpcPlanHull hull, Predicate<NpcBuildaround> meetsBuildaround, Random random) {
        List<NpcWeightedBuildaround> met = new ArrayList<>();
        float totalWeight = 0f;
        for (NpcWeightedBuildaround weighted : buildarounds) {
            if (weighted.weight() > 0f && meetsBuildaround.test(weighted.buildaround())) {
                float weight = weighted.buildaround().prefers(hull) ? weighted.weight() * PREFERRED_HULL_MULT : weighted.weight();
                met.add(new NpcWeightedBuildaround(weighted.buildaround(), weight));
                totalWeight += weight;
            }
        }
        if (met.isEmpty()) {
            return null;
        }
        float roll = random.nextFloat() * totalWeight;
        for (NpcWeightedBuildaround weighted : met) {
            roll -= weighted.weight();
            if (roll < 0f) {
                return weighted.buildaround();
            }
        }
        return met.get(met.size() - 1).buildaround();
    }

    public NpcSlotBuild with(NpcShipBuild shipBuild) {
        return new NpcSlotBuild(this, shipBuild, buildarounds.isEmpty() ? null : buildarounds.get(0).buildaround());
    }

    public NpcSlotBuild with(NpcShipBuild shipBuild, NpcBuildaround buildaround) {
        return new NpcSlotBuild(this, shipBuild, buildaround);
    }
}
