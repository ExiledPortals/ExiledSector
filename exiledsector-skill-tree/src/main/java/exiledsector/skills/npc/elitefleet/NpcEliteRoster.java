package exiledsector.skills.npc.elitefleet;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;
import com.fs.starfarer.api.util.ListMap;
import exiledsector.skills.npc.plan.NpcBuildPlan;
import exiledsector.skills.npc.plan.NpcBuildPlans;
import exiledsector.skills.npc.plan.NpcBuildaroundFit;
import exiledsector.skills.npc.plan.NpcFleetPlan;
import exiledsector.skills.npc.plan.NpcPlanHull;
import exiledsector.skills.npc.plan.NpcPlanSwaps;
import exiledsector.skills.npc.fleet.NpcFleetSeeds;
import exiledsector.skills.npc.grant.NpcGrants;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class NpcEliteRoster {

    static final String SEED_PURPOSE = "plan minimums";

    private NpcEliteRoster() {
    }

    public static void fillSlots(CampaignFleetAPI fleet) {
        FleetDataAPI fleetData = fleet.getFleetData();
        String planId = fleetData == null ? null : NpcElitePlanRecord.planIdOf(fleet.getMemoryWithoutUpdate());
        NpcBuildPlan buildPlan = planId == null || fleet.isInflated() ? null : NpcBuildPlans.byId(planId);
        FactionAPI faction = buildPlan == null ? null : NpcEliteFleets.planningFaction(fleet, NpcFleetIdentity.planFactionIdOf(fleet));
        if (faction == null) {
            return;
        }
        NpcBuildaroundFit.HullCheck hullCheck = NpcBuildaroundFit.forFaction(faction);
        Map<String, List<String>> variantIdsByHull = new HashMap<>();
        List<NpcPlanSwaps.Offer> offers = new ArrayList<>();
        for (ShipHullSpecAPI hullSpec : NpcEliteFleets.knownCombatHulls(faction)) {
            List<String> variantIds = stockVariantIds(hullSpec);
            if (!variantIds.isEmpty()) {
                variantIdsByHull.put(hullSpec.getHullId(), variantIds);
                offers.add(new NpcPlanSwaps.Offer(hullSpec.getHullId(), NpcPlanHull.of(hullSpec), hullSpec.getSuppliesToRecover(),
                        buildaround -> hullCheck.meets(buildaround, hullSpec)));
            }
        }
        FleetMemberAPI flagship = fleet.getFlagship();
        Set<String> keptMemberIds = flagship == null ? Set.of() : Set.of(flagship.getId());
        List<FleetMemberAPI> members = fleetData.getMembersListCopy();
        List<NpcPlanSwaps.Swap> swaps = NpcPlanSwaps.swaps(buildPlan, NpcFleetPlan.rosterOf(members, hullCheck), offers, keptMemberIds,
                NpcFleetPlan.slotSeed(fleet));
        if (swaps.isEmpty()) {
            return;
        }
        Map<String, FleetMemberAPI> membersById = new HashMap<>();
        members.forEach(member -> membersById.put(member.getId(), member));
        Random random = NpcFleetSeeds.fleetRandom(fleet, SEED_PURPOSE);
        for (NpcPlanSwaps.Swap swap : swaps) {
            List<String> variantIds = variantIdsByHull.get(swap.hullId());
            replace(fleet, membersById.get(swap.shipId()), variantIds.get(random.nextInt(variantIds.size())));
        }
        fleetData.sort();
        fleetData.setSyncNeeded();
        fleetData.syncIfNeeded();
    }

    private static void replace(CampaignFleetAPI fleet, FleetMemberAPI member, String variantId) {
        FleetDataAPI fleetData = fleet.getFleetData();
        FleetMemberAPI replacement = Global.getFactory().createFleetMember(FleetMemberType.SHIP, variantId);
        replacement.setShipName(member.getShipName());
        PersonAPI captain = member.getCaptain();
        fleetData.removeFleetMember(member);
        if (captain != null && !captain.isDefault()) {
            replacement.setCaptain(captain);
        }
        fleetData.addFleetMember(replacement);
        NpcGrants.moveMemberGrants(fleet, member.getId(), replacement.getId());
        replacement.getRepairTracker().setCR(replacement.getRepairTracker().getMaxCR());
    }

    private static List<String> stockVariantIds(ShipHullSpecAPI hullSpec) {
        SettingsAPI settings = Global.getSettings();
        ListMap<String> variantIdsByHull = settings.getHullIdToVariantListMap();
        List<String> listed = variantIdsByHull == null ? null : variantIdsByHull.get(hullSpec.getHullId());
        List<String> variantIds = new ArrayList<>();
        for (String variantId : listed == null ? List.<String>of() : listed) {
            ShipVariantAPI variant = settings.doesVariantExist(variantId) ? settings.getVariant(variantId) : null;
            if (variant != null && variant.isStockVariant() && !variant.isEmptyHullVariant()) {
                variantIds.add(variantId);
            }
        }
        return variantIds;
    }
}
