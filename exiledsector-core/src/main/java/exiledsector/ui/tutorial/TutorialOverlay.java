package exiledsector.ui.tutorial;

import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.ui.ScreenRect;
import exiledsector.ui.TooltipExpansion;
import exiledsector.ui.util.GLDraw;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

public final class TutorialOverlay {

    static final float DIM_ALPHA = 0.7f;
    private static final float BORDER_WIDTH = 2f;
    private static final float BORDER_MIN_ALPHA = 0.35f;
    private static final float PULSE_SECONDS = 1.6f;
    private static final float WINDOW_PADDING = 6f;

    private final TutorialsSeen seen;
    private final BooleanSupplier focusHeld;
    private final TutorialBox box = new TutorialBox();
    private final List<TutorialStep> steps = new ArrayList<>();
    private Runnable onEnd = () -> {
    };
    private int stepIndex = -1;
    private ScreenRect window = ScreenRect.NONE;
    private boolean focusDirty;
    private boolean heldLastFrame;
    private boolean pressPassedThrough;
    private float pulseClock;

    public TutorialOverlay(TutorialsSeen seen, BooleanSupplier focusHeld) {
        this.seen = seen;
        this.focusHeld = focusHeld;
    }

    public boolean shouldShow(Tutorial tutorial) {
        return seen.shouldShow(tutorial);
    }

    public boolean start(Tutorial tutorial, Runnable ended) {
        if (isRunning()) {
            return false;
        }
        steps.clear();
        for (TutorialStep step : tutorial.steps()) {
            if (step.focus().resolve() != null) {
                steps.add(step);
            }
        }
        seen.markSeen(tutorial);
        if (steps.isEmpty()) {
            return false;
        }
        onEnd = ended == null ? () -> {
        } : ended;
        pressPassedThrough = false;
        enter(0);
        return true;
    }

    public boolean isRunning() {
        return stepIndex >= 0;
    }

    int stepNumber() {
        return stepIndex + 1;
    }

    int stepCount() {
        return steps.size();
    }

    public void advance(float amount) {
        box.advance(amount);
        if (!isRunning()) {
            return;
        }
        pulseClock = (pulseClock + amount) % PULSE_SECONDS;
        TutorialAction action = currentStep().action();
        if (action != null && action.isDone()) {
            next();
        }
    }

    public void refocus() {
        focusDirty = true;
    }

    public void stop() {
        if (isRunning()) {
            end();
        }
    }

    public boolean passes(InputEventAPI event) {
        if (!isRunning()) {
            return true;
        }
        if (event.isMouseMoveEvent() || TooltipExpansion.isToggle(event)) {
            return true;
        }
        if (event.isLMBDownEvent()) {
            return pressPasses(event);
        }
        if (event.isLMBUpEvent() && pressPassedThrough) {
            pressPassedThrough = false;
            return true;
        }
        event.consume();
        return false;
    }

    private boolean pressPasses(InputEventAPI event) {
        float x = event.getX();
        float y = event.getY();
        TutorialAction action = currentStep().action();
        if (!box.contains(x, y) && action != null && !focusHeld.getAsBoolean() && action.passesClickAt(x, y)) {
            pressPassedThrough = true;
            return true;
        }
        event.consume();
        if (focusHeld.getAsBoolean()) {
            return false;
        }
        switch (box.pressAt(x, y)) {
            case NEXT -> next();
            case SKIP -> skip();
            case NONE -> {
            }
        }
        return false;
    }

    public boolean pointerReaches(float x, float y) {
        if (!isRunning()) {
            return true;
        }
        if (box.contains(x, y) || focusHeld.getAsBoolean()) {
            return false;
        }
        return window.contains(x, y) || currentStep().action() != null && currentStep().action().passesClickAt(x, y);
    }

    public ScreenRect nextButtonBounds() {
        return isRunning() ? box.nextBounds() : ScreenRect.NONE;
    }

    public ScreenRect skipButtonBounds() {
        return isRunning() ? box.skipBounds() : ScreenRect.NONE;
    }

    public boolean highlights(ScreenRect area) {
        return isRunning() && window.overlaps(area);
    }

    void next() {
        if (stepIndex + 1 >= steps.size()) {
            end();
        } else {
            currentStep().onLeave().run();
            enter(stepIndex + 1);
        }
    }

    void skip() {
        end();
    }

    private void enter(int index) {
        stepIndex = index;
        TutorialStep step = currentStep();
        step.onEnter().run();
        if (step.action() != null) {
            step.action().begin();
        }
        box.show(step, stepNumber(), stepCount());
        window = ScreenRect.NONE;
        focusDirty = true;
    }

    private void end() {
        currentStep().onLeave().run();
        stepIndex = -1;
        steps.clear();
        window = ScreenRect.NONE;
        pressPassedThrough = false;
        box.hide();
        Runnable ended = onEnd;
        onEnd = () -> {
        };
        ended.run();
    }

    private TutorialStep currentStep() {
        return steps.get(stepIndex);
    }

    public void render(PositionAPI host, float mouseX, float mouseY, float alphaMult) {
        if (!isRunning()) {
            return;
        }
        ScreenRect hostBounds = new ScreenRect(host.getX(), host.getY(), host.getWidth(), host.getHeight());
        boolean held = focusHeld.getAsBoolean();
        if (held) {
            heldLastFrame = true;
            SpotlightDim.draw(hostBounds, null, DIM_ALPHA * alphaMult);
            return;
        }
        if (heldLastFrame || focusDirty || !box.isPlaced()) {
            resolveFocus(hostBounds);
        }
        SpotlightDim.draw(hostBounds, window, DIM_ALPHA * alphaMult);
        renderBorder(alphaMult);
        box.render(mouseX, mouseY, alphaMult);
    }

    private void resolveFocus(ScreenRect hostBounds) {
        heldLastFrame = false;
        focusDirty = false;
        ScreenRect resolved = currentStep().focus().resolve();
        window = resolved == null || resolved.isEmpty() ? ScreenRect.NONE : resolved.inflated(WINDOW_PADDING);
        if (currentStep().action() != null) {
            currentStep().action().refocus();
        }
        box.place(hostBounds, window);
    }

    private void renderBorder(float alphaMult) {
        if (window.isEmpty()) {
            return;
        }
        float wave = 0.5f + 0.5f * (float) Math.cos(pulseClock / PULSE_SECONDS * Math.PI * 2f);
        float alpha = (BORDER_MIN_ALPHA + (1f - BORDER_MIN_ALPHA) * wave) * alphaMult;
        GLDraw.strokeQuad(window.left(), window.bottom(), window.width(), window.height(), Misc.getBasePlayerColor(), BORDER_WIDTH, alpha);
    }
}
