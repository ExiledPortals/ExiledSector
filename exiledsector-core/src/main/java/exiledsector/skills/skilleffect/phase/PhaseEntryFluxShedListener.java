package exiledsector.skills.skilleffect.phase;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.FluxMoves;

final class PhaseEntryFluxShedListener extends PhaseTransitionListener {

    static final String SHED_PERCENT_KEY = "exiledSector_phaseEntryHardFluxToSoftPercent";

    PhaseEntryFluxShedListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    @Override
    void onPhaseEntry() {
        FluxMoves.softenHardFlux(ownerShip.getFluxTracker(), magnitude(SHED_PERCENT_KEY));
    }
}
