package exiledsector.charts.phasing;

import com.fs.starfarer.api.Global;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.data.WeightedPick;
import exiledsector.i18n.SpecLocalisation;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;

public final class PhasedPlanetTraits {

    public static final String PHASE_DISPLACED_CONDITION_ID = "exiledSector_phase_displaced";
    public static final String PATH = "data/config/exiledSector/phased_planet_traits.csv";
    static final String ID_COLUMN = "id";
    static final int FIRST_MIDDLE_TIER = 6;
    static final int FIRST_HIGH_TIER = 11;
    private static final Logger LOG = Logger.getLogger(PhasedPlanetTraits.class);
    private static final Predicate<String> GAME_CONDITION = conditionId -> Global.getSettings().getMarketConditionSpec(conditionId) != null;
    private static final CsvTable<List<PhasedPlanetTrait>> TRAITS = new CsvTable<>(PATH, ID_COLUMN, LOG, List.of(),
            (csv, rows) -> parseTable(csv, rows, GAME_CONDITION));

    private PhasedPlanetTraits() {
    }

    public static void load() {
        ModCsv.load(ID_COLUMN, PATH, LOG, rows -> register(rows, GAME_CONDITION));
    }

    static List<String> register(JSONArray rows, Predicate<String> knownCondition) throws JSONException {
        List<String> problems = TRAITS.register(rows, (csv, traitRows) -> parseTable(csv, traitRows, knownCondition));
        LOG.info("[ExiledSector] Phased planets can roll " + TRAITS.get().size() + " trait(s)");
        return problems;
    }

    private static List<PhasedPlanetTrait> parseTable(CsvRows csv, JSONArray rows, Predicate<String> knownCondition) throws JSONException {
        List<PhasedPlanetTrait> parsed = new ArrayList<>();
        CsvRows.forEachIdRow(rows, ID_COLUMN, (id, row) -> {
            String conditionId = ModCsv.text(row, "condition");
            if (conditionId.isEmpty() || !knownCondition.test(conditionId)) {
                csv.skipRow(id, "condition " + conditionId + " is not a market condition");
                return;
            }
            parsed.add(new PhasedPlanetTrait(id, conditionId, Math.max(0f, csv.number(row, "weight", 1f, id)),
                    csv.weights(row, "regions", id, null), csv.weights(row, "anomalies", id, null),
                    new HashSet<>(CsvRows.entries(ModCsv.text(row, "guaranteed_regions"))),
                    new HashSet<>(CsvRows.entries(ModCsv.text(row, "guaranteed_anomalies"))),
                    new HashSet<>(CsvRows.entries(ModCsv.text(row, "excludes")))));
        });
        return List.copyOf(parsed);
    }

    public static void localise() {
        SpecLocalisation.marketCondition(PHASE_DISPLACED_CONDITION_ID);
        for (PhasedPlanetTrait trait : TRAITS.get()) {
            SpecLocalisation.marketCondition(trait.conditionId());
        }
    }

    public static List<PhasedPlanetTrait> all() {
        return TRAITS.get();
    }

    static void use(List<PhasedPlanetTrait> loaded) {
        TRAITS.set(loaded == null ? List.of() : List.copyOf(loaded));
    }

    static int fewestFor(int tier) {
        if (tier >= FIRST_HIGH_TIER) {
            return 2;
        }
        return tier >= FIRST_MIDDLE_TIER ? 1 : 0;
    }

    static int countFor(int tier, Random random) {
        return fewestFor(tier) + random.nextInt(2);
    }

    public static boolean isTraitCondition(String conditionId) {
        return TRAITS.get().stream().anyMatch(trait -> trait.conditionId().equals(conditionId));
    }

    public static Map<String, List<String>> assign(List<String> planetIds, int tier, String regionId, Collection<String> anomalyIds,
                                                   Random random) {
        Map<String, List<PhasedPlanetTrait>> traitsByPlanet = new LinkedHashMap<>();
        planetIds.forEach(planetId -> traitsByPlanet.put(planetId, new ArrayList<>()));
        List<String> withoutGuarantee = new ArrayList<>(planetIds);
        for (PhasedPlanetTrait trait : TRAITS.get()) {
            if (!trait.guaranteedIn(regionId, anomalyIds)) {
                continue;
            }
            List<String> candidates = withoutGuarantee.isEmpty() ? planetsThatCanTake(trait, traitsByPlanet) : withoutGuarantee;
            if (candidates.isEmpty()) {
                continue;
            }
            String planetId = candidates.get(random.nextInt(candidates.size()));
            traitsByPlanet.get(planetId).add(trait);
            withoutGuarantee.remove(planetId);
        }
        Map<String, List<String>> conditionsByPlanet = new LinkedHashMap<>();
        traitsByPlanet.forEach((planetId, picked) -> {
            fill(picked, countFor(tier, random), regionId, anomalyIds, random);
            conditionsByPlanet.put(planetId, conditionIds(picked));
        });
        return conditionsByPlanet;
    }

    private static List<String> planetsThatCanTake(PhasedPlanetTrait trait, Map<String, List<PhasedPlanetTrait>> traitsByPlanet) {
        List<String> planets = new ArrayList<>();
        traitsByPlanet.forEach((planetId, picked) -> {
            if (!picked.contains(trait) && picked.stream().noneMatch(trait::conflictsWith)) {
                planets.add(planetId);
            }
        });
        return planets;
    }

    public static List<String> roll(int tier, String regionId, Collection<String> anomalyIds, Random random) {
        List<PhasedPlanetTrait> picked = new ArrayList<>();
        fill(picked, countFor(tier, random), regionId, anomalyIds, random);
        return conditionIds(picked);
    }

    private static List<String> conditionIds(List<PhasedPlanetTrait> traits) {
        return traits.stream().map(PhasedPlanetTrait::conditionId).toList();
    }

    private static void fill(List<PhasedPlanetTrait> picked, int wanted, String regionId, Collection<String> anomalyIds, Random random) {
        while (picked.size() < wanted) {
            List<PhasedPlanetTrait> candidates = TRAITS.get().stream()
                    .filter(trait -> !picked.contains(trait) && picked.stream().noneMatch(trait::conflictsWith))
                    .filter(trait -> trait.weightFor(regionId, anomalyIds) > 0f)
                    .toList();
            if (candidates.isEmpty()) {
                break;
            }
            picked.add(WeightedPick.pick(candidates, trait -> trait.weightFor(regionId, anomalyIds), random));
        }
    }
}
