package exiledsector.skills.npc.level;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.VariantTags;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.loot.FleetDifficulties;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.skilleffect.render.Fade;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

public final class NpcLevelCaps {

    public static final int UNCAPPED = Integer.MAX_VALUE;
    public static final int BOUNTY_TOP_CAP = 25;
    public static final int BOUNTY_FLAGSHIP_LEVELS = 3;
    public static final String TAG_PREFIX = "exiledSector_npcLevelCap|";
    public static final String RECOVERY_TAG_PREFIX = "exiledSector_npcTreeRecovery|";
    public static final String ELITE_TAG_PREFIX = "exiledSector_npcElite|";
    public static final String FIXED_LEVEL_MEMORY_KEY = "$exiledSector_npcFixedLevel";
    static final String DATA_PATH = ExiledSector.configPath("npc_levels.csv");
    private static final String ID_COLUMN = "id";
    private static final String CATEGORY_COLUMN = "category";
    private static final String CAP_COLUMN = "cap";
    private static final String MIN_COLUMN = "min";
    private static final String MODE_COLUMN = "mode";
    private static final String KEEP_TREE_COLUMN = "keep_tree";
    private static final String ELITE_COLUMN = "elite";
    private static final int FULL_ELITE_PERCENT = 100;
    private static final String MODE_FIXED = "fixed";
    private static final String MODE_PLAYER = "player";
    private static final String KEEP = "keep";
    private static final String WIPE = "wipe";
    private static final Logger LOG = Logger.getLogger(NpcLevelCaps.class);
    private static final CsvTable<CapData> CAP_DATA = new CsvTable<>(DATA_PATH, ID_COLUMN, LOG, CapData.defaults(), (csv, rows) -> parseTable(rows));

    private record LevelRule(Integer cap, Integer min, Boolean fixed, Boolean keepTree, Integer elitePercent) {

        static final LevelRule EMPTY = new LevelRule(null, null, null, null, null);

        boolean isEmpty() {
            return equals(EMPTY);
        }

        LevelRule over(LevelRule base) {
            return new LevelRule(cap != null ? cap : base.cap(), min != null ? min : base.min(), fixed != null ? fixed : base.fixed(),
                    keepTree != null ? keepTree : base.keepTree(), elitePercent != null ? elitePercent : base.elitePercent());
        }
    }

    private record FactionOverride(NpcLevelCategory category, LevelRule rule) {
    }

    private record CapData(Map<NpcLevelCategory, LevelRule> ruleByCategory, Map<String, FactionOverride> overrideByFaction) {

        static CapData defaults() {
            Map<NpcLevelCategory, LevelRule> ruleByCategory = new EnumMap<>(NpcLevelCategory.class);
            for (NpcLevelCategory category : NpcLevelCategory.values()) {
                ruleByCategory.put(category, LevelRule.EMPTY);
            }
            return new CapData(ruleByCategory, Map.of());
        }
    }

    private NpcLevelCaps() {
    }

    public static void load() {
        CAP_DATA.load();
    }

