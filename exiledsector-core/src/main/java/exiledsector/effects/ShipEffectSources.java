package exiledsector.effects;


import exiledsector.domain.DomainContributions;
import exiledsector.domain.ExiledSectorDomain;
import exiledsector.npc.grant.NpcGrantSource;

import java.util.ArrayList;
import java.util.List;

public final class ShipEffectSources {

    private static final DomainContributions<ShipEffectSource> SOURCES = new DomainContributions<>(ExiledSectorDomain::shipEffectSources);
    private static final List<ShipEffectSource> CORE_SOURCES = List.of(NpcGrantSource.INSTANCE);

    private record Combined(List<ShipEffectSource> domainSources, List<ShipEffectSource> all) {
    }

    private static volatile Combined combined = new Combined(null, CORE_SOURCES);

    private ShipEffectSources() {
    }

    public static List<ShipEffectSource> all() {
        List<ShipEffectSource> domainSources = SOURCES.all();
        Combined current = combined;
        if (current.domainSources() != domainSources) {
            List<ShipEffectSource> all = new ArrayList<>(domainSources);
            all.addAll(CORE_SOURCES);
            current = new Combined(domainSources, List.copyOf(all));
            combined = current;
        }
        return current.all();
    }
}
