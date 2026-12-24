package exiledsector.items.unlocked;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.ExiledSector;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemUnlock;
import exiledsector.loot.BattleLoot;
import exiledsector.loot.DropOrigin;
import exiledsector.loot.FleetFittings;
import exiledsector.loot.Loot;
import exiledsector.loot.LootDelivery;
import exiledsector.loot.LootSource;
import exiledsector.loot.LootSources;
import exiledsector.loot.OutsideChartShare;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public final class UnlockedItemLootSource implements LootSource {

    public static final UnlockedItemLootSource INSTANCE = new UnlockedItemLootSource();
    private static final Logger LOG = Logger.getLogger(UnlockedItemLootSource.class);

    private UnlockedItemLootSource() {
    }

    @Override
    public void addEncounterLoot(BattleLoot battle, CargoAPI loot) {
        LootDelivery.toLootScreen(loot, battleDrops(battle), DropOrigin.BATTLE);
    }

    @Override
    public void deliverBattleLoot(BattleLoot battle, CargoAPI playerCargo) {
        LootDelivery.deliver(playerCargo, battleDrops(battle), DropOrigin.BATTLE, LootDelivery.ITEMS_BY_RARITY);
    }

    public static Loot battleDrops(BattleLoot battle) {
        SectorAPI sector = Global.getSector();
        if (!battle.playerWon() || sector == null || !UnlockedItemsSettings.dropsOpen(sector)) {
            return Loot.NONE;
        }
        try {
            List<FleetFittings> defeatedFleets = battle.losses().fleetFittings(LootSources::fleetLootRules);
            Predicate<ItemDefinition> uniqueAllowed = definition -> ItemUnlock.canDrop(definition, sector) && !UnlockedUniqueDrops.dropped(definition);
            List<ItemData> drops = new ArrayList<>();
            for (UnlockedFamily family : UnlockedFamilies.all()) {
                UnlockedCatalogue catalogue = family.catalogue();
                if (ItemUnlock.available(catalogue.itemType(), sector)) {
                    drops.addAll(UnlockedItemDrops.rollBattle(catalogue, defeatedFleets, OutsideChartShare.current(), uniqueAllowed,
                            battle.independentRandom()));
                }
            }
            UnlockedUniqueDrops.record(drops);
            return drops.isEmpty() ? Loot.NONE : new Loot(drops, List.of(), Map.of());
        } catch (RuntimeException e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Rolling DRM-unlocked item drops failed", e);
            return Loot.NONE;
        }
    }
}