    private static CapData parseTable(JSONArray rows) throws JSONException {
        Map<NpcLevelCategory, LevelRule> ruleByCategory = new EnumMap<>(CapData.defaults().ruleByCategory());
        Map<String, FactionOverride> overrideByFaction = new HashMap<>();
        CsvRows.forEachIdRow(rows, ID_COLUMN, (rowId, row) -> {
            String categoryText = ModCsv.text(row, CATEGORY_COLUMN);
            NpcLevelCategory category = NpcLevelCategory.fromCsvId(categoryText);
            if (!categoryText.isEmpty() && category == null) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Ignoring " + rowId + " in " + DATA_PATH + ": '" + categoryText + "' is not pirate, faction or ai");
                return;
            }
            LevelRule rule;
            try {
                rule = new LevelRule(parseLevel(ModCsv.text(row, CAP_COLUMN), CAP_COLUMN), parseLevel(ModCsv.text(row, MIN_COLUMN), MIN_COLUMN),
                        parseChoice(ModCsv.text(row, MODE_COLUMN), MODE_COLUMN, MODE_FIXED, MODE_PLAYER),
                        parseChoice(ModCsv.text(row, KEEP_TREE_COLUMN), KEEP_TREE_COLUMN, KEEP, WIPE),
                        parseElitePercent(ModCsv.text(row, ELITE_COLUMN)));
            } catch (IllegalArgumentException e) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Ignoring " + rowId + " in " + DATA_PATH + ": " + e.getMessage());
                return;
            }
            if (category != null && rowId.equals(category.csvId())) {
                ruleByCategory.put(category, rule.over(ruleByCategory.get(category)));
                return;
            }
            if (category == null && rule.isEmpty()) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Ignoring " + rowId + " in " + DATA_PATH + ": it sets no category, cap, min, mode, keep_tree or elite");
                return;
            }
            overrideByFaction.put(rowId, new FactionOverride(category, rule));
        });
        return new CapData(ruleByCategory, Map.copyOf(overrideByFaction));
    }

    private static Integer parseLevel(String text, String column) {
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Math.max(0, Integer.parseInt(text));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(column + " '" + text + "' is not a whole number", e);
        }
    }

    private static Integer parseElitePercent(String text) {
        Integer percent = parseLevel(text, ELITE_COLUMN);
        return percent == null ? null : Math.min(percent, FULL_ELITE_PERCENT);
    }

    private static Boolean parseChoice(String text, String column, String yes, String no) {
        if (text.isEmpty()) {
            return null;
        }
        if (yes.equalsIgnoreCase(text)) {
            return true;
        }
        if (no.equalsIgnoreCase(text)) {
            return false;
        }
        throw new IllegalArgumentException(column + " '" + text + "' is not " + yes + " or " + no);
    }

    public static NpcLevelLimit limitFor(CampaignFleetAPI fleet) {
        if (fleet == null) {
            return withMode(null, NpcLevelCategory.FACTION, NpcLevelLimit.of(capFor(null, false, false)), 0f);
        }
        Integer fixedLevel = fixedLevelOf(fleet.getMemoryWithoutUpdate());
        if (fixedLevel != null) {
            int clampedLevel = clampToMaxLevel(fixedLevel);
            return NpcLevelLimit.of(clampedLevel).fixedFrom(clampedLevel);
        }
        if (isChartFleet(fleet.getMemoryWithoutUpdate())) {
            return NpcLevelLimit.UNCAPPED;
        }
        String factionId = factionIdOf(fleet);
        NpcBounties.Bounty bounty = NpcBounties.find(fleet);
        NpcLevelCategory category = categoryFor(fleet, bounty);
        int categoryCap = capFor(factionId, category);
        return withMode(factionId, category, bounty == null ? NpcLevelLimit.of(categoryCap) : bountyLimit(categoryCap, bounty.difficulty()),
                eliteShare(factionId, category, bounty));
    }

    public static void fixLevel(CampaignFleetAPI fleet, int level) {
        fleet.getMemoryWithoutUpdate().set(FIXED_LEVEL_MEMORY_KEY, Math.max(0, level));
    }

    private static Integer fixedLevelOf(MemoryAPI fleetMemory) {
        Object stored = fleetMemory == null ? null : fleetMemory.get(FIXED_LEVEL_MEMORY_KEY);
        return stored instanceof Number storedLevel ? Math.max(0, storedLevel.intValue()) : null;
    }

    private static String factionIdOf(CampaignFleetAPI fleet) {
        FactionAPI faction = fleet.getFaction();
        return faction == null ? null : faction.getId();
    }

    private static NpcLevelCategory categoryFor(CampaignFleetAPI fleet, NpcBounties.Bounty bounty) {
        FactionAPI faction = fleet.getFaction();
        PersonAPI commander = fleet.getCommander();
        return categoryFor(factionIdOf(fleet),
                (bounty != null && bounty.personBounty()) || (faction != null && faction.getCustomBoolean(Factions.CUSTOM_PIRATE_BEHAVIOR)),
                commander != null && commander.isAICore());
    }

    private static NpcLevelLimit withMode(String factionId, NpcLevelCategory category, NpcLevelLimit limit, float eliteShare) {
        Boolean fixed = resolve(factionId, category, LevelRule::fixed);
        if (fixed == null ? !NpcTreeConfig.fixedLevels() : !fixed) {
            if (NpcTreeConfig.levelCaps()) {
                return limit;
            }
            int maxLevelCap = NpcElite.nodeCap(clampToMaxLevel(UNCAPPED), eliteShare);
            return new NpcLevelLimit(maxLevelCap, maxLevelCap, limit.flagshipLevels());
        }
        Integer min = resolve(factionId, category, LevelRule::min);
        return limit.fixedFrom(min != null ? min : Math.round(capFor(factionId, category) * NpcTreeConfig.fixedMinPercent() / 100f));
    }

    public static Boolean keepTreeSetting(CampaignFleetAPI fleet) {
        if (fleet == null) {
            return null;
        }
        return resolve(factionIdOf(fleet), categoryFor(fleet, NpcBounties.find(fleet)), LevelRule::keepTree);
    }

    public static float eliteShare(CampaignFleetAPI fleet) {
        if (fleet == null) {
            return 0f;
        }
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        if (isChartFleet(fleetMemory)) {
            return FleetDifficulties.bossFleet(fleetMemory) ? 1f : 0f;
        }
        NpcBounties.Bounty bounty = NpcBounties.find(fleet);
        return eliteShare(factionIdOf(fleet), categoryFor(fleet, bounty), bounty);
    }

    private static float eliteShare(String factionId, NpcLevelCategory category, NpcBounties.Bounty bounty) {
        Integer elitePercent = resolve(factionId, category, LevelRule::elitePercent);
        float factionShare = elitePercent == null ? 0f : elitePercent / (float) FULL_ELITE_PERCENT;
        return Math.max(factionShare, bounty == null ? 0f : bounty.difficulty());
    }

    public static boolean isElite(CampaignFleetAPI fleet) {
        return eliteShare(fleet) > 0f;
    }

    public static boolean isAutomatedFaction(String factionId) {
        return categoryFor(factionId, false, false) == NpcLevelCategory.AI;
    }

    public static boolean isChartFleet(CampaignFleetAPI fleet) {
        return fleet != null && isChartFleet(fleet.getMemoryWithoutUpdate());
    }

    public static boolean isLowLevel(CampaignFleetAPI fleet) {
        if (fleet == null || isChartFleet(fleet)) {
            return false;
        }
        String factionId = factionIdOf(fleet);
        NpcBounties.Bounty bounty = NpcBounties.find(fleet);
        NpcLevelCategory category = categoryFor(fleet, bounty);
        int categoryCap = capFor(factionId, category);
        int pirateCap = capOf(NpcLevelCategory.PIRATE);
        if (bounty != null) {
            return bountyLimit(categoryCap, bounty.difficulty()).cap() <= pirateCap;
        }
        return category == NpcLevelCategory.PIRATE || categoryCap <= pirateCap;
    }

    public static int capFor(FleetMemberAPI member) {
        FleetDataAPI fleetData = member == null ? null : member.getFleetData();
        return limitFor(fleetData == null ? null : fleetData.getFleet()).capFor(member != null && member.isFlagship());
    }

    static NpcLevelLimit bountyLimit(int categoryCap, float bountyDifficulty) {
        int bountyTopCap = clampToMaxLevel(BOUNTY_TOP_CAP);
        int bountyCap = categoryCap >= bountyTopCap ? categoryCap
                : Math.round(Fade.lerp(categoryCap, bountyTopCap, Fade.unit(bountyDifficulty)));
        return new NpcLevelLimit(bountyCap, clampToMaxLevel(bountyCap + BOUNTY_FLAGSHIP_LEVELS), BOUNTY_FLAGSHIP_LEVELS);
    }

    public static int capFor(FleetMemberAPI member, ShipVariantAPI variant) {
        String capTag = VariantTags.first(variant, TAG_PREFIX);
        if (capTag != null) {
            try {
                return Integer.parseInt(capTag.substring(TAG_PREFIX.length()));
            } catch (NumberFormatException e) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Ignoring malformed level cap tag " + capTag);
            }
        }
        return capFor(member);
    }

    public static void tag(ShipVariantAPI variant, int levelCap) {
        replaceTag(variant, TAG_PREFIX, TAG_PREFIX + levelCap);
    }

    public static void tagRecovery(ShipVariantAPI variant, Boolean keepTree) {
        replaceTag(variant, RECOVERY_TAG_PREFIX, keepTree == null ? null : RECOVERY_TAG_PREFIX + (keepTree ? KEEP : WIPE));
    }

    public static boolean keepsTreeOnRecovery(ShipVariantAPI variant) {
        String recoveryTag = VariantTags.first(variant, RECOVERY_TAG_PREFIX);
        if (recoveryTag == null) {
            return !NpcTreeConfig.recoveredShipsStartBlank();
        }
        return !WIPE.equals(recoveryTag.substring(RECOVERY_TAG_PREFIX.length()));
    }

    public static void tagElite(ShipVariantAPI variant, float eliteShare) {
        int elitePercent = Math.round(Fade.unit(eliteShare) * FULL_ELITE_PERCENT);
        replaceTag(variant, ELITE_TAG_PREFIX, elitePercent <= 0 ? null : ELITE_TAG_PREFIX + elitePercent);
    }

    public static float eliteShareOf(ShipVariantAPI variant) {
        String eliteTag = VariantTags.first(variant, ELITE_TAG_PREFIX);
        if (eliteTag == null) {
            return 0f;
        }
        try {
            return Fade.unit(Integer.parseInt(eliteTag.substring(ELITE_TAG_PREFIX.length())) / (float) FULL_ELITE_PERCENT);
        } catch (NumberFormatException e) {
            LOG.warn(ExiledSector.LOG_PREFIX + "Ignoring malformed elite tag " + eliteTag);
            return 0f;
        }
    }

    public static boolean hasTag(ShipVariantAPI variant) {
        return VariantTags.first(variant, TAG_PREFIX) != null;
    }

    public static void removeTag(ShipVariantAPI variant) {
        VariantTags.removeStartingWith(variant, TAG_PREFIX, RECOVERY_TAG_PREFIX, ELITE_TAG_PREFIX);
    }

    private static void replaceTag(ShipVariantAPI variant, String prefix, String wantedTag) {
        if (wantedTag != null && wantedTag.equals(VariantTags.first(variant, prefix))) {
            return;
        }
        VariantTags.removeStartingWith(variant, prefix);
        if (wantedTag != null) {
            variant.addTag(wantedTag);
        }
    }

    public static NpcLevelCategory categoryFor(String factionId, boolean pirateBehavior, boolean aiCommander) {
        FactionOverride override = overrideFor(factionId);
        if (override != null && override.category() != null) {
            return override.category();
        }
        if (aiCommander) {
            return NpcLevelCategory.AI;
        }
        return pirateBehavior ? NpcLevelCategory.PIRATE : NpcLevelCategory.FACTION;
    }

    public static int capFor(String factionId, boolean pirateBehavior, boolean aiCommander) {
        return capFor(factionId, categoryFor(factionId, pirateBehavior, aiCommander));
    }

    private static int capFor(String factionId, NpcLevelCategory category) {
        Integer csvCap = resolve(factionId, category, LevelRule::cap);
        return clampToMaxLevel(csvCap != null ? csvCap : category.settingCap());
    }

    public static int capOf(NpcLevelCategory category) {
        return capFor(null, category);
    }

    private static <T> T resolve(String factionId, NpcLevelCategory category, Function<LevelRule, T> field) {
        FactionOverride override = overrideFor(factionId);
        T factionValue = override == null ? null : field.apply(override.rule());
        return factionValue != null ? factionValue : field.apply(CAP_DATA.get().ruleByCategory().get(category));
    }

    private static FactionOverride overrideFor(String factionId) {
        return factionId == null ? null : CAP_DATA.get().overrideByFaction().get(factionId);
    }

    private static int clampToMaxLevel(int cap) {
        return Math.min(cap, Math.min(ShipLevelConfig.maxLevel(), ShipLevelConfig.maxAllocatedNodesBesidesRoot()));
    }

    private static boolean isChartFleet(MemoryAPI fleetMemory) {
        return FleetDifficulties.levelRange(fleetMemory) != null;
    }
}
