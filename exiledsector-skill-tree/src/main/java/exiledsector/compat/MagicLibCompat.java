package exiledsector.compat;

import com.fs.starfarer.api.combat.ShipVariantAPI;

import java.util.ArrayList;
import java.util.List;

public final class MagicLibCompat {

    public static final String MOD_ID = "MagicLib";
    public static final String WARNING_HULLMOD_ID = "ML_incompatibleHullmodWarning";
    public static final List<String> TESTED_VERSIONS = List.of("1.5.6", "1.6.2");
    public static final CompatTarget TARGET = new CompatTarget("MagicLib", List.of(MOD_ID), TESTED_VERSIONS,
            MagicLibCompat::missingFeatures);
    private static final String CONFLICTS_CLASS = "org.magiclib.util.MagicIncompatibleHullmods";
    private static final String VARIANT_CLASS = ShipVariantAPI.class.getName();
    private static final String STRING_CLASS = String.class.getName();
    static final List<ApiMember> USED_METHODS = List.of(
            ApiMember.staticMethod(CONFLICTS_CLASS, "getReason", List.class.getName(), VARIANT_CLASS),
            ApiMember.staticMethod(CONFLICTS_CLASS, "removeHullmodWithWarning", ApiMember.VOID, VARIANT_CLASS, STRING_CLASS, STRING_CLASS));

    private MagicLibCompat() {
    }

    static List<String> missingFeatures() {
        List<String> missing = new ArrayList<>(CompatTarget.missingHullMods(List.of(WARNING_HULLMOD_ID)));
        if (!ApiMember.missingFrom(USED_METHODS, MagicLibCompat.class.getClassLoader()).isEmpty()) {
            missing.add("MagicIncompatibleHullmods.getReason and removeHullmodWithWarning, used to resolve hull mod conflicts");
        }
        return missing;
    }
}
