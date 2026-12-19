package exiledsector.effects;

import exiledsector.GameStaticsExtension;
import exiledsector.domain.DomainsExtension;
import exiledsector.i18n.EnglishCatalogueExtension;
import exiledsector.npc.combat.PaperBattle;
import exiledsector.npc.combat.PaperBattleResult;
import exiledsector.npc.combat.PaperDamageType;
import exiledsector.npc.combat.PaperFleets;
import exiledsector.npc.combat.PaperPowerSearch;
import exiledsector.npc.combat.PaperShip;
import exiledsector.npc.combat.PaperSideTally;
import exiledsector.npc.combat.PaperTactics;
import exiledsector.skills.npc.combat.PaperEffectCoverage;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.modpool.ModPool;
import exiledsector.skills.tags.ThemeTagsExtension;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

public final class NpcPaperCombatReport {

    public static final long[] SEEDS = {1L, 2L, 3L, 4L, 5L};
    public static final float LARGE_FLEET_MULT = 2f;
    public static final List<Integer> NODE_COUNTS = List.of(15, 25, 40, 60);
    private static final int WRAP_WIDTH = 140;
    private static final String PROPERTY_PREFIX = "exiledsector.";

    public record FactionPowers(Map<NpcBuildQuality, Float> byQuality, Map<NpcPaperFleets.Part, Float> withoutPart, float largeFleet,
                                Map<Integer, Float> byNodeCount) implements Serializable {
    }

    public record PartActivity(int ships, int auditRepairs, int splashRolls, int splashedShips, Map<NpcPaperFleets.Part, Integer> shipsChangedWithout)
            implements Serializable {
    }

    public record Comparison(Map<NpcBuildQuality, Float> byQuality, Map<Integer, Float> byNodeCount) implements Serializable {
    }

    public record Matching(int fleets, int ships, int keyMismatches, int fitMismatches, int skillMismatches) implements Serializable {

        Matching plus(NpcPaperFleets.OldFleet oldFleet) {
            return new Matching(fleets + 1, ships + oldFleet.ships().size(), keyMismatches + oldFleet.keyMismatches(),
                    fitMismatches + oldFleet.fitMismatches(), skillMismatches + oldFleet.skillMismatches());
        }
    }

    public record Result(String text, Map<String, FactionPowers> powersByFaction, Map<String, PartActivity> activityByFaction,
                         Map<String, Comparison> oldVsNewByFaction, Map<String, Comparison> refitOnlyByFaction, Matching matching) implements Serializable {

        public float meanPower(NpcBuildQuality quality) {
            List<Float> powers = powersByFaction.values().stream().map(factionPowers -> factionPowers.byQuality().get(quality)).toList();
            return geometricMean(powers);
        }
    }

    private NpcPaperCombatReport() {
    }

    public static void main(String[] args) throws Exception {
        setUpLikeATestRun();
        writeResult(run(), args[0]);
    }

    static void setUpLikeATestRun() throws Exception {
        new GameStaticsExtension().beforeAll(null);
        new EnglishCatalogueExtension().beforeAll(null);
        new DomainsExtension().beforeAll(null);
        new ThemeTagsExtension().beforeAll(null);
        ModPool.useContentFromProperty();
    }

    static void writeResult(Serializable result, String resultPath) throws Exception {
        try (ObjectOutputStream output = new ObjectOutputStream(Files.newOutputStream(Path.of(resultPath)))) {
            output.writeObject(result);
        }
        System.exit(0);
    }

    public static Result runInOwnJvm(Path workFolder) throws Exception {
        return runInOwnJvm(NpcPaperCombatReport.class, "npc_paper_combat", workFolder);
    }

    private static String firstException(Path logFile) throws IOException {
        if (!Files.isRegularFile(logFile)) {
            return "";
        }
        try (Stream<String> lines = Files.lines(logFile, StandardCharsets.ISO_8859_1)) {
            return lines.filter(line -> line.startsWith("Exception in thread") || line.startsWith("Caused by:")).reduce((first, second) -> second)
                    .map(line -> " (" + line.trim() + ")").orElse("");
        }
    }

