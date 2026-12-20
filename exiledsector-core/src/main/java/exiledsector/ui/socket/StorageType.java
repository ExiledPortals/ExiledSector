package exiledsector.ui.socket;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.Translation;
import exiledsector.items.HullItemType;
import exiledsector.items.ItemType;
import exiledsector.items.ItemTypeSupport;
import exiledsector.items.ItemTypes;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

record StorageType(HullItemType hullItemType, ItemType itemType) {

    static List<StorageType> choices(List<HullItemType> hullItemTypes, List<ItemType> itemTypes) {
        List<StorageType> choices = new ArrayList<>(hullItemTypes.size() + itemTypes.size());
        hullItemTypes.forEach(hullItemType -> choices.add(new StorageType(hullItemType, null)));
        itemTypes.forEach(itemType -> choices.add(new StorageType(null, itemType)));
        return choices;
    }

    static List<ItemType> chipItemTypes(SectorAPI sector) {
        return ItemTypes.all().stream().filter(support -> support.storageChipKey() != null && support.available(sector)).map(ItemTypeSupport::type).toList();
    }

    static List<String> chosenLabels(List<StorageType> choices, ItemStorageFilter filter) {
        return FilterMenu.chosenLabels(choices, choices.stream().filter(type -> type.chosenIn(filter)).collect(Collectors.toSet()), StorageType::label);
    }

    String label() {
        return hullItemType != null ? hullItemType.displayName() : Translation.text(ItemTypes.supportOf(itemType).storageChipKey());
    }

    Color color() {
        return hullItemType != null ? ItemStoragePanel.typeColor(hullItemType) : Misc.getBasePlayerColor();
    }

    boolean chosenIn(ItemStorageFilter filter) {
        return hullItemType != null ? filter.hullItemTypes.contains(hullItemType) : filter.itemTypes.contains(itemType);
    }

    void toggleIn(ItemStorageFilter filter) {
        if (hullItemType != null) {
            filter.toggleHullItemType(hullItemType);
        } else {
            filter.toggleItemType(itemType);
        }
    }
}
