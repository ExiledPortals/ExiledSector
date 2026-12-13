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
        if (fluxFitter == null) {
            fluxFitter = new CoreAutofitPlugin(commander);
        }
        fluxFitter.addExtraVents(variant);
        fluxFitter.addExtraCaps(variant);
    }
}