    static <T> T runInOwnJvm(Class<?> mainClass, String baseName, Path workFolder) throws Exception {
        return runInOwnJvm(mainClass, baseName, workFolder, Map.of());
    }

    static <T> T runInOwnJvm(Class<?> mainClass, String baseName, Path workFolder, Map<String, String> properties) throws Exception {
        Files.createDirectories(workFolder);
        Path resultFile = workFolder.resolve(baseName + "_result.bin");
        Path logFile = workFolder.resolve(baseName + "_jvm.log");
        Files.deleteIfExists(resultFile);
        List<String> command = new ArrayList<>();
        command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        command.addAll(ManagementFactory.getRuntimeMXBean().getInputArguments().stream().filter(argument -> !argument.startsWith("-agentlib")).toList());
        String heap = System.getProperty(NpcPaperJvms.JVM_HEAP_PROPERTY);
        if (heap != null && !heap.isBlank()) {
            command.add("-Xmx" + heap.trim());
        }
        System.getProperties().stringPropertyNames().stream().filter(name -> name.startsWith(PROPERTY_PREFIX) && !properties.containsKey(name))
                .forEach(name -> command.add("-D" + name + "=" + System.getProperty(name)));
        properties.forEach((name, value) -> command.add("-D" + name + "=" + value));
        command.addAll(List.of("-cp", System.getProperty("java.class.path"), mainClass.getName(), resultFile.toString()));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(logFile.toFile()).start();
        int exitCode = process.waitFor();
        if (exitCode != 0 || !Files.isRegularFile(resultFile)) {
            throw new IllegalStateException(mainClass.getSimpleName() + " JVM exited with " + exitCode + firstException(logFile) + "; see "
                    + logFile.toAbsolutePath());
        }
        try (ObjectInputStream input = new ObjectInputStream(Files.newInputStream(resultFile))) {
            @SuppressWarnings("unchecked") T result = (T) input.readObject();
            return result;
        }
    }

    public static Result run() throws Exception {
        try (NpcPaperFleets fleets = NpcPaperFleets.open()) {
            return runWith(fleets);
        }
    }

