package exiledsector.items.weapon;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.data.RandomRounding;
import exiledsector.data.WeightedPick;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTraits;
import exiledsector.items.ItemType;
import exiledsector.items.drop.DroppableDefinitions;
import exiledsector.items.drop.ItemChances;
import exiledsector.items.drop.UniqueDropRoll;
import exiledsector.items.drop.UniqueSource;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.loot.BattleLootRates;
import exiledsector.loot.DropType;
import exiledsector.loot.FleetFittings;
import exiledsector.loot.FleetLoss;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;

public final class UnlockedWeaponDrops {

    public record Source(Map<String, Integer> destroyedWeaponMounts, String factionId) {

        public static final Source NONE = new Source(Map.of(), null);

        public Source {
            destroyedWeaponMounts = destroyedWeaponMounts == null ? Map.of() : Map.copyOf(destroyedWeaponMounts);
        }
    }

    public static final String RATE_ID = "unlocked_weapon";
    static final float BASE_RARE_SHARE = 0.25f;
    static final float BASE_UNIQUE_SHARE = 0.05f;
    static final int COMMON_MIN_MODIFIERS = 1;
    static final int COMMON_MAX_MODIFIERS = 2;
    static final int RARE_MIN_MODIFIERS = 3;
    static final int RARE_MAX_MODIFIERS = 4;
    public static final ItemStore.StackAbsorber ABSORBER = UnlockedWeaponDrops::absorb;
    private static final Logger LOG = Logger.getLogger(UnlockedWeaponDrops.class);

    private UnlockedWeaponDrops() {
    }

    public static List<ItemData> rollBattle(List<FleetFittings> defeatedFleets, float levelScaledShare, Predicate<ItemDefinition> uniqueAllowed,
                                            Random random) {
        BattleLootRates.Rate rate = BattleLootRates.rate(RATE_ID);
        if (rate == null) {
            return List.of();
        }
        float battleDeploymentPoints = FleetLoss.totalDeploymentPoints(defeatedFleets.stream().map(FleetFittings::loss).toList());
        List<ItemData> drops = new ArrayList<>();
        for (FleetFittings fleet : defeatedFleets) {
            FleetLoss loss = fleet.loss();
            ItemChances chances = loss.rules().multipliers().chances();
            float expectedDrops = rate.expectedFrom(loss, battleDeploymentPoints, levelScaledShare) * chances.quantity(DropType.UNLOCKED_WEAPON)
                    * loss.itemQuantityMult();
            int dropCount = RandomRounding.round(expectedDrops, random);
            if (dropCount > 0) {
                drops.addAll(roll(dropCount, new Source(fleet.fittedWeapons(), fleet.factionId()), chances, uniqueAllowed, random));
            }
        }
        return drops;
    }

    public static List<ItemData> roll(int dropCount, Source source, ItemChances chances, Predicate<ItemDefinition> uniqueAllowed, Random random) {
        List<ItemData> drops = new ArrayList<>();
        for (int i = 0; i < dropCount; i++) {
            ItemData drop = rollOne(source, chances, uniqueAllowed, random);
            if (drop != null) {
                drops.add(drop);
            }
        }
        return drops;
    }

    private static ItemData rollOne(Source source, ItemChances chances, Predicate<ItemDefinition> uniqueAllowed, Random random) {
        ItemRarity rarity = rollRarity(chances, random);
        if (rarity == ItemRarity.UNIQUE) {
            ItemDefinition unique = pickUnique(source.factionId(), uniqueAllowed, random);
            if (unique != null) {
                return ItemData.rolled(unique, random.nextLong())
                        .withTraits(ItemTraits.ofBaseWeapon(UnlockedWeaponDefinitions.uniqueBaseWeaponId(unique.id())));
            }
            rarity = ItemRarity.RARE;
        }
        String baseWeaponId = pickBaseWeapon(source.destroyedWeaponMounts(), random);
        ItemDefinition definition = WeaponModifierPool.forBaseWeapon(UnlockedWeaponDefinitions.forRarity(rarity), baseWeaponId);
        if (baseWeaponId == null || definition == null) {
            return null;
        }
        int modifierCount = rarity == ItemRarity.RARE ? between(RARE_MIN_MODIFIERS, RARE_MAX_MODIFIERS, random)
                : between(COMMON_MIN_MODIFIERS, COMMON_MAX_MODIFIERS, random);
        return ItemData.rolled(definition, random.nextLong(), ItemRoll.withModifierCount(modifierCount))
                .withTraits(ItemTraits.ofBaseWeapon(baseWeaponId));
    }

