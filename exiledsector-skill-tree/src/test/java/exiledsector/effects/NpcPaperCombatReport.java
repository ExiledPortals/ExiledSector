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
import exiledsector.skills.tags.ThemeTagsExtension;

import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.lang.management.ManagementFactory;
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

    public record Result(String text, Map<String, FactionPowers> powersByFaction, Map<String, PartActivity> activityByFaction) implements Serializable {

        public float meanPower(NpcBuildQuality quality) {
            List<Float> powers = powersByFaction.values().stream().map(factionPowers -> factionPowers.byQuality().get(quality)).toList();
            return geometricMean(powers);
        }
    }

    private NpcPaperCombatReport() {
    }

    public static void main(String[] args) throws Exception {
        new GameStaticsExtension().beforeAll(null);
        new EnglishCatalogueExtension().beforeAll(null);
        new DomainsExtension().beforeAll(null);
        new ThemeTagsExtension().beforeAll(null);
        Result result = run();
        try (ObjectOutputStream output = new ObjectOutputStream(Files.newOutputStream(Path.of(args[0])))) {
            output.writeObject(result);
        }
        System.exit(0);
    }

    public static Result runInOwnJvm(Path workFolder) throws Exception {
        Files.createDirectories(workFolder);
        Path resultFile = workFolder.resolve("npc_paper_combat_result.bin");
        Path logFile = workFolder.resolve("npc_paper_combat_jvm.log");
        Files.deleteIfExists(resultFile);
        List<String> command = new ArrayList<>();
        command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        command.addAll(ManagementFactory.getRuntimeMXBean().getInputArguments().stream().filter(argument -> !argument.startsWith("-agentlib")).toList());
        System.getProperties().stringPropertyNames().stream().filter(name -> name.startsWith(PROPERTY_PREFIX))
                .forEach(name -> command.add("-D" + name + "=" + System.getProperty(name)));
        command.addAll(List.of("-cp", System.getProperty("java.class.path"), NpcPaperCombatReport.class.getName(), resultFile.toString()));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(logFile.toFile()).start();
        int exitCode = process.waitFor();
        if (exitCode != 0 || !Files.isRegularFile(resultFile)) {
            throw new IllegalStateException("paper combat report JVM exited with " + exitCode + "; see " + logFile.toAbsolutePath());
        }
        try (ObjectInputStream input = new ObjectInputStream(Files.newInputStream(resultFile))) {
            return (Result) input.readObject();
        }
    }

    public static Result run() throws Exception {
        try (NpcPaperFleets fleets = NpcPaperFleets.open()) {
            return runWith(fleets);
        }
    }

    private static Result runWith(NpcPaperFleets fleets) {
        Map<String, FactionPowers> powersByFaction = new LinkedHashMap<>();
        Map<String, PartActivity> activityByFaction = new LinkedHashMap<>();
        StringBuilder fleetLines = new StringBuilder();
        StringBuilder battleLines = new StringBuilder();
        for (String factionId : NpcPaperFleets.FACTIONS) {
            Map<NpcBuildQuality, List<Float>> qualityPowers = new EnumMap<>(NpcBuildQuality.class);
            Map<NpcPaperFleets.Part, List<Float>> partPowers = new EnumMap<>(NpcPaperFleets.Part.class);
            List<Float> largePowers = new ArrayList<>();
            Map<Integer, List<Float>> nodePowers = new LinkedHashMap<>();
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
                NpcPaperFleets.Build factionBuild = NpcPaperFleets.Build.of(NpcBuildQuality.FACTION);
                NpcPaperFleets.PipelineFleet factionFleet = null;
                for (NpcBuildQuality quality : NpcBuildQuality.values()) {
                    NpcPaperFleets.PipelineFleet pipeline = fleets.pipeline(factionId, seed, NpcPaperFleets.Build.of(quality));
                    qualityPowers.computeIfAbsent(quality, key -> new ArrayList<>()).add(power(vanilla, pipeline.ships(), 1f));
                    if (quality == NpcBuildQuality.FACTION) {
                        factionFleet = pipeline;
                        largePowers.add(power(vanilla, pipeline.ships(), LARGE_FLEET_MULT));
                        battleLines.append(breakdown(factionId, seed, vanilla, pipeline.ships()));
                    }
                }
                ships += factionFleet.fitsByShip().size();
                auditRepairs += factionFleet.auditRepairs();
                splashRolls += factionFleet.splashRolls();
                splashedShips += factionFleet.splashedShips();
                for (NpcPaperFleets.Part part : NpcPaperFleets.Part.values()) {
                    NpcPaperFleets.PipelineFleet pipeline = fleets.pipeline(factionId, seed, factionBuild.without(part));
                    partPowers.computeIfAbsent(part, key -> new ArrayList<>()).add(power(vanilla, pipeline.ships(), 1f));
                    shipsChangedWithout.merge(part, factionFleet.shipsFittedDifferentlyFrom(pipeline), Integer::sum);
                }
                for (int nodeCount : NODE_COUNTS) {
                    NpcPaperFleets.PipelineFleet pipeline = fleets.pipeline(factionId, seed, factionBuild.withNodes(nodeCount));
                    nodePowers.computeIfAbsent(nodeCount, key -> new ArrayList<>()).add(power(vanilla, pipeline.ships(), 1f));
                }
            }
            if (qualityPowers.isEmpty()) {
                continue;
            }
            Map<NpcBuildQuality, Float> byQuality = new EnumMap<>(NpcBuildQuality.class);
            qualityPowers.forEach((quality, powers) -> byQuality.put(quality, geometricMean(powers)));
            Map<NpcPaperFleets.Part, Float> withoutPart = new EnumMap<>(NpcPaperFleets.Part.class);
            partPowers.forEach((part, powers) -> withoutPart.put(part, geometricMean(powers)));
            Map<Integer, Float> byNodeCount = new LinkedHashMap<>();
            nodePowers.forEach((nodeCount, powers) -> byNodeCount.put(nodeCount, geometricMean(powers)));
            powersByFaction.put(factionId, new FactionPowers(byQuality, withoutPart, geometricMean(largePowers), byNodeCount));
            activityByFaction.put(factionId, new PartActivity(ships, auditRepairs, splashRolls, splashedShips, shipsChangedWithout));
        }
        return new Result(text(powersByFaction, activityByFaction, fleetLines, battleLines, fleets) + coverage(PaperEffectCoverage.probe()),
                powersByFaction, activityByFaction);
    }

    private static float power(List<PaperShip> vanilla, List<PaperShip> pipeline, float fleetMult) {
        List<PaperShip> fixed = PaperFleets.scaledTo(pipeline, PaperFleets.deploymentPoints(pipeline) * fleetMult);
        return PaperPowerSearch.breakEven(vanilla, fixed, PaperTactics.DEFAULT).pointRatio();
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
        for (NpcPaperFleets.Part part : NpcPaperFleets.Part.values()) {
            text.append(String.format(Locale.ROOT, " %16s", "no " + part.name().toLowerCase(Locale.ROOT)));
        }
        for (int nodeCount : NODE_COUNTS) {
            text.append(String.format(Locale.ROOT, " %9s", nodeCount + " nodes"));
        }
        text.append('\n');
        powersByFaction.forEach((factionId, powers) -> {
            text.append(String.format(Locale.ROOT, "%-14s %6.2f %8.2f %6.2f %7.2f", factionId, powers.byQuality().get(NpcBuildQuality.LOW),
                    powers.byQuality().get(NpcBuildQuality.FACTION), powers.byQuality().get(NpcBuildQuality.ELITE), powers.largeFleet()));
            for (NpcPaperFleets.Part part : NpcPaperFleets.Part.values()) {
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
        for (NpcPaperFleets.Part part : NpcPaperFleets.Part.values()) {
            text.append(String.format(Locale.ROOT, " %16s", "no " + part.name().toLowerCase(Locale.ROOT)));
        }
        text.append('\n');
        activityByFaction.forEach((factionId, activity) -> {
            text.append(String.format(Locale.ROOT, "%-14s %6d %14d %13d %15d", factionId, activity.ships(), activity.auditRepairs(), activity.splashRolls(),
                    activity.splashedShips()));
            for (NpcPaperFleets.Part part : NpcPaperFleets.Part.values()) {
                text.append(String.format(Locale.ROOT, " %16d", activity.shipsChangedWithout().getOrDefault(part, 0)));
            }
            text.append('\n');
        });
        text.append("\nFleets (stock variants the autofit starts from, flagship first):\n").append(fleetLines);
        text.append("\nPipeline FACTION fleet against its vanilla twin at equal DP:\n").append(battleLines);
        text.append("\nEffects that failed to apply and are left out: ").append(fleets.failedEffects().isEmpty() ? "none" : "").append('\n');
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
