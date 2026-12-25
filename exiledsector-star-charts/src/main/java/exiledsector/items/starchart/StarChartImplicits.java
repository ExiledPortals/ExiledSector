package exiledsector.items.starchart;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.Seeds;
import exiledsector.data.CsvRows;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.modifier.ItemImplicits;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.Modifier;
import exiledsector.items.modifier.ModifierLine;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;

public final class StarChartImplicits {

    public static final String DATA_PATH = ExiledSector.configPath("star_chart_implicits.csv");
    static final String SYSTEM_TYPE_COLUMN = "system_type";
    private static final long IMPLICIT_SEED_SALT = 0x43484152544D50L;
    private static final Logger LOG = Logger.getLogger(StarChartImplicits.class);
    private static final AtomicReference<Loaded> LOADED = new AtomicReference<>();

    private record Loaded(Map<String, List<Modifier>> bySystemType, List<Modifier> corruptionPool) {
    }

    private StarChartImplicits() {
    }

    public static void load() {
        ModCsv.load(SYSTEM_TYPE_COLUMN, DATA_PATH, LOG, StarChartImplicits::register);
    }

    public static void register(JSONArray rows) throws JSONException {
        Map<String, List<Modifier>> bySystemType = new LinkedHashMap<>();
        CsvRows.forEachRow(rows, DATA_PATH, LOG, (index, row) -> {
            String systemType = StarChartDefinitions.normalisedSystemType(ModCsv.text(row, SYSTEM_TYPE_COLUMN));
            if (systemType == null) {
                throw new IllegalArgumentException(StarChartDefinitions.systemTypeProblem("the row", ModCsv.text(row, SYSTEM_TYPE_COLUMN)));
            }
            List<Modifier> implicits = parseImplicits(ModCsv.text(row, "implicits"));
            if (bySystemType.putIfAbsent(systemType, implicits) != null) {
                throw new IllegalArgumentException(systemType + " is listed more than once");
            }
        });
        Map<String, Modifier> distinctById = new LinkedHashMap<>();
        bySystemType.values().forEach(implicits -> implicits.forEach(implicit -> distinctById.putIfAbsent(implicit.id(), implicit)));
        LOADED.set(new Loaded(Collections.unmodifiableMap(bySystemType), List.copyOf(distinctById.values())));
    }

    private static List<Modifier> parseImplicits(String implicitsText) {
        List<Modifier> implicits = new ArrayList<>();
        for (String entryText : CsvRows.entries(implicitsText)) {
            Modifier implicit = ItemImplicits.referencedImplicit(entryText, ModifierScope.STAR_CHART);
            for (Modifier existing : implicits) {
                if (existing.id().equals(implicit.id())) {
                    throw new IllegalArgumentException(implicit.id() + " is listed more than once");
                }
            }
            implicits.add(implicit);
        }
        return List.copyOf(implicits);
    }

    public static boolean isLoaded() {
        return LOADED.get() != null;
    }

    public static List<Modifier> forSystemType(String systemType) {
        Loaded loaded = LOADED.get();
        if (loaded == null || systemType == null) {
            return List.of();
        }
        return loaded.bySystemType().getOrDefault(systemType, List.of());
    }

    public static List<Modifier> corruptionPool() {
        Loaded loaded = LOADED.get();
        return loaded == null ? List.of() : loaded.corruptionPool();
    }

    static Modifier anyById(String modifierId) {
        return Modifier.byId(corruptionPool(), modifierId);
    }

    static ModifierLine line(String systemType, String effectName) {
        return Modifier.lineIn(forSystemType(systemType), effectName);
    }

    static List<RolledModifier> roll(String systemType, long seed) {
        List<Modifier> implicits = forSystemType(systemType);
        if (implicits.isEmpty()) {
            return List.of();
        }
        Random random = Seeds.random(seed ^ IMPLICIT_SEED_SALT);
        List<RolledModifier> rolled = new ArrayList<>(implicits.size());
        for (Modifier implicit : implicits) {
            rolled.add(RolledModifier.roll(implicit, random));
        }
        return List.copyOf(rolled);
    }
}
