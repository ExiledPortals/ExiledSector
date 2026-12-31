package exiledsector.skills.npc.grant;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record NpcGrantSet(NpcGrantOrigin origin, NpcShipGrants fleetWide, Map<String, NpcShipGrants> byMemberId) {

    public NpcGrantSet {
        byMemberId = Collections.unmodifiableMap(new LinkedHashMap<>(byMemberId));
    }

    public NpcShipGrants memberGrants(String memberId) {
        NpcShipGrants grants = memberId == null ? null : byMemberId.get(memberId);
        return grants == null ? NpcShipGrants.NONE : grants;
    }

    NpcGrantSet movingMember(String fromMemberId, String toMemberId) {
        NpcShipGrants movedGrants = byMemberId.get(fromMemberId);
        if (movedGrants == null) {
            return this;
        }
        Map<String, NpcShipGrants> movedByMemberId = new LinkedHashMap<>(byMemberId);
        movedByMemberId.remove(fromMemberId);
        movedByMemberId.put(toMemberId, movedGrants);
        return new NpcGrantSet(origin, fleetWide, movedByMemberId);
    }

    public boolean isEmpty() {
        return fleetWide.isEmpty() && byMemberId.values().stream().allMatch(NpcShipGrants::isEmpty);
    }
}
