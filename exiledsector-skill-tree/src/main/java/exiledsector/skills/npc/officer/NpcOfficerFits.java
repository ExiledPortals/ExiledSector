package exiledsector.skills.npc.officer;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;

import java.util.HashMap;
import java.util.Map;

public final class NpcOfficerFits {

    public static final String MEMORY_KEY = "$exiledSector_npcOfficerFits";

    private NpcOfficerFits() {
    }

    public static NpcOfficerFit stored(MemoryAPI fleetMemory, FleetMemberAPI member) {
        Object storedFits = fleetMemory == null ? null : fleetMemory.get(MEMORY_KEY);
        return storedFits instanceof Map<?, ?> fitsByMemberId && fitsByMemberId.get(member.getId()) instanceof String encoded
                ? NpcOfficerFit.decode(encoded) : null;
    }

    static void store(MemoryAPI fleetMemory, FleetMemberAPI member, NpcOfficerFit fit) {
        if (fleetMemory != null) {
            of(fleetMemory).put(member.getId(), fit.encode());
        }
    }

    static void forget(MemoryAPI fleetMemory, FleetMemberAPI member) {
        Object storedFits = fleetMemory == null ? null : fleetMemory.get(MEMORY_KEY);
        if (storedFits instanceof Map<?, ?> fitsByMemberId) {
            fitsByMemberId.remove(member.getId());
        }
    }

    // fleet memory is a raw Object store; this key is only ever written as a HashMap<String, String>
    @SuppressWarnings("unchecked")
    private static Map<String, String> of(MemoryAPI fleetMemory) {
        Object storedFits = fleetMemory.get(MEMORY_KEY);
        if (storedFits instanceof Map<?, ?>) {
            return (Map<String, String>) storedFits;
        }
        Map<String, String> fitsByMemberId = new HashMap<>();
        fleetMemory.set(MEMORY_KEY, fitsByMemberId);
        return fitsByMemberId;
    }
}
