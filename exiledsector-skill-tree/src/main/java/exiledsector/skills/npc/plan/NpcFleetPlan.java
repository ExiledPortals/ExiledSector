package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import exiledsector.skills.npc.fleet.NpcFleetSeeds;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class NpcFleetPlan {

    static final String SLOT_SEED = "plan slots";
    public static final NpcFleetPlan NONE = new NpcFleetPlan(null, null, Map.of());

    private final MemoryAPI fleetMemory;
    private final NpcBuildPlan plan;
    private final Map<String, NpcSlotBuild> slotBuildsByMemberId;

    private NpcFleetPlan(MemoryAPI fleetMemory, NpcBuildPlan plan, Map<String, NpcSlotBuild> slotBuildsByMemberId) {
        this.fleetMemory = fleetMemory;
        this.plan = plan;
        this.slotBuildsByMemberId = slotBuildsByMemberId;
    }

    public static NpcFleetPlan of(CampaignFleetAPI fleet) {
        NpcBuildPlan plan = planFor(NpcElitePlanRecord.planIdOf(fleet.getMemoryWithoutUpdate()));
        if (plan == null || fleet.getFleetData() == null) {
            return NONE;
        }
        NpcBuildaroundFit.HullCheck hullCheck = NpcBuildaroundFit.forFaction(fleet.getFaction());
        return new NpcFleetPlan(fleet.getMemoryWithoutUpdate(), plan, assign(plan, fleet.getFleetData().getMembersListCopy(), slotSeed(fleet), hullCheck));
    }

    public static long slotSeed(CampaignFleetAPI fleet) {
        return NpcFleetSeeds.fleetRandom(fleet, SLOT_SEED).nextLong();
    }

    public static NpcBuildPlan planFor(String elitePlanId) {
        return elitePlanId == null ? null : NpcBuildPlans.byId(elitePlanId);
    }

    public static Map<String, NpcSlotBuild> assign(NpcBuildPlan plan, List<FleetMemberAPI> members, long seed, NpcBuildaroundFit.HullCheck hullCheck) {
        Map<String, NpcSlotBuild> slotBuildsByMemberId = new HashMap<>();
        for (NpcPlanSlotAssignment.Placement placement : NpcPlanSlotAssignment.assign(plan, shipsOf(members, hullCheck), seed)) {
            NpcPlanSlot slot = placement.slotId() == null ? null : plan.slot(placement.slotId());
            if (slot != null) {
                slotBuildsByMemberId.put(placement.shipId(), slot.with(slot.shipBuild(placement.buildId()), slot.buildaround(placement.buildaroundId())));
            }
        }
        return slotBuildsByMemberId;
    }

    public static List<NpcPlanSlotAssignment.Ship> shipsOf(List<FleetMemberAPI> members, NpcBuildaroundFit.HullCheck hullCheck) {
        List<NpcPlanSlotAssignment.Ship> ships = new ArrayList<>();
        for (FleetMemberAPI member : members) {
            if (takesASlot(member)) {
                ShipHullSpecAPI hullSpec = member.getHullSpec();
                ships.add(new NpcPlanSlotAssignment.Ship(member.getId(), NpcPlanHull.of(member), hullSpec.getSuppliesToRecover(),
                        buildaround -> hullCheck.meets(buildaround, hullSpec)));
            }
        }
        return ships;
    }

    public static List<NpcPlanSlotAssignment.Ship> rosterOf(List<FleetMemberAPI> members, NpcBuildaroundFit.HullCheck hullCheck) {
        List<NpcPlanSlotAssignment.Ship> roster = new ArrayList<>(shipsOf(members, hullCheck));
        for (FleetMemberAPI member : members) {
            if (member.getHullSpec() != null && member.isCivilian() && !member.isStation()) {
                roster.add(NpcPlanSlotAssignment.Ship.civilian(member.getId(), member.getHullSpec().getSuppliesToRecover()));
            }
        }
        return roster;
    }

    public NpcBuildPlan plan() {
        return plan;
    }

    public NpcSlotBuild slotFor(FleetMemberAPI member) {
        NpcSlotBuild storedSlot = NpcShipSlot.of(member);
        NpcSlotBuild rememberedSlot = storedSlot != null ? storedSlot : NpcShipSlot.remembered(fleetMemory, member);
        return rememberedSlot != null ? rememberedSlot : slotBuildsByMemberId.get(member.getId());
    }

    public String planIdFor(FleetMemberAPI member) {
        if (NpcShipSlot.of(member) != null) {
            return NpcShipSlot.planIdOf(member.getVariant());
        }
        if (NpcShipSlot.remembered(fleetMemory, member) != null) {
            return NpcShipSlot.rememberedPlanId(fleetMemory, member);
        }
        return plan == null ? null : plan.id();
    }

    private static boolean takesASlot(FleetMemberAPI member) {
        return member.getHullSpec() != null && member.getVariant() != null && !member.isCivilian() && !member.isFighterWing() && !member.isStation();
    }
}
