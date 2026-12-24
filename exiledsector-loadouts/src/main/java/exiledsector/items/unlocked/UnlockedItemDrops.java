package exiledsector.items.unlocked;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import exiledsector.ExiledSector;
import exiledsector.data.RandomRounding;
import exiledsector.data.WeightedPick;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTraits;
import exiledsector.items.crafting.ItemCorruption;
import exiledsector.items.drop.DroppableDefinitions;
import exiledsector.items.drop.ItemChances;
import exiledsector.items.drop.UniqueDropRoll;
import exiledsector.items.drop.UniqueSource;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.loot.BattleLootRates;
import exiledsector.loot.FleetFittings;
import exiledsector.loot.FleetLoss;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

public final class UnlockedItemDrops {

    public record Source(Map<String, Integer> fittedBaseIds, String factionId) {

        public static final Source NONE = new Source(Map.of(), null);

        public Source {
            fittedBaseIds = fittedBaseIds == null ? Map.of() : Map.copyOf(fittedBaseIds);
        }
    }

    public static final ItemStore.StackAbsorber ABSORBER = UnlockedItemDrops::absorb;
    static final float BASE_RARE_SHARE = 0.25f;
    static final float BASE_UNIQUE_SHARE = 0.01f;
    static final int COMMON_MIN_MODIFIERS = 1;
    static final int COMMON_MAX_MODIFIERS = 2;
    private static final Logger LOG = Logger.getLogger(UnlockedItemDrops.class);

    private UnlockedItemDrops() {
    }

    public static List<ItemData> rollBattle(UnlockedCatalogue catalogue, List<FleetFittings> defeatedFleets, float levelScaledShare,
                                            Predicate<ItemDefinition> uniqueAllowed, Random random) {
        UnlockedCatalogue.DropRules dropRules = catalogue.dropRules();
        BattleLootRates.Rate rate = BattleLootRates.rate(dropRules.rateId());
        if (rate == null) {
            return List.of();
        }
        float battleDeploymentPoints = FleetLoss.totalDeploymentPoints(defeatedFleets.stream().map(FleetFittings::loss).toList());
        List<ItemData> drops = new ArrayList<>();
        for (FleetFittings fleet : defeatedFleets) {
            FleetLoss loss = fleet.loss();
            ItemChances chances = loss.rules().multipliers().chances();
            float expectedDrops = rate.expectedFrom(loss, battleDeploymentPoints, levelScaledShare) * chances.quantity(dropRules.dropType())
                    * loss.itemQuantityMult();
            int dropCount = RandomRounding.round(expectedDrops, random);
            if (dropCount > 0) {
                Source source = new Source(dropRules.fittedBaseIds().apply(fleet), fleet.factionId());
                drops.addAll(roll(catalogue, dropCount, source, chances, notAlreadyIn(drops, uniqueAllowed), random));
            }
        }
        return drops;
    }

    public static List<ItemData> roll(UnlockedCatalogue catalogue, int dropCount, Source source, ItemChances chances,
                                      Predicate<ItemDefinition> uniqueAllowed, Random random) {
        List<ItemData> drops = new ArrayList<>();
        for (int i = 0; i < dropCount; i++) {
            ItemData drop = rollOne(catalogue, source, chances, notAlreadyIn(drops, uniqueAllowed), random);
            if (drop != null) {
                drops.add(drop);
            }
        }
        return drops;
    }

    private static Predicate<ItemDefinition> notAlreadyIn(List<ItemData> drops, Predicate<ItemDefinition> uniqueAllowed) {
        return definition -> uniqueAllowed.test(definition) && drops.stream().noneMatch(drop -> drop.definition() == definition);
    }

