package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;

public final class OwnStrikecraftReach {

    static final String CARRIER_HAS_STRIKECRAFT_AT_ANY_DISTANCE_KEY = "exiledSector_carrierHasStrikecraftCoveredAtAnyDistance";

    private OwnStrikecraftReach() {
    }

    public static void markCarrier(ShipAPI carrier) {
        carrier.setCustomData(CARRIER_HAS_STRIKECRAFT_AT_ANY_DISTANCE_KEY, Boolean.TRUE);
    }

    static boolean carrierMarked(ShipAPI carrier) {
        return carrier.getCustomData().containsKey(CARRIER_HAS_STRIKECRAFT_AT_ANY_DISTANCE_KEY);
    }
}
