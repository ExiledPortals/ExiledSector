package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.ShipAPI;

import java.util.Random;

final class SeekerFlareListener extends AutoFlareListener {

    static final String FLARES_PER_BURST_KEY = "exiledSector_seekerFlaresPerBurst";
    static final String FLARE_WEAPON_ID = "flarelauncher3";
    private static final String FLARE_SOUND_ID = "system_flare_launcher_active";

    SeekerFlareListener(ShipAPI ownerShip) {
        this(ownerShip, new Random());
    }

    SeekerFlareListener(ShipAPI ownerShip, Random random) {
        super(ownerShip, random, FLARES_PER_BURST_KEY, FLARE_WEAPON_ID, FLARE_SOUND_ID);
    }
}
