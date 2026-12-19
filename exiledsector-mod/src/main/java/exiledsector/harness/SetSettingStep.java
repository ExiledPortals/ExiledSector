package exiledsector.harness;

import exiledsector.ExiledSector;
import exiledsector.ModSettings;
import lunalib.backend.ui.settings.LunaSettingsLoader;
import lunalib.lunaSettings.LunaSettings;
import org.json.JSONObject;

final class SetSettingStep implements HarnessStep {

    private final String fieldId;
    private final Object value;

    SetSettingStep(String fieldId, Object value) {
        if (fieldId == null || fieldId.isBlank()) {
            throw new IllegalArgumentException("setSetting needs the LunaLib field id of an Exiled Sector setting");
        }
        if (!(value instanceof Number || value instanceof Boolean || value instanceof String)) {
            throw new IllegalArgumentException("setSetting needs a number, true, false or text value for " + fieldId + ", not " + value);
        }
        this.fieldId = fieldId;
        this.value = value;
    }

    @Override
    public String name() {
        return "setSetting " + fieldId + " = " + value;
    }

    @Override
    public StepOutcome advance(StepContext context) throws Throwable {
        if (!LunaSettingsLoader.INSTANCE.getHasLoaded()) {
            LunaSettingsLoader.INSTANCE.load();
        }
        JSONObject modSettings = LunaSettingsLoader.getSettings().get(ExiledSector.MOD_ID);
        if (modSettings == null) {
            return StepOutcome.failed("LunaLib has no settings loaded for Exiled Sector");
        }
        Object previous = modSettings.opt(fieldId);
        modSettings.put(fieldId, value);
        LunaSettings.reportSettingsChanged(ExiledSector.MOD_ID);
        Object current = value instanceof Boolean ? (Object) ModSettings.booleanOr(fieldId, !(Boolean) value) : modSettings.get(fieldId);
        if (!value.equals(current)) {
            return StepOutcome.failed(fieldId + " reads back as " + current + " after setting it to " + value);
        }
        return StepOutcome.passed("set " + fieldId + " from " + previous + " to " + value + " for this run, without saving it");
    }
}
