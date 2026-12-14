package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.impl.CoreAutofitPlugin;

final class NpcCommanderOrdnance implements NpcOrdnance {

    private final PersonAPI commander;
    private final MutableCharacterStatsAPI commanderStats;
    private CoreAutofitPlugin fluxFitter;

    NpcCommanderOrdnance(PersonAPI commander) {
        this.commander = commander;
        this.commanderStats = commander == null ? null : commander.getStats();
    }

    @Override
    public float weaponCost(WeaponSpecAPI weapon, ShipVariantAPI variant) {
        return weapon.getOrdnancePointCost(commanderStats, variant.getStatsForOpCosts());
    }

    @Override
    public float spareOrdnance(ShipVariantAPI variant) {
        return variant.getHullSpec().getOrdnancePoints(commanderStats) - variant.computeOPCost(commanderStats);
    }

    @Override
    public void spendSpareOnFlux(ShipVariantAPI variant) {
        fluxFitter().addExtraVents(variant);
        fluxFitter().addExtraCaps(variant);
    }

    @Override
    public int maxVents(ShipVariantAPI variant) {
        return fluxFitter().getMaxVents(variant.getHullSize());
    }

    @Override
    public int maxCapacitors(ShipVariantAPI variant) {
        return fluxFitter().getMaxCaps(variant.getHullSize());
    }

    private CoreAutofitPlugin fluxFitter() {
        if (fluxFitter == null) {
            fluxFitter = new CoreAutofitPlugin(commander);
        }
        return fluxFitter;
    }
}
