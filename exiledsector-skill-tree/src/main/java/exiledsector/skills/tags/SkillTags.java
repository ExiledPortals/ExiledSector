package exiledsector.skills.tags;

import exiledsector.skills.layout.TreeTags;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

public final class SkillTags {

    public static final String CORE_VOLUME = "core";
    public static final String ABYSS_VOLUME = "abyss";
    public static final String EXOTECH_VOLUME = "exotech";
    public static final String REDACTED_VOLUME = "REDACTED";
    public static final String OMEGA_VOLUME = "omega";
    public static final String DOMAIN_DRONES_VOLUME = "domain_drones";
    public static final Set<String> ABYSSAL_VOLUMES = Set.of(ABYSS_VOLUME);
    public static final Set<String> NO_EXOSHIP_ANCHOR_VOLUMES = Set.of(ABYSS_VOLUME, REDACTED_VOLUME, OMEGA_VOLUME);
    public static final String MELODIC_VOLUME = "melodic";
    public static final String DUSTKEEPER_VOLUME = "dustkeeper";
    public static final Set<String> JANUS_EXEMPT_VOLUMES = Set.of(EXOTECH_VOLUME, OMEGA_VOLUME, MELODIC_VOLUME);

    public static final List<String> FACTION_VOLUMES = List.of(
            "luddic", "tritachyon", "hegemony", "sindrian_dictat", "pirate", REDACTED_VOLUME, OMEGA_VOLUME, "persean_league", DOMAIN_DRONES_VOLUME);

    public static final List<String> VOLUME = List.of(
            CORE_VOLUME, "luddic", "tritachyon", "hegemony", "sindrian_dictat", "pirate", REDACTED_VOLUME, OMEGA_VOLUME, "persean_league", "enigma", "kesteven",
            EXOTECH_VOLUME, ABYSS_VOLUME, "nightcross", "stargazer", "tania", DOMAIN_DRONES_VOLUME, "ix_battlegroup", MELODIC_VOLUME, DUSTKEEPER_VOLUME);

    public static final List<String> HULL_REQUIREMENT = NodeRequirements.HULL_TAGS;

    public static final List<String> REQUIREMENT = NodeRequirements.TAGS;

    public static final List<String> GATE = List.of("gate_singularity_defeated", "gate_pascal_visited", "gate_existential_threat_defeated",
            "gate_ancient_prototype_found", "gate_frozen_heart_visited", "gate_remnant_fought", "gate_omega_found",
            "gate_blood_trail_defeated", "gate_frost_fire_defeated", "gate_last_strive_completed", "gate_mothership_defeated",
            "gate_kesteven_anchor_found", "gate_tania_anchor_found", "gate_ix_battlegroup_anchor_found", "gate_melodic_anchor_found",
            "gate_dustkeeper_anchor_found");

    public static final String AI_SUBSYSTEM_INTEGRATION = "ai_subsystem_integration";
    public static final String STATION_SUBSYSTEM = "station_subsystem";
    public static final List<String> RULE = List.of("logistics_cap", AI_SUBSYSTEM_INTEGRATION, STATION_SUBSYSTEM);

    private SkillTags() {
    }

    public static List<String> all() {
        return Stream.of(ThemeTags.ids(ThemeTagScope.SHIP), VOLUME, REQUIREMENT, GATE, RULE).flatMap(List::stream).toList();
    }

    public static TreeTags treeTags(List<String> tags) {
        return TreeTags.of(tags, SkillTags::isVolume);
    }

    public static boolean isVolume(String tag) {
        return tag != null && VOLUME.contains(tag);
    }

    public static boolean isRequirement(String tag) {
        return NodeRequirements.isRequirement(tag);
    }

    public static boolean isHullRequirement(String tag) {
        return NodeRequirements.isHullRequirement(tag);
    }
}
