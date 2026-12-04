package exiledsector.items.modifier;

import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.items.ItemType;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CorruptionImplicitPool {

    public static final String IMPLICIT_COLUMN = "implicit";
    private final ItemType itemType;
    private final Logger log;
    private final CsvTable<Loaded> implicits;

    private record Loaded(List<Modifier> implicits, Map<String, CorruptionTier> tiersById) {

        static final Loaded EMPTY = new Loaded(List.of(), Map.of());
    }

    public CorruptionImplicitPool(String dataPath, ItemType itemType, Logger log) {
        this.itemType = itemType;
        this.log = log;
        this.implicits = new CsvTable<>(dataPath, IMPLICIT_COLUMN, log, Loaded.EMPTY, (csv, rows) -> parseImplicits(rows));
    }

    public void load() {
        implicits.load();
    }

    public void register(JSONArray rows) throws JSONException {
        implicits.register(rows);
    }

    private Loaded parseImplicits(JSONArray rows) throws JSONException {
        Map<String, Modifier> byId = new LinkedHashMap<>();
        Map<String, CorruptionTier> tiersById = new LinkedHashMap<>();
        CsvRows.forEachRow(rows, implicits.path(), log, (index, row) -> {
            Modifier base = ItemImplicits.referencedImplicit(ModCsv.text(row, IMPLICIT_COLUMN), itemType);
            CorruptionTier firstTier = firstTier(row);
            Map<CorruptionTier, Modifier> tiers = new EnumMap<>(CorruptionTier.class);
            tiers.put(firstTier, base);
            for (CorruptionTier tier : firstTier.above()) {
                String overrideText = ModCsv.text(row, tier.overrideColumn());
                tiers.put(tier, overrideText.isEmpty() ? tier.scaledFrom(firstTier, base) : ItemImplicits.referencedImplicit(overrideText, itemType));
            }
            for (Modifier tiered : tiers.values()) {
                if (byId.containsKey(tiered.id()) || tiers.values().stream().filter(other -> other.id().equals(tiered.id())).count() > 1) {
                    throw new IllegalArgumentException(tiered.id() + " is listed more than once");
                }
            }
            tiers.forEach((tier, tiered) -> {
                byId.put(tiered.id(), tiered);
                tiersById.put(tiered.id(), tier);
            });
        });
        return new Loaded(List.copyOf(byId.values()), Map.copyOf(tiersById));
    }

    private static CorruptionTier firstTier(JSONObject row) {
        String firstTierText = ModCsv.text(row, CorruptionTier.FIRST_TIER_COLUMN);
        CorruptionTier firstTier = CorruptionTier.byNumberOrNull(firstTierText);
        if (firstTier == null) {
            throw new IllegalArgumentException("\"" + firstTierText + "\" is not a corruption tier");
        }
        for (CorruptionTier tier : CorruptionTier.values()) {
            if (tier.number() <= firstTier.number() && tier != CorruptionTier.FIRST && !ModCsv.text(row, tier.overrideColumn()).isEmpty()) {
                throw new IllegalArgumentException(tier.overrideColumn() + " is filled on a row that starts at tier " + firstTier.number());
            }
        }
        return firstTier;
    }

    public List<Modifier> implicits() {
        return implicits.get().implicits();
    }

    public CorruptionTier tierOf(String modifierId) {
        return modifierId == null ? CorruptionTier.FIRST : implicits.get().tiersById().getOrDefault(modifierId, CorruptionTier.FIRST);
    }

    public Modifier byId(String modifierId) {
        return Modifier.byId(implicits(), modifierId);
    }

    public ModifierLine line(String effectName) {
        return Modifier.lineIn(implicits(), effectName);
    }

    public void clear() {
        implicits.clear();
    }
}
