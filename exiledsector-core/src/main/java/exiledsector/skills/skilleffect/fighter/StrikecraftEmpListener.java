package exiledsector.skills.skilleffect.fighter;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.combat.CombatQueries;
import exiledsector.skills.skilleffect.damage.HitMix;
import exiledsector.skills.skilleffect.damage.HitMixListener;

final class StrikecraftEmpListener extends HitMixListener {

    static final String EMP_PERCENT_KEY = "exiledSector_strikecraftEmpDamagePercent";

    StrikecraftEmpListener(ShipAPI fighter, ShipAPI carrier) {
        super(fighter, carrier, null);
    }

    @Override
    public void resolve(HitMix.Hit hit) {
        if (!hit.shieldHit() && CombatQueries.hostileShip(ownerShip, hit.target()) != null) {
            hit.gainEmp(magnitude(EMP_PERCENT_KEY) / 100f);
        }
    }
}
