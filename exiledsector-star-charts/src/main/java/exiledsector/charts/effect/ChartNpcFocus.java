package exiledsector.charts.effect;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.charts.ChartIds;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.data.CsvRows;
import exiledsector.data.EnumKeys;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

public final class ChartNpcFocus {

    static final String DATA_PATH = ExiledSector.configPath("star_chart_npc_focus.csv");
    private static final String STAT_COLUMN = "stat";
    private static final String RAISED_COLUMN = "raised";
    private static final String LOWERED_COLUMN = "lowered";
    private static final Logger LOG = Logger.getLogger(ChartNpcFocus.class);
    private static final AtomicReference<Table> TABLE = new AtomicReference<>(Table.EMPTY);

    record Table(Map<ChartFleetStat, Map<String, Float>> focusWhenRaised, Map<ChartFleetStat, Map<String, Float>> focusWhenLowered) {
        static final Table EMPTY = new Table(Map.of(), Map.of());
    }

    private ChartNpcFocus() {
    }

    public static void load() {
        ModCsv.load(STAT_COLUMN, DATA_PATH, LOG, ChartNpcFocus::register);
    }

    public static void register(JSONArray rows) throws JSONException {
        Map<ChartFleetStat, Map<String, Float>> focusWhenRaised = new EnumMap<>(ChartFleetStat.class);
        Map<ChartFleetStat, Map<String, Float>> focusWhenLowered = new EnumMap<>(ChartFleetStat.class);
        ModCsv.forEach(rows, (index, row) -> {
            String statId = ModCsv.text(row, STAT_COLUMN);
            ChartFleetStat stat = EnumKeys.parse(ChartFleetStat.class, statId);
            if (stat == null) {
                LOG.warn("Ignoring row " + index + " in " + DATA_PATH + ": unknown chart fleet stat '" + statId + "'");
                return;
            }
            putIfAny(focusWhenRaised, stat, parseFocus(statId, ModCsv.text(row, RAISED_COLUMN)));
            putIfAny(focusWhenLowered, stat, parseFocus(statId, ModCsv.text(row, LOWERED_COLUMN)));
        });
        TABLE.set(new Table(Map.copyOf(focusWhenRaised), Map.copyOf(focusWhenLowered)));
    }

    public static void clear() {
        TABLE.set(Table.EMPTY);
    }

    static Table table() {
        return TABLE.get();
    }

    private static void putIfAny(Map<ChartFleetStat, Map<String, Float>> focusByStat, ChartFleetStat stat, Map<String, Float> focus) {
        if (!focus.isEmpty()) {
            focusByStat.put(stat, Map.copyOf(focus));
        }
    }

    static Map<String, Float> parseFocus(String statId, String focusText) {
        Map<String, Float> weightByTag = new LinkedHashMap<>();
        for (String entry : CsvRows.entries(focusText)) {
            String[] parts = entry.split(CsvRows.WEIGHT_SEPARATOR);
            String tag = parts[0].trim();
            float weight = parts.length == 2 ? CsvRows.numberOrNaN(parts[1].trim()) : Float.NaN;
            if (tag.isEmpty() || Float.isNaN(weight) || weight <= 0f) {
                LOG.warn("Ignoring focus '" + entry.trim() + "' for " + statId + " in " + DATA_PATH + ": expected tag:weight with a positive weight");
                continue;
            }
            weightByTag.put(tag, weight);
        }
        return weightByTag;
    }

    public static void grant(CampaignFleetAPI fleet, ChartGenContext context) {
        if (fleet == null || context == null) {
            return;
        }
        String encoded = encode(focusFor(context.fleetStatMults()));
        if (!encoded.isEmpty()) {
            fleet.getMemoryWithoutUpdate().set(ChartIds.NPC_FOCUS_MEMORY_KEY, encoded);
        }
    }

    public static Map<String, Float> of(MemoryAPI fleetMemory) {
        return fleetMemory == null ? Map.of() : decode(fleetMemory.getString(ChartIds.NPC_FOCUS_MEMORY_KEY));
    }

    static Map<String, Float> focusFor(Map<ChartFleetStat, Float> statMults) {
        Table table = TABLE.get();
        Map<String, Float> weightByTag = new LinkedHashMap<>();
        statMults.forEach((stat, mult) -> {
            Map<String, Float> focus = mult > 1f ? table.focusWhenRaised().get(stat) : mult < 1f ? table.focusWhenLowered().get(stat) : null;
            if (focus != null) {
                focus.forEach((tag, weight) -> weightByTag.merge(tag, weight, Math::max));
            }
        });
        return weightByTag;
    }

    static String encode(Map<String, Float> weightByTag) {
        List<String> entries = new ArrayList<>();
        weightByTag.forEach((tag, weight) -> entries.add(tag + CsvRows.WEIGHT_SEPARATOR + weight));
        return String.join(CsvRows.LIST_SEPARATOR, entries);
    }

    static Map<String, Float> decode(String encoded) {
        if (encoded == null || encoded.isEmpty()) {
            return Map.of();
        }
        Map<String, Float> weightByTag = new LinkedHashMap<>();
        for (String entry : encoded.split(CsvRows.LIST_SEPARATOR)) {
            String[] parts = entry.split(CsvRows.WEIGHT_SEPARATOR);
            float weight = parts.length == 2 ? CsvRows.numberOrNaN(parts[1]) : Float.NaN;
            if (!parts[0].isEmpty() && !Float.isNaN(weight) && weight > 0f) {
                weightByTag.put(parts[0], weight);
            }
        }
        return Map.copyOf(weightByTag);
    }
}
