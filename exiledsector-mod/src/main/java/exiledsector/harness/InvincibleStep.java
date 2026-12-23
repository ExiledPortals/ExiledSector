package exiledsector.harness;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;

import java.util.List;

final class InvincibleStep implements HarnessStep {

    private static final String SOURCE_ID = "exiledSector_harnessInvincible";

    private final String shipSelector;

    InvincibleStep(String shipSelector) {
        this.shipSelector = shipSelector;
    }

    @Override
    public String name() {
        return "invincible " + shipSelector;
    }

    @Override
    public StepOutcome advance(StepContext context) {
        CombatEngineAPI engine = SimulatorAccess.combat();
        if (engine == null) {
            return StepOutcome.failed("invincible only works in combat; run a simulate step first");
        }
        ShipAPI ship = CombatShips.find(engine, shipSelector);
        if (ship == null) {
            return StepOutcome.running("no ship matches " + shipSelector + " yet");
        }
        for (MutableStat damageTaken : damageTakenStats(ship.getMutableStats())) {
            damageTaken.modifyMult(SOURCE_ID, 0f);
        }
        return StepOutcome.passed(CombatShips.describe(ship) + " takes no hull, armor, shield, EMP, weapon or engine damage");
    }

    private static List<MutableStat> damageTakenStats(MutableShipStatsAPI stats) {
        return List.of(stats.getHullDamageTakenMult(), stats.getArmorDamageTakenMult(), stats.getShieldDamageTakenMult(),
                stats.getEmpDamageTakenMult(), stats.getWeaponDamageTakenMult(), stats.getEngineDamageTakenMult());
    }
}
