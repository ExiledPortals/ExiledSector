package exiledsector.compat;

import java.util.ArrayList;
import java.util.List;

public final class IxBattlegroupCompat {

    public static final String MOD_ID = "EmergentThreats_IX_Revival";
    public static final String FACTION_ID = "ix_battlegroup";
    public static final List<String> TESTED_VERSIONS = List.of("1.4.0", "1.5.1");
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
        missing.addAll(CompatTarget.missingFactions(List.of(FACTION_ID)));
        return missing;
    }
}
