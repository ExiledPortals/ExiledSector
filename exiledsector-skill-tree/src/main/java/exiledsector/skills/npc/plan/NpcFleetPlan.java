package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effects.NpcFleetLeveller;
import exiledsector.skills.npc.theme.NpcFleetIdentity;
import exiledsector.skills.npc.theme.NpcFleetThemeRecord;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class NpcFleetPlan {

    static final String SLOT_SEED = "plan slots";
    public static final NpcFleetPlan NONE = new NpcFleetPlan(null, Map.of());

    private final NpcBuildPlan plan;
    private final Map<String, NpcPlanSlot> slotsByMemberId;

    private NpcFleetPlan(NpcBuildPlan plan, Map<String, NpcPlanSlot> slotsByMemberId) {
        this.plan = plan;
        this.slotsByMemberId = slotsByMemberId;
    }

    public static NpcFleetPlan of(CampaignFleetAPI fleet) {
        String factionId = fleet.getFaction() == null ? null : NpcFleetIdentity.themeFactionIdOf(fleet);
        NpcBuildPlan plan = planFor(NpcFleetThemeRecord.themeIdOf(fleet.getMemoryWithoutUpdate()), factionId);
        if (plan == null || fleet.getFleetData() == null) {
            return NONE;
        }
        long seed = NpcFleetLeveller.fleetRandom(fleet, SLOT_SEED).nextLong();
        return new NpcFleetPlan(plan, assign(plan, fleet.getFleetData().getMembersListCopy(), seed));
    }

    public static NpcBuildPlan planFor(String themeId, String factionId) {
        NpcBuildPlan themePlan = themeId == null ? null : NpcBuildPlans.byId(themeId);
        if (themePlan != null) {
            return themePlan;
        }
        return factionId == null ? null : NpcBuildPlans.byId(factionId + NpcBuildPlans.DEFAULT_PLAN_SUFFIX);
    }

    public static Map<String, NpcPlanSlot> assign(NpcBuildPlan plan, List<FleetMemberAPI> members, long seed) {
        List<NpcPlanSlotAssignment.Ship> ships = new ArrayList<>();
        for (FleetMemberAPI member : members) {
            if (takesASlot(member)) {
                ships.add(new NpcPlanSlotAssignment.Ship(member.getId(), NpcPlanHull.of(member.getHullSpec()), member.getHullSpec().getSuppliesToRecover()));
            }
        }
        Map<String, NpcPlanSlot> slotsByMemberId = new HashMap<>();
        for (NpcPlanSlotAssignment.Placement placement : NpcPlanSlotAssignment.assign(plan, ships, seed)) {
            slotsByMemberId.put(placement.shipId(), plan.slot(placement.slotId()));
        }
        return slotsByMemberId;
    }

    public NpcBuildPlan plan() {
        return plan;
    }

    public NpcPlanSlot slotFor(FleetMemberAPI member) {
        NpcPlanSlot storedSlot = NpcShipSlot.of(member);
        return storedSlot != null ? storedSlot : slotsByMemberId.get(member.getId());
    }

    public String planIdFor(FleetMemberAPI member) {
        String storedPlanId = NpcShipSlot.of(member) == null ? null : NpcShipSlot.planIdOf(member.getVariant());
        return storedPlanId != null ? storedPlanId : plan == null ? null : plan.id();
    }

    private static boolean takesASlot(FleetMemberAPI member) {
        return member.getHullSpec() != null && member.getVariant() != null && !member.isCivilian() && !member.isFighterWing() && !member.isStation();
    }
}
