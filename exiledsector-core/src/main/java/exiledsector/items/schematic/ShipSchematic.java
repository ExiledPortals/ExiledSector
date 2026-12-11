package exiledsector.items.schematic;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;

import java.util.List;

public interface ShipSchematic {

    SpecialItemData toSpecialItem();

    String displayName();

    default int heldIn(CargoAPI cargo) {
        return cargo == null ? 0 : (int) cargo.getQuantity(CargoAPI.CargoItemType.SPECIAL, toSpecialItem());
    }

    default int heldAcross(List<CargoAPI> cargoes) {
        int held = 0;
        for (CargoAPI cargo : cargoes) {
            held += heldIn(cargo);
        }
        return held;
    }

    default CargoAPI firstHoldingOne(List<CargoAPI> cargoes) {
        for (CargoAPI cargo : cargoes) {
            if (heldIn(cargo) >= 1) {
                return cargo;
            }
        }
        return null;
    }

    default boolean takeOneFrom(CargoAPI cargo) {
        if (heldIn(cargo) < 1) {
            return false;
        }
        cargo.removeItems(CargoAPI.CargoItemType.SPECIAL, toSpecialItem(), 1f);
        return true;
    }
}
