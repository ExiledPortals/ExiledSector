package exiledsector.ui.cargo;

import exiledsector.items.HullItemType;
import exiledsector.items.Item;

import java.awt.Color;

public interface ItemIconLooks {

    default CargoIconLook ownLook(Item item) {
        return null;
    }

    default CargoIconLook decorated(Item item, CargoIconLook look) {
        return look;
    }

    default Color kindColor(HullItemType kind) {
        return null;
    }

    default CargoIconLook materialLook(String itemId) {
        return null;
    }
}
