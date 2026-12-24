package exiledsector.charts.generation;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import exiledsector.ExiledSector;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.content.ChartFleetMarks;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.ModCsv;
import exiledsector.items.drop.CraftingDrops;
import exiledsector.items.ItemTraits;
import exiledsector.loot.FleetLevelRange;
import exiledsector.skills.skilleffect.render.Fade;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ChartTiers {

    public static final int LOWEST_TIER = ItemTraits.LOWEST_TIER;
    public static final int HIGHEST_DROP_TIER = ItemTraits.HIGHEST_DROP_TIER;
    public static final int HIGHEST_TIER = ItemTraits.HIGHEST_TIER;
    public static final String PATH = ExiledSector.configPath("star_chart_tiers.csv");
    static final String TIER_COLUMN = "tier";
    private static final Logger LOG = Logger.getLogger(ChartTiers.class);
    static final float MAX_COLONY_ITEM_CHANCE = 1f;
    static final int BOSS_EXTRA_LEVELS = 1;
    static final String TREE_SHARE_COLUMN = "tree_share";
    static final String CRAFTING_RARITY_COLUMN = "crafting_rarity";
    static final String ATLAS_POINT_CAP_COLUMN = "atlas_point_cap";
    private static final CsvTable<Tiers> TIERS = new CsvTable<>(PATH, TIER_COLUMN, LOG, Tiers.EMPTY, ChartTiers::parseTable);

    private record ChartTierExtras(float colonyItemChance, float treeShare, float craftingRarity, int atlasPointCap) {
        static final ChartTierExtras MISSING = new ChartTierExtras(0f, 1f, CraftingDrops.BASE_RARITY, AtlasState.MAX_ATLAS_SKILL_POINTS);
    }

    private record Tiers(Map<Integer, ChartTier> byTier, Map<Integer, ChartTierExtras> extrasByTier) {
        static final Tiers EMPTY = new Tiers(Map.of(), Map.of());
    }

    private ChartTiers() {
    }

    public static void load() {
        ModCsv.load(TIER_COLUMN, PATH, LOG, ChartTiers::register);
    }

    public static void register(JSONArray rows) throws JSONException {
        TIERS.register(rows);
        warnAboutMissingTiers();
    }

    private static Tiers parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Map<Integer, ChartTier> loaded = new HashMap<>();
        Map<Integer, ChartTierExtras> loadedExtras = new HashMap<>();
        ModCsv.forEach(rows, (index, row) -> {
            String rowLabel = "row " + (index + 1);
            int tier = csv.integer(row, TIER_COLUMN, 0, rowLabel);
            if (!isValid(tier)) {
                if (!ModCsv.text(row, TIER_COLUMN).isEmpty()) {
                    csv.skipRow(rowLabel, "tier must be " + LOWEST_TIER + " to " + HIGHEST_TIER);
                }
                return;
            }
            ChartTier fallback = ChartTier.fallback(tier);
            String label = "tier " + tier;
            loaded.put(tier, new ChartTier(tier,
                    csv.number(row, "fleet_size", fallback.fleetSize(), label),
                    csv.integer(row, "fleets_min", fallback.fleetsMin(), label),
                    csv.integer(row, "fleets_max", fallback.fleetsMax(), label),
                    csv.integer(row, "officer_level_bonus", fallback.officerLevelBonus(), label),
                    csv.integer(row, "officer_count_bonus", fallback.officerCountBonus(), label),
                    csv.number(row, "fleet_quality", fallback.fleetQuality(), label),
                    csv.integer(row, "level_min", fallback.levelMin(), label),
                    csv.integer(row, "level_max", fallback.levelMax(), label),
                    csv.number(row, "cache_budget", fallback.cacheBudget(), label),
                    csv.number(row, "domain_budget", fallback.domainBudget(), label),
                    csv.number(row, "station_budget", fallback.stationBudget(), label),
                    csv.number(row, "derelict_budget", fallback.derelictBudget(), label),
                    csv.flag(row, "boss", fallback.boss(), label),
                    csv.number(row, "boss_size", fallback.bossSize(), label)));
            float colonyItemChance = csv.number(row, "colony_item_chance", 0f, label);
            if (colonyItemChance < 0f || colonyItemChance > MAX_COLONY_ITEM_CHANCE) {
                csv.problem(label, "colony_item_chance", colonyItemChance + " is outside 0 to 1 (a fraction, so 0.04 is 4%)");
            }
            float treeShare = csv.number(row, TREE_SHARE_COLUMN, 1f, label);
            if (treeShare < 0f || treeShare > 1f) {
                csv.problem(label, TREE_SHARE_COLUMN, treeShare + " is outside 0 to 1 (a fraction, so 0.5 is 50%)");
            }
            float craftingRarity = csv.number(row, CRAFTING_RARITY_COLUMN, CraftingDrops.BASE_RARITY, label);
            if (craftingRarity < 0f) {
                csv.problem(label, CRAFTING_RARITY_COLUMN, craftingRarity + " is below 0");
            }
            int atlasPointCap = csv.integer(row, ATLAS_POINT_CAP_COLUMN, AtlasState.MAX_ATLAS_SKILL_POINTS, label);
            if (atlasPointCap < 0 || atlasPointCap > AtlasState.MAX_ATLAS_SKILL_POINTS) {
                csv.problem(label, ATLAS_POINT_CAP_COLUMN, atlasPointCap + " is outside 0 to " + AtlasState.MAX_ATLAS_SKILL_POINTS);
            }
            loadedExtras.put(tier, new ChartTierExtras(Math.max(0f, Math.min(MAX_COLONY_ITEM_CHANCE, colonyItemChance)),
                    Fade.unit(treeShare), Math.max(0f, craftingRarity), Math.max(0, Math.min(AtlasState.MAX_ATLAS_SKILL_POINTS, atlasPointCap))));
        });
        return new Tiers(Map.copyOf(loaded), Map.copyOf(loadedExtras));
    }

    private static void warnAboutMissingTiers() {
        List<Integer> missing = new ArrayList<>();
        for (int tier = LOWEST_TIER; tier <= HIGHEST_TIER; tier++) {
            if (!TIERS.get().byTier().containsKey(tier)) {
                missing.add(tier);
            }
        }
        if (!missing.isEmpty()) {
            LOG.warn(ExiledSector.LOG_PREFIX + PATH + " has no row for tier(s) " + missing + "; those tiers use built-in values and have no colony item chance");
        }
    }

    public static float treeShare(int tier) {
        return extrasAt(tier).treeShare();
    }

    public static float craftingRarity(int tier) {
        return extrasAt(tier).craftingRarity();
    }

    public static int atlasPointCap(int tier) {
        return extrasAt(tier).atlasPointCap();
    }

    public static float colonyItemChance(int tier) {
        return extrasAt(tier).colonyItemChance();
    }

    private static ChartTierExtras extrasAt(int tier) {
        return TIERS.get().extrasByTier().getOrDefault(clamp(tier), ChartTierExtras.MISSING);
    }

    public static int tierForLevel(int level) {
        int matchingTier = LOWEST_TIER;
        for (int tier = LOWEST_TIER; tier <= HIGHEST_DROP_TIER; tier++) {
            if (forTier(tier).levelMin() <= level) {
                matchingTier = tier;
            }
        }
        return matchingTier;
    }

    public static int clamp(int tier) {
        return ItemTraits.clampTier(tier);
    }

    public static int clampDropTier(int tier) {
        return Math.min(HIGHEST_DROP_TIER, clamp(tier));
    }

    public static boolean isValid(int tier) {
        return tier >= LOWEST_TIER && tier <= HIGHEST_TIER;
    }

    public static ChartTier forTier(int tier) {
        int clamped = clamp(tier);
        ChartTier loaded = TIERS.get().byTier().get(clamped);
        return loaded != null ? loaded : ChartTier.fallback(clamped);
    }

    public static ChartTier adjusted(int tier, ChartGenContext context) {
        return (context == null ? ChartGenContext.none() : context).adjust(forTier(tier));
    }

    public static FleetLevelRange fleetStrengthRangeFor(MemoryAPI fleetMemory) {
        Integer storedTier = ChartFleetMarks.tierOrNull(fleetMemory);
        if (storedTier == null) {
            return null;
        }
        ChartTier tier = forTier(storedTier);
        int bonus = Math.max(0, ChartFleetMarks.strengthBonus(fleetMemory));
        int extraLevels = ChartFleetMarks.hasBossMark(fleetMemory) ? BOSS_EXTRA_LEVELS : 0;
        float treeShare = extraLevels > 0 ? 1f : treeShare(tier.tier());
        return new FleetLevelRange(scaledLevel(tier.levelMin(), bonus), scaledLevel(tier.levelMax(), bonus), extraLevels, treeShare);
    }

    static int scaledLevel(int level, int strengthBonusPercent) {
        return Math.round(level * (1f + strengthBonusPercent / ChartTier.PERCENT));
    }
}
