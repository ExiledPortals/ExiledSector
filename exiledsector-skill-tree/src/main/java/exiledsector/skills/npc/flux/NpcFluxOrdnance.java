package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.inflate.NpcOrdnance;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

public record NpcFluxOrdnance(int ordnanceBudget, Map<String, Float> commanderDiscountsByWeaponId, int maxVents, int maxCapacitors)
        implements NpcOrdnance {

    public NpcFluxOrdnance {
        commanderDiscountsByWeaponId = Map.copyOf(commanderDiscountsByWeaponId);
    }

    public static NpcFluxOrdnance of(NpcOrdnance commanderOrdnance, ShipVariantAPI fitted, Collection<WeaponSpecAPI> palette) {
        Map<String, Float> discountsByWeaponId = new HashMap<>();
        palette.forEach(weapon -> recordDiscount(discountsByWeaponId, commanderOrdnance, weapon, fitted));
        float fittedDiscount = 0f;
        for (String slotId : fitted.getNonBuiltInWeaponSlots()) {
            WeaponSpecAPI weapon = fitted.getWeaponSpec(slotId);
            if (weapon != null) {
                recordDiscount(discountsByWeaponId, commanderOrdnance, weapon, fitted);
                fittedDiscount += discountsByWeaponId.getOrDefault(weapon.getWeaponId(), 0f);
            }
        }
        float ordnanceBudget = commanderOrdnance.spareOrdnance(fitted) + fitted.computeOPCost(null) + fittedDiscount;
        return new NpcFluxOrdnance(Math.round(ordnanceBudget), discountsByWeaponId, commanderOrdnance.maxVents(fitted),
                commanderOrdnance.maxCapacitors(fitted));
    }

    private static void recordDiscount(Map<String, Float> discountsByWeaponId, NpcOrdnance commanderOrdnance, WeaponSpecAPI weapon,
                                       ShipVariantAPI fitted) {
        if (!discountsByWeaponId.containsKey(weapon.getWeaponId())) {
            float discount = commanderOrdnance.weaponCost(weapon, fitted) - weapon.getOrdnancePointCost(null, fitted.getStatsForOpCosts());
            discountsByWeaponId.put(weapon.getWeaponId(), discount);
        }
    }

    @Override
    public float weaponCost(WeaponSpecAPI weapon, ShipVariantAPI variant) {
        return weapon.getOrdnancePointCost(null, variant.getStatsForOpCosts()) + commanderDiscountsByWeaponId.getOrDefault(weapon.getWeaponId(), 0f);
    }

    @Override
    public float spareOrdnance(ShipVariantAPI variant) {
        float fittedDiscount = 0f;
        for (String slotId : variant.getNonBuiltInWeaponSlots()) {
            WeaponSpecAPI weapon = variant.getWeaponSpec(slotId);
            if (weapon != null) {
                fittedDiscount += commanderDiscountsByWeaponId.getOrDefault(weapon.getWeaponId(), 0f);
            }
        }
        return ordnanceBudget - variant.computeOPCost(null) - fittedDiscount;
    }

    @Override
    public void spendSpareOnFlux(ShipVariantAPI variant) {
        throw new UnsupportedOperationException("the flux balance spends spare ordnance on vents and capacitors itself");
    }

    @Override
    public int maxVents(ShipVariantAPI variant) {
        return maxVents;
    }

    @Override
    public int maxCapacitors(ShipVariantAPI variant) {
        return maxCapacitors;
    }
}
