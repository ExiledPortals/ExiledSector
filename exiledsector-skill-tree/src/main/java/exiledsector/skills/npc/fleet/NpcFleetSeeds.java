package exiledsector.skills.npc.fleet;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.FleetMembers;
import exiledsector.Seeds;
import exiledsector.fleet.FleetDifficulties;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;

import java.util.List;
import java.util.Random;

public record NpcFleetSeeds(MemoryAPI fleetMemory, String chartSeed, String prefix, boolean storedFleetSeed) {

    private static final String CHART_SEED_PREFIX = "chart|";
    private static final String STORED_SEED_PREFIX = "seed:";

    public static NpcFleetSeeds of(CampaignFleetAPI npcFleet) {
        MemoryAPI fleetMemory = npcFleet.getMemoryWithoutUpdate();
        String chartSeed = FleetDifficulties.levelSeed(fleetMemory);
        Long storedFleetSeed = NpcElitePlanRecord.seedOf(fleetMemory);
        String fleetKey = storedFleetSeed != null ? STORED_SEED_PREFIX + Long.toString(storedFleetSeed, Character.MAX_RADIX) : npcFleet.getId();
        String prefix = chartSeed != null ? CHART_SEED_PREFIX + chartSeed + "|" : Global.getSector().getSeedString() + "|" + fleetKey + "|";
        return new NpcFleetSeeds(fleetMemory, chartSeed, prefix, storedFleetSeed != null);
    }

    public static Random fleetRandom(CampaignFleetAPI npcFleet, String purpose) {
        return of(npcFleet).random(purpose);
    }

    public static Random shipRandom(CampaignFleetAPI npcFleet, FleetMemberAPI member, String purpose) {
        return of(npcFleet).random(shipKey(npcFleet, member) + "|" + purpose);
    }

    private static String shipKey(CampaignFleetAPI npcFleet, FleetMemberAPI member) {
        List<FleetMemberAPI> members = FleetMembers.of(npcFleet);
        int memberIndex = members.indexOf(member);
        return memberIndex < 0 ? member.getShipName() : routeKeyOf(members, memberIndex);
    }

    public Random random(String purpose) {
        return Seeds.random(prefix + purpose);
    }

    public String memberSeedText(List<FleetMemberAPI> members, int memberIndex) {
        FleetMemberAPI member = members.get(memberIndex);
        String fixedMemberSeed = FleetDifficulties.memberLevelSeed(fleetMemory, member);
        if (fixedMemberSeed != null) {
            return CHART_SEED_PREFIX + fixedMemberSeed;
        }
        if (chartSeed != null) {
            return prefix + memberIndex;
        }
        return prefix + (storedFleetSeed ? routeKeyOf(members, memberIndex) : member.getId());
    }

    private static String routeKeyOf(List<FleetMemberAPI> members, int memberIndex) {
        FleetMemberAPI member = members.get(memberIndex);
        String shipKey = member.getShipName() + "|" + member.getHullId();
        int occurrence = 0;
        for (int earlierIndex = 0; earlierIndex < memberIndex; earlierIndex++) {
            FleetMemberAPI earlier = members.get(earlierIndex);
            if (shipKey.equals(earlier.getShipName() + "|" + earlier.getHullId())) {
                occurrence++;
            }
        }
        return shipKey + "#" + occurrence;
    }
}
