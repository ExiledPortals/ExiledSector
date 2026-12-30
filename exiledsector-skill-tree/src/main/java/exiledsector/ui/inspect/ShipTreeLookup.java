package exiledsector.ui.inspect;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effects.NpcBonusScale;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillDataResolver;
import exiledsector.skills.StatBaseline;
import exiledsector.skills.npc.record.NpcTreeTag;

import java.util.List;

public final class ShipTreeLookup {

    public record ShipTree(ShipSkillData skillData, List<String> buildThemes, float bonusScale, ShipVariantAPI variant,
                           StatBaseline statBaseline, String buildRoleId) {

        public ShipTree(ShipSkillData skillData, List<String> buildThemes, float bonusScale, ShipVariantAPI variant,
                        StatBaseline statBaseline) {
            this(skillData, buildThemes, bonusScale, variant, statBaseline, null);
        }
    }

    private ShipTreeLookup() {
    }

    public static ShipTree find(FleetMemberAPI member) {
        if (member == null) {
            return null;
        }
        if (NpcTreeTag.find(member.getVariant()) != null) {
            return npcTree(member, member.getVariant());
        }
        if (!isInPlayerFleet(member)) {
            return null;
        }
        return forShip(member, member.getVariant());
    }

    public static ShipTree forShip(FleetMemberAPI member, ShipVariantAPI variant) {
        if (NpcTreeTag.find(variant) != null) {
            return npcTree(member, variant);
        }
        ShipSkillData skillData = member == null ? null : ShipSkillDataManager.find(member.getId());
        return skillData == null || skillData.isBlank() ? null
                : new ShipTree(skillData, List.of(), 1f, variant, StatBaseline.of(variant));
    }

    public static boolean isLevelledNpc(FleetMemberAPI member) {
        return member != null && NpcTreeTag.find(member.getVariant()) != null;
    }

    private static ShipTree npcTree(FleetMemberAPI member, ShipVariantAPI variant) {
        ShipSkillData skillData = SkillDataResolver.resolve(member, variant);
        return new ShipTree(skillData, NpcBuildLabel.mainThemes(skillData), NpcBonusScale.forShip(member, variant),
                variant, StatBaseline.of(variant), NpcTreeTag.roleId(NpcTreeTag.find(variant)));
    }

    /*
     * @sps ship-tree-lookup.player-fleet
     * @what Check fleet ownership before choosing the ship's tree.
     * @params member - Fleet member whose current fleet data should be inspected.
     * @pre The member is non-null.
     * @returns True only for the player fleet, false if fleet data or the fleet itself is absent.
     * @sideEffects none
     */
    private static boolean isInPlayerFleet(FleetMemberAPI member) {
        FleetDataAPI fleetData = member.getFleetData();
        CampaignFleetAPI fleet = fleetData == null ? null : fleetData.getFleet();
        return fleet != null && fleet.isPlayerFleet();
    }
}
