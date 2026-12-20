package exiledsector.skills.npc.officer;

import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI.SkillLevelAPI;
import com.fs.starfarer.api.characters.SkillSpecAPI;
import com.fs.starfarer.api.impl.campaign.ids.Skills;
import exiledsector.data.WeightedPick;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.identity.NpcRangeBand;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.inflate.NpcShipJobs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public final class NpcOfficerSkills {

    public static final List<String> MANAGED_SKILL_IDS = List.of(Skills.HELMSMANSHIP, Skills.COMBAT_ENDURANCE, Skills.IMPACT_MITIGATION,
            Skills.DAMAGE_CONTROL, Skills.FIELD_MODULATION, Skills.POINT_DEFENSE, Skills.TARGET_ANALYSIS, Skills.BALLISTIC_MASTERY,
            Skills.SYSTEMS_EXPERTISE, Skills.MISSILE_SPECIALIZATION, Skills.GUNNERY_IMPLANTS, Skills.ENERGY_WEAPON_MASTERY,
            Skills.ORDNANCE_EXPERTISE, Skills.POLARIZED_ARMOR);
    static final List<String> FILLER_SKILL_IDS = List.of(Skills.TARGET_ANALYSIS, Skills.HELMSMANSHIP, Skills.COMBAT_ENDURANCE,
            Skills.DAMAGE_CONTROL, Skills.SYSTEMS_EXPERTISE, Skills.ORDNANCE_EXPERTISE);
    static final List<String> STRIKECRAFT_SURVIVAL_SKILL_IDS = List.of(Skills.HELMSMANSHIP, Skills.DAMAGE_CONTROL, Skills.COMBAT_ENDURANCE);
    static final List<String> CLOSE_RANGE_SKILL_IDS = List.of(Skills.HELMSMANSHIP, Skills.DAMAGE_CONTROL);
    static final Set<String> SCREEN_JOBS = Set.of(NpcShipJobs.ESCORT, NpcCaptainPersonality.SUPPORT_JOB);
    static final String SCREEN_ROLE = "support";
    static final float FILLER_WEIGHT = 1f;
    static final float OTHER_WEIGHT = 0.25f;
    static final float FACTION_LEAN = 1f;
    static final float CLOSE_RANGE_LEAN = 1f;
    static final float PLAIN_LEVEL = 1f;
    static final float ELITE_LEVEL = 2f;

    private NpcOfficerSkills() {
    }

    public record Pick(List<String> skillIds, Set<String> eliteSkillIds) {

        public Pick {
            skillIds = List.copyOf(skillIds);
            eliteSkillIds = Collections.unmodifiableSet(new LinkedHashSet<>(eliteSkillIds));
        }
    }

    public record Held(List<String> skillIds, int eliteCount) {

        public Held {
            skillIds = List.copyOf(skillIds);
        }
    }

    public static boolean repick(MutableCharacterStatsAPI stats, NpcOfficerBuild build, float repickShare, Random random) {
        Held held = heldBy(stats);
        if (held.skillIds().isEmpty()) {
            return false;
        }
        Pick pick = pick(build, held.skillIds(), held.eliteCount(), repickShare, random);
        for (String skillId : held.skillIds()) {
            stats.setSkillLevel(skillId, 0f);
        }
        for (String skillId : pick.skillIds()) {
            stats.setSkillLevel(skillId, pick.eliteSkillIds().contains(skillId) ? ELITE_LEVEL : PLAIN_LEVEL);
        }
        stats.refreshCharacterStatsEffects();
        return true;
    }

    public static Held heldBy(MutableCharacterStatsAPI stats) {
        List<String> skillIds = new ArrayList<>();
        int eliteCount = 0;
        for (SkillLevelAPI skillLevel : stats.getSkillsCopy()) {
            String skillId = skillLevel.getSkill() == null ? null : skillLevel.getSkill().getId();
            if (skillId != null && skillLevel.getLevel() > 0f && MANAGED_SKILL_IDS.contains(skillId)) {
                skillIds.add(skillId);
                eliteCount += skillLevel.getLevel() >= ELITE_LEVEL ? 1 : 0;
            }
        }
        return new Held(skillIds, eliteCount);
    }

    public static boolean holdsOtherCombatSkills(MutableCharacterStatsAPI stats) {
        for (SkillLevelAPI skillLevel : stats.getSkillsCopy()) {
            SkillSpecAPI skill = skillLevel.getSkill();
            if (skill != null && skillLevel.getLevel() > 0f && !MANAGED_SKILL_IDS.contains(skill.getId()) && skill.isCombatOfficerSkill()
                    && !skill.isAptitudeEffect()) {
                return true;
            }
        }
        return false;
    }

    public static Pick pick(NpcOfficerBuild build, List<String> heldSkillIds, int eliteCount, float repickShare, Random random) {
        int skillCount = heldSkillIds.size();
        List<String> focusAndLayerSkillIds = new ArrayList<>(focusSkillIds(build));
        focusAndLayerSkillIds.addAll(layerSkillIds(build));
        Set<String> picked = new LinkedHashSet<>();
        for (String skillId : coreSkillIds(build)) {
            if (picked.size() < skillCount && allowed(skillId, build)) {
                picked.add(skillId);
            }
        }
        List<String> candidates = new ArrayList<>();
        for (String skillId : MANAGED_SKILL_IDS) {
            if (!picked.contains(skillId) && allowed(skillId, build)) {
                candidates.add(skillId);
            }
        }
        while (picked.size() < skillCount && !candidates.isEmpty()) {
            String drawn = WeightedPick.pick(candidates, skillId -> leanedWeight(skillId, build), random);
            candidates.remove(drawn);
            picked.add(drawn);
        }
        for (String heldSkillId : heldSkillIds) {
            if (picked.size() >= skillCount) {
                break;
            }
            picked.add(heldSkillId);
        }
        Set<String> kept = keptAfterRepick(new ArrayList<>(picked), heldSkillIds, Math.round(repickShare * skillCount));
        List<String> eliteOrder = new ArrayList<>();
        kept.stream().filter(focusAndLayerSkillIds::contains).forEach(eliteOrder::add);
        kept.stream().filter(skillId -> !focusAndLayerSkillIds.contains(skillId)).forEach(eliteOrder::add);
        return new Pick(new ArrayList<>(kept), new LinkedHashSet<>(eliteOrder.subList(0, Math.min(Math.max(0, eliteCount), eliteOrder.size()))));
    }

    private static Set<String> keptAfterRepick(List<String> pickedSkillIds, List<String> heldSkillIds, int repickedCount) {
        int skillCount = pickedSkillIds.size();
        Set<String> kept = new LinkedHashSet<>(pickedSkillIds.subList(0, Math.min(skillCount, Math.max(0, repickedCount))));
        heldSkillIds.stream().sorted(Comparator.comparingInt(MANAGED_SKILL_IDS::indexOf)).forEach(skillId -> {
            if (kept.size() < skillCount) {
                kept.add(skillId);
            }
        });
        for (String skillId : pickedSkillIds) {
            if (kept.size() >= skillCount) {
                break;
            }
            kept.add(skillId);
        }
        return kept;
    }

    static List<String> coreSkillIds(NpcOfficerBuild build) {
        List<String> coreSkillIds = new ArrayList<>(focusSkillIds(build));
        if (screens(build)) {
            coreSkillIds.add(Skills.POINT_DEFENSE);
        }
        coreSkillIds.addAll(layerSkillIds(build));
        if (build.longRangeRole()) {
            coreSkillIds.add(Skills.GUNNERY_IMPLANTS);
        }
        if (build.focuses(NpcWeaponFamily.STRIKECRAFT)) {
            coreSkillIds.addAll(STRIKECRAFT_SURVIVAL_SKILL_IDS);
        }
        return coreSkillIds;
    }

    static List<String> focusSkillIds(NpcOfficerBuild build) {
        Set<String> focusSkillIds = new LinkedHashSet<>();
        for (NpcWeaponFamily family : build.focusFamilies()) {
            String masterySkillId = masteryOf(family);
            if (masterySkillId != null) {
                focusSkillIds.add(masterySkillId);
            }
        }
        return new ArrayList<>(focusSkillIds);
    }

    static List<String> layerSkillIds(NpcOfficerBuild build) {
        List<String> layerSkillIds = new ArrayList<>();
        if (build.layers().contains(NpcDefenceLayer.PHASE) || build.layers().contains(NpcDefenceLayer.SHIELD)) {
            layerSkillIds.add(Skills.FIELD_MODULATION);
        }
        if (build.layers().contains(NpcDefenceLayer.ARMOUR)) {
            layerSkillIds.add(Skills.IMPACT_MITIGATION);
            layerSkillIds.add(Skills.POLARIZED_ARMOR);
        }
        return layerSkillIds;
    }

    private static String masteryOf(NpcWeaponFamily family) {
        return switch (family) {
            case BALLISTIC -> Skills.BALLISTIC_MASTERY;
            case NON_BEAM_ENERGY, BEAM -> Skills.ENERGY_WEAPON_MASTERY;
            case MISSILE -> Skills.MISSILE_SPECIALIZATION;
            case STRIKECRAFT -> null;
        };
    }

    private static boolean screens(NpcOfficerBuild build) {
        return NpcCaptainPersonality.isIn(SCREEN_JOBS, build.jobId()) || build.role() != null && SCREEN_ROLE.equals(build.role().id());
    }

    static boolean allowed(String skillId, NpcOfficerBuild build) {
        return switch (skillId) {
            case Skills.BALLISTIC_MASTERY -> build.focuses(NpcWeaponFamily.BALLISTIC);
            case Skills.ENERGY_WEAPON_MASTERY -> build.focuses(NpcWeaponFamily.NON_BEAM_ENERGY) || build.focuses(NpcWeaponFamily.BEAM);
            case Skills.MISSILE_SPECIALIZATION -> build.focuses(NpcWeaponFamily.MISSILE);
            case Skills.GUNNERY_IMPLANTS -> build.band() != NpcRangeBand.CLOSE;
            case Skills.FIELD_MODULATION -> build.shieldOrPhase();
            default -> true;
        };
    }

    static float leanedWeight(String skillId, NpcOfficerBuild build) {
        float baseWeight = FILLER_SKILL_IDS.contains(skillId) ? FILLER_WEIGHT : OTHER_WEIGHT;
        float lean = Math.max(0f, build.themeSkillWeights().getOrDefault(skillId, 0f));
        if (build.factionSkillIds().contains(skillId)) {
            lean += FACTION_LEAN;
        }
        if (build.band() == NpcRangeBand.CLOSE && CLOSE_RANGE_SKILL_IDS.contains(skillId)) {
            lean += CLOSE_RANGE_LEAN;
        }
        return baseWeight + lean;
    }
}
