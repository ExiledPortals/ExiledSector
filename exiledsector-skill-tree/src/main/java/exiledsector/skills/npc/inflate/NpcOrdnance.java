package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.impl.CoreAutofitPlugin;

public interface NpcOrdnance {

    float weaponCost(WeaponSpecAPI weapon, ShipVariantAPI variant);

    default float wingCost(FighterWingSpecAPI wing, ShipVariantAPI variant) {
        return wing.getOpCost(variant.getStatsForOpCosts());
    }

    float spareOrdnance(ShipVariantAPI variant);

    void spendSpareOnFlux(ShipVariantAPI variant);

    default int maxVents(ShipVariantAPI variant) {
        return CoreAutofitPlugin.getBaseMax(variant.getHullSize());
    }

    default int maxCapacitors(ShipVariantAPI variant) {
        return CoreAutofitPlugin.getBaseMax(variant.getHullSize());
    }
}
