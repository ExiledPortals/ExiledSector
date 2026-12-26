package exiledsector.skills.npc.report;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import exiledsector.testkit.paper.PaperShip;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.modpool.GameContent;
import exiledsector.skills.npc.ship.NpcFastHulls;
import exiledsector.skills.npc.ship.NpcFreedOp;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public final class NpcCohesionReport {

    static final float TARGET_BAND = 0.15f;
    static final int STEP_NODE_COUNT = 25;
    static final List<Float> PAID_OP_SHARES = List.of(0f, 0.3f, 0.6f, 0.9f);
    static final long[] THEME_SEEDS = {1L, 2L};
    private static final int WORST_SHIPS = 12;
    private static final int FASTEST_HULLS_LISTED = 6;
    static final float NOTABLE_SPEED_GAIN = 0.1f;
    static final float LARGE_SPEED_GAIN = 0.25f;
    static final String SEEDS_PROPERTY = "exiledsector.paperSeeds";
    static final String HEADLINE_ONLY_PROPERTY = "exiledsector.paperHeadlineOnly";
    static final String SECTIONS_PROPERTY = "exiledsector.cohesionSections";
    static final int COMPARED_SEED_COUNT = 5;
    private static final int BOOTSTRAP_DRAWS = 2000;
    private static final float INTERVAL_TAIL = 0.05f;
    private static final NpcPaperFleets.Build FACTION_DEFAULT = NpcPaperFleets.Build.of(NpcBuildQuality.FACTION);
    private static final NpcPaperFleets.Build STEP_BASE = FACTION_DEFAULT.withNodes(STEP_NODE_COUNT);
    private static final NpcPaperFleets.Build ELITE_STEP_BASE = NpcPaperFleets.Build.of(NpcBuildQuality.UNCAPPED).withNodes(STEP_NODE_COUNT);

    enum Section {
        HEADLINE, PLAN, SHOWCASE, COHESION, SPEED, THEMES, STEPS, OP_SHARE, NODE_COUNT, DIVIDEND, DIVERSITY;

        String id() {
            return name().toLowerCase(Locale.ROOT).replace('_', '-');
        }

        static Set<Section> requested() {
            String sectionText = System.getProperty(SECTIONS_PROPERTY);
            if (sectionText == null || sectionText.isBlank()) {
                return EnumSet.allOf(Section.class);
            }
            Set<Section> sections = EnumSet.noneOf(Section.class);
            for (String part : sectionText.split(",")) {
                String sectionId = part.trim();
                if (!sectionId.isEmpty()) {
                    sections.add(Arrays.stream(values()).filter(section -> section.id().equals(sectionId)).findFirst()
                            .orElseThrow(() -> new IllegalArgumentException("Unknown cohesion report section '" + sectionId + "', expected one of "
                                    + Arrays.stream(values()).map(Section::id).toList())));
                }
            }
            return sections;
        }
    }

    enum Headline {
        FACTION_DEFAULT_LEVELS("FACTION default", FACTION_DEFAULT, 1.3f),
        ELITE_60_NODES("UNCAPPED 60 nodes", NpcPaperFleets.Build.of(NpcBuildQuality.UNCAPPED).withNodes(60), 2f),
        LOW_DEFAULT_LEVELS("LOW default", NpcPaperFleets.Build.of(NpcBuildQuality.LOW), null),
        FACTION_40_NODES("FACTION 40 nodes", FACTION_DEFAULT.withNodes(40), null);

        private final String label;
        private final NpcPaperFleets.Build build;
        private final Float target;

        Headline(String label, NpcPaperFleets.Build build, Float target) {
            this.label = label;
            this.build = build;
            this.target = target;
        }

        String label() {
            return label;
        }

        Float target() {
            return target;
        }
    }

    record Step(String label, NpcPaperFleets.Build full, NpcPaperFleets.Build off) {
    }

    enum Transplant {
        OUR_WEAPONS_VANILLA_GROWN_TREE("our weapons, tree grown on vanilla's"),
        VANILLA_WEAPONS_OUR_TREE("vanilla weapons, our tree"),
        OUR_FIT_NO_TREE_VANILLA_HULL_MODS("our fit, no tree, vanilla hull mods");

        private final String label;

        Transplant(String label) {
            this.label = label;
        }
    }

    record WorstShip(String factionId, long seed, String shipName, int wasted, int charged, List<String> reasons) {
    }

    private static final class CohesionTally {

        private int ships;
        private int charged;
        private final Map<String, Integer> wasteByReason = new TreeMap<>();
        private final List<Float> pointDefenseShares = new ArrayList<>();
        private final List<Float> rangeSpreads = new ArrayList<>();
        private final List<Float> auraUse = new ArrayList<>();
        private int strikecraftNodes;
        private int strikecraftNodesWithBays;
        private final Map<String, Integer> jobs = new TreeMap<>();
        private int doctrineJobFleets;
        private int doctrineJobFleetsCovered;

        int wasted() {
            return wasteByReason.values().stream().mapToInt(Integer::intValue).sum();
        }

        void add(String factionId, long seed, NpcPaperFleets.PipelineFleet fleet, List<WorstShip> worstShips) {
            List<NpcCohesionFacts> fleetFacts = new ArrayList<>();
            for (PaperShip ship : fleet.ships()) {
                NpcPaperFleets.ShipOrdnance ordnance = fleet.ordnanceByShip().get(ship.name());
                NpcCohesionFacts facts = ordnance == null ? NpcCohesionFacts.NONE : ordnance.cohesion();
                fleetFacts.add(facts);
                ships++;
                charged += facts.chargedNodeTags().size();
                facts.wasteReasons().forEach(reason -> wasteByReason.merge(reason, 1, Integer::sum));
                if (!facts.wasteReasons().isEmpty()) {
                    worstShips.add(new WorstShip(factionId, seed, ship.name(), facts.wasteReasons().size(), facts.chargedNodeTags().size(),
                            facts.wasteReasons()));
                }
                for (Set<String> nodeTags : facts.chargedNodeTags()) {
                    if (NpcCohesionFacts.needsOf(nodeTags).containsKey(NpcCohesionFacts.STRIKECRAFT)) {
                        strikecraftNodes++;
                        strikecraftNodesWithBays += facts.loadout().contains(NpcCohesionFacts.STRIKECRAFT) ? 1 : 0;
                    }
                }
                jobs.merge(facts.jobId() == null ? "none" : facts.jobId(), 1, Integer::sum);
            }
            if (fleetFacts.isEmpty()) {
                return;
            }
            pointDefenseShares.add(fleetFacts.stream().filter(NpcCohesionFacts::pointDefense).count() / (float) fleetFacts.size());
            List<Float> anchors = fleetFacts.stream().map(NpcCohesionFacts::anchorRange).filter(range -> range > 0f).toList();
            if (!anchors.isEmpty()) {
                rangeSpreads.add(anchors.stream().max(Float::compare).orElse(0f) - anchors.stream().min(Float::compare).orElse(0f));
            }
            for (NpcCohesionFacts facts : fleetFacts) {
                for (Set<String> auraNeedKeys : facts.auraNeeds()) {
                    auraUse.add(auraUseShare(auraNeedKeys, fleetFacts));
                }
            }
            String doctrineJobId = fleet.doctrineJobId();
            if (doctrineJobId != null && !doctrineJobId.equals("line")) {
                doctrineJobFleets++;
                doctrineJobFleetsCovered += fleetFacts.stream().anyMatch(facts -> doctrineJobId.equals(facts.jobId())) ? 1 : 0;
            }
        }

        private static float auraUseShare(Set<String> auraNeedKeys, List<NpcCohesionFacts> fleetFacts) {
            if (auraNeedKeys.isEmpty()) {
                return 1f;
            }
            long using = fleetFacts.stream().filter(facts -> auraNeedKeys.stream().allMatch(key -> List.of(key.split("/")).stream()
                    .anyMatch(facts.loadout()::contains))).count();
            return using / (float) fleetFacts.size();
        }
    }

    private static final class ThemeTally {

        private final List<Float> ourWeaponLean = new ArrayList<>();
        private final List<Float> vanillaWeaponLean = new ArrayList<>();
        private final List<Float> ourNodeLean = new ArrayList<>();
        private final List<Float> ourAnchor = new ArrayList<>();
        private final List<Float> vanillaAnchor = new ArrayList<>();
        private int ships;

        void add(NpcElitePlan theme, NpcPaperFleets.PipelineFleet ours, NpcPaperFleets.PipelineFleet vanillaWeapons) {
            Set<String> weaponLean = positiveKeys(theme.weaponBias());
            Set<String> treeLean = positiveKeys(theme.treeFocus());
            for (NpcPaperFleets.ShipOrdnance ordnance : ours.ordnanceByShip().values()) {
                NpcCohesionFacts facts = ordnance.cohesion();
                ships++;
                ourWeaponLean.add(weaponLeanOf(facts, weaponLean));
                if (!facts.chargedNodeTags().isEmpty()) {
                    ourNodeLean.add(facts.chargedNodeTags().stream().filter(tags -> tags.stream().anyMatch(treeLean::contains)).count()
                            / (float) facts.chargedNodeTags().size());
                }
                if (facts.anchorRange() > 0f) {
                    ourAnchor.add(facts.anchorRange());
                }
            }
            for (NpcPaperFleets.ShipOrdnance ordnance : vanillaWeapons.ordnanceByShip().values()) {
                vanillaWeaponLean.add(weaponLeanOf(ordnance.cohesion(), weaponLean));
                if (ordnance.cohesion().anchorRange() > 0f) {
                    vanillaAnchor.add(ordnance.cohesion().anchorRange());
                }
            }
        }

        private static Set<String> positiveKeys(Map<String, Float> weights) {
            return weights.entrySet().stream().filter(entry -> entry.getValue() > 0f).map(Map.Entry::getKey).collect(Collectors.toSet());
        }

        private static float weaponLeanOf(NpcCohesionFacts facts, Set<String> lean) {
            float total = 0f;
            float leaning = 0f;
            for (NpcCohesionFacts.WeaponTags weapon : facts.weapons()) {
                total += weapon.mountWeight();
                if (weapon.tags().stream().anyMatch(lean::contains)) {
                    leaning += weapon.mountWeight();
                }
            }
            return total <= 0f ? 0f : leaning / total;
        }
    }

    static final class SpeedTally implements Serializable {

        private static final long serialVersionUID = 1L;
        final ArrayList<Float> baseSpeeds = new ArrayList<>();
        final ArrayList<Float> fittedSpeeds = new ArrayList<>();
        final ArrayList<Boolean> fastHulls = new ArrayList<>();
        final TreeMap<String, Integer> officerlessPersonalities = new TreeMap<>();

        void add(NpcPaperFleets.PipelineFleet fleet) {
            for (PaperShip ship : fleet.ships()) {
                NpcPaperFleets.SpeedFacts facts = fleet.speedByShip().get(ship.name());
                if (ship.fighter() || facts == null || facts.baseSpeed() <= 0f) {
                    continue;
                }
                baseSpeeds.add(facts.baseSpeed());
                fittedSpeeds.add(ship.mobility().speed());
                fastHulls.add(facts.fastHull());
                if (facts.officerlessPersonality() != null) {
                    officerlessPersonalities.merge(facts.officerlessPersonality(), 1, Integer::sum);
                }
            }
        }

        void add(SpeedTally other) {
            baseSpeeds.addAll(other.baseSpeeds);
            fittedSpeeds.addAll(other.fittedSpeeds);
            fastHulls.addAll(other.fastHulls);
            other.officerlessPersonalities.forEach((personality, count) -> officerlessPersonalities.merge(personality, count, Integer::sum));
        }

        String row(boolean fastOnly) {
            List<Float> bases = new ArrayList<>();
            List<Float> fitted = new ArrayList<>();
            List<Float> gains = new ArrayList<>();
            for (int index = 0; index < baseSpeeds.size(); index++) {
                if (!fastOnly || fastHulls.get(index)) {
                    bases.add(baseSpeeds.get(index));
                    fitted.add(fittedSpeeds.get(index));
                    gains.add(fittedSpeeds.get(index) / baseSpeeds.get(index) - 1f);
                }
            }
            if (bases.isEmpty()) {
                return String.format(Locale.ROOT, "%5d %6s %6s %6s %6s %6s", 0, "-", "-", "-", "-", "-");
            }
            return String.format(Locale.ROOT, "%5d %6.0f %6.0f %6s %6s %6s", bases.size(), mean(bases), mean(fitted), signedPercent(mean(gains)),
                    percent(shareOver(gains, NOTABLE_SPEED_GAIN)), percent(shareOver(gains, LARGE_SPEED_GAIN)));
        }

        String personalityMix() {
            int officerless = officerlessPersonalities.values().stream().mapToInt(Integer::intValue).sum();
            if (officerless == 0) {
                return "-";
            }
            return officerlessPersonalities.entrySet().stream().map(entry -> entry.getKey() + " " + percent(entry.getValue() / (float) officerless))
                    .collect(Collectors.joining(", "));
        }

        private static float shareOver(List<Float> gains, float threshold) {
            return gains.stream().filter(gain -> gain > threshold).count() / (float) gains.size();
        }
    }

    private NpcCohesionReport() {
    }

    public static void main(String[] args) throws Exception {
        NpcPaperCombatReport.setUpLikeATestRun();
        if (System.getProperty(SEEDS_PROPERTY) == null) {
            NpcPaperCombatReport.writeResult(run(), args[0]);
        } else {
            NpcPaperCombatReport.writeResult(noiseSamples(), args[0]);
        }
    }

    public static String run() throws Exception {
        try (NpcPaperFleets fleets = NpcPaperFleets.open()) {
            return runWith(fleets, null);
        }
    }

    static NoiseSamples noiseSamples() throws Exception {
        NoiseSamples samples = new NoiseSamples();
        try (NpcPaperFleets fleets = NpcPaperFleets.open()) {
            runWith(fleets, samples);
        }
        samples.skippedContent.addAll(GameContent.current().skipped());
        return samples;
    }

    static NoiseSamples noiseSamplesPerSeed(String baseName, long[] seeds, Map<String, String> properties) throws Exception {
        List<NpcPaperJvms.Job> jobs = new ArrayList<>();
        for (long seed : seeds) {
            Map<String, String> seedProperties = new LinkedHashMap<>(properties);
            seedProperties.put(SEEDS_PROPERTY, Long.toString(seed));
            jobs.add(new NpcPaperJvms.Job(baseName + "_seed" + seed, NpcCohesionReport.class, seedProperties));
        }
        NoiseSamples samples = new NoiseSamples();
        NpcPaperJvms.<NoiseSamples>run(jobs).values().forEach(samples::add);
        return samples;
    }

    static final class NoiseSamples implements Serializable {

        private static final long serialVersionUID = 1L;
        final LinkedHashMap<String, LinkedHashMap<Headline, ArrayList<Float>>> headlineByFaction = new LinkedHashMap<>();
        final LinkedHashMap<String, LinkedHashMap<String, ArrayList<Float>>> stepsByFaction = new LinkedHashMap<>();
        final LinkedHashMap<String, LinkedHashMap<String, ArrayList<Float>>> measuresByFaction = new LinkedHashMap<>();
        final LinkedHashMap<String, TreeSet<String>> weaponIdsByFaction = new LinkedHashMap<>();
        final TreeSet<String> skippedContent = new TreeSet<>();
        final TreeMap<String, Integer> unmetRules = new TreeMap<>();
        final TreeMap<String, TreeSet<String>> unmetRuleShips = new TreeMap<>();
        final TreeMap<String, TreeMap<String, Integer>> auditRepairsByFaction = new TreeMap<>();
        final LinkedHashMap<String, SpeedTally> speedByFaction = new LinkedHashMap<>();
        final LinkedHashMap<String, String> fastHullsBySize = new LinkedHashMap<>();
        int ships;

        void add(Map<String, ? extends Map<Headline, ? extends List<Float>>> headlines, Map<String, ? extends Map<String, ? extends List<Float>>> steps) {
            headlines.forEach((factionId, powers) -> powers.forEach((line, values) -> headlineByFaction
                    .computeIfAbsent(factionId, key -> new LinkedHashMap<>()).computeIfAbsent(line, key -> new ArrayList<>()).addAll(values)));
            steps.forEach((factionId, powers) -> powers.forEach((label, values) -> stepsByFaction
                    .computeIfAbsent(factionId, key -> new LinkedHashMap<>()).computeIfAbsent(label, key -> new ArrayList<>()).addAll(values)));
        }

        void add(NoiseSamples other) {
            add(other.headlineByFaction, other.stepsByFaction);
            other.measuresByFaction.forEach((factionId, measures) -> measures.forEach((label, values) -> measuresByFaction
                    .computeIfAbsent(factionId, key -> new LinkedHashMap<>()).computeIfAbsent(label, key -> new ArrayList<>()).addAll(values)));
            other.weaponIdsByFaction.forEach((factionId, weaponIds) -> weaponIdsByFaction.computeIfAbsent(factionId, key -> new TreeSet<>())
                    .addAll(weaponIds));
            skippedContent.addAll(other.skippedContent);
            other.unmetRules.forEach((rule, count) -> unmetRules.merge(rule, count, Integer::sum));
            other.unmetRuleShips.forEach((rule, shipNames) -> unmetRuleShips.computeIfAbsent(rule, key -> new TreeSet<>()).addAll(shipNames));
            other.auditRepairsByFaction.forEach((factionId, repairs) -> repairs.forEach((kind, count) -> auditRepairsByFaction
                    .computeIfAbsent(factionId, key -> new TreeMap<>()).merge(kind, count, Integer::sum)));
            other.speedByFaction.forEach((factionId, speed) -> speedByFaction.computeIfAbsent(factionId, key -> new SpeedTally()).add(speed));
            if (fastHullsBySize.isEmpty()) {
                fastHullsBySize.putAll(other.fastHullsBySize);
            }
            ships += other.ships;
        }

        void addFastHulls() {
            if (!fastHullsBySize.isEmpty()) {
                return;
            }
            List<ShipHullSpecAPI> loadedHulls = Global.getSettings().getAllShipHullSpecs();
            NpcFastHulls.thresholds().forEach((hullSize, threshold) -> {
                List<ShipHullSpecAPI> sized = loadedHulls.stream().filter(hull -> hull.getHullSize() == hullSize && !hull.isDHull()
                        && hull.getEngineSpec() != null).toList();
                List<ShipHullSpecAPI> fastest = sized.stream().filter(NpcFastHulls::fast)
                        .sorted(Comparator.comparingDouble((ShipHullSpecAPI hull) -> -NpcFastHulls.baseMaxSpeed(hull))).toList();
                fastHullsBySize.put(hullSize.name().toLowerCase(Locale.ROOT), String.format(Locale.ROOT, "from %.0f, %d of %d hulls; fastest: %s",
                        threshold, fastest.size(), sized.size(), fastest.stream().limit(FASTEST_HULLS_LISTED)
                                .map(hull -> hull.getHullId() + " " + Math.round(NpcFastHulls.baseMaxSpeed(hull))).collect(Collectors.joining(", "))));
            });
        }

        void addSpeed(String factionId, NpcPaperFleets.PipelineFleet fleet) {
            speedByFaction.computeIfAbsent(factionId, key -> new SpeedTally()).add(fleet);
        }

        void addAuditRepairs(String factionId, NpcPaperFleets.PipelineFleet fleet) {
            TreeMap<String, Integer> repairs = auditRepairsByFaction.computeIfAbsent(factionId, key -> new TreeMap<>());
            fleet.auditRepairKinds().forEach(kind -> repairs.merge(kind, 1, Integer::sum));
        }

        void addHardRules(String factionId, long seed, NpcPaperFleets.PipelineFleet fleet) {
            fleet.ordnanceByShip().forEach((shipName, ordnance) -> {
                ships++;
                for (String rule : ordnance.hardRules().unmet()) {
                    unmetRules.merge(rule, 1, Integer::sum);
                    unmetRuleShips.computeIfAbsent(rule, key -> new TreeSet<>()).add(factionId + " seed " + seed + " " + shipName + " "
                            + fleet.weaponIdsByShip().getOrDefault(shipName, List.of()));
                }
            });
        }

        int armamentRulesUnmet() {
            return unmetRules.entrySet().stream().filter(entry -> !NpcHardRuleCheck.TREE_FLOORS.contains(entry.getKey()))
                    .mapToInt(Map.Entry::getValue).sum();
        }

        void addDiversity(String factionId, NpcWeaponDiversity diversity) {
            diversity.measures().forEach((label, value) -> measuresByFaction.computeIfAbsent(factionId, key -> new LinkedHashMap<>())
                    .computeIfAbsent(label, key -> new ArrayList<>()).add(value));
            weaponIdsByFaction.computeIfAbsent(factionId, key -> new TreeSet<>()).addAll(diversity.distinctWeaponIds());
        }

        List<Float> headline(Headline line) {
            List<Float> values = new ArrayList<>();
            headlineByFaction.values().forEach(powers -> values.addAll(powers.getOrDefault(line, new ArrayList<>())));
            return values;
        }

        List<Float> measure(String label) {
            List<Float> values = new ArrayList<>();
            measuresByFaction.values().forEach(measures -> values.addAll(measures.getOrDefault(label, new ArrayList<>())));
            return values;
        }
    }

    static List<Step> steps() {
        List<Step> steps = new ArrayList<>();
        for (NpcPaperFleets.Switch rule : NpcPaperFleets.Switch.values()) {
            if (rule == NpcPaperFleets.Switch.ELITE_MODIFIERS) {
                steps.add(new Step("elite modifiers (UNCAPPED 25)", ELITE_STEP_BASE, ELITE_STEP_BASE.without(rule)));
            } else {
                steps.add(new Step(rule.name().toLowerCase(Locale.ROOT).replace('_', ' '), STEP_BASE, STEP_BASE.without(rule)));
            }
        }
        for (NpcPaperFleets.Part part : List.of(NpcPaperFleets.Part.OFFICER_REPICK, NpcPaperFleets.Part.FLUX_BALANCE, NpcPaperFleets.Part.AUDIT,
                NpcPaperFleets.Part.SPLASHES)) {
            steps.add(new Step(part.name().toLowerCase(Locale.ROOT).replace('_', ' '), STEP_BASE, STEP_BASE.without(part)));
        }
        return steps;
    }

    private static String runWith(NpcPaperFleets fleets, NoiseSamples samples) {
        List<Step> steps = steps();
        Map<String, Map<Headline, List<Float>>> headlineByFaction = new LinkedHashMap<>();
        Map<String, CohesionTally> cohesionByFaction = new LinkedHashMap<>();
        Map<String, Map<String, List<Float>>> stepsByFaction = new LinkedHashMap<>();
        Map<String, Map<Float, List<Float>>> opSharesByFaction = new LinkedHashMap<>();
        Map<String, Map<Integer, List<Float>>> nodeCountsByFaction = new LinkedHashMap<>();
        Map<String, Map<Transplant, List<Float>>> transplantsByFaction = new LinkedHashMap<>();
        Map<String, Map<String, ThemeTally>> themesByFaction = new LinkedHashMap<>();
        Map<String, NpcPlanReport.Pair> planByFaction = new LinkedHashMap<>();
        Map<String, Map<String, NpcPlanReport.Pair>> planByFactionAndTheme = new LinkedHashMap<>();
        Map<String, NpcPlanReport.ThemeAsk> themeAsks = new LinkedHashMap<>();
        List<WorstShip> worstShips = new ArrayList<>();
        long[] seeds = seeds();
        boolean noiseOnly = samples != null;
        boolean headlineOnly = noiseOnly && Boolean.getBoolean(HEADLINE_ONLY_PROPERTY);
        Set<Section> sections = Section.requested();
        boolean powersNeeded = sections.contains(Section.HEADLINE) || !noiseOnly && sections.contains(Section.DIVIDEND);
        boolean stepsNeeded = sections.contains(Section.STEPS) && !headlineOnly;
        NoiseSamples diversity = noiseOnly ? samples : new NoiseSamples();
        for (String factionId : fleets.factionIds()) {
            Map<Headline, List<Float>> headline = new LinkedHashMap<>();
            CohesionTally cohesion = new CohesionTally();
            Map<String, List<Float>> stepPowers = new LinkedHashMap<>();
            Map<Float, List<Float>> opSharePowers = new LinkedHashMap<>();
            Map<Integer, List<Float>> nodeCountPowers = new LinkedHashMap<>();
            Map<Transplant, List<Float>> transplantPowers = new LinkedHashMap<>();
            for (long seed : seeds) {
                List<PaperShip> vanilla = fleets.vanilla(factionId, seed);
                if (vanilla.isEmpty()) {
                    continue;
                }
                Map<NpcPaperFleets.Build, NpcPaperFleets.PipelineFleet> built = new LinkedHashMap<>();
                Map<NpcPaperFleets.Build, Float> powers = new LinkedHashMap<>();
                Function<NpcPaperFleets.Build, NpcPaperFleets.PipelineFleet> fleetFor = build -> built.computeIfAbsent(build,
                        key -> fleets.pipeline(factionId, seed, key));
                Function<NpcPaperFleets.Build, Float> powerOf = build -> powers.computeIfAbsent(build,
                        key -> NpcPaperCombatReport.power(vanilla, fleetFor.apply(key).ships(), 1f));
                for (Headline line : powersNeeded ? Headline.values() : new Headline[0]) {
                    if (!headlineOnly || line.target != null) {
                        headline.computeIfAbsent(line, key -> new ArrayList<>()).add(powerOf.apply(line.build));
                    }
                }
                if (sections.contains(Section.COHESION)) {
                    cohesion.add(factionId, seed, fleetFor.apply(FACTION_DEFAULT), worstShips);
                }
                if (sections.contains(Section.DIVERSITY)) {
                    diversity.addDiversity(factionId, NpcWeaponDiversity.of(fleets, factionId, fleetFor.apply(FACTION_DEFAULT)));
                    diversity.addHardRules(factionId, seed, fleetFor.apply(FACTION_DEFAULT));
                    diversity.addAuditRepairs(factionId, fleetFor.apply(FACTION_DEFAULT));
                }
                if (sections.contains(Section.SPEED)) {
                    diversity.addFastHulls();
                    diversity.addSpeed(factionId, fleetFor.apply(FACTION_DEFAULT));
                }
                for (Step step : stepsNeeded ? steps : List.<Step>of()) {
                    float offPower = NpcPaperCombatReport.power(vanilla, fleets.pipeline(factionId, seed, step.off()).ships(), 1f);
                    stepPowers.computeIfAbsent(step.label(), key -> new ArrayList<>()).add(powerOf.apply(step.full()) / offPower);
                }
                if (noiseOnly) {
                    continue;
                }
                if (sections.contains(Section.PLAN)) {
                    planByFaction.computeIfAbsent(factionId, key -> new NpcPlanReport.Pair()).add(fleetFor.apply(FACTION_DEFAULT),
                            fleetFor.apply(FACTION_DEFAULT.refitOnly()), null);
                }
                for (float share : sections.contains(Section.OP_SHARE) ? PAID_OP_SHARES : List.<Float>of()) {
                    NpcPaperFleets.Build build = share == NpcFreedOp.PAID_NODE_OP_SHARE ? STEP_BASE : STEP_BASE.withPaidOpShare(share);
                    opSharePowers.computeIfAbsent(share, key -> new ArrayList<>()).add(powerOf.apply(build));
                }
                for (int nodeCount : sections.contains(Section.NODE_COUNT) ? NpcPaperCombatReport.NODE_COUNTS : List.<Integer>of()) {
                    nodeCountPowers.computeIfAbsent(nodeCount, key -> new ArrayList<>()).add(powerOf.apply(FACTION_DEFAULT.withNodes(nodeCount)));
                }
                built.clear();
                if (!sections.contains(Section.DIVIDEND)) {
                    continue;
                }
                NpcPaperFleets.Build vanillaWeapons = FACTION_DEFAULT.refitOnly();
                Map<Transplant, List<PaperShip>> transplanted = new LinkedHashMap<>();
                transplanted.put(Transplant.OUR_WEAPONS_VANILLA_GROWN_TREE, fleets.withTreesFrom(factionId, seed, FACTION_DEFAULT, vanillaWeapons));
                transplanted.put(Transplant.VANILLA_WEAPONS_OUR_TREE, fleets.withTreesFrom(factionId, seed, vanillaWeapons, FACTION_DEFAULT));
                transplanted.put(Transplant.OUR_FIT_NO_TREE_VANILLA_HULL_MODS, fleets.untreedWithVanillaHullMods(factionId, seed, FACTION_DEFAULT));
                transplanted.forEach((transplant, ships) -> transplantPowers.computeIfAbsent(transplant, key -> new ArrayList<>())
                        .add(NpcPaperCombatReport.power(vanilla, ships, 1f)));
            }
            Map<String, ThemeTally> themes = new LinkedHashMap<>();
            boolean themesNeeded = !noiseOnly && (sections.contains(Section.THEMES) || sections.contains(Section.PLAN));
            for (NpcElitePlan theme : themesNeeded ? fleets.elitePlansFor(factionId) : List.<NpcElitePlan>of()) {
                ThemeTally tally = new ThemeTally();
                NpcPlanReport.ThemeAsk ask = themeAsks.computeIfAbsent(theme.id(), key -> NpcPlanReport.ThemeAsk.of(theme));
                NpcPlanReport.Pair planPair = new NpcPlanReport.Pair();
                for (long seed : THEME_SEEDS) {
                    NpcPaperFleets.PipelineFleet ours = fleets.pipeline(factionId, seed, FACTION_DEFAULT.withElitePlan(theme.id()));
                    NpcPaperFleets.PipelineFleet vanillaWeapons = fleets.pipeline(factionId, seed, FACTION_DEFAULT.refitOnly().withElitePlan(theme.id()));
                    tally.add(theme, ours, vanillaWeapons);
                    planPair.add(ours, vanillaWeapons, ask);
                }
                if (sections.contains(Section.THEMES)) {
                    themes.put(theme.id(), tally);
                }
                if (sections.contains(Section.PLAN)) {
                    planByFactionAndTheme.computeIfAbsent(factionId, key -> new LinkedHashMap<>()).put(theme.id(), planPair);
                }
            }
            headlineByFaction.put(factionId, headline);
            cohesionByFaction.put(factionId, cohesion);
            stepsByFaction.put(factionId, stepPowers);
            opSharesByFaction.put(factionId, opSharePowers);
            nodeCountsByFaction.put(factionId, nodeCountPowers);
            transplantsByFaction.put(factionId, transplantPowers);
            themesByFaction.put(factionId, themes);
        }
        if (noiseOnly) {
            samples.add(headlineByFaction, stepsByFaction);
            return "";
        }
        StringBuilder text = new StringBuilder();
        appendIf(sections.contains(Section.HEADLINE), text, () -> headlineText(headlineByFaction));
        appendIf(sections.contains(Section.PLAN), text, () -> "\n" + NpcPlanReport.legend() + NpcPlanReport.factionText(planByFaction, seedList(seeds))
                + NpcPlanReport.themeText(planByFactionAndTheme, themeAsks, seedList(THEME_SEEDS)));
        appendIf(sections.contains(Section.SHOWCASE), text, () -> showcaseText(fleets));
        appendIf(sections.contains(Section.COHESION), text, () -> cohesionText(cohesionByFaction, worstShips));
        appendIf(sections.contains(Section.SPEED), text, () -> speedText(diversity));
        appendIf(sections.contains(Section.THEMES), text, () -> themeText(themesByFaction));
        appendIf(sections.contains(Section.STEPS), text, () -> stepText(steps, stepsByFaction));
        appendIf(sections.contains(Section.OP_SHARE), text, () -> sweepText("Tree OP share sweep at FACTION " + STEP_NODE_COUNT + " nodes: power against vanilla autofit (no tree) by the share of the"
                + " OP freed by converted hull mods the tree may charge for nodes (" + percent(NpcFreedOp.PAID_NODE_OP_SHARE) + " is the current setting).", opSharesByFaction,
                share -> percent(share)));
        appendIf(sections.contains(Section.NODE_COUNT), text, () -> sweepText("Node count sweep at FACTION: power against vanilla autofit (no tree).",
                nodeCountsByFaction, nodes -> nodes + " nodes"));
        appendIf(sections.contains(Section.DIVIDEND), text, () -> dividendText(headlineByFaction, transplantsByFaction));
        appendIf(sections.contains(Section.DIVERSITY), text, () -> diversityText(diversity));
        return text.toString();
    }

    private static String showcaseText(NpcPaperFleets fleets) {
        StringBuilder text = new StringBuilder("\nShowcase fleets: each theme forced on one faction's FACTION default fleet. Weapons show their range with"
                + " the tree applied, pd marks point defense (left out of offence). Every charged node costs the same OP on a hull, so nodes are listed"
                + " by tier, small ones by how often they were taken; [groups] are the weapon groups a node's tags name.\n");
        for (NpcPlanReport.Showcase showcase : NpcPlanReport.SHOWCASES) {
            NpcElitePlan theme = fleets.factionIds().contains(showcase.factionId()) ? fleets.elitePlansFor(showcase.factionId()).stream()
                    .filter(candidate -> candidate.id().equals(showcase.elitePlanId())).findFirst().orElse(null) : null;
            if (theme == null) {
                text.append("\n").append(showcase.elitePlanId()).append(": not available for ").append(showcase.factionId()).append('\n');
                continue;
            }
            NpcPaperFleets.PipelineFleet fleet = fleets.pipeline(showcase.factionId(), NpcPlanReport.SHOWCASE_SEED, FACTION_DEFAULT.withElitePlan(theme.id()));
            text.append(NpcPlanReport.showcaseText(showcase, fleet, NpcPlanReport.ThemeAsk.of(theme)));
        }
        return text.toString();
    }

    private static void appendIf(boolean wanted, StringBuilder text, Supplier<String> section) {
        if (wanted) {
            text.append(section.get());
        }
    }

    static long[] seeds() {
        String seedText = System.getProperty(SEEDS_PROPERTY);
        if (seedText == null || seedText.isBlank()) {
            return NpcPaperCombatReport.SEEDS;
        }
        List<Long> seeds = new ArrayList<>();
        for (String part : seedText.split(",")) {
            String[] range = part.trim().split("-");
            long first = Long.parseLong(range[0].trim());
            long last = range.length > 1 ? Long.parseLong(range[1].trim()) : first;
            for (long seed = first; seed <= last; seed++) {
                seeds.add(seed);
            }
        }
        return seeds.stream().mapToLong(Long::longValue).toArray();
    }

    record Spread(float mean, float low, float high, float firstSeedsMean) {

        static Spread of(List<Float> values) {
            float mean = NpcPaperCombatReport.geometricMean(values);
            Random random = new Random(1L);
            List<Float> draws = new ArrayList<>();
            for (int draw = 0; draw < BOOTSTRAP_DRAWS && !values.isEmpty(); draw++) {
                List<Float> sample = new ArrayList<>();
                for (int index = 0; index < values.size(); index++) {
                    sample.add(values.get(random.nextInt(values.size())));
                }
                draws.add(NpcPaperCombatReport.geometricMean(sample));
            }
            draws.sort(Float::compare);
            float low = draws.isEmpty() ? mean : draws.get(Math.round(INTERVAL_TAIL * (draws.size() - 1)));
            float high = draws.isEmpty() ? mean : draws.get(Math.round((1f - INTERVAL_TAIL) * (draws.size() - 1)));
            float firstSeedsMean = NpcPaperCombatReport.geometricMean(values.subList(0, Math.min(COMPARED_SEED_COUNT, values.size())));
            return new Spread(mean, low, high, firstSeedsMean);
        }

        String cell(boolean comparedToFirstSeeds) {
            String interval = String.format(Locale.ROOT, "%.2f [%.2f-%.2f]", mean, low, high);
            return comparedToFirstSeeds ? interval + String.format(Locale.ROOT, " %+.2f", firstSeedsMean - mean) : interval;
        }
    }

    static String noiseText(long[] seeds, NoiseSamples samples) {
        Map<String, LinkedHashMap<Headline, ArrayList<Float>>> headlineByFaction = samples.headlineByFaction;
        Map<String, LinkedHashMap<String, ArrayList<Float>>> stepsByFaction = samples.stepsByFaction;
        List<String> stepLabels = stepsByFaction.values().stream().findFirst().map(labels -> List.copyOf(labels.keySet())).orElse(List.of());
        Set<Section> sections = Section.requested();
        boolean comparedToFirstSeeds = seeds.length > COMPARED_SEED_COUNT;
        StringBuilder text = new StringBuilder("NPC cohesion noise over seeds " + seedList(seeds) + ". Each cell: geometric mean [90% bootstrap"
                + " interval over seeds]" + (comparedToFirstSeeds ? " and the first " + COMPARED_SEED_COUNT + " seeds' mean minus the full mean" : "")
                + ". Headline marks: clearly over or under when the whole interval is above or below the target. Step marks: * when the interval"
                + " excludes 1.00.\n");
        if (sections.contains(Section.HEADLINE)) {
            appendNoiseHeadline(text, headlineByFaction, comparedToFirstSeeds);
        }
        if (sections.contains(Section.STEPS)) {
            text.append("\nRebuilt steps at FACTION ").append(STEP_NODE_COUNT).append(" nodes (full power over switched-off power, both against vanilla)\n");
            for (String stepLabel : stepLabels) {
                text.append(stepLabel).append('\n');
                stepsByFaction.forEach((factionId, powers) -> {
                    Spread spread = Spread.of(powers.getOrDefault(stepLabel, new ArrayList<>()));
                    text.append(String.format(Locale.ROOT, "    %-16s %s%s%n", factionId, spread.cell(comparedToFirstSeeds),
                            spread.low() > 1f || spread.high() < 1f ? " *" : ""));
                });
            }
        }
        appendIf(sections.contains(Section.DIVERSITY), text, () -> diversityText(samples));
        appendIf(sections.contains(Section.SPEED), text, () -> speedText(samples));
        return text.toString();
    }

    private static void appendNoiseHeadline(StringBuilder text, Map<String, LinkedHashMap<Headline, ArrayList<Float>>> headlineByFaction,
                                            boolean comparedToFirstSeeds) {
        text.append("\nHeadline\n");
        text.append(String.format(Locale.ROOT, "%-16s", "faction"));
        for (Headline line : Headline.values()) {
            text.append(String.format(Locale.ROOT, " %-34s", line.label + (line.target == null ? "" : " (" + ratio(line.target) + ")")));
        }
        text.append('\n');
        headlineByFaction.forEach((factionId, powers) -> {
            text.append(String.format(Locale.ROOT, "%-16s", factionId));
            for (Headline line : Headline.values()) {
                Spread spread = Spread.of(powers.getOrDefault(line, new ArrayList<>()));
                String mark = line.target == null ? "" : spread.low() > line.target ? " OVER" : spread.high() < line.target ? " UNDER" : "";
                text.append(String.format(Locale.ROOT, " %-34s", spread.cell(comparedToFirstSeeds) + mark));
            }
            text.append('\n');
        });
    }

    static String speedText(NoiseSamples samples) {
        StringBuilder text = new StringBuilder("\nTop speed of the FACTION default fleets (fighters left out). base: mean hull max speed. fitted: mean max"
                + " speed with the tree, grants and hull mods. gain: mean per-ship gain over base, then the share of ships gaining over "
                + percent(NOTABLE_SPEED_GAIN) + " and over " + percent(LARGE_SPEED_GAIN) + ". fast quarter: hulls at or above their size's top-quarter"
                + " base speed among the loaded combat hulls. personalities: share of each among ships without an officer.\n");
        text.append(String.format(Locale.ROOT, "%-16s %5s %6s %6s %6s %6s %6s | %-40s | %s%n", "faction", "ships", "base", "fitted", "gain",
                ">" + percent(NOTABLE_SPEED_GAIN), ">" + percent(LARGE_SPEED_GAIN), "fast quarter: ships, base, fitted, gain, shares", "personalities"));
        samples.speedByFaction.forEach((factionId, speed) -> text.append(String.format(Locale.ROOT, "%-16s %s | %-40s | %s%n", factionId, speed.row(false),
                speed.row(true), speed.personalityMix())));
        text.append("Fast quarter by hull size (base max speed):\n");
        samples.fastHullsBySize.forEach((hullSize, line) -> text.append(String.format(Locale.ROOT, "  %-13s %s%n", hullSize, line)));
        return text.toString();
    }

    static String diversityText(NoiseSamples samples) {
        StringBuilder text = new StringBuilder("\nWeapon diversity of the FACTION default fleets (built-in weapons left out). distinct per faction: different"
                + " weapons across all of the faction's fleets. The other columns are means per fleet: different weapons in one fleet, the share of"
                + " fitted mounts carrying kindred weapons, the share carrying other weapons the faction doesn't know (splashes), the share from mods, the share of mod weapons"
                + " with an effect script the paper model doesn't run, and the share of same-hull ship pairs in a fleet with identical weapons.\n");
        text.append(String.format(Locale.ROOT, "%-24s %12s %10s %9s %9s %9s %9s %10s%n", "faction", "per faction", "per fleet", "kindred", "splashes", "mods", "scripted",
                "identical"));
        samples.measuresByFaction.forEach((factionId, measures) -> text.append(String.format(Locale.ROOT, "%-24s %12d %10.1f %9s %9s %9s %9s %10s%n",
                factionId, samples.weaponIdsByFaction.getOrDefault(factionId, new TreeSet<>()).size(),
                mean(measures.getOrDefault(NpcWeaponDiversity.DISTINCT_PER_FLEET, new ArrayList<>())),
                percent(mean(measures.getOrDefault(NpcWeaponDiversity.KINDRED_SHARE, new ArrayList<>()))),
                percent(mean(measures.getOrDefault(NpcWeaponDiversity.SPLASH_SHARE, new ArrayList<>()))),
                percent(mean(measures.getOrDefault(NpcWeaponDiversity.MOD_SHARE, new ArrayList<>()))),
                percent(mean(measures.getOrDefault(NpcWeaponDiversity.SCRIPTED_MOD_SHARE, new ArrayList<>()))),
                measures.containsKey(NpcWeaponDiversity.IDENTICAL_SAME_HULL)
                        ? percent(mean(measures.get(NpcWeaponDiversity.IDENTICAL_SAME_HULL))) : "-")));
        text.append("\nAudit repairs kept in the FACTION default fleets, summed over seeds, by kind (job, role, or weapon swaps for a check)\n");
        samples.auditRepairsByFaction.forEach((factionId, repairs) -> text.append(String.format(Locale.ROOT, "%-24s %s%n", factionId,
                repairs.isEmpty() ? "none" : repairs.toString())));
        return text.toString();
    }

    private static String headlineText(Map<String, Map<Headline, List<Float>>> headlineByFaction) {
        StringBuilder text = new StringBuilder("NPC cohesion report. Headline: the DP multiple of the same hulls fitted by vanilla autofit, with no tree,"
                + " needed to break even against the full pipeline fleet; geometric mean over seeds " + seedList(NpcPaperCombatReport.SEEDS)
                + ". A target passes within " + percent(TARGET_BAND) + " of it; over and under say which way it misses.\n");
        text.append(String.format(Locale.ROOT, "%-16s", "faction"));
        for (Headline line : Headline.values()) {
            text.append(String.format(Locale.ROOT, " %24s", line.label + (line.target == null ? "" : " (" + ratio(line.target) + ")")));
        }
        text.append('\n');
        headlineByFaction.forEach((factionId, powers) -> {
            text.append(String.format(Locale.ROOT, "%-16s", factionId));
            for (Headline line : Headline.values()) {
                float power = NpcPaperCombatReport.geometricMean(powers.getOrDefault(line, List.of()));
                text.append(String.format(Locale.ROOT, " %24s", ratio(power) + (line.target == null ? "" : " " + verdict(power, line.target))));
            }
            text.append('\n');
        });
        return text.toString();
    }

    private static String verdict(float power, float target) {
        if (power > target * (1f + TARGET_BAND)) {
            return "over";
        }
        return power < target * (1f - TARGET_BAND) ? "under" : "pass";
    }

    private static String cohesionText(Map<String, CohesionTally> cohesionByFaction, List<WorstShip> worstShips) {
        StringBuilder text = new StringBuilder("\nCohesion of the FACTION default fleets. tree waste: charged nodes (not free, not the root) whose theme or"
                + " NPC tags ask for a loadout or layer the ship lacks (beam, missile, ballistic or energy weapons, fighter bays, a shield, phase)."
                + " PD: ships with a point defense weapon per fleet. range spread: the gap between the longest and shortest ship anchor range"
                + " (mount-weighted focus range) per fleet. aura use: per aura node, the share of its fleet whose loadout the aura's tags ask for."
                + " carrier nodes: charged strikecraft nodes on ships with fighter bays. doctrine job: fleets whose doctrine names a job other than"
                + " line that field at least one ship with it.\n");
        text.append(String.format(Locale.ROOT, "%-16s %5s %7s %6s %-34s %6s %9s %8s %13s %12s%n", "faction", "ships", "charged", "waste", "waste by need",
                "PD", "range gap", "aura use", "carrier nodes", "doctrine job"));
        cohesionByFaction.forEach((factionId, tally) -> {
            String byNeed = tally.wasteByReason.entrySet().stream().map(entry -> entry.getKey() + " " + entry.getValue()).collect(Collectors.joining(", "));
            text.append(String.format(Locale.ROOT, "%-16s %5d %7d %6s %-34s %6s %9.0f %8s %13s %12s%n", factionId, tally.ships, tally.charged,
                    percent(tally.charged == 0 ? 0f : tally.wasted() / (float) tally.charged), byNeed.isEmpty() ? "-" : byNeed,
                    percent(mean(tally.pointDefenseShares)), mean(tally.rangeSpreads), tally.auraUse.isEmpty() ? "-" : percent(mean(tally.auraUse)),
                    tally.strikecraftNodesWithBays + "/" + tally.strikecraftNodes, tally.doctrineJobFleetsCovered + "/" + tally.doctrineJobFleets));
        });
        text.append("\nJob mix (ships):\n");
        cohesionByFaction.forEach((factionId, tally) -> text.append(String.format(Locale.ROOT, "%-16s %s%n", factionId, tally.jobs.entrySet().stream()
                .map(entry -> entry.getKey() + " " + entry.getValue()).collect(Collectors.joining(", ")))));
        text.append("\nWorst ships by wasted charged nodes:\n");
        worstShips.stream().sorted(Comparator.comparingInt(WorstShip::wasted).reversed().thenComparing(WorstShip::factionId)
                        .thenComparingLong(WorstShip::seed).thenComparing(WorstShip::shipName)).limit(WORST_SHIPS)
                .forEach(ship -> text.append(String.format(Locale.ROOT, "  %-16s seed %d  %-36s %d of %d charged wasted: %s%n", ship.factionId(),
                        ship.seed(), ship.shipName(), ship.wasted(), ship.charged(), String.join(", ", ship.reasons()))));
        return text.toString();
    }

    private static String themeText(Map<String, Map<String, ThemeTally>> themesByFaction) {
        StringBuilder text = new StringBuilder("\nTheme fit, each theme forced on the faction's FACTION default fleets, seeds " + seedList(THEME_SEEDS)
                + ". weapons: mount share on weapons carrying a tag the theme's weapon bias favours, ours against vanilla autofit under the same theme."
                + " nodes: share of our charged nodes with a tag the theme's tree focus favours. anchor: mean ship anchor range.\n");
        text.append(String.format(Locale.ROOT, "%-16s %-28s %5s %16s %6s %14s%n", "faction", "theme", "ships", "weapons", "nodes", "anchor"));
        themesByFaction.forEach((factionId, themes) -> themes.forEach((elitePlanId, tally) -> text.append(String.format(Locale.ROOT,
                "%-16s %-28s %5d %16s %6s %14s%n", factionId, elitePlanId, tally.ships, percent(mean(tally.vanillaWeaponLean)) + " -> "
                        + percent(mean(tally.ourWeaponLean)), percent(mean(tally.ourNodeLean)),
                String.format(Locale.ROOT, "%.0f -> %.0f", mean(tally.vanillaAnchor), mean(tally.ourAnchor))))));
        return text.toString();
    }

    private static String stepText(List<Step> steps, Map<String, Map<String, List<Float>>> stepsByFaction) {
        StringBuilder text = new StringBuilder("\nRebuilt steps at FACTION " + STEP_NODE_COUNT + " nodes: each item switched off and everything after it"
                + " rebuilt (tree, flux, officers); the full fleet's power against vanilla autofit over that fleet's. Above 1.00 the item helps."
                + " Both fleets are measured against the same vanilla fleet because two pipeline fleets fought head to head don't break even at 1.00"
                + " even when identical: scaling a mixed fleet by repeating its ships changes its make-up. Elite modifiers only exist at UNCAPPED, so that row compares UNCAPPED builds.\n");
        text.append(String.format(Locale.ROOT, "%-28s", "item"));
        stepsByFaction.keySet().forEach(factionId -> text.append(String.format(Locale.ROOT, " %10s", shortName(factionId))));
        text.append(String.format(Locale.ROOT, " %8s%n", "all"));
        for (Step step : steps) {
            text.append(String.format(Locale.ROOT, "%-28s", step.label()));
            List<Float> all = new ArrayList<>();
            stepsByFaction.values().forEach(powers -> {
                List<Float> values = powers.getOrDefault(step.label(), List.of());
                all.addAll(values);
                text.append(String.format(Locale.ROOT, " %10s", ratio(NpcPaperCombatReport.geometricMean(values))));
            });
            text.append(String.format(Locale.ROOT, " %8s%n", ratio(NpcPaperCombatReport.geometricMean(all))));
        }
        return text.toString();
    }

    private static <K> String sweepText(String heading, Map<String, Map<K, List<Float>>> sweepByFaction, Function<K, String> label) {
        StringBuilder text = new StringBuilder("\n" + heading + "\n");
        List<K> keys = sweepByFaction.values().stream().findFirst().map(values -> new ArrayList<>(values.keySet())).orElse(new ArrayList<>());
        text.append(String.format(Locale.ROOT, "%-16s", "faction"));
        keys.forEach(key -> text.append(String.format(Locale.ROOT, " %9s", label.apply(key))));
        text.append('\n');
        sweepByFaction.forEach((factionId, powers) -> {
            text.append(String.format(Locale.ROOT, "%-16s", factionId));
            keys.forEach(key -> text.append(String.format(Locale.ROOT, " %9s", ratio(NpcPaperCombatReport.geometricMean(powers.getOrDefault(key, List.of()))))));
            text.append('\n');
        });
        return text.toString();
    }

    private static String dividendText(Map<String, Map<Headline, List<Float>>> headlineByFaction, Map<String, Map<Transplant, List<Float>>> transplantsByFaction) {
        StringBuilder text = new StringBuilder("\nSynergy dividend at FACTION default: power against vanilla autofit (no tree) of the whole pipeline and"
                + " of transplants that pair parts grown apart; dividend is the whole minus the best transplant. A transplanted tree keeps its nodes"
                + " and node-installed hull mods; grants and officers stay with the fleet that supplies the weapons.\n");
        text.append(String.format(Locale.ROOT, "%-16s %6s", "faction", "whole"));
        for (Transplant transplant : Transplant.values()) {
            text.append(String.format(Locale.ROOT, " %36s", transplant.label));
        }
        text.append(String.format(Locale.ROOT, " %9s%n", "dividend"));
        headlineByFaction.forEach((factionId, powers) -> {
            float whole = NpcPaperCombatReport.geometricMean(powers.getOrDefault(Headline.FACTION_DEFAULT_LEVELS, List.of()));
            text.append(String.format(Locale.ROOT, "%-16s %6s", factionId, ratio(whole)));
            float best = Float.NEGATIVE_INFINITY;
            for (Transplant transplant : Transplant.values()) {
                float power = NpcPaperCombatReport.geometricMean(transplantsByFaction.get(factionId).getOrDefault(transplant, List.of()));
                best = Math.max(best, power);
                text.append(String.format(Locale.ROOT, " %36s", ratio(power)));
            }
            text.append(String.format(Locale.ROOT, " %+9.2f%n", whole - best));
        });
        return text.toString();
    }

    private static String shortName(String factionId) {
        return factionId.length() <= 10 ? factionId : factionId.substring(0, 10);
    }

    static String seedList(long[] seeds) {
        List<String> values = new ArrayList<>();
        for (long seed : seeds) {
            values.add(Long.toString(seed));
        }
        return String.join(", ", values);
    }

    static float mean(List<Float> values) {
        return values.isEmpty() ? 0f : (float) values.stream().mapToDouble(Float::doubleValue).average().orElse(0d);
    }

    static String percent(float value) {
        return String.format(Locale.ROOT, "%.0f%%", 100f * value);
    }

    private static String signedPercent(float value) {
        return String.format(Locale.ROOT, "%+.0f%%", 100f * value);
    }

    private static String ratio(float value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
