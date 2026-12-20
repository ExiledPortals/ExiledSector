package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseEveryFrameCombatPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ViewportAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import exiledsector.skills.skilleffect.CombatQueries;

import java.util.List;

final class WatchBattleStep implements HarnessStep {

    static final String MIN_COMBAT_ZOOM_SETTING = "minCombatZoom";
    static final String MAX_COMBAT_ZOOM_SETTING = "maxCombatZoom";
    static final float ENGINE_ZOOM_LIMIT = 0f;
    static final float DEFAULT_MARGIN = 600f;
    static final float DEFAULT_EASE_SECONDS = 1f;

    private final float minZoom;
    private final float maxZoom;
    private final float margin;
    private final float easeSeconds;

    WatchBattleStep(float minZoom, float maxZoom, float margin, float easeSeconds) {
        if (minZoom < 0f || maxZoom < 0f) {
            throw new IllegalArgumentException("watchBattle needs zooms above 0, not " + minZoom + " and " + maxZoom);
        }
        if (minZoom != ENGINE_ZOOM_LIMIT && maxZoom != ENGINE_ZOOM_LIMIT && minZoom > maxZoom) {
            throw new IllegalArgumentException("watchBattle needs minZoom " + minZoom + " at most maxZoom " + maxZoom);
        }
        if (margin < 0f || easeSeconds < 0f) {
            throw new IllegalArgumentException("watchBattle needs a margin and easeSeconds of at least 0, not " + margin + " and " + easeSeconds);
        }
        this.minZoom = minZoom;
        this.maxZoom = maxZoom;
        this.margin = margin;
        this.easeSeconds = easeSeconds;
    }

    @Override
    public String name() {
        return "watchBattle" + (minZoom == ENGINE_ZOOM_LIMIT ? "" : " from zoom " + minZoom) + (maxZoom == ENGINE_ZOOM_LIMIT ? "" : " up to zoom " + maxZoom);
    }

    @Override
    public StepOutcome advance(StepContext context) {
        CombatEngineAPI engine = SimulatorAccess.combat();
        if (engine == null) {
            return StepOutcome.failed("watchBattle only works in combat; run a simulate step first");
        }
        BattleFrame battleFrame = new BattleFrame();
        if (!battleFrame.frameFightingShips(engine)) {
            return StepOutcome.running("no ships are fighting yet");
        }
        float lowestZoom = minZoom == ENGINE_ZOOM_LIMIT ? Global.getSettings().getFloat(MIN_COMBAT_ZOOM_SETTING) : minZoom;
        float widestZoom = maxZoom == ENGINE_ZOOM_LIMIT ? Global.getSettings().getFloat(MAX_COMBAT_ZOOM_SETTING) : maxZoom;
        if (lowestZoom > widestZoom) {
            return StepOutcome.failed("watchBattle's lowest zoom " + lowestZoom + " is above its widest zoom " + widestZoom);
        }
        ViewportAPI viewport = engine.getViewport();
        Framing framing = new Framing(lowestZoom, widestZoom, margin, easeSeconds);
        engine.addPlugin(new BattleCamera(engine, battleFrame, framing, viewport.getVisibleWidth() / viewport.getViewMult(),
                viewport.getVisibleHeight() / viewport.getViewMult()));
        return StepOutcome.passed("the camera frames the " + battleFrame.shipCount() + " fighting ships of both sides at zoom " + lowestZoom
                + " to " + widestZoom);
    }

    static float eased(float current, float target, float amount, float easeSeconds) {
        if (easeSeconds <= 0f) {
            return target;
        }
        float blend = 1f - (float) Math.exp(-amount / easeSeconds);
        return current + (target - current) * blend;
    }

    static boolean watched(ShipAPI ship) {
        int owner = ship.getOwner();
        return (owner == CombatShips.PLAYER_SIDE || owner == CombatShips.ENEMY_SIDE) && CombatQueries.isAliveNotHulk(ship) && !ship.isFighter()
                && !CombatQueries.isAfterimage(ship) && !SpawnFleetStep.isSidelined(ship);
    }