    private static Result runWith(NpcPaperFleets fleets) throws Exception {
        Map<String, FactionPowers> powersByFaction = new LinkedHashMap<>();
        Map<String, PartActivity> activityByFaction = new LinkedHashMap<>();
        Map<String, Comparison> oldVsNewByFaction = new LinkedHashMap<>();
        Map<String, Comparison> refitOnlyByFaction = new LinkedHashMap<>();
        Map<String, NpcRefitSense.Tally> oldSenseByFaction = new LinkedHashMap<>();
        Map<String, NpcRefitSense.Tally> newSenseByFaction = new LinkedHashMap<>();
        Matching matching = new Matching(0, 0, 0, 0, 0);
        StringBuilder fleetLines = new StringBuilder();
        StringBuilder battleLines = new StringBuilder();
        StringBuilder senseLines = new StringBuilder();
        for (String factionId : NpcPaperFleets.FACTIONS) {
            Map<NpcBuildQuality, List<Float>> qualityPowers = new EnumMap<>(NpcBuildQuality.class);
            Map<NpcPaperFleets.Part, List<Float>> partPowers = new EnumMap<>(NpcPaperFleets.Part.class);
            List<Float> largePowers = new ArrayList<>();
            Map<Integer, List<Float>> nodePowers = new LinkedHashMap<>();
            Map<NpcBuildQuality, List<Float>> oldVsNewQuality = new EnumMap<>(NpcBuildQuality.class);
            Map<Integer, List<Float>> oldVsNewNodes = new LinkedHashMap<>();
            Map<NpcBuildQuality, List<Float>> refitOnlyQuality = new EnumMap<>(NpcBuildQuality.class);
            Map<Integer, List<Float>> refitOnlyNodes = new LinkedHashMap<>();
            NpcRefitSense.Tally oldSense = new NpcRefitSense.Tally();
            NpcRefitSense.Tally newSense = new NpcRefitSense.Tally();
            int ships = 0;
            int auditRepairs = 0;
            int splashRolls = 0;
            int splashedShips = 0;
            Map<NpcPaperFleets.Part, Integer> shipsChangedWithout = new EnumMap<>(NpcPaperFleets.Part.class);
            for (long seed : SEEDS) {
                List<PaperShip> vanilla = fleets.vanilla(factionId, seed);
                if (vanilla.isEmpty()) {
                    continue;
                }
                fleetLines.append(String.format(Locale.ROOT, "%-14s seed %d  %5.0f DP  %s%n", factionId, seed, PaperFleets.deploymentPoints(vanilla),
                        String.join(", ", vanilla.stream().map(PaperShip::name).toList())));
                NpcPaperFleets.OldFleet oldFleet = fleets.oldBaseline(factionId, seed, null);
                matching = matching.plus(oldFleet);
                NpcPaperFleets.Build factionBuild = NpcPaperFleets.Build.of(NpcBuildQuality.FACTION);
                NpcPaperFleets.PipelineFleet factionFleet = null;
                for (NpcBuildQuality quality : NpcBuildQuality.values()) {
                    NpcPaperFleets.PipelineFleet pipeline = fleets.pipeline(factionId, seed, NpcPaperFleets.Build.of(quality));
                    qualityPowers.computeIfAbsent(quality, key -> new ArrayList<>()).add(power(vanilla, pipeline.ships(), 1f));
                    oldVsNewQuality.computeIfAbsent(quality, key -> new ArrayList<>()).add(power(oldFleet.ships(), pipeline.ships(), 1f));
                    NpcPaperFleets.PipelineFleet refitOnly = fleets.pipeline(factionId, seed, NpcPaperFleets.Build.of(quality).refitOnly());
                    refitOnlyQuality.computeIfAbsent(quality, key -> new ArrayList<>()).add(power(refitOnly.ships(), pipeline.ships(), 1f));
                    if (quality == NpcBuildQuality.FACTION) {
                        factionFleet = pipeline;
                        largePowers.add(power(vanilla, pipeline.ships(), LARGE_FLEET_MULT));
                        battleLines.append(breakdown(factionId, seed, vanilla, pipeline.ships()));
                        senseLines.append(shipSense(factionId, seed, oldFleet.ships(), pipeline.ships(), oldSense, newSense, fleets));
                        PaperBattleResult duel = PaperBattle.fight(pipeline.ships(),
                                PaperFleets.scaledTo(oldFleet.ships(), PaperFleets.deploymentPoints(pipeline.ships())));
                        newSense.addBattle(duel.first());
                        oldSense.addBattle(duel.second());
                    }
                }
                ships += factionFleet.fitsByShip().size();
                auditRepairs += factionFleet.auditRepairs();
                splashRolls += factionFleet.splashRolls();
                splashedShips += factionFleet.splashedShips();
                for (NpcPaperFleets.Part part : NpcPaperFleets.Part.SWITCHED_ONE_AT_A_TIME) {
                    NpcPaperFleets.PipelineFleet pipeline = fleets.pipeline(factionId, seed, factionBuild.without(part));
                    partPowers.computeIfAbsent(part, key -> new ArrayList<>()).add(power(vanilla, pipeline.ships(), 1f));
                    shipsChangedWithout.merge(part, factionFleet.shipsFittedDifferentlyFrom(pipeline), Integer::sum);
                }
                for (int nodeCount : NODE_COUNTS) {
                    NpcPaperFleets.PipelineFleet pipeline = fleets.pipeline(factionId, seed, factionBuild.withNodes(nodeCount));
                    nodePowers.computeIfAbsent(nodeCount, key -> new ArrayList<>()).add(power(vanilla, pipeline.ships(), 1f));
                    NpcPaperFleets.OldFleet oldNodesFleet = fleets.oldBaseline(factionId, seed, nodeCount);
                    matching = matching.plus(oldNodesFleet);
                    oldVsNewNodes.computeIfAbsent(nodeCount, key -> new ArrayList<>()).add(power(oldNodesFleet.ships(), pipeline.ships(), 1f));
                    NpcPaperFleets.PipelineFleet refitOnly = fleets.pipeline(factionId, seed, factionBuild.withNodes(nodeCount).refitOnly());
                    refitOnlyNodes.computeIfAbsent(nodeCount, key -> new ArrayList<>()).add(power(refitOnly.ships(), pipeline.ships(), 1f));
                }
            }
            if (qualityPowers.isEmpty()) {
                continue;
            }
            Map<NpcPaperFleets.Part, Float> withoutPart = new EnumMap<>(NpcPaperFleets.Part.class);
            partPowers.forEach((part, powers) -> withoutPart.put(part, geometricMean(powers)));
            powersByFaction.put(factionId, new FactionPowers(meansByQuality(qualityPowers), withoutPart, geometricMean(largePowers),
                    meansByNodeCount(nodePowers)));
            activityByFaction.put(factionId, new PartActivity(ships, auditRepairs, splashRolls, splashedShips, shipsChangedWithout));
            oldVsNewByFaction.put(factionId, new Comparison(meansByQuality(oldVsNewQuality), meansByNodeCount(oldVsNewNodes)));
            refitOnlyByFaction.put(factionId, new Comparison(meansByQuality(refitOnlyQuality), meansByNodeCount(refitOnlyNodes)));
            oldSenseByFaction.put(factionId, oldSense);
            newSenseByFaction.put(factionId, newSense);
        }
        String text = text(powersByFaction, activityByFaction, fleetLines, battleLines, fleets)
                + oldBaselineText(oldVsNewByFaction, refitOnlyByFaction, matching)
                + senseText(oldSenseByFaction, newSenseByFaction, senseLines)
                + coverage(PaperEffectCoverage.probe());
        return new Result(text, powersByFaction, activityByFaction, oldVsNewByFaction, refitOnlyByFaction, matching);
    }

