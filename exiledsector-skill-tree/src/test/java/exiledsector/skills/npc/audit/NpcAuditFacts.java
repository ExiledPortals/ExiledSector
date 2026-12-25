package exiledsector.skills.npc.audit;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class NpcAuditFacts {

    private NpcAuditFacts() {
    }

    static List<String> checkIds() {
        return NpcFleetAuditor.CHECKS.stream().map(NpcAuditCheck::id).toList();
    }

    static List<String> failedCheckIds(NpcAuditedFleet fleet) {
        return NpcFleetAuditor.CHECKS.stream().filter(check -> check.fails(fleet)).map(NpcAuditCheck::id).toList();
    }

    static Map<String, Float> shortfalls(NpcAuditedFleet fleet) {
        Map<String, Float> shortfallByCheck = new LinkedHashMap<>();
        NpcFleetAuditor.CHECKS.forEach(check -> shortfallByCheck.put(check.id(), check.shortfall(fleet)));
        return shortfallByCheck;
    }

    static int filledMountsOutside(ShipVariantAPI variant, Collection<String> mainSlotIds) {
        return NpcAuditWeapons.filledSlotIdsOutside(variant, mainSlotIds).size();
    }

    public static List<NpcAuditRepair> repairsOf(MemoryAPI fleetMemory) {
        Object stored = fleetMemory == null ? null : fleetMemory.get(NpcFleetAudits.MEMORY_KEY);
        if (!(stored instanceof Map<?, ?> repairsByMemberId)) {
            return List.of();
        }
        return repairsByMemberId.entrySet().stream()
                .filter(entry -> entry.getKey() instanceof String && entry.getValue() instanceof String)
                .map(entry -> NpcAuditRepair.decode((String) entry.getKey(), (String) entry.getValue()))
                .filter(Objects::nonNull)
                .sorted((first, second) -> first.memberId().compareTo(second.memberId()))
                .toList();
    }
}
