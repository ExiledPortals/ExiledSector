package exiledsector.items.anchor;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemIdAliases;
import exiledsector.items.ItemType;
import exiledsector.items.ItemUnlock;
import exiledsector.items.drop.FactionFleetDrops;
import exiledsector.skills.SkillTree;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.unlock.AnchorFinds;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

public final class WormholeAnchorDefinitions {

    public static final String DATA_PATH = "data/config/exiledSector/wormhole_anchors.csv";
    static final String VOLUME_COLUMN = "volume";
    static final String EXIT_NODE_COLUMN = "exit_node";
    static final String DROP_FACTIONS_COLUMN = "drop_factions";
    static final String DROP_CHANCE_COLUMN = "drop_chance";
    static final String GUARANTEED_DROP_COLUMN = "guaranteed_drop";
    static final String STORY_ONLY_COLUMN = "story_only";
    static final String MARKET_CHANCE_COLUMN = "market_chance";
    static final String PRICE_COLUMN = "price";
    public static final int DEFAULT_PRICE = 100000;
    static final float SELL_SHARE_OF_BUY_PRICE = 0.01f;
    static final String COLOR_COLUMN = "color";
    static final String CREST_FACTION_COLUMN = "crest_faction";
    public static final Color DEFAULT_COLOR = new Color(190, 90, 255);
    private static final Pattern HEX_COLOR = Pattern.compile("#[0-9A-Fa-f]{6}");
    private static final AnchorStyle DEFAULT_STYLE = new AnchorStyle(DEFAULT_COLOR, null);
    private static final Logger LOG = Logger.getLogger(WormholeAnchorDefinitions.class);
    private static final AtomicReference<Map<String, AnchorTarget>> TARGETS_BY_ID = new AtomicReference<>(Map.of());
    private static final AtomicReference<Map<String, AnchorStyle>> STYLES_BY_ID = new AtomicReference<>(Map.of());
    private static final AtomicReference<Map<String, AnchorMarket>> MARKETS_BY_ID = new AtomicReference<>(Map.of());
    private static final AtomicReference<Set<String>> STORY_ONLY_IDS = new AtomicReference<>(Set.of());

    public record AnchorTarget(String volume, String exitNodeId) {
    }

    public record AnchorStyle(Color color, String crestFactionId) {
    }

    public record AnchorMarket(float chance, int price) {
    }

    private WormholeAnchorDefinitions() {
    }

    public static void load() {
        ModCsv.load("id", DATA_PATH, LOG, WormholeAnchorDefinitions::register);
    }

    static ItemDefinition parseDefinition(JSONObject row) {
        return ItemDefinition.parseCommon(row, null, ItemType.WORMHOLE_ANCHOR, new ItemDefinition.Pools(List.of(), List.of()), null, false,
                List.of());
    }

