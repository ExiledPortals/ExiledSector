package exiledsector.skills.npc.audit;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.inflate.NpcShipJobs;

import java.util.Map;

public record NpcAuditShip(String memberId, HullSize hullSize, boolean flagship, String jobId, String roleId, NpcBuildIdentity.Frame frame,
                           NpcAuditArmament armament, boolean safetyOverrides, boolean repairable, boolean slotted, Map<String, Float> fitByRoleId) {

    public NpcAuditShip {
        armament = armament == null ? NpcAuditArmament.NONE : armament;
        frame = frame == null ? NpcBuildIdentity.Frame.GUNSHIP : frame;
        fitByRoleId = Map.copyOf(fitByRoleId);
    }

    public NpcAuditShip withArmament(NpcAuditArmament changed) {
        return new NpcAuditShip(memberId, hullSize, flagship, jobId, roleId, frame, changed, safetyOverrides, repairable, slotted, fitByRoleId);
    }

    public boolean isLineShip() {
        return NpcShipJobs.LINE.equals(jobId) || NpcShipJobs.ANCHOR.equals(jobId);
    }

    public boolean isEscort() {
        return NpcShipJobs.ESCORT.equals(jobId);
    }

    public boolean isCarrier() {
        return frame != NpcBuildIdentity.Frame.GUNSHIP || NpcShipJobs.PURE_CARRIER.equals(jobId);
    }

    public boolean isArmed() {
        return armament.damageMountWeight() > 0f;
    }

    public float fitFor(String fitRoleId) {
        return fitByRoleId.getOrDefault(fitRoleId, 0f);
    }

    int sizeRank() {
        return hullSize == null ? 0 : hullSize.ordinal();
    }
}
