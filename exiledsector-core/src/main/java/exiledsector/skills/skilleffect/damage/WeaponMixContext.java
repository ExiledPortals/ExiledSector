package exiledsector.skills.skilleffect.damage;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;

public record WeaponMixContext(MutableShipStatsAPI shipStats, WeaponSpecAPI spec, WeaponSlotAPI slot, FighterWingSpecAPI wing) {

    public WeaponMixContext(MutableShipStatsAPI shipStats, WeaponSpecAPI spec, WeaponSlotAPI slot) {
        this(shipStats, spec, slot, null);
    }

    public static WeaponMixContext onWing(FighterWingSpecAPI wing, WeaponSpecAPI spec) {
        return new WeaponMixContext(null, spec, null, wing);
    }

    public float magnitude(String key) {
        return shipStats == null ? 0f : shipStats.getDynamic().getValue(key, 0f);
    }
}
