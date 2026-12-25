package exiledsector.charts.effect;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.npc.grant.NpcGrants;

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

    public static MemoryAPI sourceFleetMemoryOf(FleetMemberAPI member) {
        if (Global.LOADING_SAVE) {
            return null;
        }
        CampaignFleetAPI fleet = sourceFleetOf(member);
        return fleet == null ? null : fleet.getMemoryWithoutUpdate();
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
