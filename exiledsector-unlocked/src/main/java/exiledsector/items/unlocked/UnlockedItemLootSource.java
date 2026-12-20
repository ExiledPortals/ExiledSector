package exiledsector.items.unlocked;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.items.ItemData;
import exiledsector.items.ItemType;
import exiledsector.items.ItemUnlock;
import exiledsector.items.weapon.UnlockedWeaponDrops;
import exiledsector.loot.BattleLoot;
import exiledsector.loot.DropOrigin;
import exiledsector.loot.Loot;
import exiledsector.loot.LootDelivery;
import exiledsector.loot.LootSource;
import exiledsector.loot.LootSources;
import exiledsector.loot.OutsideChartShare;
import org.apache.log4j.Logger;

import java.util.List;
import java.util.Map;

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
        if (!battle.playerWon() || sector == null || !UnlockedItemsSettings.dropsOpen(sector) || !ItemUnlock.available(ItemType.WEAPON, sector)) {
            return Loot.NONE;
        }
        try {
            List<ItemData> weapons = UnlockedWeaponDrops.rollBattle(battle.losses().fleetFittings(LootSources::fleetLootRules), OutsideChartShare.current(),
                    definition -> ItemUnlock.canDrop(definition, sector), battle.independentRandom());
            return weapons.isEmpty() ? Loot.NONE : new Loot(weapons, List.of(), Map.of());
        } catch (RuntimeException e) {
            LOG.error("[ExiledSector] Rolling DRM-unlocked weapon drops failed", e);
            return Loot.NONE;
        }
    }
}
