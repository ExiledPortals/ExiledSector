package exiledsector.items.lpc;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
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

public final class UnlockedLpcDrops {

    public static final String RATE_ID = "unlocked_lpc";
    public static final ItemStore.StackAbsorber ABSORBER = UnlockedLpcDrops::absorb;

    private UnlockedLpcDrops() {
    }

    public static List<ItemData> rollBattle(List<FleetFittings> defeatedFleets, float levelScaledShare, Predicate<ItemDefinition> uniqueAllowed,
                                            Random random) {
        return UnlockedItemDrops.rollBattle(UnlockedLpcCatalogue.INSTANCE, RATE_ID, defeatedFleets, FleetFittings::fittedWings,
                UnlockedLpcDrops::baseWeight, levelScaledShare, uniqueAllowed, random);
    }

    public static List<ItemData> roll(int dropCount, UnlockedItemDrops.Source source, ItemChances chances, Predicate<ItemDefinition> uniqueAllowed,
                                      Random random) {
        return UnlockedItemDrops.roll(UnlockedLpcCatalogue.INSTANCE, dropCount, source, UnlockedLpcDrops::baseWeight, chances, uniqueAllowed, random);
    }

    static String pickBaseWing(Map<String, Integer> fittedWings, Random random) {
        return UnlockedItemDrops.pickBase(fittedWings, UnlockedLpcDrops::baseWeight, random);
    }

    static double baseWeight(String wingId) {
        FighterWingSpecAPI baseSpec = UnlockedLpcSpecs.baseSpec(wingId);
        return UnlockedLpcEligibility.canWrap(baseSpec) ? Math.max(1f, baseSpec.getOpCost(null)) : 0d;
    }

    static Integer absorb(ItemStore store, CargoAPI cargo, CargoStackAPI stack) {
        return UnlockedItemDrops.absorb(UnlockedLpcCatalogue.INSTANCE, store, cargo, stack);
    }
}
