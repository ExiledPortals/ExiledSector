package exiledsector.skills.npc.audit;

import com.fs.starfarer.api.combat.ShipVariantAPI;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

final class NpcFleetAuditor {

    static final float EPSILON = 0.001f;
    static final List<NpcAuditCheck> CHECKS = List.of(new NpcElitePlanRoleCheck(), new NpcDamageCoverageCheck(), new NpcPointDefenseCheck(),
            new NpcAntiFighterCheck(), new NpcRangeBandCheck());

    private NpcFleetAuditor() {
    }

    static List<String> checkIds() {
        return CHECKS.stream().map(NpcAuditCheck::id).toList();
    }

    static NpcAuditCheck check(String checkId) {
        return CHECKS.stream().filter(check -> check.id().equals(checkId)).findFirst().orElse(null);
    }

    static List<String> failedCheckIds(NpcAuditedFleet fleet) {
        return CHECKS.stream().filter(check -> check.fails(fleet)).map(NpcAuditCheck::id).toList();
    }

    static List<String> passingCheckIds(NpcAuditedFleet fleet) {
        return CHECKS.stream().filter(check -> !check.fails(fleet)).map(NpcAuditCheck::id).toList();
    }

    static Map<String, Float> shortfalls(NpcAuditedFleet fleet) {
        Map<String, Float> shortfallByCheck = new LinkedHashMap<>();
        CHECKS.forEach(check -> shortfallByCheck.put(check.id(), check.shortfall(fleet)));
        return shortfallByCheck;
    }

    static List<NpcAuditRepair> candidates(NpcAuditedFleet fleet, Set<String> triedMemberIds, Set<String> repairedCheckIds, Random random) {
        List<NpcAuditRepair> candidates = new ArrayList<>();
        addCandidates(candidates, fleet, triedMemberIds, repairedCheckIds, false, random);
        addCandidates(candidates, fleet, triedMemberIds, repairedCheckIds, true, random);
        return candidates;
    }

    private static void addCandidates(List<NpcAuditRepair> candidates, NpcAuditedFleet fleet, Set<String> triedMemberIds, Set<String> repairedCheckIds,
                                      boolean repeatChecks, Random random) {
        for (NpcAuditCheck check : CHECKS) {
            if (repairedCheckIds.contains(check.id()) != repeatChecks || !check.fails(fleet)) {
                continue;
            }
            for (NpcAuditRepair repair : check.repairsFor(fleet, random)) {
                if (!triedMemberIds.contains(repair.memberId())) {
                    candidates.add(repair);
                }
            }
        }
    }

    static boolean keeps(NpcAuditedFleet fleet, NpcAuditProgress.Trial trial, ShipVariantAPI rebuilt) {
        return keepsEveryOtherMount(trial, rebuilt) && keeps(fleet, trial.checkId(), trial.shortfallBefore(), trial.passingCheckIds());
    }

    static boolean keepsEveryOtherMount(NpcAuditProgress.Trial trial, ShipVariantAPI rebuilt) {
        if (rebuilt == null || trial.otherFilledMounts() == NpcAuditProgress.UNCOUNTED_MOUNTS) {
            return true;
        }
        List<String> filledSlotIds = NpcAuditWeapons.filledSlotIdsOutside(rebuilt, trial.swappedSlotIds());
        return filledSlotIds.size() >= trial.otherFilledMounts() && filledSlotIds.containsAll(trial.otherFilledSlotIds());
    }

    static boolean keeps(NpcAuditedFleet fleet, String checkId, float shortfallBefore, List<String> passingCheckIds) {
        NpcAuditCheck check = check(checkId);
        if (check == null || check.shortfall(fleet) >= shortfallBefore - EPSILON) {
            return false;
        }
        for (String passingCheckId : passingCheckIds) {
            NpcAuditCheck passing = check(passingCheckId);
            if (passing != null && passing.fails(fleet)) {
                return false;
            }
        }
        return true;
    }
}
