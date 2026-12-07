package exiledsector.items.crafting.material;

import com.fs.starfarer.api.campaign.CargoAPI;

import java.util.HashMap;
import java.util.Map;

public final class TestCraftingMaterials {

    private TestCraftingMaterials() {
    }

    public static CraftingMaterials cargoOnly(CargoAPI cargo) {
        return new CraftingMaterials(cargo, null, new HashMap<>(), false);
    }

    public static CraftingMaterials stored(Map<String, Integer> storedCounts) {
        return new CraftingMaterials(null, null, storedCounts, true);
    }
}
