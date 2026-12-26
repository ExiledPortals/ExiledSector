package exiledsector.skills.npc.report;

import exiledsector.skills.npc.modpool.GeneratedContent;
import exiledsector.skills.npc.modpool.ModArchetype;
import exiledsector.skills.npc.modpool.ModPool;
import exiledsector.skills.npc.modpool.ModProfiles;
import exiledsector.skills.npc.modpool.ModSetSampler;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

final class NpcModPoolReport {

    static final String SET_COUNTS_PROPERTY = "exiledsector.paperModSets";
    static final String SET_SEED_PROPERTY = "exiledsector.paperModSetSeed";
    static final int DEFAULT_SMALL_SETS = 3;
    static final int DEFAULT_LARGE_SETS = 3;
    static final float SCRIPT_LEANING_SHARE = 0.15f;
    static final float VANILLA_AUTOFIT_POWER = 1f;
    static final float MAX_RULE_BREAKING_SHIPS = 0.25f;
    static final String VANILLA_SET = "vanilla";
    static final String GENERATED_SET = "generated extremes";
    private static final String SEED_MARK = "_seed";

    record SetResult(String name, List<String> modIds, NpcCohesionReport.NoiseSamples samples, List<String> failures) {

        float power(NpcCohesionReport.Headline line) {
            List<Float> values = samples.headline(line);
            return values.isEmpty() ? Float.NaN : NpcPaperCombatReport.geometricMean(values);
        }

        float measure(String label) {
            List<Float> values = samples.measure(label);
            return values.isEmpty() ? 0f : NpcCohesionReport.mean(values);
        }

        int unmetRules() {
            return samples.armamentRulesUnmet();
        }

        boolean breaksRulesTooOften() {
            return unmetRules() > MAX_RULE_BREAKING_SHIPS * samples.ships;
        }

        boolean belowTarget() {
            for (NpcCohesionReport.Headline line : targetLines()) {
                if (!(power(line) >= line.target() * (1f - NpcCohesionReport.TARGET_BAND))) {
                    return true;
                }
            }
            return false;
        }

        boolean losesToVanillaAutofit() {
            return targetLines().stream().anyMatch(line -> !(power(line) >= VANILLA_AUTOFIT_POWER));
        }
    }

    private NpcModPoolReport() {
    }

    static List<NpcCohesionReport.Headline> targetLines() {
        List<NpcCohesionReport.Headline> lines = new ArrayList<>();
        for (NpcCohesionReport.Headline line : NpcCohesionReport.Headline.values()) {
            if (line.target() != null) {
                lines.add(line);
            }
        }
        return lines;
    }

    static List<ModSetSampler.ModSet> sampledSets(ModPool pool, List<ModProfiles.ModProfile> profiles) {
        String[] counts = System.getProperty(SET_COUNTS_PROPERTY, DEFAULT_SMALL_SETS + "," + DEFAULT_LARGE_SETS).split(",");
        return ModSetSampler.sample(pool, profiles, Long.getLong(SET_SEED_PROPERTY, 1L), Integer.parseInt(counts[0].trim()),
                Integer.parseInt(counts[1].trim()));
    }

    static List<SetResult> measure(List<ModSetSampler.ModSet> sets, long[] seeds, boolean headlineOnly) throws Exception {
        Map<String, List<String>> modIdsBySet = new LinkedHashMap<>();
        modIdsBySet.put(VANILLA_SET, List.of());
        sets.forEach(set -> modIdsBySet.put(set.name(), set.modIds()));
        modIdsBySet.put(GENERATED_SET, List.of(GeneratedContent.MOD_ID));
        List<NpcPaperJvms.Job> jobs = new ArrayList<>();
        for (Map.Entry<String, List<String>> set : modIdsBySet.entrySet()) {
            for (long seed : seeds) {
                Map<String, String> properties = new LinkedHashMap<>();
                properties.put(NpcCohesionReport.SEEDS_PROPERTY, Long.toString(seed));
                properties.put(NpcCohesionReport.HEADLINE_ONLY_PROPERTY, Boolean.toString(headlineOnly));
                if (set.getKey().equals(GENERATED_SET)) {
                    properties.put(GeneratedContent.SEED_PROPERTY, Long.toString(seed));
                } else if (!set.getValue().isEmpty()) {
                    properties.put(ModPool.MODS_PROPERTY, String.join(",", set.getValue()));
                }
                jobs.add(new NpcPaperJvms.Job(jobName(set.getKey(), seed), NpcCohesionReport.class, properties));
            }
        }
        Map<String, String> failuresByJob = new TreeMap<>();
        Map<String, NpcCohesionReport.NoiseSamples> samplesByJob = NpcPaperJvms.run(jobs, failuresByJob);
        List<SetResult> results = new ArrayList<>();
        for (Map.Entry<String, List<String>> set : modIdsBySet.entrySet()) {
            NpcCohesionReport.NoiseSamples samples = new NpcCohesionReport.NoiseSamples();
            List<String> failures = new ArrayList<>();
            for (long seed : seeds) {
                String jobName = jobName(set.getKey(), seed);
                if (samplesByJob.containsKey(jobName)) {
                    samples.add(samplesByJob.get(jobName));
                } else {
                    failures.add("seed " + seed + ": " + failuresByJob.get(jobName));
                }
            }
            results.add(new SetResult(set.getKey(), set.getValue(), samples, failures));
        }
        return results;
    }

