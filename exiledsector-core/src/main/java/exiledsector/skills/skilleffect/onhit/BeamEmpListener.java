package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.combat.CombatQueries;
import exiledsector.skills.skilleffect.damage.HitMix;
import exiledsector.skills.skilleffect.damage.HitMixListener;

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
