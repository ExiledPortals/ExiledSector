package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;

public record NpcPhaseCloak(float activationCost, float upkeepPerSecond) {

    static NpcPhaseCloak of(ShipHullSpecAPI hullSpec, MutableShipStatsAPI stats) {
        if (!hullSpec.isPhase() || hullSpec.getShieldSpec() == null) {
            return null;
        }
        float hullCapacity = hullSpec.getFluxCapacity();
        return new NpcPhaseCloak(stats.getPhaseCloakActivationCostBonus().computeEffective(hullSpec.getShieldSpec().getPhaseCost() * hullCapacity),
                stats.getPhaseCloakUpkeepCostBonus().computeEffective(hullSpec.getShieldSpec().getPhaseUpkeep() * hullCapacity));
    }
}
