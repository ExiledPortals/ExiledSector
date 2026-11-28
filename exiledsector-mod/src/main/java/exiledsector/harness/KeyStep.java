package exiledsector.harness;

import java.util.Locale;
import java.util.Map;

final class KeyStep implements HarnessStep {

    static final int FIRST_FUNCTION_KEY_CODE = 112;
    static final int FUNCTION_KEY_COUNT = 12;
    static final Map<String, Integer> NAMED_KEY_CODES = Map.of("ESCAPE", 27, "SPACE", 32, "ENTER", 10, "TAB", 9);

    private final String keyName;
    private final int keyCode;

    KeyStep(String keyName) {
        this.keyName = keyName == null ? "" : keyName.trim().toUpperCase(Locale.ROOT);
        this.keyCode = keyCode(this.keyName);
    }

    static int keyCode(String keyName) {
        Integer named = NAMED_KEY_CODES.get(keyName);
        if (named != null) {
            return named;
        }
        if (keyName.matches("F\\d{1,2}")) {
            int functionKey = Integer.parseInt(keyName.substring(1));
            if (functionKey >= 1 && functionKey <= FUNCTION_KEY_COUNT) {
                return FIRST_FUNCTION_KEY_CODE + functionKey - 1;
            }
        }
        if (keyName.matches("[A-Z0-9]")) {
            return keyName.charAt(0);
        }
        throw new IllegalArgumentException("key presses F1 to F12, a letter, a digit, Escape, Space, Enter or Tab, not \"" + keyName + "\"");
    }

    @Override
    public String name() {
        return "key " + keyName;
    }

    @Override
    public StepOutcome advance(StepContext context) throws Throwable {
        if (context.frame() == 0) {
            HarnessMouse.pressKey(keyCode);
        }
        if (context.frame() < ClickStep.HOLD_FRAMES) {
            return StepOutcome.RUNNING;
        }
        HarnessMouse.releaseKey(keyCode);
        return StepOutcome.passed("pressed and released " + keyName);
    }
}
