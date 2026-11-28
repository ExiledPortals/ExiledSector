package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.DealtDamage;
import exiledsector.skills.skilleffect.FluxMoves;
import exiledsector.skills.skilleffect.ShipCombatListener;

final class EmpDealtHardFluxVentListener extends ShipCombatListener {

    static final String VENT_PERCENT_KEY = "exiledSector_empDealtHardFluxVentPercent";

    EmpDealtHardFluxVentListener(ShipAPI ownerShip) {
        super(ownerShip);
        DealtDamage.onEmpDamage(ownerShip, this::onEmpDealt);
    }

    void onEmpDealt(ShipAPI target, float emp) {
        if (target.isHulk() || !CombatQueries.isHostile(ownerShip, target) || !ownerIsAliveNotHulk()) {
            return;
        }
        FluxTrackerAPI flux = ownerShip.getFluxTracker();
        if (flux != null) {
            FluxMoves.ventHardFlux(flux, emp * magnitude(VENT_PERCENT_KEY) / 100f);
        }
    }
}
