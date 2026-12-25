package exiledsector.effectsource;

import exiledsector.skills.DiminishingReturns;
import exiledsector.skills.StatBaseline;

import java.util.List;

public final class ModuleParentTrees {

    private ModuleParentTrees() {
    }

    public static void register(ShipEffectContext parentContext, ShipEffectSource parentTree) {
        ModuleParents.register(parentContext, ResolvedTree.of(parentContext, 1f, StatBaseline.NONE, DiminishingReturns.OFF, List.of(parentTree)));
    }
}
