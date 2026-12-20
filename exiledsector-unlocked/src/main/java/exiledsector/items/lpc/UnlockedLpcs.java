package exiledsector.items.lpc;

import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.crafting.material.CraftingMaterialFamilies;
import exiledsector.items.crafting.material.Nanoswarm;

public final class UnlockedLpcs {

    private UnlockedLpcs() {
    }

    public static void loadItems() {
        UnlockedLpcEligibility.load();
        UnlockedLpcEffects.register();
        LpcModifierPool.load();
        UnlockedLpcDefinitions.load();
        UnlockedLpcImplicits.load();
        extendNanoswarms();
    }

    static void extendNanoswarms() {
        for (Nanoswarm nanoswarm : Nanoswarm.values()) {
            CraftingMaterialFamilies.extend(nanoswarm, ItemType.LPC);
        }
    }

    public static UnlockedLpc add(ItemStore store, ItemData itemData, String baseWingId) {
        ItemDefinition definition = itemData.definition();
        if (definition == null || definition.type() != ItemType.LPC) {
            return null;
        }
        String uniqueBaseWingId = UnlockedLpcDefinitions.uniqueBaseWingId(definition.id());
        String boundBaseWingId = uniqueBaseWingId != null ? uniqueBaseWingId : baseWingId;
        if (!UnlockedLpcEligibility.canWrap(UnlockedLpcSpecs.baseSpec(boundBaseWingId))) {
            return null;
        }
        if (!(store.add(itemData) instanceof UnlockedLpc lpc)) {
            return null;
        }
        lpc.bind(boundBaseWingId, UnlockedLpcSpecs.newUid());
        if (!UnlockedLpcSpecs.track(lpc)) {
            store.remove(lpc);
            return null;
        }
        return lpc;
    }
}
