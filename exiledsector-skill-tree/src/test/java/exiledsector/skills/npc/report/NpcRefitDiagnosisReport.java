package exiledsector.skills.npc.report;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.testkit.paper.PaperShip;
import exiledsector.skills.npc.identity.NpcLayerBalance;
import exiledsector.skills.npc.identity.NpcSafetyOverrides;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.weapon.NpcArmamentRules;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

public final class NpcRefitDiagnosisReport {

    public static final List<Integer> LADDER_NODE_COUNTS = List.of(25, 40);
    public static final int SWEEP_NODE_COUNT = 25;
    public static final List<Float> FLUX_LIMITS = List.of(0.75f, 0.9f, 1f, 1.1f, 1.25f);
    private static final String SIDE_BY_SIDE_FACTION = Factions.DIKTAT;
    private static final Set<Long> SIDE_BY_SIDE_SEEDS = Set.of(1L, 2L);
    private static final int TOP_LOST_HULL_MODS = 4;

    enum Rung {
        WEAPON_STEP("a weapon step"),
        SPLASHES("b +splashes"),
        FLUX_BALANCE("c +flux bal"),
        FULL("d +audit");

        private final String label;

        Rung(String label) {
            this.label = label;
        }

        NpcPaperFleets.Build build(int nodeCount) {
            NpcPaperFleets.Build full = NpcPaperFleets.Build.of(NpcBuildQuality.FACTION).withNodes(nodeCount);
            return switch (this) {
                case WEAPON_STEP -> full.without(NpcPaperFleets.Part.SPLASHES).without(NpcPaperFleets.Part.FLUX_BALANCE)
                        .without(NpcPaperFleets.Part.AUDIT);
                case SPLASHES -> full.without(NpcPaperFleets.Part.FLUX_BALANCE).without(NpcPaperFleets.Part.AUDIT);
                case FLUX_BALANCE -> full.without(NpcPaperFleets.Part.AUDIT);
                case FULL -> full;
            };
        }
    }

    private enum Fitter {
        VANILLA("vanilla autofit"),
        WEAPON_STEP("ours (a)"),
        SPLASHES("ours (b)"),
        FLUX_BALANCE("ours (c)"),
        FULL("ours (d)");

        private final String label;

        Fitter(String label) {
            this.label = label;
        }
    }

    private static final class FitTally {

        private final List<Float> unspentOp = new ArrayList<>();
        private final List<Float> treeOp = new ArrayList<>();
        private final List<Float> overBudgetOp = new ArrayList<>();
        private final List<Float> ventsAndCapacitors = new ArrayList<>();
        private final List<Float> unspentAfterTree = new ArrayList<>();
        private final List<Float> dissipation = new ArrayList<>();
        private final List<Float> treeNodesDifferingFromVanilla = new ArrayList<>();
        private final List<Float> slotsEmptiedFromVanilla = new ArrayList<>();
        private final List<Float> sustainedDps = new ArrayList<>();
        private final List<Float> fluxPerDissipation = new ArrayList<>();
        private int safetyOverridesShips;
        private int shipsLosingHullMods;
        private final Map<String, Integer> lostHullMods = new TreeMap<>();
        private final Map<String, Integer> unmetRules = new TreeMap<>();
        private final List<Float> mountFocusShare = new ArrayList<>();
        private int ships;
        private int mixShips;
        private int splitLayerShips;

