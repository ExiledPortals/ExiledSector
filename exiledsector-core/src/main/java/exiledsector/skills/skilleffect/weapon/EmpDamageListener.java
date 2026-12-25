package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.damage.EmpOnlyHits;
import exiledsector.skills.skilleffect.damage.HitMix;
import exiledsector.skills.skilleffect.damage.HitMixListener;
import exiledsector.skills.skilleffect.SkillEffectSupport;

final class EmpDamageListener extends HitMixListener {

    static final String EMP_INCREASED_PERCENT_KEY = "exiledSector_empDamageIncreasedPercent";
    static final String EMP_MORE_PERCENT_KEY = "exiledSector_empDamagePercent";

    EmpDamageListener(ShipAPI ownerShip) {
        super(ownerShip);
        EmpOnlyHits.register(ownerShip);
    }

    @Override
    public void resolve(HitMix.Hit hit) {
        if (hit.target() instanceof ShipAPI) {
            hit.increaseEmp(magnitude(EMP_INCREASED_PERCENT_KEY));
            hit.moreEmp(SkillEffectSupport.multFrom(magnitude(EMP_MORE_PERCENT_KEY)));
        }
    }
}
