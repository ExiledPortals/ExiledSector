package exiledsector.charts.effect;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.npc.grant.NpcGrants;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public final class ChartFleetMembers {

    private ChartFleetMembers() {
    }

    public static CampaignFleetAPI sourceFleetOf(FleetMemberAPI member) {
        return NpcGrants.sourceFleetOf(member);
    }

    static List<FleetMemberAPI> shuffledCombatShips(List<FleetMemberAPI> members, Random random) {
        List<FleetMemberAPI> combatShips = new ArrayList<>();
        for (FleetMemberAPI member : members) {
            if (member != null && member.getId() != null && !member.isFighterWing() && !member.isCivilian()) {
                combatShips.add(member);
            }
        }
        Collections.shuffle(combatShips, random);
        return combatShips;
    }

    public static void installSkillTreeHullMod(CampaignFleetAPI fleet) {
        if (fleet == null || fleet.getFleetData() == null) {
            return;
        }
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            NpcGrants.installSkillTreeHullMod(member);
        }
    }
}