    private static Map<NpcBuildQuality, Float> meansByQuality(Map<NpcBuildQuality, List<Float>> powersByQuality) {
        Map<NpcBuildQuality, Float> means = new EnumMap<>(NpcBuildQuality.class);
        powersByQuality.forEach((quality, powers) -> means.put(quality, geometricMean(powers)));
        return means;
    }

    private static Map<Integer, Float> meansByNodeCount(Map<Integer, List<Float>> powersByNodeCount) {
        Map<Integer, Float> means = new LinkedHashMap<>();
        powersByNodeCount.forEach((nodeCount, powers) -> means.put(nodeCount, geometricMean(powers)));
        return means;
    }

    static float power(List<PaperShip> scaledSide, List<PaperShip> fixedSide, float fleetMult) {
        List<PaperShip> fixed = PaperFleets.scaledTo(fixedSide, PaperFleets.deploymentPoints(fixedSide) * fleetMult);
        return PaperPowerSearch.breakEven(scaledSide, fixed, PaperTactics.DEFAULT).pointRatio();
    }

    private static String shipSense(String factionId, long seed, List<PaperShip> oldShips, List<PaperShip> newShips, NpcRefitSense.Tally oldSense,
                                    NpcRefitSense.Tally newSense, NpcPaperFleets fleets) {
        StringBuilder lines = new StringBuilder();
        for (int index = 0; index < Math.max(oldShips.size(), newShips.size()); index++) {
            PaperShip oldShip = index < oldShips.size() ? oldShips.get(index) : null;
            PaperShip newShip = index < newShips.size() ? newShips.get(index) : null;
            NpcRefitSense.ShipSense oldShipSense = oldShip == null ? null : NpcRefitSense.of(oldShip, fleets.weaponFocus(factionId, oldShip.hullId()));
            NpcRefitSense.ShipSense newShipSense = newShip == null ? null : NpcRefitSense.of(newShip, fleets.weaponFocus(factionId, newShip.hullId()));
            if (oldShipSense != null) {
                oldSense.add(oldShipSense);
            }
            if (newShipSense != null) {
                newSense.add(newShipSense);
            }
            String name = newShip == null ? oldShip.name() : oldShip == null || oldShip.name().equals(newShip.name()) ? newShip.name()
                    : oldShip.name() + " / " + newShip.name();
            lines.append(String.format(Locale.ROOT, "%-14s %d  %-34s %13s %11s %11s %11s %11s%n", factionId, seed, name,
                    percentPair(oldShipSense == null ? Float.NaN : oldShipSense.sustainedShare(), newShipSense == null ? Float.NaN : newShipSense.sustainedShare()),
                    ratioPair(oldShipSense == null ? Float.NaN : oldShipSense.fluxPerDissipation(),
                            newShipSense == null ? Float.NaN : newShipSense.fluxPerDissipation()),
                    percentPair(oldShipSense == null ? Float.NaN : oldShipSense.focusShare(), newShipSense == null ? Float.NaN : newShipSense.focusShare()),
                    percentPair(oldShipSense == null ? Float.NaN : oldShipSense.bandShare(), newShipSense == null ? Float.NaN : newShipSense.bandShare()),
                    percentPair(oldShipSense == null ? Float.NaN : oldShipSense.pointDefenseShare(),
                            newShipSense == null ? Float.NaN : newShipSense.pointDefenseShare())));
        }
        return lines.toString();
    }

