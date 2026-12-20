package exiledsector.items.lpc;

import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.unlocked.UnlockedDataRules;

public final class UnlockedLpcDataRules extends UnlockedDataRules {

    public static final UnlockedLpcDataRules INSTANCE = new UnlockedLpcDataRules();

    private UnlockedLpcDataRules() {
        super(new Shape(ModifierScope.LPC, LpcModifierPool.POOL, UnlockedLpcDefinitions.DEFINITIONS, UnlockedLpcImplicits.DATA_PATH,
                "the DRM-unlocked LPC corruption pool", UnlockedLpcSpecs::isUnlockedLpcId, UnlockedLpcEligibility::excluded,
                UnlockedLpcEligibility.EXCLUSIONS_PATH, "DRM-unlocked LPC"));
    }
}
