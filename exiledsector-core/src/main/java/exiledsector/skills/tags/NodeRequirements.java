package exiledsector.skills.tags;

import exiledsector.skills.ShipFacts;

import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

public final class NodeRequirements {

    public static final String CREWED = "req_crewed";
    public static final String AUTOMATED = "req_automated";
    public static final String UNSCRIPTED_HULL = "req_unscripted_hull";
    public static final String NO_PHASE = "req_no_phase";

    public static final List<String> HULL_TAGS = HullRequirement.tags();

    public static final List<String> TAGS = Stream.of(ShipRequirement.tags(), HULL_TAGS).flatMap(List::stream).toList();

    private NodeRequirements() {
    }

    public static String firstUnmet(Collection<String> tags, ShipProfile profile) {
        for (String tag : tags) {
            ShipRequirement requirement = ShipRequirement.byTag(tag);
            if (requirement != null && !requirement.isMetBy(profile)) {
                return tag;
            }
        }
        return null;
    }

    public static boolean isRequirement(String tag) {
        return tag != null && TAGS.contains(tag);
    }

    public static boolean isHullRequirement(String tag) {
        return tag != null && HULL_TAGS.contains(tag);
    }

    public static boolean isSatisfiedBy(Collection<String> tags, ShipProfile profile) {
        return firstUnmet(tags, profile) == null;
    }

    public static String firstUnmetHullRequirement(Collection<String> tags, ShipFacts shipFacts) {
        for (String tag : tags) {
            HullRequirement requirement = HullRequirement.byTag(tag);
            if (requirement != null && !requirement.isMetBy(shipFacts)) {
                return tag;
            }
        }
        return null;
    }
}