    private static String percentPair(float oldValue, float newValue) {
        return percent(oldValue) + "->" + percent(newValue);
    }

    private static String percent(float value) {
        return Float.isNaN(value) ? "-" : String.format(Locale.ROOT, "%.0f%%", value * 100f);
    }

    private static String ratioPair(float oldValue, float newValue) {
        return ratio(oldValue) + "->" + ratio(newValue);
    }

    private static String ratio(float value) {
        return Float.isNaN(value) ? "-" : String.format(Locale.ROOT, "%.2f", value);
    }

    private static String oldBaselineText(Map<String, Comparison> oldVsNewByFaction, Map<String, Comparison> refitOnlyByFaction, Matching matching) {
        StringBuilder text = new StringBuilder();
        text.append("\nOld vs new: the DP multiple of the old fleet (vanilla autofit plus the old tree generator, exported from ed21d70dd into "
                + "npc/old_baseline) needed to break even against the new pipeline fleet; above 1.00 the new pipeline is stronger. The old fleets "
                + "have no build quality, so every quality column fights the same old fleet; node columns pit both at that node count.\n");
        text.append(comparisonTable(oldVsNewByFaction));
        text.append("\nRefit only: the DP multiple of the pipeline with vanilla autofit in place of our weapon step (no focus lean, planFit, "
                + "splashes, flux balance or audit; same tree, grants and officer fit) needed to break even against the full pipeline; above 1.00 "
                + "our refits beat vanilla's fits under the same tree.\n");
        text.append(comparisonTable(refitOnlyByFaction));
        text.append(String.format(Locale.ROOT, "%nOld baseline matching: %d fleets, %d ships; ships whose stock variant differs from the new fleet at the "
                        + "same key %d, fits that changed on reload %d, officers whose skills differ %d.%n", matching.fleets(), matching.ships(),
                matching.keyMismatches(), matching.fitMismatches(), matching.skillMismatches()));
        return text.toString();
    }

