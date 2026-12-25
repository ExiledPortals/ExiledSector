package exiledsector.charts.run;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.JumpPointAPI.JumpDestination;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import exiledsector.ExiledSector;
import exiledsector.charts.atlas.ActiveCatalysts;
import exiledsector.charts.atlas.AtlasRunNode;
import exiledsector.charts.ChartIds;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.generation.ChartSystemFactory;
import exiledsector.charts.layout.ChartLayoutRequest;
import exiledsector.charts.objective.ChartObjectiveIntel;
import exiledsector.charts.objective.ChartObjectives;
import exiledsector.charts.phasing.ChartPlanetTraits;
import exiledsector.charts.run.cleanup.ChartRunCloser;
import exiledsector.charts.tree.AtlasTree;
import exiledsector.compat.DiyPlanetsCompat;
import exiledsector.items.crafting.material.CraftingMaterials;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemStore;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.atlas.AtlasCell;
import exiledsector.charts.atlas.AtlasEffects;
import exiledsector.charts.atlas.AtlasGenerator;
import exiledsector.charts.atlas.AtlasOpening;
import exiledsector.charts.atlas.AtlasProgress;
import exiledsector.charts.atlas.AtlasRuntime;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.items.starchart.StarChart;
import org.apache.log4j.Logger;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.Random;

public final class ChartRunActions {

    private static final Logger LOG = Logger.getLogger(ChartRunActions.class);
    private static final int RUN_ID_RADIX = 36;
    static final float ANCHOR_REACH = 600f;

    public enum OpenResult {
        OPENED,
        RUN_EXISTS,
        NO_PLAYER_FLEET,
        PLAYER_IN_TRANSITION,
        PLAYER_IN_SYSTEM,
        NO_CHART,
        NOT_REACHABLE,
        FAILED
    }

    private ChartRunActions() {
    }

    public static OpenResult openBesidePlayer(SectorAPI sector, int entriesAllowed, Random random, ChartLayoutRequest layoutRequest) {
        return openBesidePlayer(sector, entriesAllowed, random, layoutRequest, List.of());
    }

    public static OpenResult openBesidePlayer(SectorAPI sector, int entriesAllowed, Random random, ChartLayoutRequest layoutRequest,
                                              List<ChartGenContext.AppliedEffect> treeLines) {
        return openBesidePlayer(sector, entriesAllowed, random, layoutRequest.withEffects(treeLines), null, null, treeLines, null);
    }

    public static OpenResult openWithChart(SectorAPI sector, int entriesAllowed, Random random, StarChart chart) {
        if (chart == null || chart.definition() == null) {
            return OpenResult.NO_CHART;
        }
        return openBesidePlayer(sector, entriesAllowed, random, ChartLayoutRequest.forChart(chart), ItemData.of(chart).encode());
    }

    public static OpenResult openFromAtlas(SectorAPI sector, int entriesAllowed, Random random, ItemStore store, Item storedChart,
                                           AtlasCell cell) {
        if (!(storedChart instanceof StarChart chart) || chart.definition() == null || store == null || !store.holdsStarCharts()
                || store.find(chart.id()) != chart || cell == null) {
            return OpenResult.NO_CHART;
        }
        AtlasGenerator generator = AtlasRuntime.generator(sector);
        AtlasState state = AtlasState.get(sector);
        if (!AtlasOpening.check(generator, state, cell, chart).allowsOpening()) {
            return OpenResult.NOT_REACHABLE;
        }
        OpenResult playerBlocker = fleetBlocker(sector.getPlayerFleet());
        if (playerBlocker != null) {
            return playerBlocker;
        }
        CraftingMaterials materials = CraftingMaterials.forPlayer(sector.getPlayerFleet().getCargo());
        List<ActiveCatalysts.Planned> shownCatalysts = ActiveCatalysts.plan(generator, state, cell, materials::count);
        ChartRun previous = ChartRuns.currentOrNull();
        if (previous != null) {
            LOG.info(ExiledSector.LOG_PREFIX + "Closing Star Chart run " + previous.runId() + " to open another from the atlas");
            ChartObjectives.reconcileBeforeClosingOutsideBattle(sector, previous);
            previous.beginClosing();
            ChartRunCloser.close(sector, previous);
            if (ChartRuns.hasRun() || !AtlasOpening.check(generator, state, cell, chart).allowsOpening()) {
                return ChartRuns.hasRun() ? OpenResult.RUN_EXISTS : OpenResult.NOT_REACHABLE;
            }
        }
        List<ActiveCatalysts.Planned> catalysts = ActiveCatalysts.alsoApplyingIn(ActiveCatalysts.plan(generator, state, cell, materials::count), shownCatalysts);
        List<ChartGenContext.AppliedEffect> treeLines = AtlasTree.chartLines(state);
        AtlasRunNode opened = AtlasOpening.openedRunNode(generator, state, cell, chart.seed(), ActiveCatalysts.anomalyIds(catalysts), treeLines);
        AtlasRunNode runNode = ChartAnomalies.joinRunNode(opened, generator, state, cell);
        OpenResult result = openBesidePlayer(sector, entriesAllowed, random, AtlasOpening.request(generator, state, cell, chart, runNode, treeLines),
                ItemData.of(chart).encode(), runNode, treeLines, generator.effects());
        if (result == OpenResult.OPENED) {
            store.remove(chart);
            ActiveCatalysts.spend(state, catalysts, materials);
            AtlasProgress.opened(sector, generator, cell);
        }
        return result;
    }

