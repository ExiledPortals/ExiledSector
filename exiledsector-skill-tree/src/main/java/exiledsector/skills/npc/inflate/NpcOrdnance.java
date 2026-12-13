package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;

public interface NpcOrdnance {

    float weaponCost(WeaponSpecAPI weapon, ShipVariantAPI variant);

    float spareOrdnance(ShipVariantAPI variant);

    void spendSpareOnFlux(ShipVariantAPI variant);
}
