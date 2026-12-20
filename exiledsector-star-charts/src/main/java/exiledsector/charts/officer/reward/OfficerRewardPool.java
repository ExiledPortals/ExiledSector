package exiledsector.charts.officer.reward;

import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.loot.BiomeModifiers;
import exiledsector.data.WeightedPick;
import exiledsector.items.HullItemType;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemType;
import exiledsector.items.ItemTypes;
import exiledsector.items.ItemVolumes;
import exiledsector.items.crafting.material.Engram;
import exiledsector.items.crafting.material.Engrams;
import exiledsector.items.drop.CraftingDrops;
import exiledsector.items.drop.DroppableDefinitions;
import exiledsector.items.modifier.GrantedModifiers;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import java.util.stream.IntStream;

public final class OfficerRewardPool {

    static final float DOCTRINE_ARCHIVE_HULL_ITEM_WEIGHT_MULT = 0.05f;

    public static final int OFFER_COUNT = 3;
    private OfficerRewardPool() {
    }

    public static List<CarriedItem> offers(RewardContext context, int count, Random random) {
        return offers(candidates(context, random), OfficerRewardTable.shares(), count, random);
    }

    public static List<RewardGroup> offeredGroups(RewardContext context, int count, Random random) {
        return offers(context, count, random).stream().map(RewardGroup::of).toList();
    }

    public static List<CarriedItem> drawn(List<RewardGroup> groups, RewardContext context, Random random) {
        return drawn(groups, candidates(context, random), random);
    }

    static List<CarriedItem> drawn(List<RewardGroup> groups, Map<RewardKind, List<RewardCandidate>> candidates, Random random) {
        Map<RewardGroup, List<RewardCandidate>> grouped = grouped(candidates);
        List<CarriedItem> drawn = new ArrayList<>();
        for (RewardGroup group : groups) {
            RewardCandidate candidate = WeightedPick.pick(grouped.getOrDefault(group, List.of()), RewardCandidate::weight, random);
            if (candidate != null) {
                drawn.add(picked(candidate.item(), random));
            }
        }
        return List.copyOf(drawn);
    }

    public static CarriedItem startingItem(RewardContext context, StartingItemOdds odds, Random random) {
        return startingItem(candidates(context, random), OfficerRewardTable.shares(), odds, random);
    }

    public static CarriedItem luckyStartingItem(RewardContext context, StartingItemOdds odds, Random random) {
        Map<RewardKind, List<RewardCandidate>> candidates = candidates(context, random);
        Map<RewardKind, Float> poolShares = OfficerRewardTable.shares();
        CarriedItem first = startingItem(candidates, poolShares, odds, random);
        CarriedItem second = startingItem(candidates, poolShares, odds, random);
        if (first == null || second == null) {
            return first == null ? second : first;
        }
        return rarer(first, second, odds.reweighted(candidates), odds.shares(poolShares));
    }

    static CarriedItem rarer(CarriedItem first, CarriedItem second, Map<RewardKind, List<RewardCandidate>> candidates, Map<RewardKind, Float> shares) {
        Map<RewardGroup, List<RewardCandidate>> grouped = grouped(candidates);
        Map<RewardGroup, Float> groupShares = groupShares(grouped, shares);
        return drawChance(second, grouped, groupShares) < drawChance(first, grouped, groupShares) ? second : first;
    }

    private static float drawChance(CarriedItem item, Map<RewardGroup, List<RewardCandidate>> grouped, Map<RewardGroup, Float> groupShares) {
        RewardGroup group = RewardGroup.of(item);
        List<RewardCandidate> groupCandidates = grouped.getOrDefault(group, List.of());
        float totalShare = 0f;
        for (float share : groupShares.values()) {
            totalShare += share;
        }
        float groupWeight = totalWeight(groupCandidates);
        if (totalShare <= 0f || groupWeight <= 0f) {
            return 0f;
        }
        float itemWeight = totalWeight(groupCandidates.stream().filter(candidate -> candidate.item().sameItemAs(item)).toList());
        return groupShares.getOrDefault(group, 0f) / totalShare * itemWeight / groupWeight;
    }

    public static CarriedItem picked(CarriedItem offer, Random random) {
        boolean counted = OfficerRewardTable.categoryOf(offer.id()) == offer.kind();
        return offer.withCount(counted ? OfficerRewardTable.rollCount(offer.id(), random) : 1);
    }

