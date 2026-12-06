package exiledsector.ui.socket;

import exiledsector.i18n.StyledText;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStatTotals;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.name.ItemName;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public record ItemStorageRow(Item item, int storeOrder, ItemRarity rarity, List<String> searchLines, String installedShipName,
                               ItemStatTotals statTotals, int stackSize) {

    static ItemStorageRow of(Item item, int storeOrder, String installedShipName, int stackSize) {
        ItemDefinition definition = item.definition();
        ItemName displayName = item.displayName();
        List<String> shownTexts = new ArrayList<>();
        shownTexts.add(displayName.title());
        if (displayName.baseName() != null) {
            shownTexts.add(displayName.baseName());
        }
        if (definition != null) {
            shownTexts.add(item.kindName());
        }
        for (StyledText line : item.searchLines()) {
            shownTexts.add(line.plain());
        }
        List<String> searchLines = shownTexts.stream().map(text -> text.toLowerCase(Locale.ROOT)).toList();
        return new ItemStorageRow(item, storeOrder, displayName.rarity(), searchLines, installedShipName, ItemStatTotals.of(item), stackSize);
    }

    boolean installed() {
        return installedShipName != null;
    }

    boolean stacked() {
        return stackSize > 1;
    }
}
