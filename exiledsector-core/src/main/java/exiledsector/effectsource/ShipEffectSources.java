package exiledsector.effectsource;


import exiledsector.domain.DomainContributions;
import exiledsector.domain.ExiledSectorDomain;
import exiledsector.skills.npc.grant.NpcGrantSource;
import exiledsector.officers.OfficerSkillEffectSource;

import java.util.ArrayList;
import java.util.List;

public final class ShipEffectSources {

    private record Snapshot(List<ShipEffectSource> domainSources, List<ShipEffectSource> allSources) {
    }

    private static final List<ShipEffectSource> ALWAYS_ON = List.of(OfficerSkillEffectSource.INSTANCE, NpcGrantSource.INSTANCE);
    private static final DomainContributions<ShipEffectSource> SOURCES = new DomainContributions<>(ExiledSectorDomain::shipEffectSources);
    private static volatile Snapshot snapshot = new Snapshot(null, ALWAYS_ON);

    private ShipEffectSources() {
    }

    public static List<ShipEffectSource> all() {
        List<ShipEffectSource> domainSources = SOURCES.all();
        Snapshot current = snapshot;
        if (current.domainSources() != domainSources) {
            List<ShipEffectSource> allSources = new ArrayList<>(domainSources);
            allSources.addAll(ALWAYS_ON);
            current = new Snapshot(domainSources, List.copyOf(allSources));
            snapshot = current;
        }
        return current.allSources();
    }
}