        void add(NpcPaperFleets.ShipOrdnance ordnance, PaperShip ship, NpcRefitSense.ShipSense sense, NpcPaperFleets.ShipOrdnance vanillaOrdnance,
                 String fit, String vanillaFit) {
            slotsEmptiedFromVanilla.add((float) (fittedSlots(vanillaFit) - fittedSlots(fit)));
            NpcHardRuleCheck hardRules = ordnance.hardRules();
            ships++;
            mixShips += hardRules.mixJob() ? 1 : 0;
            splitLayerShips += hardRules.splitLayer() ? 1 : 0;
            mountFocusShare.add(hardRules.mountFocusShare());
            hardRules.unmet().forEach(rule -> unmetRules.merge(rule, 1, Integer::sum));
            unspentOp.add(ordnance.unspent());
            treeOp.add((float) ordnance.treeOp());
            overBudgetOp.add(Math.max(0f, ordnance.treeOp() - ordnance.unspent()));
            ventsAndCapacitors.add((float) ordnance.ventsAndCapacitors());
            unspentAfterTree.add(Math.max(0f, ordnance.unspent() - ordnance.treeOp()));
            dissipation.add(ship.flux().dissipation());
            Set<String> onlyVanilla = new TreeSet<>(vanillaOrdnance.treeNodeIds());
            onlyVanilla.removeAll(ordnance.treeNodeIds());
            treeNodesDifferingFromVanilla.add((float) onlyVanilla.size());
            sustainedDps.add(sense.sustainedDps());
            if (!Float.isNaN(sense.fluxPerDissipation())) {
                fluxPerDissipation.add(sense.fluxPerDissipation());
            }
            if (ordnance.hullMods().contains(HullMods.SAFETYOVERRIDES)
                    || ordnance.treeNodeIds().stream().anyMatch(nodeId -> nodeId.startsWith(NpcSafetyOverrides.TYPE_ID))) {
                safetyOverridesShips++;
            }
            Set<String> lost = new TreeSet<>(vanillaOrdnance.hullMods());
            lost.removeAll(ordnance.hullMods());
            if (!lost.isEmpty()) {
                shipsLosingHullMods++;
                lost.forEach(hullModId -> lostHullMods.merge(hullModId, 1, Integer::sum));
            }
        }

        static long fittedSlots(String fit) {
            return fit.substring(0, fit.indexOf('|')).chars().filter(character -> character == '=').count();
        }

        String topLostHullMods() {
            return lostHullMods.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                    .limit(TOP_LOST_HULL_MODS).map(entry -> entry.getKey() + " " + entry.getValue()).collect(Collectors.joining(", "));
        }
    }

    private NpcRefitDiagnosisReport() {
    }

    public static void main(String[] args) throws Exception {
        NpcPaperCombatReport.setUpLikeATestRun();
        NpcPaperCombatReport.writeResult(run(), args[0]);
    }

    public static String run() throws Exception {
        try (NpcPaperFleets fleets = NpcPaperFleets.open()) {
            return runWith(fleets);
        }
    }