    private static String jobName(String setName, long seed) {
        return "mod_pool_" + setName.replace(' ', '_') + SEED_MARK + seed;
    }

    static String text(ModPool pool, List<ModProfiles.ModProfile> profiles, List<ModSetSampler.ModSet> sets, List<SetResult> results, long[] seeds) {
        StringBuilder text = new StringBuilder("NPC mod pool report over seeds " + NpcCohesionReport.seedList(seeds) + ". Mod data is read from "
                + ModPool.MOD_FOLDERS + " as CSV and JSON only; no mod code runs, so a mod weapon's or hull mod's script does nothing on paper."
                + " Power is the fleet size vanilla autofit needs to match ours on the same content.\n\n");
        text.append(poolText(pool, profiles));
        text.append("\nMod sets (every archetype in each; dependencies pulled in)\n");
        for (ModSetSampler.ModSet set : sets) {
            text.append(String.format(Locale.ROOT, "  %-12s %s%n", set.name(), String.join(", ", set.modIds())));
        }
        text.append(String.format(Locale.ROOT, "  %-12s %s%n", GENERATED_SET, "generated weapons and hulls at the edges of the stat space, known to every"
                + " measured faction, a fresh draw per seed"));
        text.append(resultsText(results));
        return text.toString();
    }

    private static String poolText(ModPool pool, List<ModProfiles.ModProfile> profiles) {
        StringBuilder text = new StringBuilder("Pool: " + profiles.size() + " mods\n");
        text.append(String.format(Locale.ROOT, "  %-34s %8s %9s %6s %10s %9s %9s  %s%n", "mod", "weapons", "scripted", "hulls", "own system", "factions",
                "distance", "archetypes"));
        for (ModProfiles.ModProfile profile : profiles) {
            text.append(String.format(Locale.ROOT, "  %-34s %8d %9d %6d %10d %9d %9.2f  %s%n", profile.mod().id(), profile.weapons(),
                    profile.scriptedWeapons(), profile.hulls(), profile.hullsWithOwnSystem(), profile.ownFactionIds().size(),
                    profile.distanceFromVanilla(), String.join(", ", profile.archetypes().stream().map(ModArchetype::label).toList())));
        }
        text.append("\nArchetype counts:");
        for (ModArchetype archetype : ModArchetype.values()) {
            text.append(String.format(Locale.ROOT, " %s %d;", archetype.label(),
                    profiles.stream().filter(profile -> profile.archetypes().contains(archetype)).count()));
        }
        text.append("\n\nLeft out of the pool\n");
        pool.skipped().forEach(line -> text.append("  ").append(line).append('\n'));
        return text.toString();
    }

