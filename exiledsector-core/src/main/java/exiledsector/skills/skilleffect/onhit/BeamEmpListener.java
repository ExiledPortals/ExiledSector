package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.HitMix;
import exiledsector.skills.skilleffect.HitMixListener;

final class BeamEmpListener extends HitMixListener {

    static final String EMP_PERCENT_KEY = "exiledSector_beamDamageEmpPercent";

    BeamEmpListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    @Override
    public void resolve(HitMix.Hit hit) {
        if (!hit.shieldHit() && hit.param() instanceof BeamAPI && CombatQueries.hostileShip(ownerShip, hit.target()) != null) {
            hit.gainEmp(magnitude(EMP_PERCENT_KEY) / 100f);
        }
    }
}