    private static String runWith(NpcPaperFleets fleets) {
        Map<String, Map<Integer, Map<Rung, List<Float>>>> ladderByFaction = new LinkedHashMap<>();
        Map<String, Map<Float, List<Float>>> sweepByFaction = new LinkedHashMap<>();
        Map<String, Map<Fitter, FitTally>> fitsByFaction = new LinkedHashMap<>();
        StringBuilder sideBySide = new StringBuilder();
        StringBuilder emptiedMounts = new StringBuilder();
        for (String factionId : NpcPaperFleets.FACTIONS) {
            Map<Integer, Map<Rung, List<Float>>> ladder = new LinkedHashMap<>();
            Map<Float, List<Float>> sweep = new LinkedHashMap<>();
            Map<Fitter, FitTally> fitTallies = new EnumMap<>(Fitter.class);
            for (Fitter fitter : Fitter.values()) {
                fitTallies.put(fitter, new FitTally());
            }
            for (long seed : NpcPaperCombatReport.SEEDS) {
                for (int nodeCount : LADDER_NODE_COUNTS) {
                    NpcPaperFleets.PipelineFleet vanilla = fleets.pipeline(factionId, seed,
                            NpcPaperFleets.Build.of(NpcBuildQuality.FACTION).withNodes(nodeCount).refitOnly());
                    if (vanilla.ships().isEmpty()) {
                        continue;
                    }
                    Map<Rung, NpcPaperFleets.PipelineFleet> rungFleets = new EnumMap<>(Rung.class);
                    for (Rung rung : Rung.values()) {
                        NpcPaperFleets.PipelineFleet rungFleet = fleets.pipeline(factionId, seed, rung.build(nodeCount));
                        rungFleets.put(rung, rungFleet);
                        ladder.computeIfAbsent(nodeCount, key -> new EnumMap<>(Rung.class)).computeIfAbsent(rung, key -> new ArrayList<>())
                                .add(NpcPaperCombatReport.power(vanilla.ships(), rungFleet.ships(), 1f));
                    }
                    if (nodeCount != SWEEP_NODE_COUNT) {
                        continue;
                    }
                    Map<Fitter, NpcPaperFleets.PipelineFleet> fitterFleets = new EnumMap<>(Fitter.class);
                    fitterFleets.put(Fitter.VANILLA, vanilla);
                    fitterFleets.put(Fitter.WEAPON_STEP, rungFleets.get(Rung.WEAPON_STEP));
                    fitterFleets.put(Fitter.SPLASHES, rungFleets.get(Rung.SPLASHES));
                    fitterFleets.put(Fitter.FLUX_BALANCE, rungFleets.get(Rung.FLUX_BALANCE));
                    fitterFleets.put(Fitter.FULL, rungFleets.get(Rung.FULL));
                    tally(factionId, fitterFleets, fitTallies, fleets);
                    emptiedMounts.append(emptiedMounts(factionId, seed, fitterFleets));
                    if (factionId.equals(SIDE_BY_SIDE_FACTION) && SIDE_BY_SIDE_SEEDS.contains(seed)) {
                        sideBySide.append(sideBySide(factionId, seed, fitterFleets, fleets));
                    }
                    for (float fluxLimit : FLUX_LIMITS) {
                        NpcPaperFleets.PipelineFleet swept = fleets.pipeline(factionId, seed, Rung.FULL.build(nodeCount).withFluxLimit(fluxLimit));
                        sweep.computeIfAbsent(fluxLimit, key -> new ArrayList<>()).add(NpcPaperCombatReport.power(vanilla.ships(), swept.ships(), 1f));
                    }
                }
            }
            ladderByFaction.put(factionId, ladder);
            sweepByFaction.put(factionId, sweep);
            fitsByFaction.put(factionId, fitTallies);
        }
        return text(ladderByFaction, sweepByFaction, fitsByFaction, sideBySide, emptiedMounts);
    }

    private static void tally(String factionId, Map<Fitter, NpcPaperFleets.PipelineFleet> fitterFleets, Map<Fitter, FitTally> fitTallies,
                              NpcPaperFleets fleets) {
        NpcPaperFleets.PipelineFleet vanilla = fitterFleets.get(Fitter.VANILLA);
        fitterFleets.forEach((fitter, fleet) -> {
            for (PaperShip ship : fleet.ships()) {
                NpcPaperFleets.ShipOrdnance vanillaOrdnance = vanilla.ordnanceByShip().get(ship.name());
                fitTallies.get(fitter).add(fleet.ordnanceByShip().get(ship.name()), ship,
                        NpcRefitSense.of(ship, fleets.weaponFocus(factionId, ship.hullId())), vanillaOrdnance, fleet.fitsByShip().get(ship.name()),
                        vanilla.fitsByShip().get(ship.name()));
            }
        });
    }

    private static String emptiedMounts(String factionId, long seed, Map<Fitter, NpcPaperFleets.PipelineFleet> fitterFleets) {
        StringBuilder lines = new StringBuilder();
        NpcPaperFleets.PipelineFleet beforeBalance = fitterFleets.get(Fitter.SPLASHES);
        for (PaperShip ship : beforeBalance.ships()) {
            String fitBefore = beforeBalance.fitsByShip().get(ship.name());
            for (Fitter fitter : List.of(Fitter.FLUX_BALANCE, Fitter.FULL)) {
                NpcPaperFleets.PipelineFleet fleet = fitterFleets.get(fitter);
                String fit = fleet.fitsByShip().get(ship.name());
                if (fit != null && FitTally.fittedSlots(fit) < FitTally.fittedSlots(fitBefore)) {
                    NpcPaperFleets.ShipOrdnance ordnance = fleet.ordnanceByShip().get(ship.name());
                    lines.append(String.format(Locale.ROOT, "%s seed %d  %s  %s  OP %.0f/%.0f  tree OP %d%n        before: %s%n        after:  %s%n", factionId,
                            seed, ship.name(), fitter.label, ordnance.spent(), ordnance.total(), ordnance.treeOp(), fitBefore, fit));
                }
            }
        }
        return lines.toString();
    }

