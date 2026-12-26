package exiledsector.skills.npc.report;

import exiledsector.testkit.paper.PaperWeapon;
import exiledsector.skills.SkillTier;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

final class NpcPlanReport {

    static final Set<String> HOLDER_ROLE_IDS = Set.of("support", "bastion");
    static final long SHOWCASE_SEED = 1L;
    static final List<Showcase> SHOWCASES = List.of(new Showcase("diktat_gaze_battery", "sindrian_diktat"),
            new Showcase("league_coalition_carriers", "persean"), new Showcase("luddic_faithful_bulwark", "luddic_church"));
    private static final int SMALL_NODES_LISTED = 6;
    private static final String NONE = "-";

    record Showcase(String elitePlanId, String factionId) {
    }

    record ThemeAsk(Set<NpcWeaponFamily> families, Set<String> holderRoleIds) {

        static ThemeAsk of(NpcElitePlan theme) {
            Set<String> keys = new TreeSet<>();
            theme.weaponBias().forEach((key, weight) -> {
                if (weight > 0f) {
                    keys.add(key);
                }
            });
            theme.treeFocus().forEach((key, weight) -> {
                if (weight > 0f) {
                    keys.add(key);
                }
            });
            Set<NpcWeaponFamily> families = NpcWeaponFamily.servedBy(keys);
            Set<String> holderRoleIds = new TreeSet<>();
            theme.roleWeights().forEach((roleId, weight) -> {
                if (weight <= 0f) {
                    return;
                }
                NpcRole role = NpcRoles.byId(roleId);
                for (NpcWeaponFamily family : NpcWeaponFamily.values()) {
                    if (role != null && role.ledBy(family.tag())) {
                        families.add(family);
                    }
                }
                if (HOLDER_ROLE_IDS.contains(roleId)) {
                    holderRoleIds.add(roleId);
                }
            });
            return new ThemeAsk(families, holderRoleIds);
        }

        String describe() {
            return "theme groups: " + (families.isEmpty() ? "none" : families.stream().map(NpcPlanReport::label).collect(Collectors.joining(", ")))
                    + "; line-holder roles: " + (holderRoleIds.isEmpty() ? "none" : String.join(", ", holderRoleIds));
        }
    }

    record FleetCohesion(float concentration, NpcWeaponFamily concentratedFamily, float fleetBoost, float realised, float realisedWithHolders) {

        static FleetCohesion of(NpcPaperFleets.PipelineFleet fleet, ThemeAsk ask) {
            List<NpcPlanFacts> ships = fleet.ordnanceByShip().values().stream().map(NpcPaperFleets.ShipOrdnance::plan).toList();
            return of(ships, ask);
        }

        static FleetCohesion of(List<NpcPlanFacts> ships, ThemeAsk ask) {
            float fleetDp = 0f;
            Map<NpcWeaponFamily, Float> dpByDominant = new EnumMap<>(NpcWeaponFamily.class);
            Set<NpcWeaponFamily> auraFamilies = EnumSet.noneOf(NpcWeaponFamily.class);
            ships.forEach(ship -> auraFamilies.addAll(ship.auraFamilies()));
            float offence = 0f;
            float boosted = 0f;
            float realisedDp = 0f;
            float realisedWithHoldersDp = 0f;
            for (NpcPlanFacts ship : ships) {
                fleetDp += ship.deploymentPoints();
                NpcWeaponFamily dominant = ship.plan().dominant();
                if (dominant != null) {
                    dpByDominant.merge(dominant, ship.deploymentPoints(), Float::sum);
                }
                Set<NpcWeaponFamily> boostedFamilies = EnumSet.noneOf(NpcWeaponFamily.class);
                boostedFamilies.addAll(auraFamilies);
                boostedFamilies.addAll(ship.doctrineFamilies());
                for (Map.Entry<NpcWeaponFamily, Float> familyOffence : ship.plan().offenceByFamily().entrySet()) {
                    offence += familyOffence.getValue();
                    boosted += boostedFamilies.contains(familyOffence.getKey()) ? familyOffence.getValue() : 0f;
                }
                if (ask != null) {
                    boolean onTheme = dominant != null && ask.families().contains(dominant);
                    realisedDp += onTheme ? ship.deploymentPoints() : 0f;
                    realisedWithHoldersDp += onTheme || (ship.roleId() != null && ask.holderRoleIds().contains(ship.roleId())) ? ship.deploymentPoints() : 0f;
                }
            }
            NpcWeaponFamily concentrated = dpByDominant.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
            float concentration = fleetDp <= 0f || concentrated == null ? Float.NaN : dpByDominant.get(concentrated) / fleetDp;
            return new FleetCohesion(concentration, concentrated, offence <= 0f ? Float.NaN : boosted / offence,
                    ask == null || fleetDp <= 0f ? Float.NaN : realisedDp / fleetDp, ask == null || fleetDp <= 0f ? Float.NaN : realisedWithHoldersDp / fleetDp);
        }
    }