    record Framing(float lowestZoom, float widestZoom, float margin, float easeSeconds) {
    }

    static final class BattleFrame {

        private float leftX;
        private float bottomY;
        private float rightX;
        private float topY;
        private int shipCount;

        void clear() {
            shipCount = 0;
        }

        void include(float x, float y, float radius) {
            if (shipCount == 0) {
                leftX = x - radius;
                bottomY = y - radius;
                rightX = x + radius;
                topY = y + radius;
            } else {
                leftX = Math.min(leftX, x - radius);
                bottomY = Math.min(bottomY, y - radius);
                rightX = Math.max(rightX, x + radius);
                topY = Math.max(topY, y + radius);
            }
            shipCount++;
        }

        boolean frameFightingShips(CombatEngineAPI engine) {
            clear();
            List<ShipAPI> ships = engine.getShips();
            for (int shipIndex = 0; shipIndex < ships.size(); shipIndex++) {
                ShipAPI ship = ships.get(shipIndex);
                if (watched(ship)) {
                    include(ship.getLocation().x, ship.getLocation().y, ship.getCollisionRadius());
                }
            }
            return !isEmpty();
        }

        boolean isEmpty() {
            return shipCount == 0;
        }

        int shipCount() {
            return shipCount;
        }

        float centerX() {
            return (leftX + rightX) / 2f;
        }

        float centerY() {
            return (bottomY + topY) / 2f;
        }

        float zoomToFit(Framing framing, float unzoomedWidth, float unzoomedHeight) {
            float widthZoom = (rightX - leftX + 2f * framing.margin()) / unzoomedWidth;
            float heightZoom = (topY - bottomY + 2f * framing.margin()) / unzoomedHeight;
            return Math.max(framing.lowestZoom(), Math.min(framing.widestZoom(), Math.max(widthZoom, heightZoom)));
        }
    }

    static final class BattleCamera extends BaseEveryFrameCombatPlugin {

        private final CombatEngineAPI engine;
        private final BattleFrame battleFrame;
        private final Framing framing;
        private final float unzoomedWidth;
        private final float unzoomedHeight;
        private float cameraX;
        private float cameraY;
        private float cameraZoom;
        private boolean framed;

        BattleCamera(CombatEngineAPI engine, BattleFrame battleFrame, Framing framing, float unzoomedWidth, float unzoomedHeight) {
            this.engine = engine;
            this.battleFrame = battleFrame;
            this.framing = framing;
            this.unzoomedWidth = unzoomedWidth;
            this.unzoomedHeight = unzoomedHeight;
        }

        @Override
        public void advance(float amount, List<InputEventAPI> events) {
            ViewportAPI viewport = engine.getViewport();
            if (engine.isCombatOver() || !battleFrame.frameFightingShips(engine)) {
                viewport.setExternalControl(false);
                engine.removePlugin(this);
                return;
            }
            float targetZoom = battleFrame.zoomToFit(framing, unzoomedWidth, unzoomedHeight);
            if (framed) {
                cameraX = eased(cameraX, battleFrame.centerX(), amount, framing.easeSeconds());
                cameraY = eased(cameraY, battleFrame.centerY(), amount, framing.easeSeconds());
                cameraZoom = eased(cameraZoom, targetZoom, amount, framing.easeSeconds());
            } else {
                cameraX = battleFrame.centerX();
                cameraY = battleFrame.centerY();
                cameraZoom = targetZoom;
                framed = true;
            }
            float visibleWidth = unzoomedWidth * cameraZoom;
            float visibleHeight = unzoomedHeight * cameraZoom;
            viewport.setExternalControl(true);
            viewport.setViewMult(cameraZoom);
            viewport.set(cameraX - visibleWidth / 2f, cameraY - visibleHeight / 2f, visibleWidth, visibleHeight);
        }
    }
}