    private static String sideBySide(String factionId, long seed, Map<Fitter, NpcPaperFleets.PipelineFleet> fitterFleets, NpcPaperFleets fleets) {
        StringBuilder lines = new StringBuilder();
        NpcPaperFleets.PipelineFleet vanilla = fitterFleets.get(Fitter.VANILLA);
        for (PaperShip vanillaShip : vanilla.ships()) {
            lines.append(String.format(Locale.ROOT, "%s seed %d  %s%n", factionId, seed, vanillaShip.name()));
            Set<String> vanillaNodes = vanilla.ordnanceByShip().get(vanillaShip.name()).treeNodeIds();
            fitterFleets.forEach((fitter, fleet) -> {
                PaperShip ship = fleet.ships().stream().filter(candidate -> candidate.name().equals(vanillaShip.name())).findFirst().orElseThrow();
                NpcPaperFleets.ShipOrdnance ordnance = fleet.ordnanceByShip().get(ship.name());
                NpcRefitSense.ShipSense sense = NpcRefitSense.of(ship, fleets.weaponFocus(factionId, ship.hullId()));
                lines.append(String.format(Locale.ROOT, "    %-15s OP %3.0f/%3.0f  tree OP %3d  sustained DPS %5.0f  flux/diss %s  sustained %s  "
                                + "dissipation %4.0f  capacity %5.0f%n", fitter.label, ordnance.spent(), ordnance.total(), ordnance.treeOp(), sense.sustainedDps(),
                        ratio(sense.fluxPerDissipation()), percent(sense.sustainedShare()), ship.flux().dissipation(), ship.flux().capacity()));
                lines.append("        ").append(fleet.fitsByShip().get(ship.name())).append('\n');
                if (fitter != Fitter.VANILLA) {
                    Set<String> onlyVanilla = new TreeSet<>(vanillaNodes);
                    onlyVanilla.removeAll(ordnance.treeNodeIds());
                    Set<String> onlyOurs = new TreeSet<>(ordnance.treeNodeIds());
                    onlyOurs.removeAll(vanillaNodes);
                    lines.append("        tree nodes only under vanilla's fit: ").append(onlyVanilla).append("; only under ours: ").append(onlyOurs).append('\n');
                }
            });
        }
        return lines.toString();
    }