    static final class Side {

        private final List<Float> dedication = new ArrayList<>();
        private final List<Float> withComplement = new ArrayList<>();
        private final List<Float> statAmplification = new ArrayList<>();
        private final List<Float> tagAmplification = new ArrayList<>();
        private final List<Float> statSpill = new ArrayList<>();
        private final List<Float> tagSpill = new ArrayList<>();
        private final List<Float> rangeCoherence = new ArrayList<>();
        private final List<Float> officerFit = new ArrayList<>();
        private final List<Float> concentration = new ArrayList<>();
        private final List<Float> fleetBoost = new ArrayList<>();
        private final List<Float> realised = new ArrayList<>();
        private final List<Float> realisedWithHolders = new ArrayList<>();
        private final Map<NpcWeaponFamily, Float> dpByDominant = new EnumMap<>(NpcWeaponFamily.class);
        private float fleetDp;
        private int ships;

        void add(NpcPaperFleets.PipelineFleet fleet, ThemeAsk ask) {
            for (NpcPaperFleets.ShipOrdnance ordnance : fleet.ordnanceByShip().values()) {
                NpcPlanFacts facts = ordnance.plan();
                ships++;
                addValue(dedication, facts.plan().dedication());
                addValue(withComplement, facts.plan().withComplement());
                addValue(statAmplification, facts.statAmplification());
                addValue(tagAmplification, facts.tagAmplification());
                addValue(statSpill, facts.statSpill());
                addValue(tagSpill, facts.tagSpill());
                addValue(rangeCoherence, facts.rangeCoherence());
                addValue(officerFit, facts.officerFit());
                fleetDp += facts.deploymentPoints();
                NpcWeaponFamily dominant = facts.plan().dominant();
                if (dominant != null) {
                    dpByDominant.merge(dominant, facts.deploymentPoints(), Float::sum);
                }
            }
            FleetCohesion cohesion = FleetCohesion.of(fleet, ask);
            addValue(concentration, cohesion.concentration());
            addValue(fleetBoost, cohesion.fleetBoost());
            addValue(realised, cohesion.realised());
            addValue(realisedWithHolders, cohesion.realisedWithHolders());
        }

        float dpShare(NpcWeaponFamily family) {
            return fleetDp <= 0f ? 0f : dpByDominant.getOrDefault(family, 0f) / fleetDp;
        }

        private static void addValue(List<Float> values, float value) {
            if (Float.isFinite(value)) {
                values.add(value);
            }
        }
    }

    static final class Pair {

        final Side ours = new Side();
        final Side twin = new Side();

        void add(NpcPaperFleets.PipelineFleet oursFleet, NpcPaperFleets.PipelineFleet twinFleet, ThemeAsk ask) {
            ours.add(oursFleet, ask);
            twin.add(twinFleet, ask);
        }
    }

    private NpcPlanReport() {
    }

