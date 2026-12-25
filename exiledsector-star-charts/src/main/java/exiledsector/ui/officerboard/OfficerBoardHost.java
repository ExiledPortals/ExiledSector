package exiledsector.ui.officerboard;

import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import exiledsector.Easing;
import exiledsector.charts.atlas.AtlasCell;
import exiledsector.i18n.Translation;
import exiledsector.ui.CanvasCamera;
import exiledsector.ui.CanvasDrag;
import exiledsector.ui.ChromeMetrics;
import exiledsector.ui.PointerGesture;
import exiledsector.ui.SkillTreeSounds;
import exiledsector.ui.atlas.AtlasMapCanvas;
import exiledsector.ui.atlas.AtlasOverlayFrame;
import exiledsector.ui.atlas.AtlasScreen;
import exiledsector.ui.atlas.AtlasSpotlight;
import org.lwjgl.input.Keyboard;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.List;

public final class OfficerBoardHost {

    private static final float OFFICERS_WIDTH = 120f;
    private static final float REPLAY_WIDTH = 100f;

    private final OfficerBoard officerBoard = new OfficerBoard();
    private final CanvasCamera camera;
    private final CanvasDrag<Void> drag;
    private final PointerGesture<Void> gesture;
    private final AtlasOverlayFrame frame;
    private final AtlasSpotlight spotlight;
    private PositionAPI panelPosition;
    private TooltipMakerAPI officersElement;
    private ButtonAPI officersButton;
    private TooltipMakerAPI replayElement;
    private ButtonAPI replayButton;

    public OfficerBoardHost(CanvasCamera camera, CanvasDrag<Void> drag, AtlasOverlayFrame frame, AtlasSpotlight spotlight) {
        this.camera = camera;
        this.drag = drag;
        this.gesture = drag.gesture();
        this.frame = frame;
        this.spotlight = spotlight;
    }

    public void addButtons(CustomPanelAPI panelRoot) {
        PositionAPI position = panelRoot.getPosition();
        float bottomRowTop = position.getHeight() - AtlasScreen.PANEL_MARGIN - AtlasScreen.CHROME_PAD - ChromeMetrics.CONTROL_HEIGHT;
        float officersLeft = officersLeft(position);
        officersElement = panelRoot.createUIElement(OFFICERS_WIDTH, ChromeMetrics.CONTROL_HEIGHT, false);
        officersButton = officersElement.addButton(Translation.text("chart.atlas.officers"), AtlasScreen.Control.OFFICERS, OFFICERS_WIDTH,
                ChromeMetrics.CONTROL_HEIGHT, 0f);
        panelRoot.addUIElement(officersElement).inTL(officersLeft, bottomRowTop);
        replayElement = panelRoot.createUIElement(REPLAY_WIDTH, ChromeMetrics.CONTROL_HEIGHT, false);
        replayButton = replayElement.addButton(Translation.text("chart.atlas.officers.replay"), AtlasScreen.Control.OFFICERS_REPLAY, REPLAY_WIDTH,
                ChromeMetrics.CONTROL_HEIGHT, 0f);
        panelRoot.addUIElement(replayElement).inTL(officersLeft - AtlasScreen.BUTTON_GAP - REPLAY_WIDTH, bottomRowTop);
        replayElement.setOpacity(0f);
        replayButton.setEnabled(false);
    }

    private static float officersLeft(PositionAPI position) {
        return position.getWidth() - AtlasScreen.PANEL_MARGIN - AtlasScreen.CHROME_PAD - OFFICERS_WIDTH;
    }

    public void positionChanged(PositionAPI position) {
        panelPosition = position;
    }

    public boolean isOpen() {
        return officerBoard.isOpen();
    }

    public boolean isShowing() {
        return officerBoard.isShowing();
    }

    public void open(AtlasMapCanvas map) {
        officerBoard.open(map.generator(), map.state());
        placeOfficerBoard();
        SkillTreeSounds.panelOpened();
    }

    public void close() {
        officerBoard.close();
    }

    public void replay() {
        if (officerBoard.isOpen()) {
            officerBoard.replay();
        }
    }

    public List<Vector2f> activeFaceCentres() {
        return officerBoard.activeFaceCentres();
    }

    public List<Vector2f> battleMarkCentres() {
        return officerBoard.battleMarkCentres();
    }