    static CarriedItem startingItem(Map<RewardKind, List<RewardCandidate>> candidates, Map<RewardKind, Float> poolShares,
                                    StartingItemOdds odds, Random random) {
        List<CarriedItem> drawn = offers(odds.reweighted(candidates), odds.shares(poolShares), 1, random);
        return drawn.isEmpty() ? null : picked(drawn.get(0), random);
    }

    static List<CarriedItem> offers(Map<RewardKind, List<RewardCandidate>> candidates, Map<RewardKind, Float> shares, int count,
                                    Random random) {
        Map<RewardGroup, List<RewardCandidate>> grouped = grouped(candidates);
        Map<RewardGroup, Float> openShares = groupShares(grouped, shares);
        List<CarriedItem> offers = new ArrayList<>();
        while (offers.size() < count) {
            RewardGroup group = WeightedPick.pick(openShares, random);
            if (group == null) {
                break;
            }
            openShares.remove(group);
            offers.add(WeightedPick.pick(grouped.get(group), RewardCandidate::weight, random).item());
        }
        return List.copyOf(offers);
    }

    static Map<RewardGroup, List<RewardCandidate>> grouped(Map<RewardKind, List<RewardCandidate>> candidates) {
        Map<RewardGroup, List<RewardCandidate>> grouped = new EnumMap<>(RewardGroup.class);
        candidates.values().forEach(kindCandidates -> {
            for (RewardCandidate candidate : kindCandidates) {
                RewardGroup group = candidate.weight() > 0f ? RewardGroup.of(candidate.item()) : null;
                if (group != null) {
                    grouped.computeIfAbsent(group, unused -> new ArrayList<>()).add(candidate);
                }
            }
        });
        return grouped;
    }

    static Map<RewardGroup, Float> groupShares(Map<RewardGroup, List<RewardCandidate>> grouped, Map<RewardKind, Float> shares) {
        Map<RewardKind, Float> kindWeights = new EnumMap<>(RewardKind.class);
        grouped.forEach((group, groupCandidates) -> kindWeights.merge(group.kind(), totalWeight(groupCandidates), Float::sum));
        Map<RewardGroup, Float> groupShares = new EnumMap<>(RewardGroup.class);
        grouped.forEach((group, groupCandidates) -> {
            float share = Math.max(0f, shares.getOrDefault(group.kind(), 0f)) * totalWeight(groupCandidates) / kindWeights.get(group.kind());
            if (share > 0f) {
                groupShares.put(group, share);
            }
        });
        return groupShares;
    }

    private static float totalWeight(List<RewardCandidate> candidates) {
        float total = 0f;
        for (RewardCandidate candidate : candidates) {
            total += candidate.weight();
        }
        return total;
    }

    public static Map<RewardKind, List<RewardCandidate>> candidates(RewardContext context, Random random) {
        Map<RewardKind, List<RewardCandidate>> candidates = new EnumMap<>(RewardKind.class);
        candidates.put(RewardKind.HULL_ITEM, hullItemBaseTypes(context.itemAllowed()).stream()
                .map(definition -> new RewardCandidate(CarriedItem.of(RewardKind.HULL_ITEM, definition.id()), hullItemWeight(definition))).toList());
        candidates.put(RewardKind.BIOME_HULL_ITEM, biomeItems(sectionItemDefinitions(context.itemAllowed()), context, random));
        candidates.put(RewardKind.CRAFTING_ITEM, craftingItems(RewardKind.CRAFTING_ITEM, context));
        candidates.put(RewardKind.INHIBITOR, craftingItems(RewardKind.INHIBITOR, context));
        candidates.put(RewardKind.ENGRAM, engrams(context));
        candidates.put(RewardKind.FEEDSTOCK, feedstock(context));
        candidates.put(RewardKind.STAR_CHART, starCharts(context));
        candidates.put(RewardKind.DOCTRINE_ARCHIVE, doctrineArchives(context));
        candidates.put(RewardKind.UNIQUE, uniques(context));
        return candidates;
    }

