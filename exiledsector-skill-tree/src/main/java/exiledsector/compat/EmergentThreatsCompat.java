package exiledsector.compat;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import org.apache.log4j.Level;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.List;

public final class EmergentThreatsCompat {

    public static final String MOD_ID = "EmergentThreats_Vice";
    public static final List<String> TESTED_VERSIONS = List.of("1.4.0", "1.5.0", "1.5.1");
    public static final String AI_SUBSYSTEM_INTEGRATION = "vice_ai_subsystem_integration";
    public static final List<String> HULL_MOD_IDS = List.of("vice_attuned_emitter_diodes", "vice_field_repair_nanites",
            "vice_modular_bolt_coherer", "vice_modular_fleet_override", "vice_unified_targeting_core",
            AI_SUBSYSTEM_INTEGRATION, "vice_adaptive_drive_field", "vice_adaptive_drone_bay", "vice_adaptive_emitter_diodes",
            "vice_adaptive_flight_command", "vice_adaptive_gravity_drive", "vice_adaptive_neural_net", "vice_adaptive_phase_coils",
            "vice_adaptive_pulse_resonator", "vice_adaptive_reactor_chamber", "vice_adaptive_tactical_core",
            "vice_adaptive_temporal_shell", "vice_adaptive_thruster_control", "vice_adaptive_trajectory_analyzer",
            "vice_adaptive_entropy_arrester", "vice_adaptive_entropy_projector_abyssal", "vice_adaptive_flux_dissipator",
            "vice_adaptive_metastatic_growth", "vice_adaptive_entropy_projector");
    public static final CompatTarget TARGET = new CompatTarget("Emergent Threats", List.of(MOD_ID), TESTED_VERSIONS,
            EmergentThreatsCompat::missingFeatures);

    private static final String SUBSYSTEMS_UTIL_CLASS = "data.scripts.vice.util.RemnantSubsystemsUtil";
    private static final String VARIANT_CLASS = ShipVariantAPI.class.getName();
    static final ApiMember NEW_SUBSYSTEMS_UTIL = ApiMember.constructor(SUBSYSTEMS_UTIL_CLASS);
    static final ApiMember TAKES_SUBSYSTEMS_WITHOUT_SYNTHESIS = ApiMember.instanceMethod(SUBSYSTEMS_UTIL_CLASS,
            "isApplicableWithoutSynthesis", ApiMember.BOOLEAN, VARIANT_CLASS);
    static final ApiMember IS_ABOMINATION = ApiMember.instanceMethod(SUBSYSTEMS_UTIL_CLASS, "isAbomination", ApiMember.BOOLEAN, VARIANT_CLASS);
    private static final OptionalApi SUBSYSTEMS_API = new OptionalApi(List.of(NEW_SUBSYSTEMS_UTIL, TAKES_SUBSYSTEMS_WITHOUT_SYNTHESIS,
            IS_ABOMINATION), Logger.getLogger(EmergentThreatsCompat.class), Level.WARN,
            "Emergent Threats hull check failed; every hull is treated as needing AI Subsystem Integration and none as incompatible with it",
            OptionalApi.RuntimeFailure.RETRY_NEXT_CALL);
    private static Object subsystemsUtil;

    private EmergentThreatsCompat() {
    }

    public static boolean isModEnabled() {
        return TARGET.isEnabled();
    }

    public static boolean takesAdaptiveSubsystems(ShipVariantAPI variant) {
        return askSubsystemsUtil(TAKES_SUBSYSTEMS_WITHOUT_SYNTHESIS, variant);
    }

    public static boolean isAbomination(ShipVariantAPI variant) {
        return askSubsystemsUtil(IS_ABOMINATION, variant);
    }

    private static boolean askSubsystemsUtil(ApiMember check, ShipVariantAPI variant) {
        if (variant == null || variant.getHullSpec() == null || !isModEnabled()) {
            return false;
        }
        return SUBSYSTEMS_API.call(api -> {
            if (subsystemsUtil == null) {
                subsystemsUtil = api.handle(NEW_SUBSYSTEMS_UTIL).invoke();
            }
            return (boolean) api.handle(check).invoke(subsystemsUtil, variant);
        }, false);
    }

    static List<String> missingFeatures() {
        List<String> missing = new ArrayList<>(CompatTarget.missingHullMods(HULL_MOD_IDS));
        missing.addAll(OptionalApi.missingFeatures(new OptionalApi.Feature(SUBSYSTEMS_API,
                "RemnantSubsystemsUtil.isApplicableWithoutSynthesis and isAbomination, used to decide which hulls get AI Subsystem Integration")));
        return missing;
    }
}
