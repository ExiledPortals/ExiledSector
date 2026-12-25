package exiledsector.loot;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.items.drop.TechMiningItemListener;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.drop.ItemQuantity;

import java.util.List;
import java.util.Random;
import java.util.function.Predicate;

public interface LootSource {

    default void recordEngagement(BattleLoot battle, BattleEngagement engagement) {
    }

    default void engagementLost(BattleLoot battle, BattleEngagement engagement) {
    }

    default void addEncounterLoot(BattleLoot battle, CargoAPI loot) {
    }

    default boolean claimsDroppedPods(SectorEntityToken pods) {
        return false;
    }

    default FleetLootRules fleetLootRules(CampaignFleetAPI fleet) {
        return null;
    }

    default float itemQuantityMult(CampaignFleetAPI sourceFleet, FleetMemberAPI member) {
        return 1f;
    }

    default LootMultipliers lootMultipliersAt(LocationAPI location) {
        return null;
    }

    default LootMultipliers lootMultipliersFor(SectorEntityToken site) {
        return site == null ? null : lootMultipliersAt(site.getContainingLocation());
    }

    default void addSalvageLoot(SectorAPI sector, SectorEntityToken salvageEntity, CargoAPI loot) {
    }

    default List<ItemData> bossDrops(int chartTier, String bossFactionId, ItemQuantity quantity, Random random,
                                       Predicate<ItemDefinition> allowed) {
        return List.of();
    }

    default void addShowcaseLoot(CargoAPI loot, SectorEntityToken salvageEntity, Random random) {
    }

    default void addSiteFinds(SiteFind find) {
    }

    default void addTechMiningFinds(TechMiningItemListener.Find find) {
    }

    default void itemsBought(List<ItemData> boughtItems) {
    }

    default ItemData shape(ItemData item, DropOrigin origin, LocationAPI location) {
        return item;
    }
}
