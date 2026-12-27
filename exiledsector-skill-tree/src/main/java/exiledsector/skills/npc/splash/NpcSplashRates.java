package exiledsector.skills.npc.splash;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.skills.npc.elitefleet.NpcElitePlans;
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

    public static final String DATA_PATH = ExiledSector.configPath("npc_splash_rates.csv");
    public static final String SOURCE_COLUMN = "source";
    public static final String DEFAULT_SOURCE = "default";
    public static final String AUTOMATED_SOURCE = "fleet:automated";
    public static final String FLEET_TYPE_PREFIX = "fleet_type:";
    public static final String FACTION_PREFIX = "faction:";
    public static final int HIGHEST_TIER = 3;
    static final float LOW_QUALITY_CHANCE_MULT = 1.5f;
    static final int LOWEST_QUALITY_TIER_CAP = 1;
    public static final int VANILLA_ELIGIBLE_WEAPONS = 84;
    static final float LOADED_WEAPONS_MULT_CAP = 2f;
    static final float LOADED_WEAPONS_SHARE_AT_CAP = 4f;
    private static final String SHIP_CHANCE_COLUMN = "ship_chance";
    private static final String MAX_TIER_COLUMN = "max_tier";
    private static final Logger LOG = Logger.getLogger(NpcSplashRates.class);
    private static final CsvTable<Map<String, Rate>> RATES_BY_SOURCE = new CsvTable<>(DATA_PATH, SOURCE_COLUMN, LOG, Map.of(),
            NpcSplashRates::parseTable);

    public record Rate(float shipChance, int maxTier) {

        public static final Rate NONE = new Rate(0f, -1);
    }

    public record FleetToSplash(String factionId, String fleetType, String elitePlanId, boolean automated, NpcBuildQuality buildQuality,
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
        if (forbids(fleet)) {
            return Rate.NONE;
        }
        Rate rowRate = rowRate(fleet);
        Float planChance = planSplashChance(fleet);
        float shipChance = planChance != null ? planChance : rowRate.shipChance();
        if (shipChance <= 0f) {
            return Rate.NONE;
        }
        float qualityMult = fleet.buildQuality() == NpcBuildQuality.LOW ? LOW_QUALITY_CHANCE_MULT : 1f;
        int maxTier = Math.min(rowRate.maxTier(), qualityTierCap(fleet.fleetQuality()));
        if (fleet.inflaterMaxTier() != null) {
            maxTier = Math.min(maxTier, fleet.inflaterMaxTier());
        }
        return maxTier < 0 ? Rate.NONE : new Rate(Math.min(1f, shipChance * qualityMult), maxTier);
    }

    public static boolean forbids(FleetToSplash fleet) {
        Map<String, Rate> ratesBySource = RATES_BY_SOURCE.get();
        Float planChance = planSplashChance(fleet);
        if (planChance != null && planChance <= 0f) {
            return true;
        }
        boolean matched = false;
        for (String source : sourcesOf(fleet)) {
            Rate sourceRate = ratesBySource.get(source);
            if (sourceRate != null && sourceRate.shipChance() <= 0f) {
                return true;
            }
            matched |= sourceRate != null;
        }
        Rate defaultRate = ratesBySource.get(DEFAULT_SOURCE);
        return !matched && defaultRate != null && defaultRate.shipChance() <= 0f;
    }

    private static Rate rowRate(FleetToSplash fleet) {
        Map<String, Rate> ratesBySource = RATES_BY_SOURCE.get();
        Rate rate = null;
        for (String source : sourcesOf(fleet)) {
            Rate sourceRate = ratesBySource.get(source);
            if (sourceRate != null) {
                rate = rate == null ? sourceRate : new Rate(Math.max(rate.shipChance(), sourceRate.shipChance()), Math.min(rate.maxTier(),
                        sourceRate.maxTier()));
            }
        }
        return rate != null ? rate : ratesBySource.getOrDefault(DEFAULT_SOURCE, new Rate(0f, HIGHEST_TIER));
    }

    private static Float planSplashChance(FleetToSplash fleet) {
        NpcElitePlan elitePlan = fleet.elitePlanId() == null ? null : NpcElitePlans.byId(fleet.elitePlanId());
        return elitePlan == null ? null : elitePlan.splashChance();
    }

    public static float scaledByLoadedWeapons(float shipChance, int eligibleWeapons) {
        float loadedShare = eligibleWeapons / (float) VANILLA_ELIGIBLE_WEAPONS;
        float mult = 1f + (LOADED_WEAPONS_MULT_CAP - 1f) * (loadedShare - 1f) / (LOADED_WEAPONS_SHARE_AT_CAP - 1f);
        return Math.min(1f, shipChance * Math.max(1f, Math.min(LOADED_WEAPONS_MULT_CAP, mult)));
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
        return sources;
    }

    private static void addPrefixed(List<String> sources, String prefix, String id) {
        if (id != null && !id.isEmpty()) {
            sources.add(prefix + id);
        }
    }
}
