package exiledsector.items.schematic;

import exiledsector.ModSettings;
import exiledsector.skills.SkillTreeSetting;

public final class MasterSchematicSetting {

    public static final String REQUIRED_FIELD_ID = "exiledSector_masterSchematicsRequired";
    public static final boolean DEFAULT_REQUIRED = false;

    private static volatile boolean requiredSetting = DEFAULT_REQUIRED;

    private MasterSchematicSetting() {
    }

    public static void reloadSettings() {
        boolean required = ModSettings.booleanOr(REQUIRED_FIELD_ID, DEFAULT_REQUIRED);
        if (required == requiredSetting) {
            return;
        }
        requiredSetting = required;
        MasterSchematicActivation.settingChanged();
    }

    public static boolean required() {
        return SkillTreeSetting.enabled() && requiredSetting;
    }
}
