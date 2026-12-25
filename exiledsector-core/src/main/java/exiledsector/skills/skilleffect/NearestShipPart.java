package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI.ShipEngineAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.combat.CombatQueries;
import org.lwjgl.util.vector.Vector2f;

public record NearestShipPart(WeaponAPI weapon, ShipEngineAPI engine) {

    public static NearestShipPart of(ShipAPI ship, Vector2f point) {
        WeaponAPI nearestWeapon = null;
        float nearestWeaponDistanceSquared = Float.MAX_VALUE;
        for (WeaponAPI weapon : ship.getAllWeapons()) {
            if (weapon.isDecorative() || weapon.isDisabled() || weapon.isPermanentlyDisabled()) {
                continue;
            }
            float distanceSquared = CombatQueries.distanceSquared(weapon.getLocation(), point);
            if (distanceSquared < nearestWeaponDistanceSquared) {
                nearestWeapon = weapon;
                nearestWeaponDistanceSquared = distanceSquared;
            }
        }
        ShipEngineAPI nearestEngine = null;
        float nearestEngineDistanceSquared = Float.MAX_VALUE;
        ShipEngineControllerAPI engineController = ship.getEngineController();
        if (engineController != null) {
            for (ShipEngineAPI engine : engineController.getShipEngines()) {
                if (engine.isSystemActivated() || engine.isDisabled() || engine.isPermanentlyDisabled()) {
                    continue;
                }
                float distanceSquared = CombatQueries.distanceSquared(engine.getLocation(), point);
                if (distanceSquared < nearestEngineDistanceSquared) {
                    nearestEngine = engine;
                    nearestEngineDistanceSquared = distanceSquared;
                }
            }
        }
        if (nearestEngine != null && nearestEngineDistanceSquared < nearestWeaponDistanceSquared) {
            return new NearestShipPart(null, nearestEngine);
        }
        return nearestWeapon == null ? null : new NearestShipPart(nearestWeapon, null);
    }

    public Vector2f location() {
        return weapon != null ? weapon.getLocation() : engine.getLocation();
    }

    public void disable() {
        if (weapon != null) {
            weapon.disable();
        } else {
            engine.disable();
        }
    }
}
