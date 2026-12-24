package exiledsector.items.hull;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.ExiledSector;
import exiledsector.items.ItemUnlock;
import exiledsector.items.drop.BattleItemDrops;
import exiledsector.items.drop.HullItemDropSetting;
import exiledsector.items.drop.SectionItemDrops;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.loot.BattleLoot;
import exiledsector.loot.DropOrigin;
import exiledsector.loot.DropType;
import exiledsector.loot.FleetLossTally;
import exiledsector.loot.Loot;
import exiledsector.loot.LootDelivery;
import exiledsector.loot.LootSource;
import exiledsector.loot.LootSources;
import exiledsector.loot.OutsideChartShare;
import exiledsector.loot.SiteFind;
import org.apache.log4j.Logger;

public final class SectionItemLootSource implements LootSource {

    public static final SectionItemLootSource INSTANCE = new SectionItemLootSource();
    private static final Logger LOG = Logger.getLogger(SectionItemLootSource.class);

    private SectionItemLootSource() {
    }

    private static BattleItemDrops.Battle battleItems(BattleLoot battle) {
        FleetLossTally losses = battle.losses();
        return new BattleItemDrops.Battle(losses.fleetLosses(LootSources::fleetLootRules), losses.mostDefeatedFaction(), OutsideChartShare.current());
    }

    @Override
    public void addEncounterLoot(BattleLoot battle, CargoAPI loot) {
        LootDelivery.toLootScreen(loot, battleItemDrops(battle), DropOrigin.BATTLE);
    }

    @Override
    public void deliverBattleLoot(BattleLoot battle, CargoAPI playerCargo) {
        LootDelivery.deliver(playerCargo, battleItemDrops(battle), DropOrigin.BATTLE, LootDelivery.ITEMS_BY_RARITY);
    }

    private Loot battleItemDrops(BattleLoot battle) {
        SectorAPI sector = Global.getSector();
        if (!battle.playerWon() || sector == null) {
            return Loot.NONE;
        }
        boolean hullItemDropsOpen = HullItemDropSetting.hullItemDropsOpen(sector);
        if (!hullItemDropsOpen && !MasterSchematic.required()) {
            return Loot.NONE;
        }
        try {
            return BattleItemDrops.roll(battleItems(battle), battle.random(),
                    definition -> ItemUnlock.canDrop(definition, sector), hullItemDropsOpen);
        } catch (RuntimeException e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Rolling battle hull item drops failed", e);
            return Loot.NONE;
        }
    }

    @Override
    public void addSiteFinds(SiteFind find) {
        if (HullItemDropSetting.hullItemDropsOpen(find.sector())) {
            Loot sectionItemLoot = SectionItemDrops.rollSectionItemLoot(find.dropSite(), find.random(), find.chances(),
                    definition -> ItemUnlock.canDrop(definition, find.sector()));
            find.items().addAll(sectionItemLoot.items());
            find.schematics().addAll(sectionItemLoot.schematics());
        }
        find.schematics().addAll(SectionItemDrops.rollMasterSchematic(find.dropSite(), find.random(), find.chances().quantity(DropType.SCHEMATIC)));
    }
}
