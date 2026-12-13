package exiledsector.compat;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetInflater;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;

import java.util.ArrayList;
import java.util.List;

public final class VariantsLibCompat {

    public static final String MOD_ID = "variants_lib";
    public static final List<String> TESTED_VERSIONS = List.of("0.5.6");
    public static final CompatTarget TARGET = new CompatTarget("Variants Lib", List.of(MOD_ID), TESTED_VERSIONS,
            () -> missingFeatures(Global.getSettings().getScriptClassLoader()));
    public static final String FLEET_EDITED_KEY = "$vlmodified";
    public static final String NO_AUTOFIT_APPLIED_KEY = "$vlNoAutofitApplied";
    static final String LIBRARY_PACKAGE = "variants_lib.";
    private static final String COMMON_STRINGS_CLASS = "variants_lib.data.CommonStrings";
    static final ApiMember FLEET_EDITED_MEMKEY = ApiMember.staticGetter(COMMON_STRINGS_CLASS, "FLEET_EDITED_MEMKEY", String.class.getName());
    static final ApiMember NO_AUTOFIT_APPLIED = ApiMember.staticGetter(COMMON_STRINGS_CLASS, "NO_AUTOFIT_APPLIED", String.class.getName());

    private VariantsLibCompat() {
    }

    public static void leaveFleetAlone(CampaignFleetAPI fleet) {
        fleet.getMemoryWithoutUpdate().set(FLEET_EDITED_KEY, true);
    }

    public static boolean fitsWithoutAutofit(CampaignFleetAPI fleet) {
        FleetInflater inflater = fleet.getInflater();
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        return inflater != null && inflater.getClass().getName().startsWith(LIBRARY_PACKAGE)
                || fleetMemory != null && fleetMemory.getBoolean(NO_AUTOFIT_APPLIED_KEY);
    }

    static List<String> missingFeatures(ClassLoader loader) {
        List<String> missing = new ArrayList<>();
        if (!FLEET_EDITED_KEY.equals(libraryKey(FLEET_EDITED_MEMKEY, loader))) {
            missing.add("the fleet memory key " + FLEET_EDITED_KEY + " (" + FLEET_EDITED_MEMKEY.displayName()
                    + "), which stops it rebuilding Star Chart fleets");
        }
        if (!NO_AUTOFIT_APPLIED_KEY.equals(libraryKey(NO_AUTOFIT_APPLIED, loader))) {
            missing.add("the fleet memory key " + NO_AUTOFIT_APPLIED_KEY + " (" + NO_AUTOFIT_APPLIED.displayName()
                    + "), which marks fleets it fitted without autofit so NPC weapon fitting skips them");
        }
        return missing;
    }

    // java:S1181: MethodHandle.invoke declares Throwable, and any failure only means the key can't be read
    @SuppressWarnings("java:S1181")
    private static Object libraryKey(ApiMember key, ClassLoader loader) {
        try {
            return key.resolve(loader).invoke();
        } catch (Throwable e) {
            return null;
        }
    }
}