    public static void register(JSONArray rows) throws JSONException {
        List<ItemDefinition> definitions = new ArrayList<>();
        Map<String, AnchorTarget> targets = new LinkedHashMap<>();
        Map<String, AnchorStyle> styles = new LinkedHashMap<>();
        Map<String, AnchorMarket> markets = new LinkedHashMap<>();
        Map<String, String> definitionIdsByVolume = new LinkedHashMap<>();
        Map<String, FactionFleetDrops.Source> dropSources = new LinkedHashMap<>();
        Set<String> storyOnlyIds = new LinkedHashSet<>();
        CsvRows.forEachRow(rows, DATA_PATH, LOG, (index, row) -> {
            ItemDefinition definition = parseDefinition(row);
            String volume = ModCsv.text(row, VOLUME_COLUMN);
            if (!isVolume(volume)) {
                throw new IllegalArgumentException(definition.id() + " has volume \"" + volume + "\"; expected a tree volume other than "
                        + SkillTags.CORE_VOLUME);
            }
            String exitNodeId = ModCsv.text(row, EXIT_NODE_COLUMN);
            if (exitNodeId.isEmpty()) {
                throw new IllegalArgumentException(definition.id() + " has no exit node");
            }
            ItemDefinition otherItem = ItemDefinitions.get(definition.id());
            if ((otherItem != null && otherItem.type() != ItemType.WORMHOLE_ANCHOR) || targets.containsKey(definition.id())) {
                throw new IllegalArgumentException(definition.id() + " is already defined");
            }
            String earlierAnchor = definitionIdsByVolume.putIfAbsent(volume, definition.id());
            if (earlierAnchor != null) {
                throw new IllegalArgumentException(definition.id() + " leads to " + volume + ", which already has the anchor " + earlierAnchor);
            }
            if (!isKnownUnlock(definition.unlock())) {
                LOG.warn(definition.id() + " in " + DATA_PATH + " has the unknown unlock \"" + definition.unlock()
                        + "\", so it stays inert; use an item unlock id, " + ItemUnlock.CLEARED_CHART_TIER_PREFIX + "N or leave it blank");
            }
            float dropChance = dropChance(definition.id(), ModCsv.text(row, DROP_CHANCE_COLUMN));
            definitions.add(definition);
            targets.put(definition.id(), new AnchorTarget(volume, exitNodeId));
            styles.put(definition.id(), style(definition.id(), ModCsv.text(row, COLOR_COLUMN), ModCsv.text(row, CREST_FACTION_COLUMN)));
            markets.put(definition.id(), new AnchorMarket(chance(definition.id(), MARKET_CHANCE_COLUMN, ModCsv.text(row, MARKET_CHANCE_COLUMN)),
                    price(definition.id(), ModCsv.text(row, PRICE_COLUMN))));
            dropSources.put(definition.id(), FactionFleetDrops.Source.forVolume(volume, dropFactions(ModCsv.text(row, DROP_FACTIONS_COLUMN)), dropChance,
                    isFlagSet(ModCsv.text(row, GUARANTEED_DROP_COLUMN))));
            if (isFlagSet(ModCsv.text(row, STORY_ONLY_COLUMN))) {
                storyOnlyIds.add(definition.id());
            }
        });
        ItemDefinitions.registerOwnType(ItemType.WORMHOLE_ANCHOR, definitions);
        TARGETS_BY_ID.set(Collections.unmodifiableMap(targets));
        STYLES_BY_ID.set(Collections.unmodifiableMap(styles));
        MARKETS_BY_ID.set(Collections.unmodifiableMap(markets));
        STORY_ONLY_IDS.set(Collections.unmodifiableSet(storyOnlyIds));
        FactionFleetDrops.register(ItemType.WORMHOLE_ANCHOR, dropSources);
    }

    static AnchorStyle style(String definitionId, String colorText, String crestFactionId) {
        Color color = parseColor(colorText);
        if (color == null) {
            if (!colorText.isEmpty()) {
                LOG.error(definitionId + " in " + DATA_PATH + " has the color \"" + colorText + "\"; expected #RRGGBB, so it uses the default");
            }
            color = DEFAULT_COLOR;
        }
        return new AnchorStyle(color, crestFactionId.isEmpty() ? null : crestFactionId);
    }

    static boolean isValidColor(String colorText) {
        return colorText.isEmpty() || parseColor(colorText) != null;
    }

    private static Color parseColor(String colorText) {
        return HEX_COLOR.matcher(colorText).matches() ? Color.decode(colorText) : null;
    }

    public static AnchorStyle style(String definitionId) {
        AnchorStyle style = definitionId == null ? null : STYLES_BY_ID.get().get(ItemIdAliases.currentId(definitionId));
        return style == null ? DEFAULT_STYLE : style;
    }

    static boolean isFlagSet(String flagText) {
        return Boolean.parseBoolean(flagText);
    }

    static boolean isValidFlag(String flagText) {
        return flagText.isEmpty() || "true".equalsIgnoreCase(flagText) || "false".equalsIgnoreCase(flagText);
    }

    static float dropChance(String definitionId, String chanceText) {
        return chance(definitionId, DROP_CHANCE_COLUMN, chanceText);
    }

    static float chance(String definitionId, String column, String chanceText) {
        return CsvRows.chance(chanceText, definitionId, column, DATA_PATH, LOG);
    }

    static int price(String definitionId, String priceText) {
        if (priceText.isEmpty()) {
            return DEFAULT_PRICE;
        }
        float price = CsvRows.numberOrNaN(priceText);
        if (!(price >= 0f) || price > Integer.MAX_VALUE) {
            LOG.error(definitionId + " in " + DATA_PATH + " has the price \"" + priceText + "\"; expected a number of 0 or more, so it costs "
                    + DEFAULT_PRICE);
            return DEFAULT_PRICE;
        }
        return Math.round(price);
    }

