package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseEveryFrameCombatPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ViewportAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import exiledsector.skills.skilleffect.CombatQueries;
import org.lwjgl.input.Keyboard;

import java.util.List;

final class WatchBattleStep implements HarnessStep {

    static final String MIN_COMBAT_ZOOM_SETTING = "minCombatZoom";
    static final String MAX_COMBAT_ZOOM_SETTING = "maxCombatZoom";
    static final float ENGINE_ZOOM_LIMIT = 0f;
    static final float DEFAULT_MARGIN = 600f;
    static final float DEFAULT_EASE_SECONDS = 1f;
    static final float ZOOM_STEP_PER_NOTCH = 1.15f;
    static final float KEY_PAN_SCREENS_PER_SECOND = 0.75f;
    static final int AUTO_FRAMING_KEY = Keyboard.KEY_HOME;

    private final float minZoom;
    private final float maxZoom;
    private final float margin;
    private final float easeSeconds;
    private final boolean manual;

    WatchBattleStep(float minZoom, float maxZoom, float margin, float easeSeconds, boolean manual) {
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
        this.manual = manual;
    }

    @Override
    public String name() {
        return "watchBattle" + (minZoom == ENGINE_ZOOM_LIMIT ? "" : " from zoom " + minZoom) + (maxZoom == ENGINE_ZOOM_LIMIT ? "" : " up to zoom " + maxZoom)
                + (manual ? "" : " without manual control");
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
                viewport.getVisibleHeight() / viewport.getViewMult(), manual ? new CameraInput() : null));
        return StepOutcome.passed("the camera frames the " + battleFrame.shipCount() + " fighting ships of both sides at zoom " + lowestZoom
                + " to " + widestZoom + (manual ? ", until a drag, WASD, the arrow keys or the wheel take it over (Home gives it back)" : ""));
    }

    static float eased(float current, float target, float amount, float easeSeconds) {
        if (easeSeconds <= 0f) {
            return target;
        }
        float blend = 1f - (float) Math.exp(-amount / easeSeconds);
        return current + (target - current) * blend;
    }

    static float zoomed(float zoom, int notches, float lowestZoom, float widestZoom) {
        float steppedZoom = zoom / (float) Math.pow(ZOOM_STEP_PER_NOTCH, notches);
        return Math.max(lowestZoom, Math.min(widestZoom, steppedZoom));
    }

    static float dragged(float cameraCoordinate, int screenDelta, float worldPerScreenUnit) {
        return cameraCoordinate - screenDelta * worldPerScreenUnit;
    }

    static float keyPanned(float cameraCoordinate, boolean towardLower, boolean towardHigher, float visibleSpan, float realSeconds) {
        int direction = (towardHigher ? 1 : 0) - (towardLower ? 1 : 0);
        return cameraCoordinate + direction * visibleSpan * KEY_PAN_SCREENS_PER_SECOND * realSeconds;
    }

    static boolean watched(ShipAPI ship) {
        int owner = ship.getOwner();
        return (owner == CombatShips.PLAYER_SIDE || owner == CombatShips.ENEMY_SIDE) && CombatQueries.isAliveNotHulk(ship) && !ship.isFighter()
                && !CombatQueries.isAfterimage(ship) && !SpawnFleetStep.isSidelined(ship);
    }

    record Framing(float lowestZoom, float widestZoom, float margin, float easeSeconds) {
    }

    static final class CameraInput {

        private boolean manualMode;
        private boolean dragging;
        private boolean panLeft;
        private boolean panRight;
        private boolean panDown;
        private boolean panUp;
        private int dragDeltaX;
        private int dragDeltaY;
        private int scrollNotches;

        void read(List<InputEventAPI> events) {
            dragDeltaX = 0;
            dragDeltaY = 0;
            scrollNotches = 0;
            for (int eventIndex = 0; eventIndex < events.size(); eventIndex++) {
                InputEventAPI event = events.get(eventIndex);
                if (!event.isConsumed() && handle(event)) {
                    event.consume();
                }
            }
        }

        boolean handle(InputEventAPI event) {
            if (event.isMouseScrollEvent()) {
                scrollNotches += Integer.signum(event.getEventValue());
                manualMode = true;
                return true;
            }
            if ((event.isLMBEvent() || event.isRMBEvent()) && (event.isMouseDownEvent() || event.isMouseUpEvent())) {
                dragging = event.isMouseDownEvent();
                return true;
            }
            if (event.isMouseMoveEvent()) {
                if (!dragging) {
                    return false;
                }
                dragDeltaX += event.getDX();
                dragDeltaY += event.getDY();
                manualMode = manualMode || event.getDX() != 0 || event.getDY() != 0;
                return true;
            }
            if (event.isKeyDownEvent() || event.isKeyUpEvent()) {
                return handleKey(event.getEventValue(), event.isKeyDownEvent());
            }
            return false;
        }

        private boolean handleKey(int keyCode, boolean pressed) {
            if (keyCode == AUTO_FRAMING_KEY) {
                if (pressed) {
                    manualMode = false;
                }
                return true;
            }
            if (keyCode == Keyboard.KEY_A || keyCode == Keyboard.KEY_LEFT) {
                panLeft = pressed;
            } else if (keyCode == Keyboard.KEY_D || keyCode == Keyboard.KEY_RIGHT) {
                panRight = pressed;
            } else if (keyCode == Keyboard.KEY_S || keyCode == Keyboard.KEY_DOWN) {
                panDown = pressed;
            } else if (keyCode == Keyboard.KEY_W || keyCode == Keyboard.KEY_UP) {
                panUp = pressed;
            } else {
                return false;
            }
            manualMode = manualMode || pressed;
            return true;
        }

        boolean manualMode() {
            return manualMode;
        }

        float pannedX(float cameraX, float worldPerScreenUnit, float visibleWidth, float realSeconds) {
            return keyPanned(dragged(cameraX, dragDeltaX, worldPerScreenUnit), panLeft, panRight, visibleWidth, realSeconds);
        }

        float pannedY(float cameraY, float worldPerScreenUnit, float visibleHeight, float realSeconds) {
            return keyPanned(dragged(cameraY, dragDeltaY, worldPerScreenUnit), panDown, panUp, visibleHeight, realSeconds);
        }

        float zoomedBy(float cameraZoom, Framing framing) {
            return scrollNotches == 0 ? cameraZoom : zoomed(cameraZoom, scrollNotches, framing.lowestZoom(), framing.widestZoom());
        }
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
        private final CameraInput cameraInput;
        private float cameraX;
        private float cameraY;
        private float cameraZoom;
        private boolean framed;

        BattleCamera(CombatEngineAPI engine, BattleFrame battleFrame, Framing framing, float unzoomedWidth, float unzoomedHeight, CameraInput cameraInput) {
            this.engine = engine;
            this.battleFrame = battleFrame;
            this.framing = framing;
            this.unzoomedWidth = unzoomedWidth;
            this.unzoomedHeight = unzoomedHeight;
            this.cameraInput = cameraInput;
        }

        @Override
        public void advance(float amount, List<InputEventAPI> events) {
            ViewportAPI viewport = engine.getViewport();
            if (engine.isCombatOver() || !battleFrame.frameFightingShips(engine)) {
                viewport.setExternalControl(false);
                engine.removePlugin(this);
                return;
            }
            if (cameraInput != null) {
                cameraInput.read(events);
            }
            if (cameraInput != null && cameraInput.manualMode() && framed) {
                followUser(viewport, amount);
            } else {
                followBattle(amount);
            }
            float visibleWidth = unzoomedWidth * cameraZoom;
            float visibleHeight = unzoomedHeight * cameraZoom;
            viewport.setExternalControl(true);
            viewport.setViewMult(cameraZoom);
            viewport.set(cameraX - visibleWidth / 2f, cameraY - visibleHeight / 2f, visibleWidth, visibleHeight);
        }

        private void followUser(ViewportAPI viewport, float amount) {
            float timeMult = engine.getTimeMult().getModifiedValue();
            float realSeconds = timeMult > 0f ? amount / timeMult : 0f;
            float worldPerScreenUnit = viewport.convertScreenWidthToWorldWidth(1f);
            cameraX = cameraInput.pannedX(cameraX, worldPerScreenUnit, unzoomedWidth * cameraZoom, realSeconds);
            cameraY = cameraInput.pannedY(cameraY, worldPerScreenUnit, unzoomedHeight * cameraZoom, realSeconds);
            cameraZoom = cameraInput.zoomedBy(cameraZoom, framing);
        }

        private void followBattle(float amount) {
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
        }
    }
}
