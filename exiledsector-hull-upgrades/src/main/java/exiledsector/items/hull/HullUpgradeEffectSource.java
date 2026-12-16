package exiledsector.items.hull;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effects.AuraOverflow;
import exiledsector.effects.AuraSwitchOff;
import exiledsector.effects.ModuleLinks;
import exiledsector.effects.ResolvedTree;
import exiledsector.effects.ShipEffectContext;
import exiledsector.effects.ShipEffectSource;
import exiledsector.items.pattern.HullPatternClones;
import exiledsector.officers.OfficerSkillEffectSource;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.DiminishingReturns;
import exiledsector.skills.AffinityScaling;
import exiledsector.skills.AffinitySteps;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.EffectTotals;
import exiledsector.skills.ShipSections;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.StatBaseline;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.aura.Aura;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import exiledsector.skills.skilleffect.stationmodule.ModuleShare;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class HullUpgradeEffectSource implements ShipEffectSource {

    public static final HullUpgradeEffectSource INSTANCE = new HullUpgradeEffectSource();
    static final String MOD_ID_PREFIX = "exiledSector_framework_";

    private record ModuleTotalsKey(HullSize moduleHullSize) {
    }

    record SectionSource(ShipSkillData shipData, ShipVariantAPI variant, boolean parentsItems) {

        SectionSource(ShipSkillData shipData, ShipVariantAPI variant) {
            this(shipData, variant, false);
        }

        List<ShipSections.UnlockedSection> sections() {
            return ShipSections.forVariant(shipData, variant);
        }

        int sModCount() {
            return variant == null ? 0 : variant.getSMods().size();
        }
    }

    private HullUpgradeEffectSource() {
    }

    @Override
    public Object cacheKey(ShipEffectContext context) {
        SectionSource source = sectionSource(context);
        List<ShipSections.UnlockedSection> sections = source.sections();
        List<String> targets = sections.stream().map(unlocked -> String.valueOf(new HullItemOrigin(unlocked).targetSlotId())).toList();
        Object parentRevision = source.parentsItems() && source.shipData() != null ? source.shipData().revision() : null;
        return Arrays.asList(sections, targets, source.sModCount(), HullPatternClones.stampFor(source.shipData()), parentRevision);
    }

    @Override
    public AuraSwitchOff auraSwitchOff() {
        return AuraSwitchOff.SECOND;
    }

    @Override
    public String originName(Object origin, ShipSkillData shipData) {
        return origin instanceof HullItemOrigin hullItem && hullItem.unlocked().item() != null ? hullItem.unlocked().item().name() : null;
    }

    @Override
    public List<EffectContribution> contributions(ShipEffectContext context) {
        SectionSource source = sectionSource(context);
        List<EffectContribution> contributions = contributions(source.sections(), context.hullSize(), source.sModCount());
        return source.parentsItems() ? withoutEffectsModulesCannotUse(contributions) : contributions;
    }

    static List<EffectContribution> withoutEffectsModulesCannotUse(List<EffectContribution> contributions) {
        List<EffectContribution> usable = new ArrayList<>(contributions.size());
        for (EffectContribution contribution : contributions) {
            List<SkillTypeEffect> effects = contribution.effects().stream()
                    .filter(effect -> modulesCanUse(effect.effect())).toList();
            if (!effects.isEmpty()) {
                usable.add(contribution.withEffects(effects));
            }
        }
        return usable;
    }


    private static boolean modulesCanUse(SkillEffect effect) {
        AffinityScaling scaling = effect.affinityScaling();
        SkillEffect landsAs = scaling == null ? effect : scaling.target();
        return AffinitySteps.feedsAffinityTotals(effect) || landsAs.moduleShare() != ModuleShare.EXCLUDE && !Aura.isAuraEffect(landsAs);
    }

    static SectionSource sectionSource(ShipEffectContext context) {
        String moduleRecordId = ShipRecords.taggedShipId(context.variant());
        if (ShipRecords.isModuleRecordId(moduleRecordId) && !ModuleHullItems.ownItems()) {
            FleetMemberAPI parent = ModuleHullItems.parentOfRecord(moduleRecordId);
            return new SectionSource(ShipSkillDataManager.find(ShipRecords.moduleParentId(moduleRecordId)), parent == null ? null : parent.getVariant(),
                    true);
        }
        return new SectionSource(context.shipData(), context.variant());
    }

    public static List<EffectContribution> contributions(List<ShipSections.UnlockedSection> sections, HullSize hullSize, int sModCount) {
        List<EffectContribution> contributions = new ArrayList<>();
        for (ShipSections.UnlockedSection unlocked : sections) {
            List<SkillTypeEffect> effects = perSMod(ShipSections.appliedEffects(unlocked, hullSize), sModCount);
            if (!effects.isEmpty()) {
                contributions.add(EffectContribution.scaledPermanent(new HullItemOrigin(unlocked), MOD_ID_PREFIX + unlocked.section().id() + "_",
                        Collections.unmodifiableList(effects)));
            }
        }
        return contributions;
    }

    @Override
    public Map<SkillEffect, Float> moduleContributions(ShipEffectContext parentContext, ResolvedTree parentTree, ShipVariantAPI moduleVariant) {
        HullSize moduleHullSize = ModuleLinks.moduleHullSize(moduleVariant, parentTree.hullSize());
        if (ModuleHullItems.ownItems()) {
            String moduleRecordId = ModuleHullItems.ownRecordId(moduleVariant);
            if (moduleRecordId == null) {
                return Map.of();
            }
            SectionSource source = new SectionSource(ShipSkillDataManager.find(moduleRecordId), moduleVariant);
            return ownModuleTotals(withOfficerModifiers(parentContext, contributions(source.sections(), moduleHullSize, source.sModCount())),
                    StatBaseline.of(moduleVariant), DiminishingReturns.current());
        }
        return parentTree.derived(new ModuleTotalsKey(moduleHullSize),
                () -> moduleTotals(parentTree.contributions(), parentTree.hullSize(), moduleHullSize));
    }

    static List<EffectContribution> withOfficerModifiers(ShipEffectContext parentContext, List<EffectContribution> moduleItemContributions) {
        if (moduleItemContributions.isEmpty()) {
            return moduleItemContributions;
        }
        List<EffectContribution> officerModifiers = OfficerSkillEffectSource.ownModuleItemModifiers(parentContext, hasAura(moduleItemContributions));
        if (officerModifiers.isEmpty()) {
            return moduleItemContributions;
        }
        List<EffectContribution> combined = new ArrayList<>(moduleItemContributions);
        combined.addAll(officerModifiers);
        return combined;
    }

    private static boolean hasAura(List<EffectContribution> contributions) {
        for (EffectContribution contribution : contributions) {
            for (SkillTypeEffect effect : contribution.effects()) {
                if (Aura.withMainEffect(effect.effect()) != null) {
                    return true;
                }
            }
        }
        return false;
    }

    static Map<SkillEffect, Float> ownModuleTotals(List<EffectContribution> contributions, StatBaseline baseline, DiminishingReturns.Config diminishing) {
        if (contributions.isEmpty()) {
            return Map.of();
        }
        EffectTotals totals = AuraOverflow.withinLimit(INSTANCE, contributions, remaining -> EffectTotals.of(remaining, 1f, baseline, diminishing));
        for (EffectTotals.Group group : totals.groups()) {
            if (group.temporarySeconds() == null) {
                Map<SkillEffect, Float> moduleTotals = new LinkedHashMap<>(group.totals());
                moduleTotals.keySet().removeIf(effect -> effect.moduleShare() == ModuleShare.EXCLUDE && !Aura.isAuraEffect(effect)
                        || AffinitySteps.feedsAffinityTotals(effect) || effect.affinityScaling() != null);
                return moduleTotals;
            }
        }
        return Map.of();
    }

    static Map<SkillEffect, Float> moduleTotals(List<EffectContribution> parentContributions, HullSize parentHullSize, HullSize moduleHullSize) {
        List<EffectContribution> hullItemContributions = new ArrayList<>();
        List<EffectContribution> otherContributions = new ArrayList<>();
        for (EffectContribution contribution : parentContributions) {
            if (contribution.permanent() && contribution.origin() instanceof HullItemOrigin) {
                hullItemContributions.add(contribution);
            } else {
                otherContributions.add(contribution);
            }
        }
        if (hullItemContributions.isEmpty()) {
            return Map.of();
        }
        Map<SkillEffect, Float> sums = new LinkedHashMap<>();
        for (EffectContribution contribution : hullItemContributions) {
            ShipSections.UnlockedSection unlocked = ((HullItemOrigin) contribution.origin()).unlocked();
            Map<SkillEffect, Float> flatScales = flatScales(unlocked, parentHullSize, moduleHullSize);
            for (SkillTypeEffect effect : contribution.effects()) {
                if (!AffinitySteps.feedsAffinityTotals(effect.effect()) && effect.effect().affinityScaling() == null) {
                    add(sums, effect.effect(), effect.magnitude() * flatScales.getOrDefault(effect.effect(), 1f));
                }
            }
        }
        Map<SkillEffect, Float> affinityTotals = AffinitySteps.totals(parentContributions);
        addSteppedAffinityGain(sums, parentContributions, affinityTotals, AffinitySteps.totals(otherContributions));
        AffinitySteps.scaledBonuses(hullItemContributions, affinityTotals, AffinitySteps.equalTolerance(parentContributions))
                .forEach(bonus -> add(sums, bonus.effect(), bonus.magnitude()));
        sums.keySet().removeIf(effect -> effect.moduleShare() == ModuleShare.EXCLUDE || Aura.isAuraEffect(effect));
        return EffectTotals.permanentTotals(sums);
    }

    private static void addSteppedAffinityGain(Map<SkillEffect, Float> sums, List<EffectContribution> parentContributions,
                                               Map<SkillEffect, Float> affinityTotals, Map<SkillEffect, Float> affinityTotalsWithoutHullItems) {
        Map<SkillEffect, Float> bonusesWithoutHullItems = new HashMap<>();
        AffinitySteps.bonuses(affinityTotalsWithoutHullItems)
                .forEach(bonus -> bonusesWithoutHullItems.merge(bonus.effect(), bonus.magnitude(), Float::sum));
        Map<SkillEffect, Float> resolvedRatios = AffinitySteps.resolvedBonusRatios(parentContributions);
        for (SkillTypeEffect bonus : AffinitySteps.bonuses(affinityTotals)) {
            float gain = bonus.magnitude() - bonusesWithoutHullItems.getOrDefault(bonus.effect(), 0f);
            if (gain > 0f) {
                add(sums, bonus.effect(), gain * resolvedRatios.getOrDefault(bonus.effect(), 1f));
            }
        }
    }

    private static Map<SkillEffect, Float> flatScales(ShipSections.UnlockedSection unlocked, HullSize parentHullSize, HullSize moduleHullSize) {
        if (moduleHullSize == parentHullSize) {
            return Map.of();
        }
        Map<SkillEffect, Float> atModuleSize = flatSums(ShipSections.appliedEffects(unlocked, moduleHullSize));
        Map<SkillEffect, Float> scales = new HashMap<>();
        flatSums(ShipSections.appliedEffects(unlocked, parentHullSize))
                .forEach((effect, parentSum) -> scales.put(effect, atModuleSize.getOrDefault(effect, 0f) / parentSum));
        return scales;
    }

    private static Map<SkillEffect, Float> flatSums(List<SkillTypeEffect> effects) {
        Map<SkillEffect, Float> sums = new HashMap<>();
        for (SkillTypeEffect effect : effects) {
            if (effect.effect().statMode() == StatMode.FLAT) {
                sums.merge(effect.effect(), effect.magnitude(), Float::sum);
            }
        }
        sums.values().removeIf(sum -> sum == 0f);
        return sums;
    }

    private static void add(Map<SkillEffect, Float> sums, SkillEffect effect, float magnitude) {
        sums.merge(effect, magnitude, (total, added) -> EffectTotals.combined(effect, total, added));
    }

    private static List<SkillTypeEffect> perSMod(List<SkillTypeEffect> effects, int sModCount) {
        return effects.stream().map(effect -> effect.effect() == SpecialSkillEffect.HIGHEST_AFFINITY_FLAT_PER_S_MOD
                ? new SkillTypeEffect(effect.effect(), effect.magnitude() * sModCount) : effect).toList();
    }
}