    private static int between(int lowest, int highest, Random random) {
        return lowest + random.nextInt(highest - lowest + 1);
    }

    static ItemRarity rollRarity(ItemChances chances, Random random) {
        float uniqueShare = uniqueShare(chances);
        float rarityRoll = random.nextFloat();
        if (rarityRoll < uniqueShare) {
            return ItemRarity.UNIQUE;
        }
        return rarityRoll < uniqueShare + rareShare(chances) ? ItemRarity.RARE : ItemRarity.COMMON;
    }

    static float uniqueShare(ItemChances chances) {
        return UniqueDropRoll.conversionChance(BASE_UNIQUE_SHARE, chances, DropType.UNLOCKED_WEAPON);
    }

    static float rareShare(ItemChances chances) {
        return Math.min(1f - uniqueShare(chances), UniqueDropRoll.conversionChance(BASE_RARE_SHARE, chances, DropType.UNLOCKED_WEAPON));
    }

    static ItemDefinition pickUnique(String factionId, Predicate<ItemDefinition> uniqueAllowed, Random random) {
        List<ItemDefinition> candidates = new ArrayList<>();
        for (ItemDefinition definition : ItemDefinitions.ofType(ItemType.WEAPON)) {
            if (definition.unique() && definition.rarity() > 0f && UniqueSource.allowsSite(definition.uniqueSources(), null)
                    && UnlockedWeaponDefinitions.uniqueBaseWeaponId(definition.id()) != null && uniqueAllowed.test(definition)) {
                candidates.add(definition);
            }
        }
        return WeightedPick.pick(candidates, definition -> DroppableDefinitions.factionWeight(definition, factionId), random);
    }

    static String pickBaseWeapon(Map<String, Integer> weaponMounts, Random random) {
        Map<String, Float> weights = new LinkedHashMap<>();
        weaponMounts.forEach((weaponId, mountCount) -> {
            WeaponSpecAPI baseSpec = UnlockedWeaponSpecs.baseSpec(weaponId);
            if (mountCount > 0 && UnlockedWeaponEligibility.canWrap(baseSpec)) {
                weights.put(weaponId, mountCount * baseSpec.getOrdnancePointCost(null));
            }
        });
        return WeightedPick.pick(weights, random);
    }

    static Integer absorb(ItemStore store, CargoAPI cargo, CargoStackAPI stack) {
        ItemData dropped = ItemData.of(stack.getSpecialDataIfSpecial());
        ItemDefinition definition = dropped == null ? null : dropped.definition();
        if (definition == null || definition.type() != ItemType.WEAPON) {
            return null;
        }
        int stackCount = Math.round(stack.getSize());
        if (stackCount < 1) {
            return 0;
        }
        String baseWeaponId = dropped.traits() == null ? null : dropped.traits().baseWeaponId();
        int absorbedCount = 0;
        while (absorbedCount < stackCount && UnlockedWeapons.add(store, dropped, baseWeaponId) != null) {
            absorbedCount++;
        }
        if (absorbedCount == stackCount) {
            cargo.removeStack(stack);
            return absorbedCount;
        }
        LOG.warn("[ExiledSector] Leaving a DRM-unlocked weapon in cargo: it could not be added to storage (base weapon " + baseWeaponId + ")");
        if (absorbedCount > 0) {
            stack.subtract(absorbedCount);
        }
        return absorbedCount;
    }
}