    static String legend() {
        return "Build plans. offence weight: a weapon's nominal DPS, except limited-ammo weapons count their magazine's damage spread over "
                + Math.round(NpcOffence.MAGAZINE_SECONDS) + " seconds plus any reload rate, capped at their nominal DPS (fighters spread it over their"
                + " refit time); point defense weapons are left out, and a wing counts its fighters times their weapons. Groups: beam, non-beam energy,"
                + " ballistic, missile, strikecraft. dedic: the share of a ship's offence weight in its largest group. +compl: that plus its complement"
                + " (beam: missile and non-beam energy; non-beam energy: missile and beam; ballistic: missile; strikecraft: missile; missile: none)."
                + " amp stat: the offence-weighted mean gain of the ship's weapons and wings from its tree, grants and officer against the same ship bare,"
                + " a weapon's gain being its offence weight x range x damage per flux over bare, a wing's its fighters x fighter DPS / refit time over"
                + " bare. amp tags: the share of taken nodes (grants included, the root and affinity nodes left out) whose tags name a group holding at least "
                + percent(NpcShipPlan.BARELY_USED_SHARE) + " of the ship's offence. spill stat: the gains of a reference weapon per group (Heavy"
                + " Mauler, Heavy Blaster, Graviton Beam beyond the energy gain, Harpoon, Broadsword wing) are split into what all weapons share, what"
                + " both gun types share beyond that, and each group's own part; spill is the share of that gain in parts reaching only groups under "
                + percent(NpcShipPlan.BARELY_USED_SHARE) + " of the ship's offence."
                + " spill tags: the share of taken nodes naming a weapon group that name only such groups. range: the share of anti-ship gun DPS"
                + " within " + percent(NpcRefitSense.BAND_TOLERANCE) + " of the ship's DPS-median range, tree range bonuses applied. officer: of the"
                + " officer's weapon skills (the masteries, Gunnery Implants, Target Analysis; on strikecraft ships also Helmsmanship, Damage Control"
                + " and Combat Endurance), the share boosting a group the ship uses. concentr: the largest share of fleet DP whose ships share one"
                + " largest group. boost: the share of fleet offence in groups boosted by an aura node anywhere in the fleet or a doctrine node on the"
                + " same ship. realised: the share of fleet DP on ships whose largest group is one the theme names (weapon bias, tree focus, or a"
                + " role led by that group); +hold also counts ships whose own role is a support or bastion role the theme names. Per-ship columns"
                + " are means over ships, fleet columns means over fleets; each cell is ours/twin, the twin being the same hulls fitted by vanilla"
                + " autofit with our tree and officers grown on them.\n";
    }

    static String factionText(Map<String, Pair> byFaction, String seeds) {
        StringBuilder text = new StringBuilder("\nBuild plans of the FACTION default fleets (no theme), seeds " + seeds + ".\n");
        text.append(header(String.format(Locale.ROOT, "%-16s %5s", "faction", "ships"), false));
        byFaction.forEach((factionId, pair) -> text.append(String.format(Locale.ROOT, "%-16s %5d", factionId, pair.ours.ships))
                .append(cells(pair, false)).append('\n'));
        text.append("\nPlan mix of the FACTION default fleets: share of DP by each ship's largest group, ours/twin.\n");
        text.append(String.format(Locale.ROOT, "%-16s", "faction"));
        for (NpcWeaponFamily family : NpcWeaponFamily.values()) {
            text.append(String.format(Locale.ROOT, " %12s", label(family)));
        }
        text.append('\n');
        byFaction.forEach((factionId, pair) -> {
            text.append(String.format(Locale.ROOT, "%-16s", factionId));
            for (NpcWeaponFamily family : NpcWeaponFamily.values()) {
                text.append(String.format(Locale.ROOT, " %12s", pairCell(pair.ours.dpShare(family), pair.twin.dpShare(family))));
            }
            text.append('\n');
        });
        return text.toString();
    }

    static String themeText(Map<String, Map<String, Pair>> byFactionAndTheme, Map<String, ThemeAsk> asks, String seeds) {
        StringBuilder text = new StringBuilder("\nBuild plans of each theme forced on the faction's FACTION default fleets, seeds " + seeds + ".\n");
        text.append(header(String.format(Locale.ROOT, "%-16s %-26s %5s", "faction", "theme", "ships"), true));
        byFactionAndTheme.forEach((factionId, themes) -> themes.forEach((elitePlanId, pair) -> text.append(String.format(Locale.ROOT, "%-16s %-26s %5d",
                factionId, elitePlanId, pair.ours.ships)).append(cells(pair, true)).append('\n')));
        text.append("Theme asks:\n");
        asks.forEach((elitePlanId, ask) -> text.append(String.format(Locale.ROOT, "  %-26s %s%n", elitePlanId, ask.describe())));
        return text.toString();
    }

    private static String header(String lead, boolean themed) {
        StringBuilder header = new StringBuilder(lead);
        for (String column : columns(themed)) {
            header.append(String.format(Locale.ROOT, " %9s", column));
        }
        return header.append('\n').toString();
    }

    private static List<String> columns(boolean themed) {
        List<String> columns = new ArrayList<>(List.of("dedic", "+compl", "amp stat", "amp tags", "spill st", "spill tg", "range", "officer",
                "concentr", "boost"));
        if (themed) {
            columns.addAll(List.of("realised", "+hold"));
        }
        return columns;
    }

