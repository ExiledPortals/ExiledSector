package exiledsector.charts.run.diagnostics;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.impl.campaign.procgen.StarSystemGenerator.StarSystemType;
import exiledsector.charts.layout.ChartLayoutGenerator;
import exiledsector.charts.layout.ChartLayoutRequest;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRunActions;
import exiledsector.charts.run.ChartRuns;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.items.ItemType;
import exiledsector.items.starchart.StarChart;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

public class ChartSoakScript implements EveryFrameScript {

    static final int MAX_FRAMES_PER_SYSTEM = 600;
    static final List<String> COMPARED_COUNTS = List.of("used procgen names", "Hyperspace Topography scans", "star systems",
            "hyperspace entities other than fleets", "chart-tagged entities", "Economy markets", "intel", "fleets in the sector",
            "chart fleets anywhere", "sector scripts", "sector listeners");
    private static final Logger LOG = Logger.getLogger(ChartSoakScript.class);

    private final int systemsToSoak;
    private final Consumer<String> reporter;
    private final Random random;
    private final ChartCensus before;
    private int systemsDone;
    private int generatedLayouts;
    private int fallbackLayouts;
    private final Set<String> typesSeen = new TreeSet<>();
    private final Set<Integer> tiersSeen = new TreeSet<>();
    private final Set<String> bossesSeen = new TreeSet<>();
    private int fleetsGenerated;
    private int poisGenerated;
    private int chartsOpened;
    private int framesWaiting;
    private String pendingRunId;
    private StarSystemAPI pendingSystem;
    private boolean done;

    public ChartSoakScript(int systemsToSoak, ChartCensus before, Consumer<String> reporter, Random random) {
        this.systemsToSoak = systemsToSoak;
        this.before = before;
        this.reporter = reporter;
        this.random = random;
    }

    @Override
    public boolean isDone() {
        return done;
    }

    @Override
    public boolean runWhilePaused() {
        return true;
    }

    /*
     * @sps chart-soak.advance
     * @what Advance the chart soak by one campaign frame, doing nothing after completion.
     * @params amount - Elapsed time, ignored because cleanup timeouts count frames.
     * @pre An active soak requires a live campaign sector.
     * @sideEffects May open a chart system and request collapse, track cleanup, update counts or finish by logging and sending a census report. Logs runtime or linkage failures and attempts a failure report.
     * @throws RuntimeException - Failure handling itself fails while logging, taking the census or delivering the report.
     * @throws LinkageError - A required game class or member is unavailable during failure handling.
     */
    @Override
    public void advance(float amount) {
        if (done) {
            return;
        }
        try {
            step(Global.getSector());
        } catch (RuntimeException | LinkageError e) {
            LOG.error("[ExiledSector] The Star Chart soak failed after " + systemsDone + " system(s)", e);
            finish(Global.getSector(), "failed after " + systemsDone + " system(s): " + e);
        }
    }

    void step(SectorAPI sector) {
        if (pendingRunId == null) {
            if (systemsDone >= systemsToSoak) {
                finish(sector, "finished");
                return;
            }
            openNext(sector);
            return;
        }
        framesWaiting++;
        boolean recordGone = ChartRuns.currentOrNull() == null;
        boolean systemGone = pendingSystem == null || !sector.getStarSystems().contains(pendingSystem);
        if (recordGone && systemGone) {
            systemsDone++;
            pendingRunId = null;
            pendingSystem = null;
            framesWaiting = 0;
            return;
        }
        if (framesWaiting > MAX_FRAMES_PER_SYSTEM) {
            finish(sector, "stopped: system " + pendingRunId + " was still there after " + MAX_FRAMES_PER_SYSTEM + " frames");
        }
    }

    private void openNext(SectorAPI sector) {
        StarChart chart = chartForIteration(systemsDone, random);
        ChartRunActions.OpenResult result;
        if (chart != null) {
            result = ChartRunActions.openWithChart(sector, 1, random, chart);
        } else {
            ChartLayoutRequest layoutRequest = new ChartLayoutRequest(random.nextLong(), typeForIteration(systemsDone), tierForIteration(systemsDone));
            result = ChartRunActions.openBesidePlayer(sector, 1, random, layoutRequest);
        }
        if (result != ChartRunActions.OpenResult.OPENED) {
            finish(sector, "stopped: opening system " + (systemsDone + 1) + " returned " + result);
            return;
        }
        if (chart != null) {
            chartsOpened++;
        }
        ChartRun run = ChartRuns.currentOrNull();
        if (run.isLayoutGenerated()) {
            generatedLayouts++;
        } else {
            fallbackLayouts++;
        }
        if (run.hasLayout()) {
            typesSeen.add(run.layoutType());
        }
        tiersSeen.add(run.tier());
        bossesSeen.add(run.hasBoss() ? run.bossType().key() : "none");
        fleetsGenerated += run.contentFleets();
        poisGenerated += run.contentPois();
        pendingRunId = run.runId();
        pendingSystem = run.system(sector);
        framesWaiting = 0;
        run.collapseOuter();
    }

    static StarChart chartForIteration(int iteration, Random random) {
        List<ItemDefinition> charts = new ArrayList<>(ItemDefinitions.ofType(ItemType.STAR_CHART));
        if (iteration % 2 == 0 || charts.isEmpty()) {
            return null;
        }
        ItemDefinition definition = charts.get((iteration / 2) % charts.size());
        Item preview = ItemData.rolled(definition, random.nextLong(), ItemRoll.atTier(tierForIteration(iteration))).preview();
        return preview instanceof StarChart chart ? chart : null;
    }

    static int tierForIteration(int iteration) {
        int tierCount = ChartTiers.HIGHEST_DROP_TIER - ChartTiers.LOWEST_TIER + 1;
        return ChartTiers.LOWEST_TIER + Math.floorMod(iteration, tierCount);
    }

    static StarSystemType typeForIteration(int iteration) {
        List<StarSystemType> types = ChartLayoutGenerator.ALLOWED_TYPES;
        int slot = iteration % (types.size() + 1);
        return slot < types.size() ? types.get(slot) : null;
    }

    private void finish(SectorAPI sector, String outcome) {
        done = true;
        pendingSystem = null;
        ChartCensus after = ChartCensus.take(sector);
        List<String> changes = after.changesSince(before);
        String report = "Star Chart soak " + outcome + ", " + systemsDone + " of " + systemsToSoak + " system(s) opened and closed.\n"
                + "Layouts: " + generatedLayouts + " generated, " + fallbackLayouts + " fell back to a single star; types " + typesSeen + ".\n"
                + "Content: " + fleetsGenerated + " fleet(s) and " + poisGenerated + " point(s) of interest across tiers " + tiersSeen
                + ", bosses " + bossesSeen + "; " + chartsOpened + " system(s) opened from rolled Star Charts with modifiers.\n"
                + (changes.isEmpty() ? "Unchanged before vs after: " + String.join(", ", COMPARED_COUNTS) + "."
                : "CHANGED before vs after: " + String.join("; ", changes)
                + " (fleets and intel can also change if the game ran unpaused during the soak).")
                + "\nBefore: " + before.describe() + "\nAfter:  " + after.describe();
        LOG.info("[ExiledSector] " + report);
        reporter.accept(report);
    }
}
