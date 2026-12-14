package exiledsector.skills.npc.audit;

import java.util.List;
import java.util.Random;

interface NpcAuditCheck {

    String id();

    float shortfall(NpcAuditedFleet fleet);

    default boolean fails(NpcAuditedFleet fleet) {
        return shortfall(fleet) > NpcFleetAuditor.EPSILON;
    }

    List<NpcAuditRepair> repairsFor(NpcAuditedFleet fleet, Random random);
}
