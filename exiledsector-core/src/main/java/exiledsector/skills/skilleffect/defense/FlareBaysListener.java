package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.ShipAPI;

import java.util.Random;

final class FlareBaysListener extends AutoFlareListener {

    static final String FLARES_PER_BURST_KEY = "exiledSector_flareBaysFlaresPerBurst";
    static final String FLARE_WEAPON_ID = "flarelauncher1";
    private static final String FLARE_SOUND_ID = "launch_flare_1";

    FlareBaysListener(ShipAPI ownerShip) {
        this(ownerShip, new Random());
    }

    FlareBaysListener(ShipAPI ownerShip, Random random) {
        super(ownerShip, random, FLARES_PER_BURST_KEY, FLARE_WEAPON_ID, FLARE_SOUND_ID);
    }
}