    static String resultsText(List<SetResult> results) {
        List<NpcCohesionReport.Headline> lines = targetLines();
        StringBuilder text = new StringBuilder("\nPower per set: geometric mean [90% bootstrap interval] over every measured faction and seed. distinct:"
                + " different weapons per fleet; kindred and splashes: share of fitted mounts holding a kindred weapon or another weapon the faction"
                + " doesn't know; mods: share of fitted mounts holding a mod weapon; scripted: share holding a mod weapon with an effect script; rules: hard armament rules"
                + " broken, out of all ships (tree floors are listed below and not counted here; a hull whose mounts or OP cannot meet a rule still"
                + " counts).\n");
        text.append(String.format(Locale.ROOT, "%-20s", "set"));
        lines.forEach(line -> text.append(String.format(Locale.ROOT, " %-28s", line.label() + " (" + line.target() + ")")));
        text.append(String.format(Locale.ROOT, " %8s %8s %9s %7s %9s %12s  %s%n", "distinct", "kindred", "splashes", "mods", "scripted", "rules",
                "flags"));
        List<SetResult> modSets = results.stream().filter(result -> !result.name().equals(VANILLA_SET) && !result.samples().headlineByFaction.isEmpty())
                .toList();
        for (SetResult result : results) {
            text.append(String.format(Locale.ROOT, "%-20s", result.name()));
            if (result.samples().headlineByFaction.isEmpty()) {
                text.append(" no result\n");
                continue;
            }
            for (NpcCohesionReport.Headline line : lines) {
                NpcCohesionReport.Spread spread = NpcCohesionReport.Spread.of(result.samples().headline(line));
                text.append(String.format(Locale.ROOT, " %-28s", String.format(Locale.ROOT, "%.2f [%.2f-%.2f]", spread.mean(), spread.low(), spread.high())));
            }
            List<String> flags = new ArrayList<>();
            if (result.losesToVanillaAutofit()) {
                flags.add("LOSES TO VANILLA AUTOFIT");
            } else if (result.belowTarget()) {
                flags.add("below target");
            }
            if (result.measure(NpcWeaponDiversity.SCRIPTED_MOD_SHARE) > SCRIPT_LEANING_SHARE) {
                flags.add("leans on scripted weapons");
            }
            if (result.breaksRulesTooOften()) {
                flags.add("hard rules broken on over " + NpcCohesionReport.percent(MAX_RULE_BREAKING_SHIPS) + " of ships");
            }
            if (!result.failures().isEmpty()) {
                flags.add(result.failures().size() + " seeds threw");
            }
            text.append(String.format(Locale.ROOT, " %8.1f %8s %9s %7s %9s %12s  %s%n", result.measure(NpcWeaponDiversity.DISTINCT_PER_FLEET),
                    NpcCohesionReport.percent(result.measure(NpcWeaponDiversity.KINDRED_SHARE)),
                    NpcCohesionReport.percent(result.measure(NpcWeaponDiversity.SPLASH_SHARE)),
                    NpcCohesionReport.percent(result.measure(NpcWeaponDiversity.MOD_SHARE)),
                    NpcCohesionReport.percent(result.measure(NpcWeaponDiversity.SCRIPTED_MOD_SHARE)),
                    result.unmetRules() + "/" + result.samples().ships, String.join(", ", flags)));
        }
        if (!modSets.isEmpty()) {
            text.append('\n');
            for (NpcCohesionReport.Headline line : lines) {
                SetResult worst = modSets.stream().min(Comparator.comparingDouble(result -> result.power(line))).orElseThrow();
                List<Float> powers = modSets.stream().map(result -> result.power(line)).toList();
                text.append(String.format(Locale.ROOT, "%s over %d sets: mean %.2f, worst %.2f in %s%n", line.label(), modSets.size(),
                        NpcPaperCombatReport.geometricMean(powers), worst.power(line), worst.name()));
            }
        }
        text.append("\nSets below target (under " + NpcCohesionReport.percent(1f - NpcCohesionReport.TARGET_BAND) + " of a target) and their mods\n");
        List<SetResult> below = modSets.stream().filter(SetResult::belowTarget).toList();
        if (below.isEmpty()) {
            text.append("  none\n");
        }
        for (SetResult result : below) {
            text.append(String.format(Locale.ROOT, "  %s: %s%n", result.name(), String.join(", ", result.modIds())));
            worstFactions(result).forEach(line -> text.append("    ").append(line).append('\n'));
        }
        text.append("\nHard rules and tree floors unmet per set, with the ships breaking an armament rule\n");
        for (SetResult result : results) {
            text.append(String.format(Locale.ROOT, "  %-20s %s%n", result.name(), result.samples().unmetRules.isEmpty() ? "none" : result.samples().unmetRules));
            result.samples().unmetRuleShips.forEach((rule, shipNames) -> {
                if (!NpcHardRuleCheck.TREE_FLOORS.contains(rule)) {
                    shipNames.forEach(shipName -> text.append("    ").append(rule).append(": ").append(shipName).append('\n'));
                }
            });
        }
        text.append("\nPower per faction and set (FACTION default / UNCAPPED 60 nodes)\n");
        for (SetResult result : results) {
            text.append("  ").append(result.name()).append('\n');
            result.samples().headlineByFaction.forEach((factionId, powers) -> {
                text.append(String.format(Locale.ROOT, "    %-28s", factionId));
                lines.forEach(line -> text.append(String.format(Locale.ROOT, " %6.2f", NpcPaperCombatReport.geometricMean(powers.get(line)))));
                text.append('\n');
            });
        }
        text.append("\nSeeds that threw\n");
        boolean anyFailure = false;
        for (SetResult result : results) {
            for (String failure : result.failures()) {
                anyFailure = true;
                text.append(String.format(Locale.ROOT, "  %s %s%n", result.name(), failure));
            }
        }
        text.append(anyFailure ? "" : "  none\n");
        text.append("\nMod data skipped while loading, per set\n");
        for (SetResult result : results) {
            TreeSet<String> skipped = result.samples().skippedContent;
            text.append(String.format(Locale.ROOT, "  %s: %d lines%n", result.name(), skipped.size()));
            skipped.forEach(line -> text.append("    ").append(line).append('\n'));
        }
        return text.toString();
    }

    private static List<String> worstFactions(SetResult result) {
        List<String> lines = new ArrayList<>();
        for (NpcCohesionReport.Headline line : targetLines()) {
            result.samples().headlineByFaction.entrySet().stream()
                    .filter(entry -> entry.getValue().containsKey(line))
                    .min(Comparator.comparingDouble(entry -> NpcPaperCombatReport.geometricMean(entry.getValue().get(line))))
                    .ifPresent(entry -> lines.add(String.format(Locale.ROOT, "%s lowest: %s %.2f", line.label(), entry.getKey(),
                            NpcPaperCombatReport.geometricMean(entry.getValue().get(line)))));
        }
        return lines;
    }
}
