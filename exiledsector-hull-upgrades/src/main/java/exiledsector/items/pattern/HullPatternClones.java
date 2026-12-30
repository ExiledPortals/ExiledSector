package exiledsector.items.pattern;

import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.hull.ShipSection;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipSections;
import exiledsector.skills.ShipSkillData;

import java.util.List;

public final class HullPatternClones {

    public record Source(HullPattern pattern, ShipSkillData patternData, List<ShipSections.UnlockedSection> patternSections) {

        public Item itemFor(ShipSection section) {
            if (!pattern.isSelected(section)) {
                return null;
            }
            for (ShipSections.UnlockedSection patternSection : patternSections) {
                if (patternSection.section() == section) {
                    return patternSection.appliesItem() && !isUnique(patternSection.item()) ? patternSection.item() : null;
                }
            }
            return null;
        }

        public Object stamp() {
            return List.of(HullPatterns.revision(), patternData.revision(), patternSections);
        }
    }

    private HullPatternClones() {
    }

    public static Source sourceFor(ShipSkillData followerData) {
        if (followerData == null) {
            return null;
        }
        ShipSkillData follower = followerData.original();
        HullPatterns patterns = HullPatterns.get();
        if (patterns.isEmpty()) {
            return null;
        }
        for (HullPattern pattern : patterns.all()) {
            for (String followerId : pattern.followerIds()) {
                if (ShipSkillDataManager.find(followerId) == follower) {
                    return activeSource(pattern);
                }
            }
        }
        return null;
    }

    public static Object stampFor(ShipSkillData followerData) {
        Source source = sourceFor(followerData);
        return source == null ? null : source.stamp();
    }

    /*
     * @sps hull-pattern-clones.active-source
     * @what Resolve the pattern ship's data and unlocked sections for a follower.
     * @params pattern - Pattern identifying the ship that supplies the cloned items.
     * @pre Campaign save data must be accessible.
     * @sideEffects May initialize the persistent ship data store and the player fleet member cache.
     * @returns A clone source, or null if the pattern ship lacks saved skill data or active sections cannot be resolved.
     * @throws NullPointerException - The pattern is null.
     */
    static Source activeSource(HullPattern pattern) {
        ShipSkillData patternData = ShipSkillDataManager.find(pattern.patternShipId());
        List<ShipSections.UnlockedSection> patternSections = patternData == null ? null : HullPatternActivity.activePatternSections(pattern);
        return patternSections == null ? null : new Source(pattern, patternData, patternSections);
    }

    public static boolean isUnique(Item item) {
        ItemDefinition definition = item == null ? null : item.definition();
        return definition != null && definition.unique();
    }
}
