package exiledsector.skills.npc.splash;

import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.skills.npc.level.NpcBuildQuality;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class NpcSplashRates {

    public static final String DATA_PATH = "data/config/exiledSector/npc_splash_rates.csv";
    public static final String SOURCE_COLUMN = "source";
    public static final String DEFAULT_SOURCE = "default";
    public static final String AUTOMATED_SOURCE = "fleet:automated";
    public static final String FLEET_TYPE_PREFIX = "fleet_type:";
    public static final String FACTION_PREFIX = "faction:";
    public static final String THEME_PREFIX = "theme:";
    public static final int HIGHEST_TIER = 3;
    static final float LOW_QUALITY_CHANCE_MULT = 1.5f;
    static final int LOWEST_QUALITY_TIER_CAP = 1;
    private static final String SHIP_CHANCE_COLUMN = "ship_chance";
    private static final String MAX_TIER_COLUMN = "max_tier";
    private static final Logger LOG = Logger.getLogger(NpcSplashRates.class);
    private static final CsvTable<Map<String, Rate>> RATES_BY_SOURCE = new CsvTable<>(DATA_PATH, SOURCE_COLUMN, LOG, Map.of(),
            NpcSplashRates::parseTable);

    public record Rate(float shipChance, int maxTier) {

        public static final Rate NONE = new Rate(0f, -1);
    }

    public record FleetToSplash(String factionId, String fleetType, String themeId, boolean automated, NpcBuildQuality buildQuality,
                                float fleetQuality, Integer inflaterMaxTier) {
    }

    private NpcSplashRates() {
    }

    public static void load() {
        RATES_BY_SOURCE.load();
    }

    private static Map<String, Rate> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Map<String, Rate> ratesBySource = new HashMap<>();
        CsvRows.forEachIdRow(rows, SOURCE_COLUMN, (source, row) -> {
            float shipChance = CsvRows.chance(ModCsv.text(row, SHIP_CHANCE_COLUMN), source, SHIP_CHANCE_COLUMN, DATA_PATH, LOG);
            int maxTier = csv.integer(row, MAX_TIER_COLUMN, HIGHEST_TIER, source);
            ratesBySource.put(source, new Rate(Math.min(1f, shipChance), Math.max(0, Math.min(HIGHEST_TIER, maxTier))));
        });
        return Collections.unmodifiableMap(ratesBySource);
    }

    public static Rate of(FleetToSplash fleet) {
        Map<String, Rate> ratesBySource = RATES_BY_SOURCE.get();
        Rate rate = null;
        for (String source : sourcesOf(fleet)) {
            Rate sourceRate = ratesBySource.get(source);
            if (sourceRate == null) {
                continue;
            }
            if (sourceRate.shipChance() <= 0f) {
                return Rate.NONE;
            }
            rate = rate == null ? sourceRate : new Rate(Math.max(rate.shipChance(), sourceRate.shipChance()), Math.min(rate.maxTier(),
                    sourceRate.maxTier()));
        }
        if (rate == null) {
            rate = ratesBySource.getOrDefault(DEFAULT_SOURCE, Rate.NONE);
        }
        if (rate.shipChance() <= 0f) {
            return Rate.NONE;
        }
        float qualityMult = fleet.buildQuality() == NpcBuildQuality.LOW ? LOW_QUALITY_CHANCE_MULT : 1f;
        int maxTier = Math.min(rate.maxTier(), qualityTierCap(fleet.fleetQuality()));
        if (fleet.inflaterMaxTier() != null) {
            maxTier = Math.min(maxTier, fleet.inflaterMaxTier());
        }
        return maxTier < 0 ? Rate.NONE : new Rate(Math.min(1f, rate.shipChance() * qualityMult), maxTier);
    }

    static int qualityTierCap(float fleetQuality) {
        return Math.max(LOWEST_QUALITY_TIER_CAP, Math.min(HIGHEST_TIER, Math.round(fleetQuality * HIGHEST_TIER)));
    }

    private static List<String> sourcesOf(FleetToSplash fleet) {
        List<String> sources = new ArrayList<>();
        if (fleet.automated()) {
            sources.add(AUTOMATED_SOURCE);
        }
        addPrefixed(sources, FLEET_TYPE_PREFIX, fleet.fleetType());
        addPrefixed(sources, FACTION_PREFIX, fleet.factionId());
        addPrefixed(sources, THEME_PREFIX, fleet.themeId());
        return sources;
    }

    private static void addPrefixed(List<String> sources, String prefix, String id) {
        if (id != null && !id.isEmpty()) {
            sources.add(prefix + id);
        }
    }
}
