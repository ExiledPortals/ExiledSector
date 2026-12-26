package exiledsector.skills.npc.report;

import exiledsector.testkit.paper.PaperFleets;
import exiledsector.testkit.paper.PaperShip;
import exiledsector.skills.npc.level.NpcBuildQuality;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class NpcPaperSeedSweep {

    static final String FACTIONS_PROPERTY = "exiledsector.paperSeedSweep";
    static final int SEED_COUNT = 20;
    private static final int REPORT_SEED_COUNT = NpcPaperCombatReport.SEEDS.length;

    private NpcPaperSeedSweep() {
    }

    public static void main(String[] args) throws Exception {
        NpcPaperCombatReport.setUpLikeATestRun();
        NpcPaperCombatReport.writeResult(run(sweptFactions()), args[0]);
    }

    static List<String> sweptFactions() {
        String factions = System.getProperty(FACTIONS_PROPERTY, "");
        return Arrays.stream(factions.split(",")).map(String::trim).filter(factionId -> !factionId.isEmpty()).toList();
    }

    static String run(List<String> factionIds) throws Exception {
        StringBuilder text = new StringBuilder("NPC paper combat seed sweep: per seed, the DP multiple of the vanilla autofit fleet needed to break even "
                + "against the pipeline fleet at each build quality, and of the refit-only FACTION fleet against the full FACTION fleet (above 1.00 our "
                + "refits win). Means are geometric, over every seed and over the main report's first " + REPORT_SEED_COUNT + ".\n");
        try (NpcPaperFleets fleets = NpcPaperFleets.open()) {
            for (String factionId : factionIds) {
                text.append(factionSweep(fleets, factionId));
            }
        }
        return text.toString();
    }

    private static String factionSweep(NpcPaperFleets fleets, String factionId) {
        StringBuilder lines = new StringBuilder(String.format(Locale.ROOT, "%n%-14s %4s %5s %6s %8s %6s %10s  %s%n", factionId, "seed", "DP", "LOW",
                "FACTION", "UNCAPPED", "refit only", "fleet"));
        Map<NpcBuildQuality, List<Float>> powersByQuality = new EnumMap<>(NpcBuildQuality.class);
        List<Float> refitOnlyPowers = new ArrayList<>();
        for (long seed = 1; seed <= SEED_COUNT; seed++) {
            List<PaperShip> vanilla = fleets.vanilla(factionId, seed);
            if (vanilla.isEmpty()) {
                continue;
            }
            Map<NpcBuildQuality, Float> seedPowers = new EnumMap<>(NpcBuildQuality.class);
            List<PaperShip> factionShips = null;
            for (NpcBuildQuality quality : NpcBuildQuality.values()) {
                List<PaperShip> pipeline = fleets.pipeline(factionId, seed, NpcPaperFleets.Build.of(quality)).ships();
                seedPowers.put(quality, NpcPaperCombatReport.power(vanilla, pipeline, 1f));
                powersByQuality.computeIfAbsent(quality, key -> new ArrayList<>()).add(seedPowers.get(quality));
                if (quality == NpcBuildQuality.FACTION) {
                    factionShips = pipeline;
                }
            }
            List<PaperShip> refitOnly = fleets.pipeline(factionId, seed, NpcPaperFleets.Build.of(NpcBuildQuality.FACTION).refitOnly()).ships();
            float refitOnlyPower = NpcPaperCombatReport.power(refitOnly, factionShips, 1f);
            refitOnlyPowers.add(refitOnlyPower);
            lines.append(String.format(Locale.ROOT, "%-14s %4d %5.0f %6.2f %8.2f %6.2f %10.2f  %s%n", "", seed, PaperFleets.deploymentPoints(vanilla),
                    seedPowers.get(NpcBuildQuality.LOW), seedPowers.get(NpcBuildQuality.FACTION), seedPowers.get(NpcBuildQuality.UNCAPPED), refitOnlyPower,
                    String.join(", ", vanilla.stream().map(PaperShip::name).toList())));
        }
        lines.append(meanLine("mean, all", powersByQuality, refitOnlyPowers, Integer.MAX_VALUE));
        lines.append(meanLine("mean, first " + REPORT_SEED_COUNT, powersByQuality, refitOnlyPowers, REPORT_SEED_COUNT));
        return lines.toString();
    }

    private static String meanLine(String label, Map<NpcBuildQuality, List<Float>> powersByQuality, List<Float> refitOnlyPowers, int seedLimit) {
        return String.format(Locale.ROOT, "%-25s %6.2f %8.2f %6.2f %10.2f%n", label, firstMean(powersByQuality.get(NpcBuildQuality.LOW), seedLimit),
                firstMean(powersByQuality.get(NpcBuildQuality.FACTION), seedLimit), firstMean(powersByQuality.get(NpcBuildQuality.UNCAPPED), seedLimit),
                firstMean(refitOnlyPowers, seedLimit));
    }

    private static float firstMean(List<Float> powers, int seedLimit) {
        if (powers == null) {
            return Float.NaN;
        }
        return NpcPaperCombatReport.geometricMean(powers.subList(0, Math.min(seedLimit, powers.size())));
    }
}
