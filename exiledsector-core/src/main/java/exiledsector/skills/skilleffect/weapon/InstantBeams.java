package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.BeamWeaponSpecAPI;

public final class InstantBeams {

    public static final String KEY = "exiledSector_instantBeams";
    static final float INSTANT_BEAM_SPEED = 1_000_000f;

    private InstantBeams() {
    }

    public static boolean active(MutableShipStatsAPI stats) {
        return stats != null && stats.getDynamic().getValue(KEY, 0f) > 0f;
    }

    public static void apply(ShipAPI ship) {
        for (WeaponAPI weapon : ship.getAllWeapons()) {
            if (weapon.isBeam()) {
                weapon.ensureClonedSpec();
                if (weapon.getSpec() instanceof BeamWeaponSpecAPI spec) {
                    spec.setBeamSpeed(INSTANT_BEAM_SPEED);
                }
            }
        }
    }
}
