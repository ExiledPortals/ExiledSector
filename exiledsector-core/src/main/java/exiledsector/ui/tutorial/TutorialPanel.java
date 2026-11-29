package exiledsector.ui.tutorial;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import exiledsector.ui.refit.UiReflection;
import exiledsector.ui.util.FramedPanelPlugin;

import java.util.List;

public final class TutorialPanel extends BaseCustomUIPanelPlugin {

    private final CustomPanelAPI hostPanel;
    private final TutorialOverlay overlay;
    private final CustomPanelAPI coverPanel;
    private PositionAPI coverPosition;

    private TutorialPanel(CustomPanelAPI hostPanel, TutorialOverlay overlay) {
        this.hostPanel = hostPanel;
        this.overlay = overlay;
        PositionAPI hostPosition = hostPanel.getPosition();
        coverPanel = Global.getSettings().createCustom(hostPosition.getWidth(), hostPosition.getHeight(), this);
        hostPanel.addComponent(coverPanel).inTL(0f, 0f);
    }

    public static TutorialPanel cover(CustomPanelAPI hostPanel, TutorialOverlay overlay) {
        return new TutorialPanel(hostPanel, overlay);
    }

    public void raise() {
        hostPanel.removeComponent(coverPanel);
        hostPanel.addComponent(coverPanel).inTL(0f, 0f);
    }

    @Override
    public void advance(float amount) {
        overlay.advance(amount);
        keepOnTop();
    }

    private void keepOnTop() {
        List<?> children;
        try {
            children = UiReflection.children(hostPanel);
        } catch (Throwable failure) {
            children = List.of();
        }
        int coverIndex = children.indexOf(coverPanel);
        if (coverIndex < 0) {
            raise();
            return;
        }
        boolean pointerInside = overlay.pointerReaches(Global.getSettings().getMouseX(), Global.getSettings().getMouseY());
        for (Object child : children.subList(coverIndex + 1, children.size())) {
            if (!mayFloatAbove(child, pointerInside)) {
                raise();
                return;
            }
        }
    }

    private static boolean mayFloatAbove(Object child, boolean pointerInside) {
        if (!(child instanceof CustomPanelAPI panel)) {
            return false;
        }
        if (panel.getPlugin() == null) {
            return true;
        }
        return pointerInside && panel.getPlugin() instanceof FramedPanelPlugin framed && framed.isHoverTooltip();
    }

    public void remove() {
        hostPanel.removeComponent(coverPanel);
    }

    @Override
    public void positionChanged(PositionAPI coverPosition) {
        this.coverPosition = coverPosition;
    }

    @Override
    public void processInput(List<InputEventAPI> events) {
        for (InputEventAPI event : events) {
            if (!event.isConsumed()) {
                overlay.passes(event);
            }
        }
    }

    @Override
    public void render(float alphaMult) {
        if (coverPosition != null) {
            overlay.render(coverPosition, Global.getSettings().getMouseX(), Global.getSettings().getMouseY(), alphaMult);
        }
    }
}
