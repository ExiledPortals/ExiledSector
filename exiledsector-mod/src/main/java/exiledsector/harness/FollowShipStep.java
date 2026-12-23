package exiledsector.harness;

import com.fs.starfarer.api.combat.BaseEveryFrameCombatPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ViewportAPI;
import com.fs.starfarer.api.input.InputEventAPI;

import java.util.List;

final class FollowShipStep implements HarnessStep {

    static final float KEEP_ZOOM = 0f;

    private final String shipSelector;
    private final float zoom;

    FollowShipStep(String shipSelector, float zoom) {
        if (zoom < 0f) {
            throw new IllegalArgumentException("followShip needs a zoom above 0, not " + zoom);
        }
        this.shipSelector = shipSelector;
        this.zoom = zoom;
    }

    @Override
    public String name() {
        return "followShip " + shipSelector + (zoom == KEEP_ZOOM ? "" : " at zoom " + zoom);
    }

    @Override
    public StepOutcome advance(StepContext context) {
        CombatEngineAPI engine = SimulatorAccess.combat();
        if (engine == null) {
            return StepOutcome.failed("followShip only works in combat; run a simulate step first");
        }
        ShipAPI ship = CombatShips.find(engine, shipSelector);
        if (ship == null) {
            return StepOutcome.running("no ship matches " + shipSelector + " yet");
        }
        ViewportAPI viewport = engine.getViewport();
        float viewMult = zoom == KEEP_ZOOM ? viewport.getViewMult() : zoom;
        engine.addPlugin(new CameraLock(engine, shipSelector, ship, viewport.getVisibleWidth() / viewport.getViewMult(),
                viewport.getVisibleHeight() / viewport.getViewMult(), viewMult));
        return StepOutcome.passed("the camera follows " + CombatShips.describe(ship) + " at zoom " + viewMult);
    }

    static final class CameraLock extends BaseEveryFrameCombatPlugin {

        private final CombatEngineAPI engine;
        private final String shipSelector;
        private ShipAPI followedShip;
        private final float unzoomedWidth;
        private final float unzoomedHeight;
        private final float viewMult;

        CameraLock(CombatEngineAPI engine, String shipSelector, ShipAPI ship, float unzoomedWidth, float unzoomedHeight, float viewMult) {
            this.engine = engine;
            this.shipSelector = shipSelector;
            this.followedShip = ship;
            this.unzoomedWidth = unzoomedWidth;
            this.unzoomedHeight = unzoomedHeight;
            this.viewMult = viewMult;
        }

        @Override
        public void advance(float amount, List<InputEventAPI> events) {
            ViewportAPI viewport = engine.getViewport();
            if (!engine.isEntityInPlay(followedShip) || !followedShip.isAlive()) {
                followedShip = CombatShips.PLAYER.equalsIgnoreCase(shipSelector) ? null : CombatShips.find(engine, shipSelector);
            }
            if (followedShip == null && CombatShips.FIGHTER.equalsIgnoreCase(shipSelector) && engine.getPlayerShip() != null) {
                return;
            }
            if (followedShip == null) {
                viewport.setExternalControl(false);
                engine.removePlugin(this);
                return;
            }
            float visibleWidth = unzoomedWidth * viewMult;
            float visibleHeight = unzoomedHeight * viewMult;
            viewport.setExternalControl(true);
            viewport.setViewMult(viewMult);
            viewport.set(followedShip.getLocation().x - visibleWidth / 2f, followedShip.getLocation().y - visibleHeight / 2f, visibleWidth, visibleHeight);
        }
    }
}