    private static String comparisonTable(Map<String, Comparison> comparisonByFaction) {
        StringBuilder text = new StringBuilder(String.format(Locale.ROOT, "%-14s %6s %8s %6s", "faction", "LOW", "FACTION", "ELITE"));
        for (int nodeCount : NODE_COUNTS) {
            text.append(String.format(Locale.ROOT, " %9s", nodeCount + " nodes"));
        }
        text.append('\n');
        comparisonByFaction.forEach((factionId, comparison) -> {
            text.append(String.format(Locale.ROOT, "%-14s %6.2f %8.2f %6.2f", factionId, comparison.byQuality().get(NpcBuildQuality.LOW),
                    comparison.byQuality().get(NpcBuildQuality.FACTION), comparison.byQuality().get(NpcBuildQuality.ELITE)));
            for (int nodeCount : NODE_COUNTS) {
                text.append(String.format(Locale.ROOT, " %9.2f", comparison.byNodeCount().get(nodeCount)));
            }
            text.append('\n');
        });
        return text.toString();
    }

    private static String senseText(Map<String, NpcRefitSense.Tally> oldSenseByFaction, Map<String, NpcRefitSense.Tally> newSenseByFaction,
                                    StringBuilder senseLines) {
        StringBuilder text = new StringBuilder();
        text.append("\nRefit sense, old fit -> new FACTION fit, mean per ship. sustained: share of gun DPS the ship keeps firing on its dissipation. "
                + "flux/diss: gun flux per second over dissipation. focus: share of anti-ship DPS from weapons its faction and ship system focus "
                + "favour (ships with such a focus only). band: share of anti-ship gun DPS within ").append(Math.round(NpcRefitSense.BAND_TOLERANCE * 100f))
                .append("% of its DPS-weighted median range. PD ships: ships with any point defense weapon.\n");
        text.append(String.format(Locale.ROOT, "%-14s %13s %11s %18s %11s %11s%n", "faction", "sustained", "flux/diss", "focus (ships)", "band",
                "PD ships"));
        oldSenseByFaction.forEach((factionId, oldSense) -> {
            NpcRefitSense.Tally newSense = newSenseByFaction.get(factionId);
            text.append(String.format(Locale.ROOT, "%-14s %13s %11s %18s %11s %11s%n", factionId,
                    percentPair(oldSense.sustainedShare(), newSense.sustainedShare()), ratioPair(oldSense.fluxPerDissipation(), newSense.fluxPerDissipation()),
                    percentPair(oldSense.focusShare(), newSense.focusShare()) + " (" + newSense.focusedShips() + ")",
                    percentPair(oldSense.bandShare(), newSense.bandShare()), percentPair(oldSense.pointDefenseShipShare(), newSense.pointDefenseShipShare())));
        });
        text.append("\nDamage, old -> new: anti-ship DPS by damage type, and where each side's damage landed when the new FACTION fleet fought the "
                + "old fleet at equal DP.\n");
        text.append(String.format(Locale.ROOT, "%-14s", "faction"));
        for (PaperDamageType type : PaperDamageType.values()) {
            text.append(String.format(Locale.ROOT, " %11s", type.name().toLowerCase(Locale.ROOT)));
        }
        for (PaperSideTally.Layer layer : PaperSideTally.Layer.values()) {
            text.append(String.format(Locale.ROOT, " %11s", layer.name().toLowerCase(Locale.ROOT)));
        }
        text.append('\n');
        oldSenseByFaction.forEach((factionId, oldSense) -> {
            NpcRefitSense.Tally newSense = newSenseByFaction.get(factionId);
            text.append(String.format(Locale.ROOT, "%-14s", factionId));
            for (PaperDamageType type : PaperDamageType.values()) {
                text.append(String.format(Locale.ROOT, " %11s", percentPair(oldSense.dpsShare(type), newSense.dpsShare(type))));
            }
            for (PaperSideTally.Layer layer : PaperSideTally.Layer.values()) {
                text.append(String.format(Locale.ROOT, " %11s", percentPair(oldSense.battleShare(layer), newSense.battleShare(layer))));
            }
            text.append('\n');
        });
        text.append("\nRefit sense per ship, old fit -> new FACTION fit:\n");
        text.append(String.format(Locale.ROOT, "%-14s %s  %-34s %13s %11s %11s %11s %11s%n", "faction", "s", "ship", "sustained", "flux/diss", "focus",
                "band", "PD dps"));
        return text.append(senseLines).toString();
    }

