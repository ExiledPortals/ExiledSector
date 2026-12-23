package exiledsector.ui.refit.filter;

import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;

record PickerContext(ShipAPI ship, MutableCharacterStatsAPI characterStats, WeaponSlotAPI slot) {

    MutableShipStatsAPI shipStats() {
        return ship == null ? null : ship.getMutableStats();
    }
}
