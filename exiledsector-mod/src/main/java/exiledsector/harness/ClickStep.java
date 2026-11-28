package exiledsector.harness;

import java.util.ArrayList;
import java.util.List;

final class ClickStep implements HarnessStep {

    static final int HOLD_FRAMES = 3;
    static final int KEY_LEAD_FRAMES = 2;
    static final String LEFT = "left";
    static final String RIGHT = "right";

    private final boolean rightButton;
    private final boolean holdingControl;
    private final boolean holdingShift;
    private final float holdSeconds;
    private float pressedAtSeconds = -1f;

    ClickStep(String button, boolean holdingControl, boolean holdingShift, float holdSeconds) {
        if (!LEFT.equals(button) && !RIGHT.equals(button)) {
            throw new IllegalArgumentException("click presses the " + LEFT + " or " + RIGHT + " button, not \"" + button + "\"");
        }
        this.rightButton = RIGHT.equals(button);
        this.holdingControl = holdingControl;
        this.holdingShift = holdingShift;
        this.holdSeconds = Math.max(0f, holdSeconds);
    }

    @Override
    public String name() {
        String click = (holdingControl ? "ctrl-" : "") + (holdingShift ? "shift-" : "") + "click";
        String pressed = rightButton ? click + " " + RIGHT : click;
        return holdSeconds > 0f ? pressed + " held " + holdSeconds + " s" : pressed;
    }

    @Override
    public StepOutcome advance(StepContext context) throws Throwable {
        List<Integer> heldKeys = heldKeys();
        int pressFrame = heldKeys.isEmpty() ? 0 : KEY_LEAD_FRAMES;
        int releaseFrame = pressFrame + HOLD_FRAMES;
        int frame = context.frame();
        if (frame == 0) {
            for (int key : heldKeys) {
                HarnessMouse.pressKey(key);
            }
        }
        if (frame == pressFrame) {
            HarnessMouse.press(buttonMask());
            pressedAtSeconds = context.seconds();
        }
        if (frame < releaseFrame || context.seconds() - pressedAtSeconds < holdSeconds) {
            return StepOutcome.RUNNING;
        }
        HarnessMouse.release(buttonMask());
        for (int key : heldKeys) {
            HarnessMouse.releaseKey(key);
        }
        return StepOutcome.passed(name() + " at " + Math.round(HarnessMouse.position().x) + ", " + Math.round(HarnessMouse.position().y));
    }

    private List<Integer> heldKeys() {
        List<Integer> keys = new ArrayList<>();
        if (holdingControl) {
            keys.add(HarnessMouse.CONTROL_KEY);
        }
        if (holdingShift) {
            keys.add(HarnessMouse.SHIFT_KEY);
        }
        return keys;
    }

    private int buttonMask() {
        return rightButton ? HarnessMouse.RIGHT_BUTTON_MASK : HarnessMouse.LEFT_BUTTON_MASK;
    }
}