    private static String breakdown(String factionId, long seed, List<PaperShip> vanilla, List<PaperShip> pipeline) {
        List<PaperShip> evenVanilla = PaperFleets.scaledTo(vanilla, PaperFleets.deploymentPoints(pipeline));
        PaperBattleResult result = PaperBattle.fight(pipeline, evenVanilla);
        return String.format(Locale.ROOT, "%-14s seed %d  score %.2f  exchange %s  time %4.0fs%s%n%s%s", factionId, seed, result.firstScore(),
                exchange(result), result.seconds(), result.timedOut() ? " (time limit)" : "", sideLine("pipeline", result.first()),
                sideLine("vanilla", result.second()));
    }

    private static String exchange(PaperBattleResult result) {
        float ratio = result.firstExchangeRatio();
        return Float.isInfinite(ratio) ? "inf" : String.format(Locale.ROOT, "%.2f", ratio);
    }

    private static String sideLine(String label, PaperSideTally tally) {
        float total = Math.max(1f, tally.totalDamage());
        StringBuilder types = new StringBuilder();
        for (PaperDamageType type : PaperDamageType.values()) {
            if (tally.damage(type) > 0f) {
                types.append(String.format(Locale.ROOT, " %s %.0f%%", type.name().toLowerCase(Locale.ROOT), tally.damage(type) / total * 100f));
            }
        }
        return String.format(Locale.ROOT, "    %-9s lost %5.1f/%5.1f DP  shield %3.0f%% armour %3.0f%% hull %3.0f%%  |%s  | overloads %d, PD kills %d, "
                        + "flux>90%% %.0fs, range edge %.0fs%n", label, tally.lostPoints(), tally.deployedPoints(),
                tally.damage(PaperSideTally.Layer.SHIELD) / total * 100f, tally.damage(PaperSideTally.Layer.ARMOUR) / total * 100f,
                tally.damage(PaperSideTally.Layer.HULL) / total * 100f, types, tally.overloads(), tally.pointDefenseKills(), tally.highFluxSeconds(),
                tally.rangeEdgeSeconds());
    }

