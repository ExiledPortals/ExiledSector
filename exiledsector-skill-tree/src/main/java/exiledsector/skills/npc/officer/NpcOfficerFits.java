package exiledsector.skills.npc.officer;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.npc.record.NpcMemberMemory;

public final class NpcOfficerFits {

    public static final String MEMORY_KEY = "$exiledSector_npcOfficerFits";

    private NpcOfficerFits() {
    }

    public static NpcOfficerFit stored(MemoryAPI fleetMemory, FleetMemberAPI member) {
        String encoded = NpcMemberMemory.peek(fleetMemory, MEMORY_KEY, member.getId());
        return encoded == null ? null : NpcOfficerFit.decode(encoded);
    }

    static void store(MemoryAPI fleetMemory, FleetMemberAPI member, NpcOfficerFit fit) {
        if (fleetMemory != null) {
            NpcMemberMemory.of(fleetMemory, MEMORY_KEY).put(member.getId(), fit.encode());
        }
    }

    static void forget(MemoryAPI fleetMemory, FleetMemberAPI member) {
        NpcMemberMemory.forget(fleetMemory, MEMORY_KEY, member.getId());
    }
}
