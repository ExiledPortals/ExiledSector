package exiledsector.charts;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.DockedStorage;
import exiledsector.ExiledSector;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.anomaly.ChartAnomaly;
import exiledsector.charts.anomaly.sector.SectorAnomalies;
import exiledsector.compat.Guarded;
import exiledsector.charts.atlas.AtlasCatalysts;
import exiledsector.charts.atlas.AtlasData;
import exiledsector.charts.atlas.territory.TerritoryExclusions;
import exiledsector.charts.content.ChartBosses;
import exiledsector.charts.content.ChartColonyItems;
import exiledsector.charts.content.ChartFactions;
import exiledsector.charts.content.ChartPois;
import exiledsector.charts.effect.ChartEffects;
import exiledsector.charts.effect.ChartNpcFocus;
import exiledsector.charts.effect.ChartPrefixRewards;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.layout.feature.ChartFeatures;
import exiledsector.charts.loot.ChartDropRules;
import exiledsector.charts.loot.ChartLoot;
import exiledsector.charts.officer.OfficerRanks;
import exiledsector.charts.officer.reward.OfficerRewardTable;
import exiledsector.charts.officer.scar.ScarTable;
import exiledsector.charts.officer.turn.ChallengeLossScars;
import exiledsector.charts.anomaly.skirmish.SkirmishRecords;
import exiledsector.charts.officer.turn.OfficerTurnTables;
import exiledsector.charts.phasing.PhasedPlanetTraits;
import exiledsector.charts.run.ChartBlockedAbilities;
import exiledsector.charts.run.ChartCampaignPlugin;
import exiledsector.charts.run.ChartContentListener;
import exiledsector.charts.run.ChartRunScript;
import exiledsector.charts.run.cleanup.ChartDefenderTallies;
import exiledsector.charts.run.cleanup.ChartLoadSweep;
import exiledsector.charts.run.diagnostics.ChartSoakScript;
import exiledsector.charts.tree.AtlasTreeData;
import exiledsector.items.ItemStore;
import exiledsector.items.starchart.StarChartStore;
import exiledsector.ui.chart.ChartInfoTab;
import org.apache.log4j.Logger;

public final class StarCharts {

    private static final Logger LOG = Logger.getLogger(StarCharts.class);

    private StarCharts() {
    }

    public static void onGameLoad(SectorAPI sector, boolean newGame) {
        ChartLoadSweep.sweep(sector);
        ChartDefenderTallies.register(sector);
        sector.unregisterPlugin(ChartCampaignPlugin.ID);
        sector.registerPlugin(new ChartCampaignPlugin());
        sector.removeTransientScriptsOfClass(ChartRunScript.class);
        sector.removeTransientScriptsOfClass(ChartSoakScript.class);
        sector.addTransientScript(new ChartRunScript());
        if (sector.getListenerManager() != null) {
            sector.getListenerManager().removeListenerOfClass(ChartContentListener.class);
            sector.getListenerManager().addListener(new ChartContentListener(), true);
            sector.getListenerManager().removeListenerOfClass(ChartInfoTab.class);
            sector.getListenerManager().addListener(new ChartInfoTab(), true);
        }
        SkirmishRecords.dropPlayerInserted(sector);
        Guarded.run(StarCharts::sectorStepFailed, "load the sector anomalies", () -> SectorAnomalies.onGameLoad(sector, newGame));
        absorbCharts(sector);
    }

    private static void sectorStepFailed(String stepName, Throwable cause) {
        LOG.warn(ExiledSector.LOG_PREFIX + "Loading the sector anomalies could not " + stepName, cause);
    }

    public static int absorbCharts(SectorAPI sector) {
        CampaignFleetAPI playerFleet = sector.getPlayerFleet();
        try {
            ItemStore existing = StarChartStore.ifCreated();
            if (existing != null) {
                existing.freezeNames();
            }
            int movedCount = 0;
            for (CargoAPI cargo : DockedStorage.withPlayerCargo(playerFleet == null ? null : playerFleet.getCargo())) {
                movedCount += StarChartStore.carriedIn(cargo) ? StarChartStore.get().absorbFrom(cargo) : 0;
            }
            return movedCount;
        } catch (RuntimeException e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Moving Star Charts from cargo into storage failed", e);
            return 0;
        }
    }

    public static void loadData() {
        ChartEffects.register();
        ChartPrefixRewards.load();
        ChartBlockedAbilities.load();
        ChartTiers.load();
        ChartDropRules.load();
        OfficerRewardTable.load();
        ChartPois.load();
        ChartLoot.load();
        ChartColonyItems.load();
        ChartFactions.load();
        ChartBosses.load();
        ChartAnomalies.load();
        AtlasCatalysts.load();
        ChartAnomalies.all().forEach(ChartAnomaly::loadData);
        ChartFeatures.load();
        AtlasData.load();
        TerritoryExclusions.load();
        OfficerRanks.load();
        OfficerTurnTables.load();
        ChartNpcFocus.load();
        ChallengeLossScars.register();
        SkirmishRecords.register();
        AtlasTreeData.load();
        ScarTable.load();
        PhasedPlanetTraits.load();
    }
}
