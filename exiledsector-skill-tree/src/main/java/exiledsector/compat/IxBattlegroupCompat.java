package exiledsector.compat;

import com.fs.starfarer.api.Global;

import java.util.ArrayList;
import java.util.List;

public final class IxBattlegroupCompat {

    public static final String MOD_ID = "EmergentThreats_IX_Revival";
    public static final String FACTION_ID = "ix_battlegroup";
    public static final List<String> TESTED_VERSIONS = List.of("1.4.0");
    public static final List<String> HULL_MOD_IDS = List.of("ix_dawnstar_proton", "ix_dawnstar_neutron", "ix_dawnstar_electron");
    public static final CompatTarget TARGET = new CompatTarget("IX Battlegroup volume", List.of(MOD_ID), TESTED_VERSIONS,
            IxBattlegroupCompat::missingFeatures);

    private IxBattlegroupCompat() {
    }

    public static boolean isModEnabled() {
        return TARGET.isEnabled();
    }

    static List<String> missingFeatures() {
        List<String> missing = new ArrayList<>(CompatTarget.missingHullMods(HULL_MOD_IDS));
        if (!CompatTarget.specExists(() -> Global.getSettings().getFactionSpec(FACTION_ID))) {
            missing.add("the faction " + FACTION_ID);
        }
        return missing;
    }
}
