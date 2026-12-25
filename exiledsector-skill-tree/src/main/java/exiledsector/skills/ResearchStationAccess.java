package exiledsector.skills;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.compat.EmergentThreatsCompat;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.unlock.BlueprintCategory;
import exiledsector.skills.unlock.SkillTypeUnlockStatus;
import exiledsector.skills.unlock.UnlockCondition;
import exiledsector.skills.shiptree.ShipSkillData;

import java.util.List;

public enum ResearchStationAccess {
    QUALIFIED_HULL, AUTOMATED, INTEGRATION, MISSING_BLUEPRINT, INCOMPATIBLE_HULL;

    private static final List<UnlockCondition> BLUEPRINT = List.of(
            UnlockCondition.blueprint(BlueprintCategory.HULLMOD, EmergentThreatsCompat.AI_SUBSYSTEM_INTEGRATION));

    public boolean isFree() {
        return this == QUALIFIED_HULL || this == AUTOMATED;
    }

    public boolean allowsIntegration() {
        return this == INTEGRATION;
    }

    public static ResearchStationAccess of(ShipVariantAPI variant, ShipSkillData data) {
        return of(EmergentThreatsCompat.takesAdaptiveSubsystems(variant), EmergentThreatsCompat.isAbomination(variant),
                !SkillTypeUnlockStatus.isLocked(BLUEPRINT, data), ShipProfile.automated(variant));
    }

    static ResearchStationAccess of(boolean qualifiedHull, boolean incompatibleHull, boolean blueprintKnown, boolean automated) {
        if (qualifiedHull) {
            return QUALIFIED_HULL;
        }
        if (incompatibleHull) {
            return INCOMPATIBLE_HULL;
        }
        if (!blueprintKnown) {
            return MISSING_BLUEPRINT;
        }
        return automated ? AUTOMATED : INTEGRATION;
    }
}
