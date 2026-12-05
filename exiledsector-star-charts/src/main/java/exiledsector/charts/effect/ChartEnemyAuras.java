package exiledsector.charts.effect;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ExiledSector;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.modifiers.ModifierLine;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class ChartEnemyAuras {

    public static final String PATH = ExiledSector.configPath("star_chart_enemy_auras.csv");
    private static final String HULL_ITEM_COLUMN = "hull_item";
    private static final String WEIGHT_COLUMN = "weight";
    private static final float DEFAULT_WEIGHT = 1f;
    private static final Logger LOG = Logger.getLogger(ChartEnemyAuras.class);
    private static final CsvTable<Map<String, Float>> WEIGHT_BY_HULL_ITEM = new CsvTable<>(PATH, HULL_ITEM_COLUMN, LOG, Map.of(),
            ChartEnemyAuras::parseTable);

    record Origin(String hullItemId) {
    }

    private ChartEnemyAuras() {
    }

    public static void load() {
        WEIGHT_BY_HULL_ITEM.load();
    }

    public static void register(JSONArray rows) throws JSONException {
        WEIGHT_BY_HULL_ITEM.register(rows);
    }

    public static void resetForTests() {
        WEIGHT_BY_HULL_ITEM.clear();
    }

    private static Map<String, Float> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Map<String, Float> weightByHullItem = new LinkedHashMap<>();
        CsvRows.forEachIdRow(rows, HULL_ITEM_COLUMN, (hullItemId, row) -> {
            float weight = csv.number(row, WEIGHT_COLUMN, DEFAULT_WEIGHT, hullItemId);
            if (weight > 0f) {
                weightByHullItem.put(hullItemId, weight);
            }
        });
        return Map.copyOf(weightByHullItem);
    }

    static boolean anyAvailable() {
        for (String hullItemId : WEIGHT_BY_HULL_ITEM.get().keySet()) {
            if (ItemDefinitions.get(hullItemId) != null) {
                return true;
            }
        }
        return false;
    }

    static Map<String, String> assign(List<FleetMemberAPI> members, int auraShips, Random random) {
        Map<String, Float> weights = WEIGHT_BY_HULL_ITEM.get();
        if (auraShips <= 0 || members == null || weights.isEmpty()) {
            return Map.of();
        }
        List<FleetMemberAPI> carriers = new ArrayList<>();
        for (FleetMemberAPI member : members) {
            if (member != null && member.getId() != null && !member.isFighterWing() && !member.isCivilian()) {
                carriers.add(member);
            }
        }
        Collections.shuffle(carriers, random);
        Map<String, String> hullItemIdByMemberId = new LinkedHashMap<>();
        for (FleetMemberAPI carrier : carriers.subList(0, Math.min(auraShips, carriers.size()))) {
            hullItemIdByMemberId.put(carrier.getId(), pick(weights, random));
        }
        return hullItemIdByMemberId;
    }

    private static String pick(Map<String, Float> weights, Random random) {
        float total = 0f;
        for (float weight : weights.values()) {
            total += weight;
        }
        float roll = random.nextFloat() * total;
        String picked = null;
        for (Map.Entry<String, Float> entry : weights.entrySet()) {
            picked = entry.getKey();
            roll -= entry.getValue();
            if (roll < 0f) {
                break;
            }
        }
        return picked;
    }

    static List<SkillTypeEffect> effects(String hullItemId, HullSize hullSize) {
        ItemDefinition definition = hullItemId == null ? null : ItemDefinitions.get(hullItemId);
        if (definition == null) {
            return List.of();
        }
        List<SkillTypeEffect> effects = new ArrayList<>();
        for (PoolEntry entry : definition.pool()) {
            for (ModifierLine line : entry.modifier().lines()) {
                SkillEffect effect = effectNamed(line.effectName());
                if (effect != null) {
                    effects.add(new SkillTypeEffect(effect, line.valueFor((line.min() + line.max()) / 2f, hullSize)));
                }
            }
        }
        return effects;
    }

    static String displayName(String hullItemId) {
        ItemDefinition definition = ItemDefinitions.get(hullItemId);
        return definition == null ? null : definition.displayName();
    }

    private static SkillEffect effectNamed(String effectName) {
        try {
            return SkillEffect.byName(effectName);
        } catch (IllegalArgumentException e) {
            LOG.warn("[ExiledSector] Skipping the unknown effect " + effectName + " on an enemy aura from " + PATH);
            return null;
        }
    }
}
