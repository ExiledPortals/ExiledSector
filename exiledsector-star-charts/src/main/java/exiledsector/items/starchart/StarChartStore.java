package exiledsector.items.starchart;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import exiledsector.ExiledSector;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemStore;
import exiledsector.persistence.SaveData;

import java.util.List;

public final class StarChartStore {

    static final String DATA_KEY_NAME = "starCharts";

    private StarChartStore() {
    }

    public static String dataKey() {
        return ExiledSector.key(DATA_KEY_NAME);
    }

    public static ItemStore get() {
        return SaveData.getOrCreate(dataKey(), ItemStore::forStarCharts);
    }

    public static ItemStore ifCreated() {
        return SaveData.findOrNull(dataKey(), ItemStore.class);
    }

    public static List<Item> owned() {
        ItemStore store = ifCreated();
        return store == null ? List.of() : store.owned();
    }

    public static boolean carriedIn(CargoAPI cargo) {
        if (cargo == null) {
            return false;
        }
        for (CargoStackAPI stack : cargo.getStacksCopy()) {
            SpecialItemData special = stack.getSpecialDataIfSpecial();
            if (special != null && ItemData.STAR_CHART_ITEM_ID.equals(special.getId())) {
                return true;
            }
        }
        return false;
    }
}
