package exiledsector.loot;

import com.fs.starfarer.api.campaign.CargoAPI;
import exiledsector.items.crafting.material.CraftingMaterials;

final class MaterialStorageTransfer implements LootTakenListener {

    @Override
    public void reportLootTaken(CargoAPI playerCargo) {
        CraftingMaterials.forPlayer(playerCargo).storeCarried();
    }
}
