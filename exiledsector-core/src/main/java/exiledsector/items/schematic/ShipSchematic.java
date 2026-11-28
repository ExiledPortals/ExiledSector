package exiledsector.items.schematic;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;

public interface ShipSchematic {

    SpecialItemData toSpecialItem();

    String displayName();

    default int heldIn(CargoAPI cargo) {
        return cargo == null ? 0 : (int) cargo.getQuantity(CargoAPI.CargoItemType.SPECIAL, toSpecialItem());
    }

    default boolean takeOneFrom(CargoAPI cargo) {
        if (heldIn(cargo) < 1) {
            return false;
        }
        cargo.removeItems(CargoAPI.CargoItemType.SPECIAL, toSpecialItem(), 1f);
        return true;
    }
}