    public static List<CarriedItem> possible(RewardGroup group, Predicate<ItemDefinition> itemAllowed, Predicate<String> craftingItemAllowed) {
        return switch (group.kind()) {
            case CRAFTING_ITEM, INHIBITOR, FEEDSTOCK -> OfficerRewardTable.itemsIn(group.kind()).stream()
                    .filter(craftingItemAllowed)
                    .map(itemId -> CarriedItem.of(group.kind(), itemId))
                    .filter(item -> RewardGroup.of(item) == group)
                    .toList();
            case ENGRAM -> Engrams.all().stream().map(Engram::itemId)
                    .filter(itemId -> CarriedItem.isSafeId(itemId) && craftingItemAllowed.test(itemId))
                    .map(itemId -> CarriedItem.of(RewardKind.ENGRAM, itemId)).toList();
            case STAR_CHART -> ItemDefinitions.ofType(ItemType.STAR_CHART).stream()
                    .filter(definition -> DroppableDefinitions.isDroppable(definition) && itemAllowed.test(definition) && rollsAtAnyChartTier(definition))
                    .map(definition -> CarriedItem.of(RewardKind.STAR_CHART, definition.id())).toList();
            case HULL_ITEM -> hullItemBaseTypes(itemAllowed).stream()
                    .map(definition -> CarriedItem.of(RewardKind.HULL_ITEM, definition.id())).toList();
            case BIOME_HULL_ITEM -> sectionItemDefinitions(itemAllowed).stream()
                    .map(definition -> CarriedItem.of(RewardKind.BIOME_HULL_ITEM, definition.id())).toList();
            case DOCTRINE_ARCHIVE -> doctrineArchiveDefinitions(itemAllowed).stream()
                    .map(definition -> CarriedItem.of(RewardKind.DOCTRINE_ARCHIVE, definition.id())).toList();
            case UNIQUE -> uniqueHullItemDefinitions(itemAllowed).stream()
                    .map(definition -> CarriedItem.of(RewardKind.UNIQUE, definition.id())).toList();
        };
    }

    private static boolean rollsAtAnyChartTier(ItemDefinition definition) {
        return IntStream.rangeClosed(ChartTiers.LOWEST_TIER, ChartTiers.HIGHEST_DROP_TIER).anyMatch(tier -> ItemTypes.rollsAtTier(definition, tier));
    }

    private static float hullItemWeight(ItemDefinition definition) {
        boolean doctrineArchive = definition.hullItemType() == HullItemType.DOCTRINE_ARCHIVE;
        return doctrineArchive ? definition.rarity() * DOCTRINE_ARCHIVE_HULL_ITEM_WEIGHT_MULT : definition.rarity();
    }

    private static List<ItemDefinition> hullItemBaseTypes(Predicate<ItemDefinition> allowed) {
        return ItemDefinitions.ofType(ItemType.HULL_ITEM).stream()
                .filter(definition -> isHullItemBaseType(definition) && allowed.test(definition))
                .toList();
    }

    private static boolean isHullItemBaseType(ItemDefinition definition) {
        boolean inUniqueGroup = definition.unique() && DroppableDefinitions.isDroppable(definition);
        return !inUniqueGroup && definition.rarity() > 0f && ItemVolumes.dropsNow(definition) && CarriedItem.isSafeId(definition.id());
    }

    private static List<ItemDefinition> sectionItemDefinitions(Predicate<ItemDefinition> allowed) {
        return hullItemDefinitions(definition -> !definition.unique() && definition.isSectionItem() && allowed.test(definition));
    }

    private static List<ItemDefinition> uniqueHullItemDefinitions(Predicate<ItemDefinition> allowed) {
        return hullItemDefinitions(definition -> definition.unique() && allowed.test(definition));
    }

    private static List<ItemDefinition> hullItemDefinitions(Predicate<ItemDefinition> wanted) {
        return ItemDefinitions.ofType(ItemType.HULL_ITEM).stream()
                .filter(definition -> DroppableDefinitions.isDroppable(definition) && wanted.test(definition))
                .toList();
    }

    private static List<RewardCandidate> biomeItems(List<ItemDefinition> baseTypes, RewardContext context, Random random) {
        List<RewardCandidate> biomeItems = new ArrayList<>();
        for (ItemDefinition definition : baseTypes) {
            String biomeId = biomeFor(definition, context, random);
            if (biomeId != null) {
                biomeItems.add(new RewardCandidate(new CarriedItem(RewardKind.BIOME_HULL_ITEM, definition.id(), biomeId, 1), definition.rarity()));
            }
        }
        return biomeItems;
    }

