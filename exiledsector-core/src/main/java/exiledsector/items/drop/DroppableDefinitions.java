package exiledsector.items.drop;

import exiledsector.data.WeightedPick;
import exiledsector.items.HullItemType;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemType;
import exiledsector.items.ItemTypes;
import exiledsector.items.ItemVolumes;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.regex.Pattern;

public final class DroppableDefinitions {

    static final float FACTION_SOURCE_WEIGHT_MULT = 2f;
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9_.-]+");

    private DroppableDefinitions() {
    }

    public static boolean isDroppable(ItemDefinition definition) {
        return ItemTypes.inGenericPools(definition) && isDroppableOfItsType(definition);
    }

    public static boolean isDroppableOfItsType(ItemDefinition definition) {
        return definition.rarity() > 0f && SAFE_ID.matcher(definition.id()).matches() && ItemVolumes.dropsNow(definition);
    }

    public static boolean hasDroppable(HullItemType kind) {
        return ItemDefinitions.all().stream().anyMatch(definition -> definition.hullItemType() == kind && isDroppable(definition));
    }

    public static boolean hasDroppableBasic(HullItemType kind) {
        return hasDroppableBasic(kind, definition -> true);
    }

    private static boolean hasDroppableBasic(HullItemType kind, Predicate<ItemDefinition> filter) {
        return ItemDefinitions.all().stream().anyMatch(definition -> isDroppableBasic(definition, kind) && filter.test(definition));
    }

    private static boolean isDroppableBasic(ItemDefinition definition, HullItemType kind) {
        return definition.hullItemType() == kind && !definition.unique() && isDroppable(definition);
    }

    public static ItemDefinition pickBasicOfKind(HullItemType kind, Random random) {
        return pickBasicOfKind(kind, random, definition -> true);
    }

    public static ItemDefinition pickBasicOfKind(HullItemType kind, Random random, Predicate<ItemDefinition> filter) {
        return pick(random, definition -> definition.hullItemType() == kind && !definition.unique() && filter.test(definition));
    }

    public static ItemDefinition pickSectionItemBasic(Random random) {
        return pickSectionItemBasic(random, definition -> true);
    }

    public static ItemDefinition pickSectionItemBasic(Random random, Predicate<ItemDefinition> filter) {
        List<HullItemType> kindsWithBasics = sectionsWithBasics(filter);
        return kindsWithBasics.isEmpty() ? null : pickBasicOfKind(kindsWithBasics.get(random.nextInt(kindsWithBasics.size())), random, filter);
    }

    public static List<HullItemType> sectionsWithBasics() {
        return sectionsWithBasics(definition -> true);
    }

    private static List<HullItemType> sectionsWithBasics(Predicate<ItemDefinition> filter) {
        List<HullItemType> kindsWithBasics = new ArrayList<>();
        for (HullItemType kind : HullItemType.sections()) {
            if (hasDroppableBasic(kind, filter)) {
                kindsWithBasics.add(kind);
            }
        }
        return kindsWithBasics;
    }

    public static Predicate<ItemDefinition> uniqueSectionItems(HullItemType kind, Predicate<ItemDefinition> allowedUniques) {
        return candidate -> candidate.isSectionItem() && (kind == null || candidate.hullItemType() == kind) && allowedUniques.test(candidate);
    }

    public static ItemDefinition pickUnique(Random random, Predicate<ItemDefinition> allowedUniques) {
        return pickUniqueAtSite(null, random, allowedUniques);
    }

    public static ItemDefinition pickUniqueAtSite(String siteId, Random random, Predicate<ItemDefinition> allowedUniques) {
        return pick(random, definition -> definition.unique() && UniqueSource.allowsSite(definition.uniqueSources(), siteId)
                && allowedUniques.test(definition));
    }

    public static ItemDefinition pickUniqueFromAnySource(Random random, Predicate<ItemDefinition> allowedUniques) {
        return pick(random, definition -> definition.unique() && allowedUniques.test(definition));
    }

    public static ItemDefinition pickUniqueFromFaction(String factionId, Random random, Predicate<ItemDefinition> allowedUniques) {
        return pick(random, definition -> definition.unique() && UniqueSource.allowsSite(definition.uniqueSources(), null)
                && allowedUniques.test(definition), definition -> factionWeight(definition, factionId));
    }

    public static double factionWeight(ItemDefinition definition, String factionId) {
        float mult = UniqueSource.favoursFaction(definition.uniqueSources(), factionId) ? FACTION_SOURCE_WEIGHT_MULT : 1f;
        return definition.rarity() * mult;
    }

    public static ItemDefinition pickOfType(Random random, ItemType type, Predicate<ItemDefinition> filter) {
        return pickOfType(random, type, filter, ItemDefinition::rarity);
    }

    public static ItemDefinition pickOfType(Random random, ItemType type, Predicate<ItemDefinition> filter,
                                            ToDoubleFunction<ItemDefinition> weightOf) {
        List<ItemDefinition> candidates = new ArrayList<>();
        for (ItemDefinition definition : ItemDefinitions.ofType(type)) {
            if (filter.test(definition) && isDroppableOfItsType(definition)) {
                candidates.add(definition);
            }
        }
        return WeightedPick.pick(candidates, weightOf, random);
    }

    private static ItemDefinition pick(Random random, Predicate<ItemDefinition> filter) {
        return pick(random, filter, ItemDefinition::rarity);
    }

    private static ItemDefinition pick(Random random, Predicate<ItemDefinition> filter, ToDoubleFunction<ItemDefinition> weightOf) {
        List<ItemDefinition> candidates = new ArrayList<>();
        for (ItemDefinition definition : ItemDefinitions.all()) {
            if (filter.test(definition) && isDroppable(definition)) {
                candidates.add(definition);
            }
        }
        return WeightedPick.pick(candidates, weightOf, random);
    }
}