    private static String cells(Pair pair, boolean themed) {
        List<String> cells = new ArrayList<>(List.of(meanCell(pair.ours.dedication, pair.twin.dedication),
                meanCell(pair.ours.withComplement, pair.twin.withComplement), meanCell(pair.ours.statAmplification, pair.twin.statAmplification),
                meanCell(pair.ours.tagAmplification, pair.twin.tagAmplification), meanCell(pair.ours.statSpill, pair.twin.statSpill),
                meanCell(pair.ours.tagSpill, pair.twin.tagSpill), meanCell(pair.ours.rangeCoherence, pair.twin.rangeCoherence),
                meanCell(pair.ours.officerFit, pair.twin.officerFit), meanCell(pair.ours.concentration, pair.twin.concentration),
                meanCell(pair.ours.fleetBoost, pair.twin.fleetBoost)));
        if (themed) {
            cells.add(meanCell(pair.ours.realised, pair.twin.realised));
            cells.add(meanCell(pair.ours.realisedWithHolders, pair.twin.realisedWithHolders));
        }
        StringBuilder text = new StringBuilder();
        cells.forEach(cell -> text.append(String.format(Locale.ROOT, " %9s", cell)));
        return text.toString();
    }

    private static String meanCell(List<Float> ours, List<Float> twin) {
        return pairCell(ours.isEmpty() ? Float.NaN : NpcCohesionReport.mean(ours), twin.isEmpty() ? Float.NaN : NpcCohesionReport.mean(twin));
    }

    static String pairCell(float ours, float twin) {
        return whole(ours) + "/" + whole(twin);
    }

    private static String whole(float share) {
        return Float.isFinite(share) ? String.format(Locale.ROOT, "%.0f", 100f * share) : NONE;
    }

    static String showcaseText(Showcase showcase, NpcPaperFleets.PipelineFleet fleet, ThemeAsk ask) {
        FleetCohesion cohesion = FleetCohesion.of(fleet, ask);
        StringBuilder text = new StringBuilder(String.format(Locale.ROOT, "%n%s forced on %s, seed %d (%s)%n", showcase.elitePlanId(), showcase.factionId(),
                SHOWCASE_SEED, ask.describe()));
        text.append(String.format(Locale.ROOT, "  fleet: realised %s, +hold %s, concentration %s (%s), boost %s%n", percentOrNone(cohesion.realised()),
                percentOrNone(cohesion.realisedWithHolders()), percentOrNone(cohesion.concentration()),
                cohesion.concentratedFamily() == null ? NONE : label(cohesion.concentratedFamily()), percentOrNone(cohesion.fleetBoost())));
        text.append(String.format(Locale.ROOT, "  %-34s %4s %-12s %-13s %-30s %9s %13s %6s %7s%n", "ship", "dp", "job", "role", "plan (dedic, +compl)",
                "amp", "spill st/tg", "range", "officer"));
        fleet.ordnanceByShip().forEach((shipName, ordnance) -> text.append(shipText(shipName, ordnance.plan(), fleet.fitsByShip().get(shipName))));
        return text.toString();
    }

    private static String shipText(String shipName, NpcPlanFacts facts, String fit) {
        NpcShipPlan plan = facts.plan();
        String planCell = plan.dominant() == null ? "no offence" : label(plan.dominant()) + " " + percentOrNone(plan.dedication()) + ", "
                + percentOrNone(plan.withComplement());
        StringBuilder text = new StringBuilder(String.format(Locale.ROOT, "  %-34s %4.0f %-12s %-13s %-30s %9s %13s %6s %7s%n", shipName,
                facts.deploymentPoints(), orNone(facts.jobId()), orNone(facts.roleId()), planCell, signedPercentOrNone(facts.statAmplification()),
                percentOrNone(facts.statSpill()) + "/" + percentOrNone(facts.tagSpill()), percentOrNone(facts.rangeCoherence()),
                percentOrNone(facts.officerFit())));
        text.append("      weapons: ").append(weaponsText(facts.weapons())).append('\n');
        text.append("      wings:   ").append(facts.wingIds().isEmpty() ? NONE : counted(facts.wingIds())).append('\n');
        text.append("      fit:     ").append(fitText(fit)).append('\n');
        text.append("      offence: ").append(offenceText(plan)).append('\n');
        text.append("      nodes:   ").append(nodesText(facts.nodes())).append('\n');
        text.append("      officer: ").append(facts.officerSkills().isEmpty() ? "none" : facts.officerSkills().entrySet().stream()
                .map(skill -> skill.getKey() + (skill.getValue() >= 2f ? " (elite)" : "")).collect(Collectors.joining(", "))).append('\n');
        return text.toString();
    }

