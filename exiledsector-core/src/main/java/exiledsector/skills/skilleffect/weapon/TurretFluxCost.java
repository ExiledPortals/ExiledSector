package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;

import java.util.List;

final class TurretFluxCost {

    static final float REDUCTION_PERCENT_PER_HARDPOINT = 10f;

    private TurretFluxCost() {
    }

    static float reductionPercent(ShipVariantAPI variant, float maxReductionPercent) {
        ShipHullSpecAPI hullSpec = variant == null ? null : variant.getHullSpec();
        float reduction = hardpointSlots(hullSpec) * REDUCTION_PERCENT_PER_HARDPOINT;
        return Math.min(reduction, Math.max(0f, maxReductionPercent));
    }

    static int hardpointSlots(ShipHullSpecAPI hullSpec) {
        List<WeaponSlotAPI> slots = hullSpec == null ? null : hullSpec.getAllWeaponSlotsCopy();
        if (slots == null) {
            return 0;
        }
        int hardpoints = 0;
        for (WeaponSlotAPI slot : slots) {
            if (slot.isWeaponSlot() && slot.isHardpoint() && !slot.isHidden() && !slot.isDecorative() && !slot.isSystemSlot()) {
                hardpoints++;
            }
        }
        return hardpoints;
    }
}
