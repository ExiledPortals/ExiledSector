package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.npc.grant.NpcGrantSet;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.npc.elite.NpcAuraReservation;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.npc.record.NpcTreeTag;

import java.util.ArrayList;
import java.util.List;

final class NpcGrantedAuraReservation {

    private NpcGrantedAuraReservation() {
    }

    static boolean reservesCapacity(MemoryAPI fleetMemory, FleetMemberAPI member) {
        if (fleetMemory == null || member.getHullSpec() == null) {
            return false;
        }
        return grantedAurasReserve(fleetMemory, member) || treeAurasReserve(fleetMemory, member);
    }

    private static boolean grantedAurasReserve(MemoryAPI fleetMemory, FleetMemberAPI member) {
        List<String> grantedAuraHullItemIds = new ArrayList<>();
        for (NpcGrantSet grants : NpcGrants.active(fleetMemory).sets()) {
            grantedAuraHullItemIds.addAll(grants.memberGrants(member.getId()).auraHullItemIds());
        }
        return !grantedAuraHullItemIds.isEmpty()
                && NpcAuraReservation.reservedPercent(grantedAuraHullItemIds, List.of(), member.getHullSpec().getHullSize()) > 0f;
    }

    private static boolean treeAurasReserve(MemoryAPI fleetMemory, FleetMemberAPI member) {
        String treeRecord = NpcTreeRecords.peek(fleetMemory).get(member.getId());
        if (treeRecord == null || !NpcTreeRecords.isLevelled(treeRecord)) {
            return false;
        }
        ShipSkillData tree = NpcTreeTag.decode(treeRecord);
        return tree != null && AllocatedNode.of(tree).stream().anyMatch(allocated -> NpcAuraReservation.carriesReservingAura(allocated.effectiveType()));
    }
}
