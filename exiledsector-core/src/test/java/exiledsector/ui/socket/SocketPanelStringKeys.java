package exiledsector.ui.socket;

import exiledsector.items.Item;
import exiledsector.items.crafting.material.CraftingInhibitor;
import exiledsector.items.crafting.material.MaterialItems;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.modifiers.ModifierSlot;

import java.util.ArrayList;
import java.util.List;

public final class SocketPanelStringKeys {

    private static final String SHORT_SUFFIX = ".short";

    private SocketPanelStringKeys() {
    }

    public static List<String> builtKeys() {
        List<String> keys = new ArrayList<>();
        for (String itemId : MaterialItems.ids()) {
            keys.add("material." + itemId + ".name");
            keys.add("material." + itemId + ".description");
        }
        for (Nanoswarm craftingItem : Nanoswarm.values()) {
            keys.add(HullCraftingBench.INSTANCE.craftingItemDescriptionKey(craftingItem));
        }
        for (CraftingInhibitor inhibitor : CraftingInhibitor.values()) {
            keys.add(InhibitorTrayEntry.descriptionKey(inhibitor));
            keys.add(CraftingBenchPanel.inhibitorOnKey(inhibitor));
        }
        keys.add(InhibitorTray.INSTANCE.titleKey());
        keys.add(InhibitorTray.INSTANCE.emptyKey());
        for (ModifierSlot slot : List.of(ModifierSlot.PREFIX, ModifierSlot.SUFFIX)) {
            keys.add(Item.captionSlotKey(slot));
        }
        keys.add("item.tooltip.captionLine");
        for (SocketPanelTab tab : SocketPanelTab.values()) {
            String shortLabelKey = tab.shortLabelKey();
            keys.add(shortLabelKey.substring(0, shortLabelKey.length() - SHORT_SUFFIX.length()));
            keys.add(shortLabelKey);
        }
        return keys;
    }
}