    public static OpenResult openFromStore(SectorAPI sector, int entriesAllowed, Random random, ItemStore store, Item storedChart) {
        if (!(storedChart instanceof StarChart chart) || store == null || !store.holdsStarCharts() || store.find(chart.id()) != chart) {
            return OpenResult.NO_CHART;
        }
        OpenResult result = openWithChart(sector, entriesAllowed, random, chart);
        if (result == OpenResult.OPENED) {
            store.remove(chart);
        }
        return result;
    }

    private static OpenResult openBesidePlayer(SectorAPI sector, int entriesAllowed, Random random, ChartLayoutRequest layoutRequest,
                                               String chartData) {
        return openBesidePlayer(sector, entriesAllowed, random, layoutRequest, chartData, null, List.of(), null);
    }

    private static OpenResult openBesidePlayer(SectorAPI sector, int entriesAllowed, Random random, ChartLayoutRequest layoutRequest,
                                               String chartData, AtlasRunNode atlasNode, List<ChartGenContext.AppliedEffect> treeLines,
                                               AtlasEffects mapEffects) {
        if (ChartRuns.hasRun()) {
            return OpenResult.RUN_EXISTS;
        }
        OpenResult playerBlocker = fleetBlocker(sector.getPlayerFleet());
        if (playerBlocker != null) {
            return playerBlocker;
        }
        CampaignFleetAPI playerFleet = sector.getPlayerFleet();
        LocationAPI origin = playerFleet.getContainingLocation();
        Vector2f playerLocation = playerFleet.getLocation();
        ChartRun run = new ChartRun(newRunId(random), ChartIds.locationIdOf(origin), playerLocation.x, playerLocation.y, entriesAllowed);
        SectorEntityToken anchor = marketBeside(origin, playerLocation);
        run.recordOriginEntity(anchor == null ? null : anchor.getId());
        run.recordChart(chartData);
        run.recordAtlasNode(atlasNode);
        run.recordAtlasTreeLines(treeLines);
        run.recordAtlasMapEffects(mapEffects);
        ChartRuns.store(run);
        try {
            ChartSystemFactory.ChartSystem created = ChartSystemFactory.createSystem(sector, run.runId(), layoutRequest);
            run.recordLayout(created.layout());
            run.recordContent(created.content());
            if (!run.hasBoss()) {
                LOG.error(ExiledSector.LOG_PREFIX + "Star Chart run " + run.runId() + " placed no boss; cleaning up and keeping the chart");
                return abandon(sector, run);
            }
            ChartPlanetTraits.seed(sector, run, created.system());
            DiyPlanetsCompat.keepBarQuestsOut(created.system());
            ChartSystemFactory.addOuterWormhole(origin, playerLocation, anchor, run.runId());
            ChartObjectiveIntel.addFor(sector, run);
            return OpenResult.OPENED;
        } catch (RuntimeException | LinkageError e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Opening Star Chart run " + run.runId() + " failed; cleaning up what was created", e);
            return abandon(sector, run);
        }
    }

    private static OpenResult abandon(SectorAPI sector, ChartRun run) {
        run.recordAtlasNode(null);
        run.beginClosing();
        ChartRunCloser.close(sector, run);
        return OpenResult.FAILED;
    }

