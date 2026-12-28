package exiledsector.skills.npc.faction;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

public final class NpcFactionTech {

    public static final String DATA_PATH = ExiledSector.configPath("npc_faction_tech.csv");
    public static final String FACTION_COLUMN = "faction";
    static final String TECH_COLUMN = "tech";
    static final String MARKET_COLUMN = "market";
    public static final float MIN_POSITION = 0f;
    public static final float MAX_POSITION = 100f;
    private static final Map<HullSize, Float> WEIGHT_BY_HULL_SIZE = Map.of(HullSize.FRIGATE, 1f, HullSize.DESTROYER, 2f, HullSize.CRUISER, 3f,
            HullSize.CAPITAL_SHIP, 4f);
    private static final Logger LOG = Logger.getLogger(NpcFactionTech.class);
    private static final CsvTable<Map<String, FactionOverride>> OVERRIDE_BY_FACTION = new CsvTable<>(DATA_PATH, FACTION_COLUMN, LOG, Map.of(),
            NpcFactionTech::parseTable);

    public record FactionOverride(Float position, Boolean market) {
    }

    public record Reading(Map<NpcTechLevel, Float> shares, Float position) {

        public Reading {
            shares = Map.copyOf(shares);
        }
    }

    private NpcFactionTech() {
    }

    public static void load() {
        OVERRIDE_BY_FACTION.load();
        NexerelinMarketFactions.load();
    }

    private static Map<String, FactionOverride> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Map<String, FactionOverride> overrides = new HashMap<>();
        CsvRows.forEachIdRow(rows, FACTION_COLUMN, (factionId, row) -> {
            String positionText = ModCsv.text(row, TECH_COLUMN);
            Float position = positionText.isEmpty() ? null : parsePosition(positionText);
            if (!positionText.isEmpty() && position == null) {
                csv.skipRow(factionId, "its tech '" + positionText + "' is not a number from 0 to 100");
                return;
            }
            Boolean market = csv.optionalFlag(row, MARKET_COLUMN, factionId);
            if (position != null || market != null) {
                overrides.put(factionId, new FactionOverride(position, market));
            }
        });
        return Map.copyOf(overrides);
    }

    public static Float parsePosition(String positionText) {
        try {
            float position = Float.parseFloat(positionText.trim());
            return position >= MIN_POSITION && position <= MAX_POSITION ? position : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static FactionOverride overrideFor(String factionId) {
        return factionId == null ? null : OVERRIDE_BY_FACTION.get().get(factionId);
    }

    public static boolean isMarketFaction(String factionId) {
        FactionOverride override = overrideFor(factionId);
        if (override != null && override.market() != null) {
            return override.market();
        }
        return NexerelinMarketFactions.contains(factionId);
    }

    public static Float positionOf(String factionId, Collection<ShipHullSpecAPI> knownCombatHulls) {
        FactionOverride override = overrideFor(factionId);
        return override != null && override.position() != null ? override.position() : read(knownCombatHulls).position();
    }

    public static Reading read(Collection<ShipHullSpecAPI> knownCombatHulls) {
        Map<NpcTechLevel, Float> weights = new EnumMap<>(NpcTechLevel.class);
        float totalWeight = 0f;
        for (ShipHullSpecAPI hullSpec : knownCombatHulls) {
            NpcTechLevel techLevel = NpcHullTech.of(hullSpec);
            Float weight = WEIGHT_BY_HULL_SIZE.get(hullSpec.getHullSize());
            if (techLevel != null && weight != null) {
                weights.merge(techLevel, weight, Float::sum);
                totalWeight += weight;
            }
        }
        Map<NpcTechLevel, Float> shares = new EnumMap<>(NpcTechLevel.class);
        float position = 0f;
        for (NpcTechLevel techLevel : NpcTechLevel.values()) {
            float share = totalWeight <= 0f ? 0f : weights.getOrDefault(techLevel, 0f) / totalWeight;
            shares.put(techLevel, share);
            position += share * techLevel.position();
        }
        return new Reading(shares, totalWeight <= 0f ? null : position);
    }
}
