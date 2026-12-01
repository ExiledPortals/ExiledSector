package exiledsector.compat;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.skills.skilleffect.shipsystem.ShipSystemSwap;

import java.util.List;
import java.util.function.Predicate;

public final class EmergentThreatsSubsystems {

    public static final String FLEET_JUMP_SYSTEM_ID = "vice_fleetjump";
    static final List<String> PHASE_SKIMMER_SYSTEM_IDS = List.of("displacer", FLEET_JUMP_SYSTEM_ID);
    static final List<String> GRAVITY_DRIVE_HULL_MOD_IDS = List.of("vice_lampetia_remnant", "vice_resplendent_remnant",
            "vice_resplendent_prototype", "ix_converted_hull");
    static final List<String> UNCREWED_BAY_HULL_MOD_IDS = List.of("SKR_remote", "rat_autonomous_bays");
    static final List<String> DRONE_TACTICS_HULL_MOD_IDS = List.of("vice_abomination_interface", "vice_ai_subsystem_integration");
    static final String DRONE_TACTICS_FLAG = "$xo_drone_tactics_is_active";

    private EmergentThreatsSubsystems() {
    }

    public static boolean takesGravityDrive(String hullId, Predicate<String> hasHullMod) {
        if (hasHullMod != null && GRAVITY_DRIVE_HULL_MOD_IDS.stream().anyMatch(hasHullMod)) {
            return true;
        }
        String systemId = baseSystemId(hullId);
        return systemId != null && PHASE_SKIMMER_SYSTEM_IDS.contains(systemId);
    }

    public static boolean hasCrewedWing(ShipVariantAPI variant) {
        if (variant == null || allowsCrewedWings(variant)) {
            return false;
        }
        for (String wingId : variant.getNonBuiltInWings()) {
            FighterWingSpecAPI wing = wingSpec(wingId);
            if (wing != null && wing.getVariant() != null && wing.getVariant().getHullSpec().getMinCrew() != 0f) {
                return true;
            }
        }
        return false;
    }

    private static boolean allowsCrewedWings(ShipVariantAPI variant) {
        if (UNCREWED_BAY_HULL_MOD_IDS.stream().anyMatch(variant::hasHullMod)) {
            return true;
        }
        SectorAPI sector = Global.getSector();
        return sector != null && sector.getMemoryWithoutUpdate().is(DRONE_TACTICS_FLAG, true)
                && DRONE_TACTICS_HULL_MOD_IDS.stream().anyMatch(variant::hasHullMod);
    }

    private static FighterWingSpecAPI wingSpec(String wingId) {
        SettingsAPI settings = Global.getSettings();
        if (wingId == null || settings == null) {
            return null;
        }
        try {
            return settings.getFighterWingSpec(wingId);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String baseSystemId(String hullId) {
        SettingsAPI settings = Global.getSettings();
        if (hullId == null || settings == null) {
            return null;
        }
        try {
            ShipHullSpecAPI hullSpec = settings.getHullSpec(hullId);
            return hullSpec == null ? null : ShipSystemSwap.originalSystemId(hullSpec);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
