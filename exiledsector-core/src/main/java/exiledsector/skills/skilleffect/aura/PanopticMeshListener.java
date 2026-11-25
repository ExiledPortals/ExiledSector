package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.ScaledBonus;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.TickTimer;
import exiledsector.skills.skilleffect.weapon.WeaponScope;
import exiledsector.skills.skilleffect.weapon.WeaponStatFamily;

import java.util.List;

import static exiledsector.skills.skilleffect.ScaledBonus.percent;
import static exiledsector.skills.skilleffect.StatTarget.liveBonus;

final class PanopticMeshListener extends ShipCombatListener implements AdvanceableListener {

    static final String RANGE_PERCENT_KEY = "exiledSector_panopticMeshRangePercent";
    static final String CR_LOSS_PERCENT_KEY = "exiledSector_panopticMeshCrLossPercent";
    static final int MAX_MESHED_SHIPS = 4;
    private static final float COUNT_INTERVAL_SECONDS = 1f;
    private static final String MOD_ID = "exiledSector_panopticMesh";
    private static final ScaledBonus MESH_BONUS = new ScaledBonus(
            percent(WeaponStatFamily.RANGE.target(WeaponScope.ALL), RANGE_PERCENT_KEY),
            percent(liveBonus(MutableShipStatsAPI::getCRLossPerSecondPercent), CR_LOSS_PERCENT_KEY));

    private final TickTimer countTimer = TickTimer.dueOnFirstAdvance(COUNT_INTERVAL_SECONDS);
    private final ScaledBonus.Tracker meshBonus = MESH_BONUS.tracker();

    PanopticMeshListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    static boolean isMeshed(ShipAPI ship) {
        return ship.getMutableStats().getDynamic().getValue(RANGE_PERCENT_KEY, 0f) > 0f;
    }

    static int meshedAllies(ShipAPI ownerShip, List<ShipAPI> ships) {
        int count = 0;
        for (ShipAPI other : ships) {
            if (other != ownerShip && !other.isFighter() && other.getParentStation() == null && other.getOwner() == ownerShip.getOwner()
                    && CombatQueries.isAliveNotHulk(other) && !CombatQueries.isAfterimage(other) && isMeshed(other)) {
                count++;
            }
        }
        return Math.min(MAX_MESHED_SHIPS, count);
    }

    @Override
    public void advance(float amount) {
        if (!countTimer.advance(amount)) {
            return;
        }
        CombatEngineAPI engine = Global.getCombatEngine();
        int meshed = engine == null || !ownerIsAliveNotHulk() ? 0 : meshedAllies(ownerShip, engine.getShips());
        meshBonus.apply(ownerShip.getMutableStats(), MOD_ID, meshed);
    }
}