    private static String text(Map<String, FactionPowers> powersByFaction, Map<String, PartActivity> activityByFaction, StringBuilder fleetLines,
                               StringBuilder battleLines, NpcPaperFleets fleets) {
        StringBuilder text = new StringBuilder();
        text.append("NPC paper combat: fleet power is the DP multiple of the same hulls fitted by vanilla autofit needed to break even against the "
                + "pipeline fleet (1.00 = as strong as vanilla). Geometric mean over seeds ").append(Arrays.toString(SEEDS))
                .append(". Officer skills, tree, grants, hull mods and flux settling reach the ships through their stats.\n\n");
        text.append(String.format(Locale.ROOT, "%-14s %6s %8s %6s %7s", "faction", "LOW", "FACTION", "ELITE", "x" + LARGE_FLEET_MULT));
        for (NpcPaperFleets.Part part : NpcPaperFleets.Part.SWITCHED_ONE_AT_A_TIME) {
            text.append(String.format(Locale.ROOT, " %16s", "no " + part.name().toLowerCase(Locale.ROOT)));
        }
        for (int nodeCount : NODE_COUNTS) {
            text.append(String.format(Locale.ROOT, " %9s", nodeCount + " nodes"));
        }
        text.append('\n');
        powersByFaction.forEach((factionId, powers) -> {
            text.append(String.format(Locale.ROOT, "%-14s %6.2f %8.2f %6.2f %7.2f", factionId, powers.byQuality().get(NpcBuildQuality.LOW),
                    powers.byQuality().get(NpcBuildQuality.FACTION), powers.byQuality().get(NpcBuildQuality.ELITE), powers.largeFleet()));
            for (NpcPaperFleets.Part part : NpcPaperFleets.Part.SWITCHED_ONE_AT_A_TIME) {
                text.append(String.format(Locale.ROOT, " %16.2f", powers.withoutPart().get(part)));
            }
            for (int nodeCount : NODE_COUNTS) {
                text.append(String.format(Locale.ROOT, " %9.2f", powers.byNodeCount().get(nodeCount)));
            }
            text.append('\n');
        });
        text.append("\nPart activity in the FACTION fleets, summed over seeds: audit repairs kept, ships whose splash roll succeeded, ships carrying a "
                + "weapon from outside their faction's palette, and ships whose fit (weapons, hull mods, wings, vents, capacitors) changes when each "
                + "part is off:\n");
        text.append(String.format(Locale.ROOT, "%-14s %6s %14s %13s %15s", "faction", "ships", "audit repairs", "splash rolls", "splashed ships"));
        for (NpcPaperFleets.Part part : NpcPaperFleets.Part.SWITCHED_ONE_AT_A_TIME) {
            text.append(String.format(Locale.ROOT, " %16s", "no " + part.name().toLowerCase(Locale.ROOT)));
        }
        text.append('\n');
        activityByFaction.forEach((factionId, activity) -> {
            text.append(String.format(Locale.ROOT, "%-14s %6d %14d %13d %15d", factionId, activity.ships(), activity.auditRepairs(), activity.splashRolls(),
                    activity.splashedShips()));
            for (NpcPaperFleets.Part part : NpcPaperFleets.Part.SWITCHED_ONE_AT_A_TIME) {
                text.append(String.format(Locale.ROOT, " %16d", activity.shipsChangedWithout().getOrDefault(part, 0)));
            }
            text.append('\n');
        });
        text.append("\nFleets (stock variants the autofit starts from, flagship first):\n").append(fleetLines);
        text.append("\nPipeline FACTION fleet against its vanilla twin at equal DP:\n").append(battleLines);
        text.append("\nEffects that failed to apply and are left out (pipeline and old baseline fleets): ").append(fleets.failedEffects().isEmpty() ? "none" : "").append('\n');
        fleets.failedEffects().forEach(failed -> text.append("    ").append(failed).append('\n'));
        return text.toString();
    }

    private static String coverage(Map<PaperEffectCoverage.Reach, Set<String>> effectsByReach) {
        StringBuilder text = new StringBuilder("\nTree effects by how the model sees them (probed by applying each to blank stats):\n");
        text.append(String.format(Locale.ROOT, "    modelled through stats: %d effects\n", effectsByReach.get(PaperEffectCoverage.Reach.MODELLED).size()));
        text.append("    left out, change only stats the model doesn't read:\n").append(wrapped(effectsByReach.get(PaperEffectCoverage.Reach.STAT_NOT_MODELLED)));
        text.append("    left out, change no stat (listeners, combat scripts, situational, campaign):\n")
                .append(wrapped(effectsByReach.get(PaperEffectCoverage.Reach.NO_STAT)));
        return text.toString();
    }

    private static String wrapped(Set<String> names) {
        StringBuilder text = new StringBuilder();
        StringBuilder line = new StringBuilder("       ");
        for (String name : names) {
            if (line.length() + name.length() > WRAP_WIDTH) {
                text.append(line).append('\n');
                line = new StringBuilder("       ");
            }
            line.append(' ').append(name);
        }
        return text.append(line).append('\n').toString();
    }

    static float geometricMean(List<Float> values) {
        if (values.isEmpty()) {
            return 0f;
        }
        double logSum = 0d;
        for (float value : values) {
            logSum += Math.log(Math.max(1e-6f, value));
        }
        return (float) Math.exp(logSum / values.size());
    }
}
