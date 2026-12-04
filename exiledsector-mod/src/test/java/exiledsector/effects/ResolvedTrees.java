package exiledsector.effects;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.items.hull.HullUpgradeEffectSource;
import exiledsector.skills.DiminishingReturns;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.ShipSections;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.StatBaseline;

import java.util.List;

final class ResolvedTrees {

    record FixedSections(List<ShipSections.UnlockedSection> sections) implements ShipEffectSource {

        @Override
        public Object cacheKey(ShipEffectContext context) {
            return sections;
        }

        @Override
        public List<EffectContribution> contributions(ShipEffectContext context) {
            return HullUpgradeEffectSource.contributions(sections, context.hullSize(), 0);
        }

        @Override
        public String originName(Object origin, ShipSkillData shipData) {
            return HullUpgradeEffectSource.INSTANCE.originName(origin, shipData);
        }
    }

    private ResolvedTrees() {
    }

    static ResolvedTree of(ShipSkillData shipData, HullSize hullSize) {
        return of(shipData, hullSize, 1f);
    }

    static ResolvedTree of(ShipSkillData shipData, HullSize hullSize, float bonusScale) {
        return of(shipData, hullSize, bonusScale, List.of());
    }

    static ResolvedTree of(ShipSkillData shipData, HullSize hullSize, float bonusScale, List<ShipSections.UnlockedSection> sections) {
        return of(shipData, hullSize, bonusScale, sections, StatBaseline.NONE, DiminishingReturns.OFF);
    }

    static ResolvedTree of(ShipSkillData shipData, HullSize hullSize, float bonusScale, List<ShipSections.UnlockedSection> sections,
                           StatBaseline statBaseline, DiminishingReturns.Config diminishing) {
        return ResolvedTree.of(new ShipEffectContext(shipData, null, null, hullSize), bonusScale, statBaseline, diminishing,
                List.of(SkillTreeEffectSource.INSTANCE, new FixedSections(sections)));
    }
}
