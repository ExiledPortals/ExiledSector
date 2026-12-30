package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.CombatQueries;
import org.lwjgl.util.vector.Vector2f;

import java.util.IdentityHashMap;
import java.util.Map;

final class RepairCoordinatorListener extends AuraSourceListener {

    static final String ARMOR_REPAIR_PERCENT_KEY = "exiledSector_repairCoordinatorArmorPercent";

    private final Map<ShipAPI, Float> armorRepairedByAlly = new IdentityHashMap<>();
    private ShipAPI repairTarget;
    private int repairCellX;
    private int repairCellY;

    RepairCoordinatorListener(ShipAPI ownerShip) {
        super(ownerShip);
        registerField();
    }

    @Override
    void registerField() {
        RepairCoordinatorField.register(this);
    }

    float armorRepairPercentPerSecond() {
        return ownerShip.isRetreating() || !auraActive() ? 0f : hullScaledStrength(ARMOR_REPAIR_PERCENT_KEY);
    }

    @Override
    boolean auraActive() {
        return ownerShip.getFluxTracker() != null && !ownerShip.getFluxTracker().isOverloadedOrVenting();
    }

    @Override
    float range() {
        return auraRange(RepairCoordinatorField.RANGE);
    }

    /*
     * @sps repair-coordinator.work-on
     * @what Record the ally and armor cell selected for repair.
     * @params ally - Ship whose armor grid contains the cell.
     * @params cellX - Column in the armor grid.
     * @params cellY - Row in the armor grid.
     * @sideEffects Replaces the listener's target ship and cell coordinates without repairing the cell.
     */
    void workOn(ShipAPI ally, int cellX, int cellY) {
        repairTarget = ally;
        repairCellX = cellX;
        repairCellY = cellY;
    }

    void stopWork() {
        repairTarget = null;
    }

    Vector2f workPoint() {
        ShipAPI ally = repairTarget;
        if (ally == null || !CombatQueries.isAliveNotHulk(ally) || ally.getArmorGrid() == null) {
            return null;
        }
        return ally.getArmorGrid().getLocation(repairCellX, repairCellY);
    }

    float armorRepaired(ShipAPI ally) {
        return armorRepairedByAlly.getOrDefault(ally, 0f);
    }

    void recordRepair(ShipAPI ally, float armorPoints) {
        armorRepairedByAlly.merge(ally, armorPoints, Float::sum);
    }
}
