package exiledsector.skills.npc.grant;

import exiledsector.domain.DomainContributions;
import exiledsector.domain.ExiledSectorDomain;

import java.util.ArrayList;
import java.util.List;

public final class NpcGrantOrigins {

    private static final DomainContributions<NpcGrantOrigin> KNOWN = DomainContributions.fromEveryDomain(ExiledSectorDomain::npcGrantOrigins);

    private NpcGrantOrigins() {
    }

    static NpcGrantOrigin resolve(String domainId, String id) {
        NpcGrantOrigin unnamed = new NpcGrantOrigin(domainId, id, null);
        List<NpcGrantOrigin> knownOfDomain = new ArrayList<>();
        for (NpcGrantOrigin known : KNOWN.all()) {
            if (known.sameSource(unnamed)) {
                return known;
            }
            if (known.domainId().equals(domainId)) {
                knownOfDomain.add(known);
            }
        }
        return new NpcGrantOrigin(domainId, id, null, false, () -> knownOfDomain.stream().allMatch(NpcGrantOrigin::isActive));
    }
}