    private void placeOfficerBoard() {
        float boardBottom = panelPosition.getY() + AtlasScreen.PANEL_MARGIN + AtlasScreen.CHROME_PAD + ChromeMetrics.CONTROL_HEIGHT + AtlasScreen.BUTTON_GAP;
        float boardTop = panelPosition.getY() + panelPosition.getHeight() - AtlasScreen.sidePanelTop();
        officerBoard.place(frame.innerLeft() + AtlasScreen.CHROME_PAD, boardBottom, frame.innerWidth() - AtlasScreen.CHROME_PAD * 2f, boardTop - boardBottom);
    }

    public void input(InputEventAPI event, AtlasMapCanvas map) {
        if (event.isMouseMoveEvent()) {
            drag.pointerMoved(event.getX(), event.getY(), event.getDX(), event.getDY());
        } else if (event.isKeyboardEvent() && event.getEventValue() == Keyboard.KEY_ESCAPE) {
            if (event.isKeyDownEvent()) {
                officerBoard.close();
            }
        } else if (event.isKeyboardEvent() && event.getEventValue() == Keyboard.KEY_F2) {
            if (event.isKeyDownEvent()) {
                officerBoard.openHoveredCodex();
            }
        } else if (event.isMouseDownEvent() && event.isLMBEvent()) {
            if (!officerBoard.contains(event.getX(), event.getY())) {
                gesture.pressTarget(null, officerBoard, event.getX(), event.getY(), false, false, true);
            }
        } else if (event.isMouseUpEvent() && event.isLMBUpEvent()) {
            released(map, event.getX(), event.getY());
        } else if (event.isMouseScrollEvent() && !officerBoard.contains(event.getX(), event.getY())) {
            camera.scrollAt(event.getEventValue() > 0, event.getX(), event.getY(), panelPosition);
        }
        event.consume();
    }

    private void released(AtlasMapCanvas map, float x, float y) {
        boolean pressedOutside = gesture.isActive();
        boolean clickedOutside = gesture.releasedOn(officerBoard) && !officerBoard.contains(x, y);
        drag.release();
        if (clickedOutside) {
            officerBoard.close();
        } else if (!pressedOutside && officerBoard.contains(x, y)) {
            clicked(map, x, y);
        }
    }

    private void clicked(AtlasMapCanvas map, float x, float y) {
        AtlasCell battleCell = officerBoard.clickedBattleCell(x, y);
        AtlasCell commandCentre = officerBoard.clickedCommandCentre(x, y);
        if (battleCell != null) {
            spotlightFromBoard(map, battleCell);
        } else if (commandCentre != null) {
            spotlightFromBoard(map, commandCentre);
        } else if (officerBoard.clickedOfficer(x, y)) {
            SkillTreeSounds.refused();
        }
    }

    private void spotlightFromBoard(AtlasMapCanvas map, AtlasCell cell) {
        float visibleCentreX = (frame.innerLeft() + officerBoard.left()) / 2f;
        float panelCentreX = panelPosition.getX() + panelPosition.getWidth() / 2f;
        camera.panTo(map.displayX(cell) + (panelCentreX - visibleCentreX) / camera.zoom(), map.displayY(cell));
        spotlight.start(cell);
        SkillTreeSounds.panelOpened();
    }

    public void advance(float amount, float mouseX, float mouseY, float focusLevel, boolean focusing) {
        if (panelPosition != null && officerBoard.isShowing()) {
            placeOfficerBoard();
        }
        officerBoard.advance(amount, mouseX, mouseY);
        float officersOpacity = 1f - Easing.smooth(focusLevel);
        if (officersElement != null) {
            officersElement.setOpacity(officersOpacity);
            officersButton.setEnabled(!focusing);
        }
        if (replayElement != null) {
            boolean replayShown = officerBoard.isOpen() && officerBoard.canReplay();
            replayElement.setOpacity(replayShown ? officersOpacity : 0f);
            replayButton.setEnabled(replayShown);
        }
    }

    public void render(float alpha, float mouseX, float mouseY, Color accent) {
        float countRight = panelPosition.getX() + officersLeft(panelPosition) - AtlasScreen.BUTTON_GAP * 2f - REPLAY_WIDTH;
        float rowCentreY = panelPosition.getY() + AtlasScreen.PANEL_MARGIN + AtlasScreen.CHROME_PAD + ChromeMetrics.CONTROL_HEIGHT / 2f;
        officerBoard.renderChartCount(countRight, rowCentreY, alpha);
        officerBoard.render(alpha, mouseX, mouseY, accent);
    }
}
