package exiledsector.items;

import exiledsector.i18n.I18n;
import exiledsector.i18n.StyledText;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ModifierParts;
import exiledsector.items.modifier.Modifier;
import exiledsector.items.modifier.ModifierEffect;
import exiledsector.items.modifier.ModifierEffects;
import exiledsector.items.modifier.ModifierLine;
import exiledsector.skills.skilleffect.DescribeContext;
import exiledsector.skills.skilleffect.SkillEffect;

import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ItemStatPool {

    static final String VALUE_MARK = "#";
    private static final String LOCALE_SEPARATOR = "\u0000";
    private static final Pattern SHOWN_NUMBER = Pattern.compile("\\d[\\d,]*(?:\\.\\d+)?");
    private static final Pattern LEADING_NON_LETTERS = Pattern.compile("^[^\\p{L}]+");
    private static final AtomicReference<Pools> CACHED = new AtomicReference<>();

    private record Pools(ModifierParts.Index index, Map<HullItemType, Set<String>> statsByKind, Map<ItemType, Set<String>> statsByItemType,
                         Set<String> allStats, Map<String, Float> sampleValues, Map<String, ItemType> itemTypeByStat, Map<String, String> labels) {
    }

    private ItemStatPool() {
    }

    public static List<String> stats(Collection<HullItemType> chosenKinds) {
        return stats(chosenKinds, List.of());
    }

    public static List<String> stats(Collection<HullItemType> chosenKinds, Collection<ItemType> chosenItemTypes) {
        Pools pools = pools();
        Set<String> stats = new LinkedHashSet<>();
        for (HullItemType kind : chosenKinds) {
            stats.addAll(pools.statsByKind().getOrDefault(kind, Set.of()));
        }
        for (ItemType itemType : chosenItemTypes) {
            stats.addAll(pools.statsByItemType().getOrDefault(itemType, Set.of()));
        }
        Collection<String> listed = stats.isEmpty() ? pools.allStats() : stats;
        return listed.stream().sorted(Comparator.comparing(statName -> sortKey(label(pools, statName)))).toList();
    }

    public static String label(String statName) {
        return label(pools(), statName);
    }

    private static String label(Pools pools, String statName) {
        String localeKey = I18n.locale() + LOCALE_SEPARATOR + statName;
        ItemType itemType = pools.itemTypeByStat().getOrDefault(statName, ItemType.HULL_ITEM);
        return pools.labels().computeIfAbsent(localeKey, key -> labelFor(statName, pools.sampleValues().get(statName), itemType));
    }

    private static String sortKey(String statLabel) {
        return LEADING_NON_LETTERS.matcher(statLabel).replaceFirst("").toLowerCase(Locale.ROOT);
    }

    private static Pools pools() {
        ModifierParts.Index index = ModifierParts.index();
        Pools cached = CACHED.get();
        if (cached != null && cached.index() == index) {
            return cached;
        }
        Pools built = build(index);
        CACHED.set(built);
        return built;
    }

    private static Pools build(ModifierParts.Index index) {
        ModifierEffects effects = ItemEffects.forType(ItemType.HULL_ITEM);
        Map<String, Float> sampleValues = new LinkedHashMap<>();
        Map<HullItemType, Set<String>> statsByKind = new EnumMap<>(HullItemType.class);
        Set<String> allStats = new LinkedHashSet<>();
        for (HullItemType kind : HullItemType.sections()) {
            Set<String> kindStats = new LinkedHashSet<>();
            index.modifiers(kind).forEach(modifier -> addLines(kindStats, modifier, effects, sampleValues));
            statsByKind.put(kind, kindStats);
            allStats.addAll(kindStats);
        }
        Map<ItemType, Set<String>> statsByItemType = new EnumMap<>(ItemType.class);
        Map<String, ItemType> itemTypeByStat = new LinkedHashMap<>();
        for (ItemTypeSupport support : ItemTypes.all()) {
            if (support.storageChipKey() != null) {
                statsByItemType.put(support.type(), itemTypeStats(support.type(), sampleValues, itemTypeByStat, allStats));
            }
        }
        return new Pools(index, statsByKind, statsByItemType, Set.copyOf(allStats), sampleValues, itemTypeByStat, new ConcurrentHashMap<>());
    }

    private static Set<String> itemTypeStats(ItemType itemType, Map<String, Float> sampleValues, Map<String, ItemType> itemTypeByStat,
                                             Set<String> hullItemStats) {
        ModifierEffects effects = ItemEffects.forType(itemType);
        Set<String> typeStats = new LinkedHashSet<>();
        for (ItemDefinition definition : ItemDefinitions.ofType(itemType)) {
            definition.pool().forEach(entry -> addLines(typeStats, entry.modifier(), effects, sampleValues));
        }
        for (Modifier modifier : ItemModifiers.all()) {
            if (ItemModifiers.scopes(modifier.id()).stream().anyMatch(scope -> scope.itemType() == itemType)) {
                addLines(typeStats, modifier, effects, sampleValues);
            }
        }
        typeStats.stream().filter(statName -> !hullItemStats.contains(statName)).forEach(statName -> itemTypeByStat.putIfAbsent(statName, itemType));
        return typeStats;
    }

    private static void addLines(Set<String> stats, Modifier modifier, ModifierEffects effects, Map<String, Float> sampleValues) {
        for (ModifierLine line : modifier.lines()) {
            String currentName = effects.currentName(line.effectName());
            String statName = currentName == null ? line.effectName() : currentName;
            stats.add(statName);
            sampleValues.putIfAbsent(statName, line.isScaled() ? line.scaledValues().get(0) : line.boundFarthestFromZero());
        }
    }

    static String labelFor(String statName, Float sampleValue, ItemType itemType) {
        ModifierEffect effect = ItemEffects.forType(itemType).byName(statName);
        if (effect == null || sampleValue == null) {
            return statName;
        }
        StyledText description = effect instanceof SkillEffect skillEffect
                ? skillEffect.description(sampleValue, DescribeContext.withoutReservationsFor(null)) : effect.description(sampleValue);
        String plain = description.plain();
        if (!description.spans().isEmpty()) {
            StyledText.Span valueSpan = description.spans().get(0);
            Matcher numberMatcher = SHOWN_NUMBER.matcher(plain).region(valueSpan.start(), valueSpan.end());
            if (numberMatcher.find()) {
                plain = plain.substring(0, numberMatcher.start()) + VALUE_MARK + plain.substring(numberMatcher.end());
            }
        }
        plain = plain.trim();
        return plain.endsWith(".") ? plain.substring(0, plain.length() - 1) : plain;
    }
}