    private static ItemData rollOne(UnlockedCatalogue catalogue, Source source, ItemChances chances, Predicate<ItemDefinition> uniqueAllowed,
                                    Random random) {
        ItemRarity rarity = rollRarity(catalogue, chances, random);
        if (rarity == ItemRarity.UNIQUE) {
            ItemDefinition unique = pickUnique(catalogue, source.factionId(), uniqueAllowed, random);
            if (unique != null) {
                return ItemData.rolled(unique, random.nextLong()).withTraits(ItemTraits.ofBaseSpec(catalogue.uniqueBaseId(unique.id())));
            }
            rarity = ItemRarity.RARE;
        }
        String baseId = pickBase(source.fittedBaseIds(), catalogue.dropRules().baseWeight(), random);
        if (baseId == null) {
            return null;
        }
        if (rarity == ItemRarity.RARE) {
            ItemDefinition rare = catalogue.forRarity(ItemRarity.RARE, baseId);
            List<Integer> modifierCounts = rare == null ? List.of() : ItemCorruption.rareBaseModifierCounts(rare);
            if (!modifierCounts.isEmpty()) {
                return rolled(rare, modifierCounts.get(random.nextInt(modifierCounts.size())), baseId, random);
            }
        }
        ItemDefinition common = catalogue.forRarity(ItemRarity.COMMON, baseId);
        return common == null ? null : rolled(common, between(COMMON_MIN_MODIFIERS, COMMON_MAX_MODIFIERS, random), baseId, random);
    }

    private static ItemData rolled(ItemDefinition definition, int modifierCount, String baseId, Random random) {
        return ItemData.rolled(definition, random.nextLong(), ItemRoll.withModifierCount(modifierCount)).withTraits(ItemTraits.ofBaseSpec(baseId));
    }

    private static int between(int lowest, int highest, Random random) {
        return lowest + random.nextInt(highest - lowest + 1);
    }

    public static ItemRarity rollRarity(UnlockedCatalogue catalogue, ItemChances chances, Random random) {
        float uniqueShare = uniqueShare(catalogue, chances);
        float rarityRoll = random.nextFloat();
        if (rarityRoll < uniqueShare) {
            return ItemRarity.UNIQUE;
        }
        return rarityRoll < uniqueShare + rareShare(catalogue, chances) ? ItemRarity.RARE : ItemRarity.COMMON;
    }

    public static float uniqueShare(UnlockedCatalogue catalogue, ItemChances chances) {
        return UniqueDropRoll.conversionChance(BASE_UNIQUE_SHARE, chances, catalogue.dropRules().dropType());
    }

    public static float rareShare(UnlockedCatalogue catalogue, ItemChances chances) {
        return Math.min(1f - uniqueShare(catalogue, chances),
                UniqueDropRoll.conversionChance(BASE_RARE_SHARE, chances, catalogue.dropRules().dropType()));
    }

    public static ItemDefinition pickUnique(UnlockedCatalogue catalogue, String factionId, Predicate<ItemDefinition> uniqueAllowed, Random random) {
        return DroppableDefinitions.pickOfType(random, catalogue.itemType(),
                definition -> definition.unique() && UniqueSource.allowsSite(definition.uniqueSources(), null)
                        && catalogue.uniqueBaseId(definition.id()) != null && uniqueAllowed.test(definition),
                definition -> DroppableDefinitions.factionWeight(definition, factionId));
    }

    public static String pickBase(Map<String, Integer> fittedBaseIds, ToDoubleFunction<String> baseWeight, Random random) {
        Map<String, Float> weights = new LinkedHashMap<>();
        fittedBaseIds.forEach((baseId, fittedCount) -> {
            float weight = fittedCount > 0 ? (float) baseWeight.applyAsDouble(baseId) : 0f;
            if (weight > 0f) {
                weights.put(baseId, fittedCount * weight);
            }
        });
        return WeightedPick.pick(weights, random);
    }

    static Integer absorb(ItemStore store, CargoAPI cargo, CargoStackAPI stack) {
        ItemData dropped = ItemData.of(stack.getSpecialDataIfSpecial());
        ItemDefinition definition = dropped == null ? null : dropped.definition();
        UnlockedCatalogue catalogue = definition == null ? null : UnlockedFamilies.catalogueOf(definition.type());
        if (catalogue == null) {
            return null;
        }
        int stackCount = Math.round(stack.getSize());
        if (stackCount < 1) {
            return 0;
        }
        String baseId = dropped.traits() == null ? null : dropped.traits().baseSpecId();
        int absorbedCount = 0;
        while (absorbedCount < stackCount && catalogue.add(store, dropped, baseId) != null) {
            absorbedCount++;
        }
        if (absorbedCount == stackCount) {
            cargo.removeStack(stack);
            return absorbedCount;
        }
        LOG.warn(ExiledSector.LOG_PREFIX + "Leaving a DRM-unlocked " + catalogue.itemType().id() + " in cargo: it could not be added to storage (base " + baseId + ")");
        if (absorbedCount > 0) {
            stack.subtract(absorbedCount);
        }
        return absorbedCount;
    }
}