    public static int sellBaseValue(int price, float buyPriceMult, float sellPriceMult) {
        if (!(sellPriceMult > 0f) || !(buyPriceMult > 0f)) {
            return Math.round(price * SELL_SHARE_OF_BUY_PRICE);
        }
        return Math.round(price * SELL_SHARE_OF_BUY_PRICE * buyPriceMult / sellPriceMult);
    }

    public static boolean storyOnly(String definitionId) {
        return definitionId != null && STORY_ONLY_IDS.get().contains(ItemIdAliases.currentId(definitionId));
    }

    public static AnchorMarket market(String definitionId) {
        return definitionId == null ? null : MARKETS_BY_ID.get().get(ItemIdAliases.currentId(definitionId));
    }

    public static List<ItemDefinition> rollMarketStock(String factionId, Random random) {
        return rollMarketStock(factionId, 1f, random);
    }

    public static List<ItemDefinition> rollMarketStock(String factionId, float chanceMult, Random random) {
        List<ItemDefinition> stocked = new ArrayList<>();
        for (Map.Entry<String, AnchorMarket> entry : MARKETS_BY_ID.get().entrySet()) {
            FactionFleetDrops.Source source = FactionFleetDrops.source(entry.getKey());
            ItemDefinition definition = ItemDefinitions.get(entry.getKey());
            float chance = entry.getValue().chance() * chanceMult;
            if (chance > 0f && source != null && source.dropsFrom(factionId) && FactionFleetDrops.available(definition)
                    && random.nextFloat() < chance) {
                stocked.add(definition);
            }
        }
        return stocked;
    }

    public static List<ItemDefinition> factionAnchors(String factionId) {
        List<ItemDefinition> anchors = new ArrayList<>();
        for (String definitionId : TARGETS_BY_ID.get().keySet()) {
            FactionFleetDrops.Source source = FactionFleetDrops.source(definitionId);
            ItemDefinition definition = ItemDefinitions.get(definitionId);
            if (definition != null && source != null && !source.anyFaction() && source.dropsFrom(factionId)) {
                anchors.add(definition);
            }
        }
        return anchors;
    }

    static Set<String> dropFactions(String factionsText) {
        Set<String> factionIds = new LinkedHashSet<>(CsvRows.entries(factionsText));
        return factionIds;
    }

    public static String definitionIdFor(String volume) {
        for (Map.Entry<String, AnchorTarget> target : TARGETS_BY_ID.get().entrySet()) {
            if (target.getValue().volume().equals(volume)) {
                return target.getKey();
            }
        }
        return null;
    }

    static boolean isKnownUnlock(String unlockId) {
        return ItemUnlock.isKnownUnlock(unlockId);
    }

    static boolean isVolume(String volume) {
        return SkillTags.isVolume(volume) && !SkillTags.CORE_VOLUME.equals(volume);
    }

    public static AnchorTarget target(String definitionId) {
        return definitionId == null ? null : TARGETS_BY_ID.get().get(ItemIdAliases.currentId(definitionId));
    }

    public static String volume(String definitionId) {
        AnchorTarget target = target(definitionId);
        return target == null ? null : target.volume();
    }

    public static String exitNodeId(String definitionId) {
        AnchorTarget target = target(definitionId);
        return target == null ? null : target.exitNodeId();
    }

    public static boolean volumeActive(String definitionId) {
        String exitNodeId = exitNodeId(definitionId);
        return exitNodeId != null && SkillTree.get(exitNodeId) != null;
    }

    public static boolean obtainable(String definitionId, SectorAPI sector) {
        return WormholeAnchor.obtainable(definitionId, sector);
    }

    public static void recordFound(Collection<ItemData> items, SectorAPI sector, String reason) {
        for (ItemData item : items) {
            ItemDefinition definition = item == null ? null : item.definition();
            if (definition != null && definition.type() == ItemType.WORMHOLE_ANCHOR) {
                AnchorFinds.record(sector, volume(definition.id()), reason);
            }
        }
    }

    public static void clear() {
        TARGETS_BY_ID.set(Map.of());
        STYLES_BY_ID.set(Map.of());
        MARKETS_BY_ID.set(Map.of());
        STORY_ONLY_IDS.set(Set.of());
        ItemDefinitions.clearOwnType(ItemType.WORMHOLE_ANCHOR);
        FactionFleetDrops.clear(ItemType.WORMHOLE_ANCHOR);
    }
}
