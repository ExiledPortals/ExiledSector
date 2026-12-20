package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.WeaponRangeModifier;
import exiledsector.skills.skilleffect.WeaponLocalMagnitudes;

final class UnlockedWeaponRangeListener implements WeaponRangeModifier {

    static final String RANGE_PERCENT_KEY = "exiledSector_unlockedWeaponRangePercent";

    @Override
    public float getWeaponRangePercentMod(ShipAPI ship, WeaponAPI weapon) {
        return WeaponLocalMagnitudes.of(ship, weapon, RANGE_PERCENT_KEY);
    }

    @Override
    public float getWeaponRangeMultMod(ShipAPI ship, WeaponAPI weapon) {
        return 1f;
    }

    @Override
    public float getWeaponRangeFlatMod(ShipAPI ship, WeaponAPI weapon) {
        return 0f;
    }
}
