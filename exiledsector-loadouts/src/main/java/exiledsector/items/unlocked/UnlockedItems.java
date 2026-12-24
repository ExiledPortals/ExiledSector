package exiledsector.items.unlocked;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.items.ItemStore;

public final class UnlockedItems {

    private UnlockedItems() {
    }

    public static void onApplicationLoad() {
        UnlockedFamilies.all().forEach(family -> family.effects().register());
        UnlockedFamilies.fittings().forEach(fitting -> fitting.specs().registerIndexed());
    }

    public static void rebuildOwned() {
        if (Global.getSector() != null) {
            UnlockedFamilies.rebuildAll(ItemStore.get().owned());
        }
    }

    public static void onGameLoad() {
        SectorAPI sector = Global.getSector();
        if (sector != null) {
            UnlockedItemSaves.registerSpecs(ItemStore.get());
            UnlockedItemSaves.restore(sector);
        }
    }

    public static void beforeGameSave() {
        UnlockedItemSaves.stripBeforeSave(Global.getSector());
    }

    public static void afterGameSave() {
        UnlockedItemSaves.restore(Global.getSector());
    }
}
