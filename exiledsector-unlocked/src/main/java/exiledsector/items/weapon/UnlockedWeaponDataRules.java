package exiledsector.items.weapon;

import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.unlocked.UnlockedDataRules;

public final class UnlockedWeaponDataRules extends UnlockedDataRules {

    public static final UnlockedWeaponDataRules INSTANCE = new UnlockedWeaponDataRules();

    private UnlockedWeaponDataRules() {
        super(new Shape(ModifierScope.WEAPON, WeaponModifierPool.POOL, UnlockedWeaponDefinitions.DEFINITIONS, UnlockedWeaponImplicits.DATA_PATH,
                "the DRM-unlocked weapon corruption pool", UnlockedWeaponSpecs::isUnlockedWeaponId, UnlockedWeaponEligibility::excluded,
                UnlockedWeaponEligibility.EXCLUSIONS_PATH, "DRM-unlocked weapon"));
    }
}
