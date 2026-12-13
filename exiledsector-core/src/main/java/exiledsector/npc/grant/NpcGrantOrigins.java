package exiledsector.npc.grant;

import exiledsector.domain.DomainContributions;
import exiledsector.domain.ExiledSectorDomain;

public final class NpcGrantOrigins {

    private static final DomainContributions<NpcGrantOrigin> KNOWN = DomainContributions.fromEveryDomain(ExiledSectorDomain::npcGrantOrigins);

    private NpcGrantOrigins() {
    }

    static NpcGrantOrigin resolve(String domainId, String id) {
        NpcGrantOrigin unnamed = new NpcGrantOrigin(domainId, id, null);
        for (NpcGrantOrigin known : KNOWN.all()) {
            if (known.sameSource(unnamed)) {
                return known;
            }
        }
        return unnamed;
    }
}
