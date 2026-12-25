package exiledsector.skills.npc.grant;

import exiledsector.ExiledSector;
import exiledsector.domain.ExiledSectorDomain;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public record NpcGrantRecord(List<NpcGrantSet> sets) {

    public static final NpcGrantRecord NONE = new NpcGrantRecord(List.of());

    public NpcGrantRecord {
        sets = List.copyOf(sets);
    }

    public boolean isEmpty() {
        return sets.isEmpty();
    }

    public NpcGrantSet set(NpcGrantOrigin origin) {
        for (NpcGrantSet set : sets) {
            if (set.origin().sameSource(origin)) {
                return set;
            }
        }
        return null;
    }

    public NpcGrantRecord active() {
        if (sets.isEmpty()) {
            return this;
        }
        List<ExiledSectorDomain> enabledDomains = ExiledSector.enabledDomains();
        List<NpcGrantSet> activeSets = new ArrayList<>(sets.size());
        for (NpcGrantSet set : sets) {
            if (set.origin().isActive() && enabledDomains.stream().anyMatch(domain -> set.origin().domainId().equals(domain.id()))) {
                activeSets.add(set);
            }
        }
        return activeSets.size() == sets.size() ? this : new NpcGrantRecord(activeSets);
    }

    public List<String> fleetNodeIds() {
        Set<String> nodeIds = new LinkedHashSet<>();
        sets.forEach(set -> nodeIds.addAll(set.fleetWide().nodeIds()));
        return List.copyOf(nodeIds);
    }

    public List<String> nodeIdsFor(String memberId) {
        Set<String> nodeIds = new LinkedHashSet<>();
        for (NpcGrantSet set : sets) {
            nodeIds.addAll(set.fleetWide().nodeIds());
            nodeIds.addAll(set.memberGrants(memberId).nodeIds());
        }
        return List.copyOf(nodeIds);
    }

    public boolean grantsTo(String memberId) {
        return sets.stream().anyMatch(set -> set.origin().isActive() && (!set.fleetWide().isEmpty() || !set.memberGrants(memberId).isEmpty()));
    }

    public boolean isElite(String memberId) {
        return sets.stream().anyMatch(set -> set.fleetWide().elite() || set.memberGrants(memberId).elite());
    }

    NpcGrantRecord replacing(NpcGrantSet replacement) {
        List<NpcGrantSet> replaced = new ArrayList<>(sets.size() + 1);
        boolean placed = false;
        for (NpcGrantSet set : sets) {
            if (!set.origin().sameSource(replacement.origin())) {
                replaced.add(set);
            } else if (!replacement.isEmpty()) {
                replaced.add(replacement);
                placed = true;
            }
        }
        if (!placed && !replacement.isEmpty()) {
            replaced.add(replacement);
        }
        return new NpcGrantRecord(replaced);
    }
}
