package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.ShipCombatListener;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

final class PlasmaAggregatorListener extends ShipCombatListener implements AdvanceableListener {

    static final String FIRE_RATE_PERCENT_KEY = "exiledSector_plasmaAggregatorFireRatePercent";
    static final String FLUX_COST_PERCENT_KEY = "exiledSector_plasmaAggregatorFluxCostPercent";
    private static final String MOD_ID_PREFIX = "exiledSector_plasmaAggregator_";

    private final List<WeaponAPI> fasterWeapons = new ArrayList<>();
    private final List<WeaponAPI> sustainedBeams = new ArrayList<>();
    private final Map<WeaponAPI, Boolean> refundedShots = new IdentityHashMap<>();
    private boolean sorted;

    PlasmaAggregatorListener(ShipAPI ownerShip) {
        super(ownerShip, MOD_ID_PREFIX);
    }

    @Override
    public void advance(float amount) {
        if (!ownerIsAliveNotHulk()) {
            ownerShip.getMutableStats().getFluxDissipation().unmodify(modId);
            return;
        }
        if (!sorted) {
            sortWeapons();
        }
        SynergyWeapons.hasten(fasterWeapons, amount, magnitude(FIRE_RATE_PERCENT_KEY) / 100f, false);
        float fluxShare = magnitude(FLUX_COST_PERCENT_KEY) / 100f;
        refundShots(fluxShare);
        ownerShip.getMutableStats().getFluxDissipation().modifyFlat(modId, sustainedBeamRefund(fluxShare));
    }

    private void sortWeapons() {
        sorted = true;
        for (WeaponAPI weapon : ownerShip.getAllWeapons()) {
            if (weapon.isDecorative()) {
                continue;
            }
            if (SynergyWeapons.isSynergy(weapon) && !SynergyWeapons.isSustainedBeam(weapon)) {
                fasterWeapons.add(weapon);
            }
            if (!SynergyWeapons.isSynergyOrInSynergyMount(weapon)) {
                continue;
            }
            if (SynergyWeapons.isSustainedBeam(weapon)) {
                sustainedBeams.add(weapon);
            } else {
                refundedShots.put(weapon, true);
            }
        }
    }

    private void refundShots(float fluxShare) {
        float refund = 0f;
        for (Map.Entry<WeaponAPI, Boolean> shot : refundedShots.entrySet()) {
            WeaponAPI weapon = shot.getKey();
            if (weapon.isFiring()) {
                if (Boolean.FALSE.equals(shot.getValue())) {
                    shot.setValue(true);
                    refund += weapon.getFluxCostToFire() * fluxShare;
                }
            } else if (!weapon.isInBurst()) {
                shot.setValue(false);
            }
        }
        if (refund <= 0f) {
            return;
        }
        FluxTrackerAPI flux = ownerShip.getFluxTracker();
        float softFlux = flux.getCurrFlux() - flux.getHardFlux();
        if (softFlux > 0f) {
            flux.decreaseFlux(Math.min(softFlux, refund));
        }
    }

    /*
     * @sps plasma-aggregator.sustained-beam-refund
     * @what Calculate the flat dissipation bonus for tracked sustained beams that are firing.
     * @params fluxShare - Fraction of each firing beam's flux cost to refund.
     * @sideEffects none
     * @returns The sum of firing costs times the fraction, or zero when no tracked beam is firing.
     */
    private float sustainedBeamRefund(float fluxShare) {
        float refund = 0f;
        for (WeaponAPI beam : sustainedBeams) {
            if (beam.isFiring()) {
                refund += beam.getFluxCostToFire() * fluxShare;
            }
        }
        return refund;
    }
}
