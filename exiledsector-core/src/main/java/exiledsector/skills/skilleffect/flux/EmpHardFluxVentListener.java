package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.combat.listeners.DamageListener;
import exiledsector.skills.skilleffect.FluxMoves;
import exiledsector.skills.skilleffect.ShipCombatListener;

final class EmpHardFluxVentListener extends ShipCombatListener implements DamageListener {

    static final String VENT_PERCENT_KEY = "exiledSector_empDamageTakenHardFluxVentPercent";

    EmpHardFluxVentListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    @Override
    public void reportDamageApplied(Object source, CombatEntityAPI target, ApplyDamageResultAPI result) {
        if (target != ownerShip || result.getEmpDamage() <= 0f || !ownerIsAliveNotHulk()) {
            return;
        }
        FluxTrackerAPI flux = ownerShip.getFluxTracker();
        if (flux != null) {
            FluxMoves.ventHardFlux(flux, result.getEmpDamage() * magnitude(VENT_PERCENT_KEY) / 100f);
        }
    }
}