    static String fitText(String fit) {
        if (fit == null) {
            return NONE;
        }
        String[] parts = fit.split("\\|", -1);
        if (parts.length < 4) {
            return fit.trim();
        }
        return "hull mods: " + orNone(parts[1].trim()) + "; wings: " + orNone(parts[2].trim()) + "; vents/caps: " + parts[3].trim();
    }

    private static String weaponsText(List<PaperWeapon> weapons) {
        if (weapons.isEmpty()) {
            return NONE;
        }
        List<String> entries = new ArrayList<>();
        for (PaperWeapon weapon : weapons.stream().sorted(Comparator.comparing((PaperWeapon weapon) -> NpcOffence.counts(weapon) ? 0 : 1)
                .thenComparing(weapon -> NpcOffence.familyOf(weapon).ordinal()).thenComparing(PaperWeapon::id)).toList()) {
            entries.add(weapon.id() + " " + Math.round(weapon.range()) + (NpcOffence.counts(weapon) ? "" : " pd"));
        }
        return counted(entries);
    }

    private static String offenceText(NpcShipPlan plan) {
        if (plan.total() <= 0f) {
            return NONE;
        }
        return plan.offenceByFamily().entrySet().stream().sorted(Map.Entry.<NpcWeaponFamily, Float>comparingByValue().reversed())
                .map(entry -> label(entry.getKey()) + " " + percentOrNone(plan.share(entry.getKey()))).collect(Collectors.joining(", "))
                + String.format(Locale.ROOT, " of %.0f", plan.total());
    }

    static String nodesText(List<NpcPlanFacts.NodeLine> nodes) {
        if (nodes.isEmpty()) {
            return "no tree";
        }
        long charged = nodes.stream().filter(NpcPlanFacts.NodeLine::charged).count();
        List<String> keystones = nodes.stream().filter(node -> node.tier() == SkillTier.KEYSTONE).map(NpcPlanReport::nodeText).toList();
        List<String> notables = nodes.stream().filter(node -> node.tier() == SkillTier.NOTABLE).map(NpcPlanReport::nodeText).toList();
        Map<String, Integer> smallCounts = new TreeMap<>();
        nodes.stream().filter(node -> node.tier() != SkillTier.KEYSTONE && node.tier() != SkillTier.NOTABLE)
                .forEach(node -> smallCounts.merge(nodeText(node), 1, Integer::sum));
        String small = smallCounts.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(SMALL_NODES_LISTED).map(entry -> entry.getKey() + (entry.getValue() > 1 ? " x" + entry.getValue() : ""))
                .collect(Collectors.joining(", "));
        return charged + " charged, " + (nodes.size() - charged) + " free; keystones: " + (keystones.isEmpty() ? NONE : String.join(", ", keystones))
                + "; notables: " + (notables.isEmpty() ? NONE : String.join(", ", notables)) + "; most taken small: " + (small.isEmpty() ? NONE : small);
    }

    private static String nodeText(NpcPlanFacts.NodeLine node) {
        String families = node.families().isEmpty() ? "" : " [" + node.families().stream().map(NpcPlanReport::label).collect(Collectors.joining("/")) + "]";
        return node.typeId() + families + (node.charged() ? "" : " (free)");
    }

    private static String counted(Collection<String> entries) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        entries.forEach(entry -> counts.merge(entry, 1, Integer::sum));
        return counts.entrySet().stream().map(entry -> (entry.getValue() > 1 ? entry.getValue() + "x " : "") + entry.getKey())
                .collect(Collectors.joining(", "));
    }

    static String label(NpcWeaponFamily family) {
        return family == NpcWeaponFamily.NON_BEAM_ENERGY ? "energy" : family.tag();
    }

    private static String orNone(String value) {
        return value == null || value.isEmpty() ? NONE : value;
    }

    private static String percent(float share) {
        return NpcCohesionReport.percent(share);
    }

    private static String percentOrNone(float share) {
        return Float.isFinite(share) ? percent(share) : NONE;
    }

    private static String signedPercentOrNone(float share) {
        return Float.isFinite(share) ? String.format(Locale.ROOT, "%+.0f%%", 100f * share) : NONE;
    }
}
