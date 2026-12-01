package exiledsector.compat;

import com.fs.starfarer.api.Global;

import java.util.ArrayList;
import java.util.List;

public final class NightcrossCompat {

    public static final String MOD_ID = "Nightcross";
    public static final List<String> TESTED_VERSIONS = List.of("2.1.5", "2.1.6", "2.1.7", "2.2.2");
    public static final List<String> REQUIRED_HULL_MOD_IDS = List.of("nightcrosstargeting", "na_tidalgrid",
            "na_hardlightmatrix", "na_hardlightmatrix2", "na_energizedarmor", "na_stargazerstars", "na_stargazerhullmod",
            "na_plasmaaggregator", "na_superconductingconduits", "na_stargazerdiss", "na_stargazerheal", "na_stargazerrage",
            "na_stargazersoulsteal");
    public static final CompatTarget TARGET = new CompatTarget("Nightcross Armory volumes", List.of(MOD_ID), TESTED_VERSIONS,
            NightcrossCompat::missingFeatures);

    private NightcrossCompat() {
    }

    static List<String> missingFeatures() {
        List<String> missing = new ArrayList<>(CompatTarget.missingHullMods(REQUIRED_HULL_MOD_IDS));
        if (!NightcrossStardust.reachable()) {
            missing.add("NA_StargazerStardust's swarm methods and StardustParams fields, used by the Stargazer nodes (they grant no stardust without them)");
        }
        for (String hullId : NightcrossUnlocks.PROTOTYPE_HULL_IDS.stream().sorted().toList()) {
            if (!CompatTarget.specExists(() -> Global.getSettings().getHullSpec(hullId))) {
                missing.add("the Ancient Prototype hull " + hullId + ", used by the Ancient Prototype gate");
            }
        }
        return missing;
    }

    public static boolean isModEnabled() {
        return TARGET.isEnabled();
    }
}
