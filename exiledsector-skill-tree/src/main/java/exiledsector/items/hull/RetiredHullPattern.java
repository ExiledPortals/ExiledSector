package exiledsector.items.hull;

import java.util.Map;
import java.util.Set;

final class RetiredHullPattern {

    static final String SAVED_CLASS_NAME = "exiledsector.items.pattern.HullPattern";

    private Set<String> selectedSectionIds;
    private Map<String, String> followerNamesById;

    RetiredHullPattern(Set<String> selectedSectionIds, Map<String, String> followerNamesById) {
        this.selectedSectionIds = selectedSectionIds;
        this.followerNamesById = followerNamesById;
    }

    int paidSockets() {
        int selectedCount = selectedSectionIds == null ? 0 : selectedSectionIds.size();
        int followerCount = followerNamesById == null ? 0 : followerNamesById.size();
        return selectedCount * followerCount;
    }
}
