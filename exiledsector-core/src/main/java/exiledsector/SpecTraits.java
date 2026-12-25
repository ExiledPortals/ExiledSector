package exiledsector;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.loading.WeaponSpecAPI;

import java.util.Set;

public final class SpecTraits {

    private SpecTraits() {
    }

    public static boolean isPointDefense(WeaponSpecAPI weaponSpec) {
        Set<AIHints> aiHints = weaponSpec == null ? null : weaponSpec.getAIHints();
        return aiHints != null && (aiHints.contains(AIHints.PD) || aiHints.contains(AIHints.PD_ONLY));
    }

    public static boolean isPointDefense(WeaponAPI weapon) {
        return weapon != null && (weapon.hasAIHint(AIHints.PD) || weapon.hasAIHint(AIHints.PD_ONLY));
    }

    public static boolean hasShields(ShieldType shieldType) {
        return shieldType == ShieldType.FRONT || shieldType == ShieldType.OMNI;
    }

    public static int moduleFighterBays(ShipVariantAPI variant) {
        if (variant == null || variant.getModuleSlots() == null) {
            return 0;
        }
        int moduleBays = 0;
        for (String moduleSlotId : variant.getModuleSlots()) {
            ShipVariantAPI moduleVariant = variant.getModuleVariant(moduleSlotId);
            if (moduleVariant != null && moduleVariant.getHullSpec() != null) {
                moduleBays += moduleVariant.getHullSpec().getFighterBays();
            }
        }
        return moduleBays;
    }
}
