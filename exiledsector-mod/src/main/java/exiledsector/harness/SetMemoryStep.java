package exiledsector.harness;

import com.fs.starfarer.api.Global;

final class SetMemoryStep extends CampaignStep {

    static final String GLOBAL_PREFIX = "$global.";

    private final String memoryKey;
    private final Object value;

    SetMemoryStep(String key, Object value) {
        if (key == null || !key.startsWith(GLOBAL_PREFIX) || key.length() == GLOBAL_PREFIX.length()) {
            throw new IllegalArgumentException("setMemory needs a global memory key, such as \"$global.sotf_timeWithSierra\", not \"" + key + "\"");
        }
        if (!(value instanceof Number || value instanceof Boolean || value instanceof String)) {
            throw new IllegalArgumentException("setMemory needs a number, true, false or text value for " + key + ", not " + value);
        }
        this.memoryKey = "$" + key.substring(GLOBAL_PREFIX.length());
        this.value = value instanceof Number number ? number.floatValue() : value;
    }

    @Override
    public String name() {
        return "setMemory " + memoryKey + " = " + value;
    }

    @Override
    protected StepOutcome advanceInCampaign(StepContext context) {
        Global.getSector().getMemoryWithoutUpdate().set(memoryKey, value);
        return StepOutcome.passed("set " + memoryKey + " to " + value);
    }
}
