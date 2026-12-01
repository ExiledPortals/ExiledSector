package exiledsector.skills.tags;

import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.compat.EmergentThreatsSubsystems;
import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.data.EnumKeys;
import exiledsector.skills.ShipFacts;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public enum HullRequirement {
    CIVILIAN_HULL("req_civilian_hull", shipFacts -> shipFacts.hasHullMod().test(HullMods.CIVGRADE)),
    NON_PHASE_HULL("req_non_phase_hull", shipFacts -> !shipFacts.phaseHull()),
    SYSTEM_CHARGES("req_system_charges", ShipFacts::limitedSystemCharges),
    MODULES("req_modules", ShipFacts::hasModules),
    PHASE_CONCORD("req_phase_concord", shipFacts -> SecretsOfTheFrontierCompat.hasPhaseConcord(shipFacts.hasFixedHullMod())),
    PHASE_SKIMMER("req_phase_skimmer", shipFacts -> EmergentThreatsSubsystems.takesGravityDrive(shipFacts.hullId(), shipFacts.hasFixedHullMod()));

    private static final Map<String, HullRequirement> BY_TAG = EnumKeys.index(values(), HullRequirement::tag);

    private final String tag;
    private final Predicate<ShipFacts> metBy;

    HullRequirement(String tag, Predicate<ShipFacts> metBy) {
        this.tag = tag;
        this.metBy = metBy;
    }

    public String tag() {
        return tag;
    }

    public boolean isMetBy(ShipFacts shipFacts) {
        return metBy.test(shipFacts);
    }

    public static HullRequirement byTag(String tag) {
        return BY_TAG.get(tag);
    }

    public static List<String> tags() {
        return Arrays.stream(values()).map(HullRequirement::tag).toList();
    }
}
