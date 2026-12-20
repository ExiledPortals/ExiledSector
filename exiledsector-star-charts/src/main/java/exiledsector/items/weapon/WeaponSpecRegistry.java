package exiledsector.items.weapon;

import com.fs.starfarer.api.loading.WeaponSpecAPI;

public interface WeaponSpecRegistry {

    WeaponSpecAPI find(String weaponId);

    void put(String weaponId, WeaponSpecAPI spec);
}