    private static String text(Map<String, Map<Integer, Map<Rung, List<Float>>>> ladderByFaction, Map<String, Map<Float, List<Float>>> sweepByFaction,
                               Map<String, Map<Fitter, FitTally>> fitsByFaction, StringBuilder sideBySide, StringBuilder emptiedMounts) {
        StringBuilder text = new StringBuilder();
        text.append("NPC refit diagnosis at FACTION quality: each power is the DP multiple of the same fleet fitted by vanilla autofit under the new "
                + "tree, grants and officer fit needed to break even against the rung's fleet (above 1.00 the rung beats vanilla autofit). Geometric "
                + "mean over seeds ").append(Arrays.toString(NpcPaperCombatReport.SEEDS)).append(".\n");
        text.append("Rungs: (a) our weapon step only, no splashes, flux balance or audit; (b) a + splashes; (c) b + flux balance; (d) c + audit, the "
                + "full pipeline.\n\n");
        text.append(String.format(Locale.ROOT, "%-16s", "faction"));
        for (int nodeCount : LADDER_NODE_COUNTS) {
            for (Rung rung : Rung.values()) {
                text.append(String.format(Locale.ROOT, " %15s", nodeCount + "n " + rung.label));
            }
        }
        text.append('\n');
        ladderByFaction.forEach((factionId, ladder) -> {
            text.append(String.format(Locale.ROOT, "%-16s", factionId));
            for (int nodeCount : LADDER_NODE_COUNTS) {
                for (Rung rung : Rung.values()) {
                    text.append(String.format(Locale.ROOT, " %15.2f", NpcPaperCombatReport.geometricMean(ladder.get(nodeCount).get(rung))));
                }
            }
            text.append('\n');
        });
        text.append("\nFlux balance target sweep at ").append(SWEEP_NODE_COUNT).append(" nodes, rung (d): every balancing ship's band limit (weapon flux "
                + "per second over dissipation) set to the column's value instead of its own (1.2 steady, 1.5 close range or Safety Overrides, 1.0 "
                + "phase or battlecarrier). Same power as the ladder.\n");
        text.append(String.format(Locale.ROOT, "%-16s %8s", "faction", "own"));
        FLUX_LIMITS.forEach(limit -> text.append(String.format(Locale.ROOT, " %8s", String.format(Locale.ROOT, "%.2f", limit))));
        text.append('\n');
        sweepByFaction.forEach((factionId, sweep) -> {
            text.append(String.format(Locale.ROOT, "%-16s %8.2f", factionId,
                    NpcPaperCombatReport.geometricMean(ladderByFaction.get(factionId).get(SWEEP_NODE_COUNT).get(Rung.FULL))));
            FLUX_LIMITS.forEach(limit -> text.append(String.format(Locale.ROOT, " %8.2f", NpcPaperCombatReport.geometricMean(sweep.get(limit)))));
            text.append('\n');
        });
        text.append("\nFits at ").append(SWEEP_NODE_COUNT).append(" nodes, mean per ship: OP left unspent (hull OP less the fit's OP cost), the "
                + "tree's OP cost (paid nodes times the hull size's node cost), OP over budget once the tree is paid, OP on vents and capacitors, OP left once the tree is paid, dissipation, sustained "
                + "anti-ship DPS (guns throttled to dissipation, missiles by ammo regeneration), gun flux over dissipation, tree nodes the vanilla "
                + "fit's tree has that this fit's tree lacks, weapon slots the vanilla fit fills that this fit leaves empty, ships with Safety Overrides (the hull mod or the tree's Safety Overrides node, which replaces it), and ships missing a hull mod the vanilla fit has.\n");
        text.append(String.format(Locale.ROOT, "%-16s %-15s %8s %8s %8s %6s %6s %6s %9s %9s %9s %6s %4s %5s  %s%n", "faction", "fit", "unspent", "tree OP",
                "over", "v+c", "left", "diss", "sust DPS", "flux/diss", "node diff", "empty", "SO", "lost", "lost hull mods"));
        fitsByFaction.forEach((factionId, tallies) -> tallies.forEach((fitter, tally) -> text.append(String.format(Locale.ROOT,
                "%-16s %-15s %8.1f %8.1f %8.1f %6.1f %6.1f %6.0f %9.0f %9.2f %9.1f %6.2f %4d %5d  %s%n", factionId, fitter.label, mean(tally.unspentOp),
                mean(tally.treeOp), mean(tally.overBudgetOp), mean(tally.ventsAndCapacitors), mean(tally.unspentAfterTree), mean(tally.dissipation), mean(tally.sustainedDps), mean(tally.fluxPerDissipation),
                mean(tally.treeNodesDifferingFromVanilla), mean(tally.slotsEmptiedFromVanilla), tally.safetyOverridesShips, tally.shipsLosingHullMods, tally.topLostHullMods()))));
        text.append("\nHard rules at ").append(SWEEP_NODE_COUNT).append(" nodes: ships breaking each rule on their final fit and tree. range spread: "
                + "anti-ship guns more than ").append((int) NpcArmamentRules.RANGE_SPREAD).append(" range apart; damage mix: a line, anchor or strike ship "
                + "missing shield pressure or armour cracking (mix ships: how many need it); main family: focus family below ")
                .append(percent(NpcArmamentRules.MAIN_FAMILY_MOUNT_SHARE)).append(" of anti-ship mount weight; tree focus: fewer focus nodes than the "
                + "focus share of the tree; shield layer and hardened shields: shielded ships leaning shield (more shield than armour nodes, or split) "
                + "below the layer share or without Hardened Shields. focus mounts: mean focus share of anti-ship mount weight.\n");
        List<String> ruleNames = List.of("range spread", "damage mix", "main family", NpcHardRuleCheck.TREE_FOCUS, NpcHardRuleCheck.SHIELD_LAYER,
                NpcHardRuleCheck.HARDENED_SHIELDS);
        text.append(String.format(Locale.ROOT, "%-16s %-15s %5s %5s %5s %12s %10s %11s %10s %12s %16s %12s%n", "faction", "fit", "ships", "mix",
                "split", "range spread", "damage mix", "main family", "tree focus", "shield layer", "hardened shields", "focus mounts"));
        fitsByFaction.forEach((factionId, tallies) -> List.of(Fitter.VANILLA, Fitter.FULL).forEach(fitter -> {
            FitTally tally = tallies.get(fitter);
            text.append(String.format(Locale.ROOT, "%-16s %-15s %5d %5d %5d", factionId, fitter.label, tally.ships, tally.mixShips, tally.splitLayerShips));
            ruleNames.forEach(rule -> text.append(String.format(Locale.ROOT, " %" + Math.max(10, rule.length()) + "d", tally.unmetRules.getOrDefault(rule, 0))));
            text.append(String.format(Locale.ROOT, " %12s%n", percent(mean(tally.mountFocusShare))));
        }));
        text.append(String.format(Locale.ROOT, "%nSplit-layer hulls (armour score at least %.2f of their size's median, shield score from %.2f to %.2f), "
                        + "with armour and shield scores:%n", NpcLayerBalance.STRONG_ARMOUR_SCORE, NpcLayerBalance.MINIMUM_SHIELD_SCORE,
                NpcLayerBalance.AVERAGE_SHIELD_SCORE)).append(splitLayerHulls());
        text.append("\n").append(SIDE_BY_SIDE_FACTION).append(" ships side by side at ").append(SWEEP_NODE_COUNT)
                .append(" nodes (fit: slot=weapon | hull mods | wings | vents and capacitors):\n");
        text.append(sideBySide);
        text.append("\nShips at ").append(SWEEP_NODE_COUNT).append(" nodes whose flux balance (c) or audit (d) leaves fewer mounts filled than "
                + "their fit before the balance (b):\n");
        return text.append(emptiedMounts.isEmpty() ? "none\n" : emptiedMounts).toString();
    }

