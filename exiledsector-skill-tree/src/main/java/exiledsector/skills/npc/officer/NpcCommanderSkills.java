package exiledsector.skills.npc.officer;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI.SkillLevelAPI;
import com.fs.starfarer.api.characters.SkillSpecAPI;
import com.fs.starfarer.api.impl.campaign.ids.Skills;
import exiledsector.data.WeightedPick;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class NpcCommanderSkills {

    static final List<String> LEANED_ADMIRAL_SKILL_IDS = List.of(Skills.TACTICAL_DRILLS, Skills.COORDINATED_MANEUVERS, Skills.WOLFPACK_TACTICS,
            Skills.CREW_TRAINING, Skills.FIGHTER_UPLINK, Skills.CARRIER_GROUP, Skills.SUPPORT_DOCTRINE, Skills.ELECTRONIC_WARFARE,
            Skills.FLUX_REGULATION, Skills.CYBERNETIC_AUGMENTATION, Skills.PHASE_CORPS);
    static final Map<String, Map<String, Float>> ADMIRAL_SKILL_LEANS_BY_ROLE = Map.of(
            "brawler", Map.of(Skills.TACTICAL_DRILLS, 1f, Skills.CREW_TRAINING, 1f),
            "artillery", Map.of(Skills.ELECTRONIC_WARFARE, 1.5f, Skills.TACTICAL_DRILLS, 0.5f),
            "skirmisher", Map.of(Skills.COORDINATED_MANEUVERS, 1.5f, Skills.WOLFPACK_TACTICS, 1f),
            "missile", Map.of(Skills.TACTICAL_DRILLS, 1f, Skills.ELECTRONIC_WARFARE, 0.5f),
            "carrier", Map.of(Skills.CARRIER_GROUP, 1.5f, Skills.FIGHTER_UPLINK, 1.5f),
            "bastion", Map.of(Skills.CREW_TRAINING, 1.5f, Skills.TACTICAL_DRILLS, 0.5f),
            "phase_striker", Map.of(Skills.PHASE_CORPS, 2f, Skills.FLUX_REGULATION, 0.5f),
            "support", Map.of(Skills.SUPPORT_DOCTRINE, 1.5f, Skills.COORDINATED_MANEUVERS, 0.5f));
    static final float BASE_WEIGHT = 0.25f;
    static final float FACTION_LEAN = 1f;
    static final float ADMIRAL_SKILL_LEVEL = 1f;

    private NpcCommanderSkills() {
    }

    public static boolean lean(MutableCharacterStatsAPI stats, NpcElitePlan elitePlan, List<String> factionCommanderSkillIds, Random random) {
        if (elitePlan == null) {
            return false;
        }
        List<String> heldSkillIds = heldBy(stats);
        if (heldSkillIds.isEmpty()) {
            return false;
        }
        List<String> pickedSkillIds = pick(elitePlan, factionCommanderSkillIds, heldSkillIds, random);
        for (String heldSkillId : heldSkillIds) {
            stats.setSkillLevel(heldSkillId, 0f);
        }
        for (String pickedSkillId : pickedSkillIds) {
            stats.setSkillLevel(pickedSkillId, ADMIRAL_SKILL_LEVEL);
        }
        stats.refreshCharacterStatsEffects();
        return true;
    }

    static List<String> heldBy(MutableCharacterStatsAPI stats) {
        List<String> heldSkillIds = new ArrayList<>();
        for (SkillLevelAPI skillLevel : stats.getSkillsCopy()) {
            SkillSpecAPI skill = skillLevel.getSkill();
            if (skill != null && skill.getId() != null && skillLevel.getLevel() > 0f && skill.isAdmiralSkill()) {
                heldSkillIds.add(skill.getId());
            }
        }
        return heldSkillIds;
    }

    static List<String> pick(NpcElitePlan elitePlan, List<String> factionCommanderSkillIds, List<String> heldSkillIds, Random random) {
        Set<String> candidateIds = new LinkedHashSet<>(LEANED_ADMIRAL_SKILL_IDS);
        candidateIds.addAll(factionCommanderSkillIds);
        List<String> candidates = new ArrayList<>();
        for (String candidateId : candidateIds) {
            if (admissible(candidateId)) {
                candidates.add(candidateId);
            }
        }
        Set<String> picked = new LinkedHashSet<>();
        while (picked.size() < heldSkillIds.size() && !candidates.isEmpty()) {
            String drawn = WeightedPick.pick(candidates, skillId -> weightOf(skillId, elitePlan, factionCommanderSkillIds), random);
            candidates.remove(drawn);
            picked.add(drawn);
        }
        for (String heldSkillId : heldSkillIds) {
            if (picked.size() >= heldSkillIds.size()) {
                break;
            }
            picked.add(heldSkillId);
        }
        return new ArrayList<>(picked);
    }

    static float weightOf(String skillId, NpcElitePlan elitePlan, List<String> factionCommanderSkillIds) {
        float weight = BASE_WEIGHT + (factionCommanderSkillIds.contains(skillId) ? FACTION_LEAN : 0f);
        for (Map.Entry<String, Float> roleWeight : elitePlan.roleWeights().entrySet()) {
            Map<String, Float> leans = ADMIRAL_SKILL_LEANS_BY_ROLE.get(roleWeight.getKey());
            if (leans != null) {
                weight += Math.max(0f, roleWeight.getValue()) * leans.getOrDefault(skillId, 0f);
            }
        }
        return weight;
    }

    private static boolean admissible(String skillId) {
        SettingsAPI settings = Global.getSettings();
        SkillSpecAPI skill = settings == null ? null : settings.getSkillSpec(skillId);
        return skill != null && skill.isAdmiralSkill() && !skill.hasTag(Skills.TAG_PLAYER_ONLY);
    }
}