    static SectorEntityToken marketBeside(LocationAPI location, Vector2f point) {
        SectorEntityToken nearest = null;
        float nearestGap = ANCHOR_REACH;
        for (SectorEntityToken entity : location.getAllEntities()) {
            if (entity.getMarket() == null || entity.getMarket().isPlanetConditionMarketOnly() || entity.getLocation() == null) {
                continue;
            }
            Vector2f at = entity.getLocation();
            float gap = (float) Math.hypot(at.x - point.x, at.y - point.y) - entity.getRadius();
            if (gap <= nearestGap) {
                nearestGap = gap;
                nearest = entity;
            }
        }
        return nearest;
    }

    public static OpenResult fleetBlocker(CampaignFleetAPI playerFleet) {
        if (playerFleet == null || playerFleet.getContainingLocation() == null) {
            return OpenResult.NO_PLAYER_FLEET;
        }
        if (playerFleet.isInHyperspaceTransition()) {
            return OpenResult.PLAYER_IN_TRANSITION;
        }
        return ChartIds.isChartSystem(playerFleet.getContainingLocation()) ? OpenResult.PLAYER_IN_SYSTEM : null;
    }

    static String newRunId(Random random) {
        return Long.toString(random.nextLong() & Long.MAX_VALUE, RUN_ID_RADIX);
    }

    public static boolean enter(SectorAPI sector, ChartRun run, SectorEntityToken outerWormhole) {
        CampaignFleetAPI playerFleet = sector.getPlayerFleet();
        if (!run.canEnter() || playerFleet == null || playerFleet.isInHyperspaceTransition() || !ChartEntryBans.breached(run, playerFleet).isEmpty()
                || !ChartEntryFuel.canAfford(run, playerFleet)) {
            return false;
        }
        StarSystemAPI system = run.system(sector);
        if (system == null) {
            run.beginClosing();
            return false;
        }
        SectorEntityToken entry = ChartSystemFactory.entryPoint(system, system.getEntityById(run.innerWormholeId()));
        ChartRunScript.blockEscapeAbilities(playerFleet);
        sector.doHyperspaceTransition(playerFleet, outerWormhole, new JumpDestination(entry, system.getName()));
        return true;
    }

    public static boolean returnToOrigin(SectorAPI sector, ChartRun run, SectorEntityToken jumpSource) {
        CampaignFleetAPI playerFleet = sector.getPlayerFleet();
        if (playerFleet == null || playerFleet.isInHyperspaceTransition()) {
            return false;
        }
        SectorEntityToken arrival = returnPoint(sector, run);
        if (arrival == null) {
            return false;
        }
        run.requestReturn();
        sector.doHyperspaceTransition(playerFleet, jumpSource, new JumpDestination(arrival, arrival.getContainingLocation().getName()));
        return true;
    }

    static SectorEntityToken returnPoint(SectorAPI sector, ChartRun run) {
        SectorEntityToken outer = run.isOuterCollapsed() ? null : sector.getEntityById(run.outerWormholeId());
        if (outer != null && outer.getContainingLocation() != null && !ChartIds.isChartSystem(outer.getContainingLocation())) {
            Vector2f outerLocation = outer.getLocation();
            return outer.getContainingLocation().createToken(outerLocation.x + ChartSystemFactory.ENTRY_OFFSET, outerLocation.y);
        }
        SectorEntityToken anchor = run.originEntityId() == null ? null : sector.getEntityById(run.originEntityId());
        if (anchor != null && anchor.getContainingLocation() != null && !ChartIds.isChartSystem(anchor.getContainingLocation())) {
            Vector2f anchorLocation = anchor.getLocation();
            return anchor.getContainingLocation().createToken(anchorLocation.x + anchor.getRadius() + ChartSystemFactory.ENTRY_OFFSET,
                    anchorLocation.y);
        }
        LocationAPI origin = ChartIds.resolveLocation(sector, run.originLocationId());
        if (origin != null && !ChartIds.isChartSystem(origin)) {
            return origin.createToken(run.originX(), run.originY());
        }
        LocationAPI respawn = sector.getRespawnLocation();
        if (respawn != null && !ChartIds.isChartSystem(respawn) && sector.getRespawnCoordinates() != null) {
            return respawn.createToken(sector.getRespawnCoordinates());
        }
        LocationAPI hyperspace = sector.getHyperspace();
        return hyperspace == null ? null : hyperspace.createToken(0f, 0f);
    }
}
