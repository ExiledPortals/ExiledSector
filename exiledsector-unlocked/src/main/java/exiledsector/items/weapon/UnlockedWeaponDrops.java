package exiledsector.items.weapon;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.drop.ItemChances;
import exiledsector.items.unlocked.UnlockedItemDrops;
import exiledsector.loot.FleetFittings;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;

public final class UnlockedWeaponDrops {

    public static final String RATE_ID = "unlocked_weapon";
    public static final ItemStore.StackAbsorber ABSORBER = UnlockedWeaponDrops::absorb;

    private UnlockedWeaponDrops() {
    }

    public static List<ItemData> rollBattle(List<FleetFittings> defeatedFleets, float levelScaledShare, Predicate<ItemDefinition> uniqueAllowed,
                                            Random random) {
        return UnlockedItemDrops.rollBattle(UnlockedWeaponCatalogue.INSTANCE, RATE_ID, defeatedFleets, FleetFittings::fittedWeapons,
                UnlockedWeaponDrops::baseWeight, levelScaledShare, uniqueAllowed, random);
    }

    public static List<ItemData> roll(int dropCount, UnlockedItemDrops.Source source, ItemChances chances, Predicate<ItemDefinition> uniqueAllowed,
                                      Random random) {
        return UnlockedItemDrops.roll(UnlockedWeaponCatalogue.INSTANCE, dropCount, source, UnlockedWeaponDrops::baseWeight, chances, uniqueAllowed,
                random);
    }

    static String pickBaseWeapon(Map<String, Integer> weaponMounts, Random random) {
        return UnlockedItemDrops.pickBase(weaponMounts, UnlockedWeaponDrops::baseWeight, random);
    }

    static double baseWeight(String weaponId) {
        WeaponSpecAPI baseSpec = UnlockedWeaponSpecs.baseSpec(weaponId);
        return UnlockedWeaponEligibility.canWrap(baseSpec) ? baseSpec.getOrdnancePointCost(null) : 0d;
    }

    static Integer absorb(ItemStore store, CargoAPI cargo, CargoStackAPI stack) {
        return UnlockedItemDrops.absorb(UnlockedWeaponCatalogue.INSTANCE, store, cargo, stack);
    }
}
