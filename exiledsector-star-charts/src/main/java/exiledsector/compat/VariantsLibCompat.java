package exiledsector.compat;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;

import java.util.List;

public final class VariantsLibCompat {

    public static final String MOD_ID = "variants_lib";
    public static final List<String> TESTED_VERSIONS = List.of("0.5.6");
    public static final CompatTarget TARGET = new CompatTarget("Variants Lib", List.of(MOD_ID), TESTED_VERSIONS,
            () -> missingFeatures(Global.getSettings().getScriptClassLoader()));
    public static final String FLEET_EDITED_KEY = "$vlmodified";
    static final ApiMember FLEET_EDITED_MEMKEY = ApiMember.staticGetter("variants_lib.data.CommonStrings", "FLEET_EDITED_MEMKEY",
            String.class.getName());

    private VariantsLibCompat() {
    }

    public static void leaveFleetAlone(CampaignFleetAPI fleet) {
        fleet.getMemoryWithoutUpdate().set(FLEET_EDITED_KEY, true);
    }

    static List<String> missingFeatures(ClassLoader loader) {
        if (FLEET_EDITED_KEY.equals(libraryFleetEditedKey(loader))) {
            return List.of();
        }
        return List.of("the fleet memory key " + FLEET_EDITED_KEY + " (" + FLEET_EDITED_MEMKEY.displayName()
                + "), which stops it rebuilding Star Chart fleets");
    }

    // java:S1181: MethodHandle.invoke declares Throwable, and any failure only means the key can't be read
    @SuppressWarnings("java:S1181")
    private static Object libraryFleetEditedKey(ClassLoader loader) {
        try {
            return FLEET_EDITED_MEMKEY.resolve(loader).invoke();
        } catch (Throwable e) {
            return null;
        }
    }
}
