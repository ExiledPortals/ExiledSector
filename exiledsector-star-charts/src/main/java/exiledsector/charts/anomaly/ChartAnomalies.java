package exiledsector.charts.anomaly;

import com.fs.starfarer.api.campaign.BattleCreationPlugin;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import exiledsector.ModCsv;
import exiledsector.charts.anomaly.abyssstorm.AbyssalStorm;
import exiledsector.charts.anomaly.breach.SpatialBreach;
import exiledsector.charts.anomaly.convoy.SupplyConvoy;
import exiledsector.charts.anomaly.debris.AnomalousDebris;
import exiledsector.charts.anomaly.excavation.ExcavationSites;
import exiledsector.charts.anomaly.facility.PreCollapseFacility;
import exiledsector.charts.anomaly.forge.AbyssalResearchComplex;
import exiledsector.charts.anomaly.forge.DerelictForge;
import exiledsector.charts.anomaly.listeningpost.ListeningPost;
import exiledsector.charts.anomaly.hypershunt.CoronalHypershunt;
import exiledsector.charts.anomaly.relay.RelayNetwork;
import exiledsector.charts.anomaly.shipyard.AbyssalShipyard;
import exiledsector.charts.anomaly.holdouts.Holdouts;
import exiledsector.charts.anomaly.skirmish.FactionSkirmish;
import exiledsector.charts.anomaly.landmark.DomainMothership;
import exiledsector.charts.anomaly.landmark.RemnantNexusStation;
import exiledsector.charts.anomaly.stormfront.StormFront;
import exiledsector.charts.atlas.AtlasCell;
import exiledsector.charts.atlas.AtlasGenerator;
import exiledsector.charts.atlas.AtlasRunChoice;
import exiledsector.charts.atlas.AtlasRunNode;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.compat.ChartModGates;
import exiledsector.compat.FirstFailureLog;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.table.BuiltInTable;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.skills.skilleffect.render.Fade;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public final class ChartAnomalies {

    public static final String PATH = "data/config/exiledSector/chart_anomalies.csv";
    static final String ID_COLUMN = "id";
    static final List<ChartAnomaly> BUILT_IN = List.of(StarAnomalies.BLACK_HOLE, StarAnomalies.NEUTRON_STAR, DenseNebula.INSTANCE,
            MagneticStorm.INSTANCE, StellarFlares.INSTANCE, SpatialBreach.INSTANCE, FactionSkirmish.INSTANCE, Holdouts.INSTANCE,
            RelayNetwork.INSTANCE, ExcavationSites.INSTANCE, SupplyConvoy.INSTANCE, AnomalousDebris.INSTANCE,
            StormFront.INSTANCE,
            DerelictForge.INSTANCE, ListeningPost.INSTANCE, PreCollapseFacility.INSTANCE, CoronalHypershunt.INSTANCE,
            RemnantNexusStation.INSTANCE, DomainMothership.INSTANCE, AbyssalShipyard.INSTANCE, AbyssalResearchComplex.INSTANCE, AbyssalStorm.INSTANCE);
    static final List<RunWideRule> RUN_WIDE_RULES = List.of(SettlingDust.RULE);
    private static final Logger LOG = Logger.getLogger(ChartAnomalies.class);
    private static volatile List<ChartAnomaly> anomalies = BUILT_IN;
    private static final CsvTable<Map<String, Definition>> DEFINITIONS = new CsvTable<>(PATH, ID_COLUMN, LOG, Map.of(), ChartAnomalies::parseTable);
    private static final Map<Class<?>, List<?>> ROLES = new ConcurrentHashMap<>();
    private static final FirstFailureLog HOOK_FAILURES = FirstFailureLog.errors(LOG);

    public record Definition(String id, float weight, int minTier, int maxTier, String requiredMod, String icon, boolean insertable,
                             Set<String> excludes, boolean replacesStar, List<ChartGenContext.AppliedEffect> effects, Set<String> biomes,
                             float openingChance) implements ExclusiveAnomaly {

        public Definition {
            requiredMod = requiredMod == null ? "" : requiredMod;
            icon = icon == null ? "" : icon;
            weight = Math.max(0f, weight);
            excludes = excludes == null ? Set.of() : Set.copyOf(excludes);
            biomes = biomes == null ? Set.of() : Set.copyOf(biomes);
            insertable = insertable && !replacesStar && biomes.isEmpty();
            effects = effects == null ? List.of() : List.copyOf(effects);
            openingChance = Float.isFinite(openingChance) && !replacesStar && biomes.isEmpty() ? Fade.unit(openingChance) : 0f;
        }

        public Definition(String id, float weight, int minTier, int maxTier, String requiredMod, String icon, boolean insertable,
                          Set<String> excludes, boolean replacesStar, List<ChartGenContext.AppliedEffect> effects, Set<String> biomes) {
            this(id, weight, minTier, maxTier, requiredMod, icon, insertable, excludes, replacesStar, effects, biomes, 0f);
        }

        public Definition(String id, float weight, int minTier, int maxTier, String requiredMod, String icon, boolean insertable,
                          Set<String> excludes, boolean replacesStar, List<ChartGenContext.AppliedEffect> effects) {
            this(id, weight, minTier, maxTier, requiredMod, icon, insertable, excludes, replacesStar, effects, Set.of());
        }

        public Definition(String id, float weight, int minTier, int maxTier, String requiredMod, String icon, boolean insertable,
                          Set<String> excludes, boolean replacesStar) {
            this(id, weight, minTier, maxTier, requiredMod, icon, insertable, excludes, replacesStar, List.of());
        }

        public boolean allowedAt(int tier) {
            return tier >= minTier && tier <= maxTier;
        }

        public boolean perBiome() {
            return !biomes.isEmpty();
        }

        public boolean rollsOnOpening() {
            return openingChance > 0f;
        }

        public boolean keptWhenSpent() {
            return replacesStar || perBiome();
        }

    }

    private ChartAnomalies() {
    }

    public static void load() {
        ModCsv.load(ID_COLUMN, PATH, LOG, ChartAnomalies::register);
    }

    public static List<String> register(JSONArray rows) throws JSONException {
        List<String> problems = DEFINITIONS.register(rows);
        LOG.info("[ExiledSector] Star Charts can roll " + DEFINITIONS.get().size() + " anomaly/anomalies");
        return problems;
    }

    private static Map<String, Definition> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Map<String, Definition> loaded = BuiltInTable.rows(rows, csv, "anomaly", id -> byId(id) != null, ChartAnomalies::parse);
        return Collections.unmodifiableMap(new LinkedHashMap<>(loaded));
    }

    private static Definition parse(CsvRows csv, JSONObject row, String id) {
        BuiltInTable.TierRange tiers = BuiltInTable.TierRange.parse(csv, row, id);
        ChartAnomaly anomaly = byId(id);
        boolean replacesStar = anomaly instanceof StarRule;
        boolean insertable = csv.flag(row, "insertable", false, id);
        if (insertable && replacesStar) {
            csv.problem(id, "insertable", "yes (an anomaly that replaces the star can't be inserted)");
        }
        Set<String> biomes = new LinkedHashSet<>(CsvRows.entries(ModCsv.text(row, "biomes")));
        if (insertable && !biomes.isEmpty()) {
            csv.problem(id, "insertable", "yes (an anomaly placed once per biome can't be inserted)");
        }
        Set<String> excludes = new LinkedHashSet<>();
        for (String excluded : CsvRows.entries(ModCsv.text(row, "excludes"))) {
            if (excluded.equals(id) || byId(excluded) == null) {
                csv.problem(id, "excludes", excluded);
            } else {
                excludes.add(excluded);
            }
        }
        List<ChartGenContext.AppliedEffect> effects = new ArrayList<>();
        csv.weights(row, "effects", id, null, true).forEach((name, value) -> {
            ChartModifier effect = ChartModifier.byNameOrNull(name);
            if (effect == null) {
                csv.problem(id, "effects", name + " (not a chart effect)");
            } else {
                effects.add(new ChartGenContext.AppliedEffect(effect, value));
            }
        });
        float openingChance = csv.number(row, "opening_chance", 0f, id);
        if (openingChance > 0f && (replacesStar || !biomes.isEmpty())) {
            csv.problem(id, "opening_chance", openingChance + " (an anomaly that replaces the star or is placed once per biome can't roll when a chart opens)");
        }
        return new Definition(id, csv.number(row, "weight", 1f, id), tiers.minTier(), tiers.maxTier(), ModCsv.text(row, "requires_mod"),
                ModCsv.text(row, "icon"), insertable, excludes, replacesStar, effects, biomes, openingChance);
    }

    public static ChartAnomaly byId(String id) {
        return BuiltInTable.find(anomalies, ChartAnomaly::id, id);
    }

    public static List<ChartAnomaly> all() {
        return anomalies;
    }

    public static <R extends ChartAnomaly> List<R> with(Class<R> role) {
        @SuppressWarnings("unchecked")
        List<R> cached = (List<R>) ROLES.computeIfAbsent(role, wanted -> anomalies.stream().filter(wanted::isInstance).map(wanted::cast).toList());
        return cached;
    }

    public static <R extends ChartAnomaly> List<R> inRun(ChartRun run, Class<R> role) {
        return among(run == null ? List.of() : run.anomalyIds(), role);
    }

    public static <R extends ChartAnomaly> List<R> among(Collection<String> ids, Class<R> role) {
        return with(role).stream().filter(anomaly -> ids.contains(anomaly.id())).toList();
    }

    public static <R extends ChartAnomaly> R role(String id, Class<R> role) {
        ChartAnomaly anomaly = byId(id);
        return role.isInstance(anomaly) ? role.cast(anomaly) : null;
    }

    public static InteractionDialogPlugin dialogFor(SectorEntityToken target) {
        return dialogAfter(null, target);
    }

    public static InteractionDialogPlugin dialogAfter(ChartAnomaly previous, SectorEntityToken target) {
        AnomalyRun run = target == null ? null : AnomalyRun.in(target.getContainingLocation());
        if (run == null) {
            return null;
        }
        List<RunParticipant> participants = among(run.anomalyIds(), RunParticipant.class);
        int previousIndex = participants.indexOf(previous);
        if (previous != null && previousIndex < 0) {
            return null;
        }
        for (RunParticipant anomaly : participants.subList(previousIndex + 1, participants.size())) {
            InteractionDialogPlugin dialog = askSafely(anomaly, "dialog", () -> anomaly.dialogFor(run, target));
            if (dialog != null) {
                return dialog;
            }
        }
        return null;
    }

    public static BattleCreationPlugin battleFor(SectorEntityToken opponent) {
        for (RunParticipant anomaly : with(RunParticipant.class)) {
            BattleCreationPlugin battle = askSafely(anomaly, "battle", () -> anomaly.battleFor(opponent));
            if (battle != null) {
                return battle;
            }
        }
        return null;
    }

    public static void checkRun(SectorAPI sector, AnomalyRun run) {
        for (RunParticipant anomaly : among(run.anomalyIds(), RunParticipant.class)) {
            runSafely(anomaly, "run check", () -> anomaly.checkRun(sector, run));
        }
    }

    public static void fleetGone(AnomalyRun run, CampaignFleetAPI fleet) {
        for (RunParticipant anomaly : among(run.anomalyIds(), RunParticipant.class)) {
            runSafely(anomaly, "fleet check", () -> anomaly.fleetGone(run, fleet));
        }
    }

    public static List<String> intelLines(AnomalyRun run) {
        List<String> lines = new ArrayList<>();
        for (RunParticipant anomaly : among(run.anomalyIds(), RunParticipant.class)) {
            String line = askSafely(anomaly, "intel", () -> anomaly.intelText(run));
            if (line != null) {
                lines.add(line);
            }
        }
        for (RunWideRule rule : runWideRules(run)) {
            String line = askSafely(rule.owner(), rule.hookName() + " intel", () -> rule.intelText(run.run()));
            if (line != null) {
                lines.add(line);
            }
        }
        return lines;
    }

    public static AtlasRunNode joinRunNode(AtlasRunNode node, AtlasGenerator generator, AtlasState state, AtlasCell cell, AtlasRunChoice choice) {
        AtlasRunNode joined = node;
        for (AtlasRule anomaly : among(node.anomalyIds(), AtlasRule.class)) {
            AtlasRunNode current = joined;
            AtlasRunNode next = askSafely(anomaly, "run join", () -> anomaly.joinRunNode(current, generator, state, cell, choice));
            joined = next == null ? current : next;
        }
        return joined;
    }

    public static void runCompleted(SectorAPI sector, ChartRun run) {
        for (AtlasRule anomaly : atlasRulesOf(run)) {
            runSafely(anomaly, "run completion", () -> anomaly.runCompleted(sector, run));
        }
    }

    public static void runClosed(SectorAPI sector, ChartRun run) {
        for (AtlasRule anomaly : atlasRulesOf(run)) {
            runSafely(anomaly, "run close", () -> anomaly.runClosed(sector, run));
        }
    }

    private static List<AtlasRule> atlasRulesOf(ChartRun run) {
        AtlasRunNode node = run.atlasNode();
        return node == null ? List.of() : among(node.anomalyIds(), AtlasRule.class);
    }

    public static void clearFrom(CampaignFleetAPI fleet) {
        for (RunParticipant anomaly : with(RunParticipant.class)) {
            runSafely(anomaly, "cleanup", () -> anomaly.clearFrom(fleet));
        }
    }

    public static void battleWon(LocationAPI location) {
        AnomalyRun run = AnomalyRun.in(location);
        if (run == null) {
            return;
        }
        for (LootShaper anomaly : among(run.anomalyIds(), LootShaper.class)) {
            runSafely(anomaly, "battle won", () -> anomaly.battleWon(run));
        }
        for (RunWideRule rule : runWideRules(run)) {
            runSafely(rule.owner(), rule.hookName(), () -> rule.battleWon(run));
        }
    }

    private static List<RunWideRule> runWideRules(AnomalyRun run) {
        return run.inChart() ? RUN_WIDE_RULES : List.of();
    }

    public static float bossStarChartPercent(ChartRun run) {
        float percent = 0f;
        for (LootShaper anomaly : inRun(run, LootShaper.class)) {
            Float added = askSafely(anomaly, "boss star charts", () -> anomaly.bossStarChartPercent(run));
            percent += added == null ? 0f : added;
        }
        for (RunWideRule rule : RUN_WIDE_RULES) {
            Float added = askSafely(rule.owner(), rule.hookName() + " boss star charts", () -> rule.bossStarChartPercent(run));
            percent += added == null ? 0f : added;
        }
        return percent;
    }

    public static List<LootShaper> holdingPlayerBattle() {
        return with(LootShaper.class).stream().filter(LootShaper::holdsPlayerBattle).toList();
    }

    private static void runSafely(ChartAnomaly anomaly, String hook, Runnable call) {
        askSafely(anomaly, hook, () -> {
            call.run();
            return null;
        });
    }

    public static void forgetHookFailures() {
        HOOK_FAILURES.reset();
    }

    private static <T> T askSafely(ChartAnomaly anomaly, String hook, Supplier<T> call) {
        try {
            return call.get();
        } catch (RuntimeException | LinkageError e) {
            HOOK_FAILURES.report(anomaly.id() + ":" + hook,
                    "[ExiledSector] The " + anomaly.id() + " anomaly's " + hook + " failed; it is skipped until the next try", e);
            return null;
        }
    }

    public static Collection<Definition> definitions() {
        return DEFINITIONS.get().values();
    }

    public static Definition definition(String id) {
        return id == null ? null : DEFINITIONS.get().get(id);
    }

    public static boolean usable(String id) {
        Definition definition = definition(id);
        return definition != null && byId(id) != null && ChartModGates.met(definition.requiredMod());
    }

    public static boolean conflicts(String first, String second) {
        Definition definition = definition(first);
        return definition != null && definition.conflictsWith(definition(second));
    }

    public static boolean accepts(List<String> accepted, String id) {
        if (!usable(id) || accepted.contains(id)) {
            return false;
        }
        for (String existing : accepted) {
            if (conflicts(existing, id)) {
                return false;
            }
        }
        return true;
    }

    public static StarRule starOf(Collection<String> ids) {
        for (String id : ids) {
            StarRule star = role(id, StarRule.class);
            if (star != null && usable(id)) {
                return star;
            }
        }
        return null;
    }

    public static <R extends ChartAnomaly> List<R> anomaliesOf(Collection<String> ids, Class<R> role) {
        return ids.stream().map(id -> role(id, role)).filter(Objects::nonNull).toList();
    }

    public static List<ChartGenContext.AppliedEffect> effectsOf(Collection<String> ids) {
        List<ChartGenContext.AppliedEffect> effects = new ArrayList<>();
        for (String id : ids) {
            Definition definition = definition(id);
            if (definition != null) {
                effects.addAll(definition.effects());
            }
        }
        return effects;
    }

    public static List<String> planned(ChartGenContext context) {
        if (context == null) {
            return List.of();
        }
        List<String> accepted = new ArrayList<>();
        for (String id : context.forcedAnomalies()) {
            if (accepts(accepted, id)) {
                accepted.add(id);
            }
        }
        return List.copyOf(accepted);
    }

    public static void useForTests(List<ChartAnomaly> testAnomalies, List<Definition> testDefinitions) {
        anomalies = List.copyOf(testAnomalies);
        ROLES.clear();
        Map<String, Definition> byId = new LinkedHashMap<>();
        testDefinitions.forEach(definition -> byId.put(definition.id(), definition));
        DEFINITIONS.set(Collections.unmodifiableMap(byId));
    }

    public static void useForTests(List<Definition> testDefinitions) {
        useForTests(BUILT_IN, testDefinitions);
    }

    public static void resetForTests() {
        anomalies = BUILT_IN;
        ROLES.clear();
        DEFINITIONS.clear();
    }
}
