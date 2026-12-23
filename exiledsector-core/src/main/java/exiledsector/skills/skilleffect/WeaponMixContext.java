package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;

public record WeaponMixContext(MutableShipStatsAPI shipStats, WeaponSpecAPI spec, WeaponSlotAPI slot) {

    public float magnitude(String key) {
        return shipStats == null ? 0f : shipStats.getDynamic().getValue(key, 0f);
    }
}