    private static String splitLayerHulls() {
        List<ShipHullSpecAPI> hulls = new ArrayList<>(Global.getSettings().getAllShipHullSpecs());
        hulls.sort(Comparator.comparing((ShipHullSpecAPI hull) -> hull.getHullSize()).thenComparing(ShipHullSpecAPI::getHullId));
        StringBuilder lines = new StringBuilder();
        for (ShipHullSpecAPI hull : hulls) {
            if (NpcLayerBalance.balanced(hull)) {
                lines.append(String.format(Locale.ROOT, "    %-14s %-24s armour %.2f  shield %.2f%n", hull.getHullSize(), hull.getHullId(),
                        NpcLayerBalance.armourScore(hull), NpcLayerBalance.shieldScore(hull)));
            }
        }
        return lines.isEmpty() ? "    none\n" : lines.toString();
    }

    private static float mean(List<Float> values) {
        double sum = 0d;
        for (float value : values) {
            sum += value;
        }
        return values.isEmpty() ? Float.NaN : (float) (sum / values.size());
    }

    private static String percent(float value) {
        return Float.isNaN(value) ? "-" : String.format(Locale.ROOT, "%.0f%%", value * 100f);
    }

    private static String ratio(float value) {
        return Float.isNaN(value) ? "-" : String.format(Locale.ROOT, "%.2f", value);
    }
}
