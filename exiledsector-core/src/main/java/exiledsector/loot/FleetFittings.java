package exiledsector.loot;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;

import java.util.Map;

public record FleetFittings(FleetLoss loss, String factionId, Map<String, Integer> fittedWeapons, Map<String, Integer> fittedWings) {

    public FleetFittings {
        fittedWeapons = fittedWeapons == null ? Map.of() : Map.copyOf(fittedWeapons);
        fittedWings = fittedWings == null ? Map.of() : Map.copyOf(fittedWings);
    }

    public static void count(FleetMemberAPI member, Map<String, Integer> fittedWeapons, Map<String, Integer> fittedWings) {
        if (member != null && !member.isFighterWing()) {
            count(member.getVariant(), fittedWeapons, fittedWings);
        }
    }

    private static void count(ShipVariantAPI variant, Map<String, Integer> fittedWeapons, Map<String, Integer> fittedWings) {
        if (variant == null) {
            return;
        }
        for (String slotId : variant.getNonBuiltInWeaponSlots()) {
            String weaponId = variant.getWeaponId(slotId);
            if (weaponId != null) {
                fittedWeapons.merge(weaponId, 1, Integer::sum);
            }
        }
        for (String wingId : variant.getNonBuiltInWings()) {
            if (wingId != null) {
                fittedWings.merge(wingId, 1, Integer::sum);
            }
        }
        for (String moduleSlotId : variant.getModuleSlots()) {
            count(variant.getModuleVariant(moduleSlotId), fittedWeapons, fittedWings);
        }
    }
}
