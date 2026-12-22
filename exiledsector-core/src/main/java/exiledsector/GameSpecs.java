package exiledsector;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;

public final class GameSpecs {

    private GameSpecs() {
    }

    public static ShipHullSpecAPI hullOrNull(String hullId) {
        SettingsAPI settings = Global.getSettings();
        if (hullId == null || settings == null) {
            return null;
        }
        try {
            return settings.getHullSpec(hullId);
        } catch (RuntimeException missingHull) {
            return null;
        }
    }

    public static WeaponSpecAPI weaponOrNull(String weaponId) {
        SettingsAPI settings = Global.getSettings();
        if (weaponId == null || settings == null) {
            return null;
        }
        try {
            return settings.getWeaponSpec(weaponId);
        } catch (RuntimeException missingWeapon) {
            return null;
        }
    }

    public static FighterWingSpecAPI wingOrNull(String wingId) {
        SettingsAPI settings = Global.getSettings();
        if (wingId == null || settings == null) {
            return null;
        }
        try {
            return settings.getFighterWingSpec(wingId);
        } catch (RuntimeException missingWing) {
            return null;
        }
    }
}
