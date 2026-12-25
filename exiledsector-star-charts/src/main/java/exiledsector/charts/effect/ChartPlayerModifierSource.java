package exiledsector.charts.effect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.effectsource.ResolvedTree;
import exiledsector.effectsource.ShipEffectContext;
import exiledsector.effectsource.ShipEffectSource;

public final class ChartPlayerModifierSource implements ShipEffectSource {

    public static final ChartPlayerModifierSource INSTANCE = new ChartPlayerModifierSource();

    private ChartPlayerModifierSource() {
    }

    @Override
    public void applyToShip(MutableShipStatsAPI stats) {
        ChartPlayerModifiers.applyToShip(stats);
    }

    @Override
    public void applyToFighter(ShipAPI fighter, ShipAPI ship) {
        ChartPlayerModifiers.applyToFighter(fighter, ship);
    }

    @Override
    public void afterShipCreation(ShipAPI ship, ResolvedTree resolvedTree) {
        ChartPlayerModifiers.afterShipCreation(ship);
    }

    @Override
    public void applyToModule(ShipEffectContext parentContext, MutableShipStatsAPI moduleStats) {
        ChartPlayerModifiers.applyToModule(parentContext.member(), moduleStats);
    }

    @Override
    public void afterModuleCreation(ShipEffectContext parentContext, ShipAPI module) {
        ChartPlayerModifiers.afterModuleCreation(parentContext.member(), module);
    }

    @Override
    public void applyToModuleFighter(ShipEffectContext parentContext, ShipAPI fighter, ShipAPI module) {
        ChartPlayerModifiers.applyToModuleFighter(parentContext.member(), fighter, module);
    }
}
