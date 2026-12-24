package exiledsector.charts.loot;

import com.fs.starfarer.api.campaign.CargoAPI;
import exiledsector.items.starchart.StarChartStore;
import exiledsector.loot.LootTakenListener;

public final class ChartStorageTransfer implements LootTakenListener {

    @Override
    public void reportLootTaken(CargoAPI playerCargo) {
        if (StarChartStore.carriedIn(playerCargo)) {
            StarChartStore.get().absorbFrom(playerCargo);
        }
    }
}
