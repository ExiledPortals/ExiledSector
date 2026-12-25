package exiledsector.effectsource;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.DiminishingReturns;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.StatBaseline;

import java.util.List;

final class ResolvedTrees {

    private ResolvedTrees() {
    }

    static ResolvedTree of(ShipSkillData shipData, HullSize hullSize) {
        return of(shipData, hullSize, 1f);
    }

    static ResolvedTree of(ShipSkillData shipData, HullSize hullSize, float bonusScale) {
        return ResolvedTree.of(new ShipEffectContext(shipData, null, null, hullSize), bonusScale, StatBaseline.NONE, DiminishingReturns.OFF,
                List.of(SkillTreeEffectSource.INSTANCE));
    }
}