    static String biomeFor(ItemDefinition definition, RewardContext context, Random random) {
        String centreBiomeId = context.commandCentreBiomeId();
        if (!BiomeModifiers.grantableFor(definition, centreBiomeId).isEmpty() && CarriedItem.isSafeId(centreBiomeId)) {
            return centreBiomeId;
        }
        List<String> openBiomes = BiomeModifiers.modifiersFor(definition.hullItemType()).stream()
                .filter(modifierId -> GrantedModifiers.canGrant(definition, modifierId))
                .map(BiomeModifiers::biomeOfModifier)
                .filter(biomeId -> CarriedItem.isSafeId(biomeId) && context.biomeOpen().test(biomeId))
                .distinct()
                .toList();
        return openBiomes.isEmpty() ? null : openBiomes.get(random.nextInt(openBiomes.size()));
    }

    private static List<RewardCandidate> craftingItems(RewardKind category, RewardContext context) {
        List<RewardCandidate> craftingItems = new ArrayList<>();
        for (String itemId : OfficerRewardTable.itemsIn(category)) {
            float weightAtRarity = CraftingDrops.weightAtRarity(itemId, context.lootMultipliers());
            if (weightAtRarity > 0f && context.craftingItemAllowed().test(itemId)) {
                craftingItems.add(new RewardCandidate(CarriedItem.of(category, itemId), weightAtRarity));
            }
        }
        return craftingItems;
    }

    private static List<RewardCandidate> engrams(RewardContext context) {
        List<RewardCandidate> engrams = new ArrayList<>();
        for (Engram engram : Engrams.all()) {
            if (engram.dropsAt(context.tier()) && CarriedItem.isSafeId(engram.itemId()) && context.craftingItemAllowed().test(engram.itemId())) {
                engrams.add(new RewardCandidate(CarriedItem.of(RewardKind.ENGRAM, engram.itemId()), engram.weight()));
            }
        }
        return engrams;
    }

    private static List<RewardCandidate> feedstock(RewardContext context) {
        List<RewardCandidate> feedstock = new ArrayList<>();
        for (String itemId : OfficerRewardTable.itemsIn(RewardKind.FEEDSTOCK)) {
            if (context.craftingItemAllowed().test(itemId)) {
                feedstock.add(new RewardCandidate(CarriedItem.of(RewardKind.FEEDSTOCK, itemId), OfficerRewardTable.weightOf(itemId)));
            }
        }
        return feedstock;
    }

    private static List<RewardCandidate> starCharts(RewardContext context) {
        return ItemDefinitions.ofType(ItemType.STAR_CHART).stream()
                .filter(definition -> DroppableDefinitions.isDroppable(definition) && ItemTypes.rollsAtTier(definition, ChartTiers.clampDropTier(context.tier()))
                        && context.itemAllowed().test(definition))
                .map(definition -> new RewardCandidate(CarriedItem.of(RewardKind.STAR_CHART, definition.id()), definition.rarity()))
                .toList();
    }

    private static List<RewardCandidate> doctrineArchives(RewardContext context) {
        return doctrineArchiveDefinitions(context.itemAllowed()).stream()
                .map(definition -> new RewardCandidate(CarriedItem.of(RewardKind.DOCTRINE_ARCHIVE, definition.id()),
                        OfficerRewardTable.weightOf(definition.id())))
                .toList();
    }

    private static List<ItemDefinition> doctrineArchiveDefinitions(Predicate<ItemDefinition> allowed) {
        List<ItemDefinition> definitions = new ArrayList<>();
        for (String itemId : OfficerRewardTable.itemsIn(RewardKind.DOCTRINE_ARCHIVE)) {
            ItemDefinition definition = ItemDefinitions.get(itemId);
            if (definition != null && definition.rarity() > 0f && ItemVolumes.dropsNow(definition) && allowed.test(definition)) {
                definitions.add(definition);
            }
        }
        return definitions;
    }

    private static List<RewardCandidate> uniques(RewardContext context) {
        List<RewardCandidate> uniques = new ArrayList<>();
        for (ItemDefinition definition : uniqueHullItemDefinitions(context.itemAllowed())) {
            uniques.add(new RewardCandidate(CarriedItem.of(RewardKind.UNIQUE, definition.id()),
                    (float) DroppableDefinitions.factionWeight(definition, context.factionId())));
        }
        return uniques;
    }
}
