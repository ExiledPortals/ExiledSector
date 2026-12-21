package exiledsector.skills.npc.plan;

import java.util.List;

public record NpcBuildPlan(String id, List<NpcPlanSlot> slots) {

    public NpcBuildPlan {
        slots = List.copyOf(slots);
    }

    public NpcPlanSlot slot(String slotId) {
        for (NpcPlanSlot slot : slots) {
            if (slot.id().equals(slotId)) {
                return slot;
            }
        }
        return null;
    }
}
