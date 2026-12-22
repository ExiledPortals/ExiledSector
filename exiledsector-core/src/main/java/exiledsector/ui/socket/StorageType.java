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

sealed interface StorageType permits StorageType.ForHullItemType, StorageType.ForItemType {

    static List<StorageType> choices(List<HullItemType> hullItemTypes, List<ItemType> itemTypes) {
        List<StorageType> choices = new ArrayList<>(hullItemTypes.size() + itemTypes.size());
        hullItemTypes.forEach(hullItemType -> choices.add(new ForHullItemType(hullItemType)));
        itemTypes.forEach(itemType -> choices.add(new ForItemType(itemType)));
        return choices;
    }

    static List<ItemType> chipItemTypes(SectorAPI sector) {
        return ItemTypes.all().stream().filter(support -> support.storageChipKey() != null && support.available(sector)).map(ItemTypeSupport::type).toList();
    }

    static List<String> chosenLabels(List<StorageType> choices, ItemStorageFilter filter) {
        return FilterMenu.chosenLabels(choices, choices.stream().filter(type -> type.chosenIn(filter)).collect(Collectors.toSet()), StorageType::label);
    }

    String label();

    Color color();

    boolean chosenIn(ItemStorageFilter filter);

    void toggleIn(ItemStorageFilter filter);

    record ForHullItemType(HullItemType hullItemType) implements StorageType {

        @Override
        public String label() {
            return hullItemType.displayName();
        }

        @Override
        public Color color() {
            return ItemStoragePanel.typeColor(hullItemType);
        }

        @Override
        public boolean chosenIn(ItemStorageFilter filter) {
            return filter.hullItemTypes.contains(hullItemType);
        }

        @Override
        public void toggleIn(ItemStorageFilter filter) {
            filter.toggleHullItemType(hullItemType);
        }
    }

    record ForItemType(ItemType itemType) implements StorageType {

        @Override
        public String label() {
            return Translation.text(ItemTypes.supportOf(itemType).storageChipKey());
        }

        @Override
        public Color color() {
            return Misc.getBasePlayerColor();
        }

        @Override
        public boolean chosenIn(ItemStorageFilter filter) {
            return filter.itemTypes.contains(itemType);
        }

        @Override
        public void toggleIn(ItemStorageFilter filter) {
            filter.toggleItemType(itemType);
        }
    }
}
