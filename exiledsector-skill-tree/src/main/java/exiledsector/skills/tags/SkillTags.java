package exiledsector.skills.tags;

import exiledsector.skills.layout.TreeTags;

import java.util.List;
import java.util.Set;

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

    public static final String AI_SUBSYSTEM_INTEGRATION = "ai_subsystem_integration";
    public static final String STATION_SUBSYSTEM = "station_subsystem";

    private SkillTags() {
    }

    public static TreeTags treeTags(List<String> tags) {
        return TreeTags.of(tags, SkillTags::isVolume);
    }

    public static boolean isVolume(String tag) {
        return tag != null && VOLUME.contains(tag);
    }

    public static boolean isHullRequirement(String tag) {
        return NodeRequirements.isHullRequirement(tag);
    }
}
