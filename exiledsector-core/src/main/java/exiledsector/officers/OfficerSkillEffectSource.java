package exiledsector.officers;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.characters.SkillSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effects.ModuleParents;
import exiledsector.effects.ResolvedTree;
import exiledsector.effects.ShipEffectContext;
import exiledsector.effects.ShipEffectSource;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.EffectTotals;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.aura.Aura;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class OfficerSkillEffectSource implements ShipEffectSource {

    public static final OfficerSkillEffectSource INSTANCE = new OfficerSkillEffectSource();
    static final String MOD_ID_PREFIX = "exiledSector_officerSkill_";

    public record Origin(String skillId) {
    }

    private OfficerSkillEffectSource() {
    }

    @Override
    public Object cacheKey(ShipEffectContext context) {
        return levels(captainOf(context));
    }

    @Override
    public List<EffectContribution> contributions(ShipEffectContext context) {
        return contributions(levels(captainOf(context)));
    }

    @Override
    public Map<SkillEffect, Float> moduleContributions(ShipEffectContext parentContext, ResolvedTree parentTree, ShipVariantAPI moduleVariant) {
        return moduleTotals(levels(captainOf(parentContext)));
    }

    @Override
    public String originName(Object origin, ShipSkillData shipData) {
        if (!(origin instanceof Origin skillOrigin)) {
            return null;
        }
        SkillSpecAPI spec = Global.getSettings().getSkillSpec(skillOrigin.skillId());
        return spec == null ? null : spec.getName();
    }

    public static List<EffectContribution> ownModuleItemModifiers(ShipEffectContext parentContext, boolean moduleHasAuras) {
        List<EffectContribution> modifiers = new ArrayList<>();
        for (EffectContribution contribution : contributions(levels(captainOf(parentContext)))) {
            List<SkillTypeEffect> effects = contribution.effects().stream()
                    .filter(effect -> modifiesOwnModuleItems(effect.effect(), moduleHasAuras)).toList();
            if (!effects.isEmpty()) {
                modifiers.add(contribution.withEffects(effects));
            }
        }
        return modifiers;
    }

    private static boolean modifiesOwnModuleItems(SkillEffect effect, boolean moduleHasAuras) {
        return effect.socketedItemScaling() != null || moduleHasAuras && Aura.isAuraEffect(effect) && Aura.withMainEffect(effect) == null;
    }

    static List<EffectContribution> contributions(Map<String, Float> levels) {
        if (levels.isEmpty()) {
            return List.of();
        }
        List<EffectContribution> contributions = new ArrayList<>();
        levels.forEach((skillId, level) -> {
            OfficerSkill skill = OfficerSkills.skill(skillId);
            List<SkillTypeEffect> effects = skill == null ? List.of() : skill.effectsAt(level);
            if (!effects.isEmpty()) {
                contributions.add(new EffectContribution(new Origin(skillId), MOD_ID_PREFIX + skillId + "_", effects,
                        null, null, false, false));
            }
        });
        return contributions;
    }

    static Map<SkillEffect, Float> moduleTotals(Map<String, Float> levels) {
        Map<SkillEffect, Float> sums = new LinkedHashMap<>();
        for (EffectContribution contribution : contributions(levels)) {
            for (SkillTypeEffect effect : contribution.effects()) {
                if (effect.effect().moduleShare().isShared()) {
                    sums.merge(effect.effect(), effect.magnitude(), Float::sum);
                }
            }
        }
        return sums.isEmpty() ? Map.of() : EffectTotals.permanentTotals(sums);
    }

    static Map<String, Float> levels(PersonAPI captain) {
        MutableCharacterStatsAPI stats = captain == null ? null : captain.getStats();
        if (stats == null) {
            return Map.of();
        }
        Map<String, Float> levels = null;
        for (OfficerSkill skill : OfficerSkills.all()) {
            float level = stats.getSkillLevel(skill.id());
            if (level > 0f) {
                if (levels == null) {
                    levels = new LinkedHashMap<>();
                }
                levels.put(skill.id(), level);
            }
        }
        return levels == null ? Map.of() : levels;
    }

    private static PersonAPI captainOf(ShipEffectContext context) {
        if (context == null) {
            return null;
        }
        FleetMemberAPI parentMember = ModuleParents.parentOfOwnTree(context.variant());
        FleetMemberAPI captainedMember = parentMember == null ? context.member() : parentMember;
        return captainedMember == null ? null : captainedMember.getCaptain();
    }
}
