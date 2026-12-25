package exiledsector.effectsource.phantom;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.compat.EmergentThreatsVisuals;

public interface PhantomHullModVisual {

    PhantomHullModVisual NONE = new PhantomHullModVisual() {
    };

    static PhantomHullModVisual forHullMod(String hullModId) {
        return EmergentThreatsVisuals.forHullMod(hullModId);
    }

    default void afterShipCreation(ShipAPI ship) {
    }

    default void advanceInCombat(ShipAPI ship, float amount) {
    }
}
