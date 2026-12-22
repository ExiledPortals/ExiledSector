package exiledsector.skills.npc.audit;

import exiledsector.data.WeightedPick;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

final class NpcElitePlanRoleCheck implements NpcAuditCheck {

    static final String ID = "elite_plan_roles";
    static final float NEEDED_ROLE_WEIGHT = 2f;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public float shortfall(NpcAuditedFleet fleet) {
        return missingRoleIds(fleet).size();
    }

    @Override
    public List<NpcAuditRepair> repairsFor(NpcAuditedFleet fleet, Random random) {
        List<NpcAuditRepair> repairs = new ArrayList<>();
        for (String missingRoleId : missingRoleIds(fleet)) {
            Map<NpcAuditShip, Float> fitByCandidate = new LinkedHashMap<>();
            for (NpcAuditShip ship : fleet.ships()) {
                if (ship.repairable() && !ship.slotted() && ship.fitFor(missingRoleId) > 0f && !holdsANeededRoleAlone(fleet, ship)) {
                    fitByCandidate.put(ship, ship.fitFor(missingRoleId));
                }
            }
            while (!fitByCandidate.isEmpty()) {
                NpcAuditShip chosen = WeightedPick.pick(fitByCandidate, random);
                if (chosen == null) {
                    break;
                }
                fitByCandidate.remove(chosen);
                repairs.add(NpcAuditRepair.role(chosen.memberId(), missingRoleId));
            }
        }
        return repairs;
    }

    static List<String> missingRoleIds(NpcAuditedFleet fleet) {
        return fleet.neededRoleIds().stream().filter(roleId -> fleet.ships().stream().noneMatch(ship -> roleId.equals(ship.roleId()))).toList();
    }

    private static boolean holdsANeededRoleAlone(NpcAuditedFleet fleet, NpcAuditShip ship) {
        if (ship.roleId() == null || !fleet.neededRoleIds().contains(ship.roleId())) {
            return false;
        }
        return fleet.ships().stream().filter(other -> Objects.equals(other.roleId(), ship.roleId())).count() == 1;
    }
}
