package exiledsector.items.subroutine;

import exiledsector.items.ItemDataIntegrity.Severity;
import exiledsector.items.ItemDataIntegrity.Violation;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemRows;
import exiledsector.items.ItemFixtures;
import exiledsector.items.ItemStore;
import exiledsector.items.Item;
import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.crafting.ItemCorruption;
import exiledsector.items.drop.FactionFleetDrops;
import exiledsector.items.drop.HullItemDropSetting;
import exiledsector.items.drop.ItemChances;
import exiledsector.items.drop.SalvageSiteDrops;
import exiledsector.loot.DropType;
import exiledsector.skills.shiptree.AiSubsystemNodes;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.skilleffect.logistics.FoundItemQuantity;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModspecCachesTest {

    private static final String CACHE = "cache";
    private static final String ALWAYS_NODE_CACHE = "always_node_cache";

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() throws Exception {
        game.playerLevel(1);
        for (SkillNode node : List.of(node("core_notable_a", SkillTier.NOTABLE, "core", List.of()), node("core_notable_b", SkillTier.NOTABLE, "core", List.of()),
                node("core_choice", SkillTier.NOTABLE, "core", List.of("core_notable_a_type")), node("core_small", SkillTier.SMALL, "core", List.of()),
                node("hegemony_notable", SkillTier.NOTABLE, "hegemony", List.of()), node("hegemony_keystone", SkillTier.KEYSTONE, "hegemony", List.of()),
                node("abyss_notable", SkillTier.NOTABLE, "abyss", List.of()))) {
            SkillTree.register(node);
        }
        JSONArray rows = new JSONArray()
                .put(cacheRow(CACHE, "0.3", "0.3").put(ModspecCaches.EXCLUDED_NODES_COLUMN, "core_notable_b")
                        .put(ModspecCaches.SALVAGE_CHANCE_COLUMN, "1").put(ModspecCaches.DROP_CHANCE_COLUMN, "0.5"))
                .put(cacheRow(ALWAYS_NODE_CACHE, "1", "1"))
                .put(ItemFixtures.subroutineRow("plain_cache", SubroutineKind.MODSPEC_CACHE))
                .put(ItemFixtures.doctrineArchiveRow("doctrine_chip"));
        TestItemRows.register(rows);
        ModspecCaches.register(rows);
        SalvageSiteDrops.register(new JSONArray().put(new JSONObject().put("site", "derelict").put("chances", "1").put("hullItemUniqueChance", "0")));
    }

    private static JSONObject cacheRow(String id, String corruptNodeChance, String twiceCorruptNodeChance) throws Exception {
        return ItemFixtures.subroutineRow(id, SubroutineKind.MODSPEC_CACHE).put(ModspecCaches.CORRUPT_NODE_CHANCE_COLUMN, corruptNodeChance)
                .put(ModspecCaches.TWICE_CORRUPT_NODE_CHANCE_COLUMN, twiceCorruptNodeChance);
    }

    private static SkillNode node(String id, SkillTier tier, String volume, List<String> optionIds) {
        SkillType type = new SkillType.Builder(id + "_type", id, "a.png", tier).effects(List.of()).choiceOptionIds(optionIds).build();
        return new SkillNode(id, type, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of(volume));
    }

    private static SkillNode gatedNotable(String id, String volume, String gateTag) {
        SkillType type = new SkillType.Builder(id + "_type", id, "a.png", SkillTier.NOTABLE).effects(List.of()).build();
        return new SkillNode(id, type, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of(volume, gateTag));
    }

    @Test
    void aCacheRollsFromTheNotablesOfEveryVolumeLeavingOutExcludedAndChoiceOnes() {
        assertEquals(List.of("abyss_notable", "core_notable_a", "hegemony_notable"), SubroutineNodePools.candidates(ItemDefinitions.get(CACHE)));

        Subroutine rolled = assertInstanceOf(Subroutine.class, new ItemStore().add(ItemDefinitions.get(CACHE), 42L));
        assertEquals(1, rolled.rolledNodeIds().size());
        assertNull(rolled.corruption());
    }

    @Test
    void aiSubsystemsAndTheirIntegrationNodeNeverRoll() {
        SkillType integrationType = new SkillType.Builder(AiSubsystemNodes.INTEGRATION_TYPE_ID, "integration", "a.png", SkillTier.NOTABLE).effects(List.of())
                .build();
        SkillType subsystem = new SkillType.Builder("subsystem_type", "subsystem", "a.png", SkillTier.NOTABLE).effects(List.of())
                .tags(List.of(SkillTags.AI_SUBSYSTEM)).build();
        SkillTree.register(new SkillNode("integration_notable", integrationType, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of("core")));
        SkillTree.register(new SkillNode("subsystem_notable", subsystem, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of("core")));

        assertEquals(List.of("abyss_notable", "core_notable_a", "hegemony_notable"), SubroutineNodePools.candidates(ItemDefinitions.get(CACHE)));
    }

    @Test
    void corruptingACacheAddsANodeAndTwiceCorruptingItAddsAnother() {
        ItemStore store = new ItemStore();
        Subroutine cache = assertInstanceOf(Subroutine.class, store.add(ItemDefinitions.get(ALWAYS_NODE_CACHE), 7L));
        Random random = new Random(5L);

        assertSame(cache, ItemCorruption.corrupt(store, cache, random, definition -> true));
        assertEquals(CorruptionOutcome.NODE_ADDED, cache.corruption());
        assertEquals(2, new HashSet<>(cache.rolledNodeIds()).size());

        ItemCorruption.Result twice = ItemCorruption.twiceCorrupt(store, cache, random, definition -> true);
        assertEquals(CorruptionOutcome.NODE_ADDED, twice.outcome());
        assertSame(cache, twice.item());
        assertEquals(CorruptionOutcome.NODE_ADDED, cache.twiceCorruption());
        assertEquals(3, new HashSet<>(cache.rolledNodeIds()).size());
        assertTrue(List.of("abyss_notable", "core_notable_a", "core_notable_b", "hegemony_notable").containsAll(cache.rolledNodeIds()));
        assertEquals(cache.rolledNodeIds(), new Subroutine(cache).rolledNodeIds(), "the added nodes survive a reload");
    }

    @Test
    void theCorruptNodeChanceIsAFixedShareOfTheRoll() {
        ItemStore store = new ItemStore();
        Random random = new Random(3L);
        int trials = 20_000;
        int nodesAdded = 0;
        for (int trial = 0; trial < trials; trial++) {
            Item cache = store.add(ItemDefinitions.get(CACHE), random.nextLong());
            ItemCorruption.corrupt(store, cache, random, definition -> true);
            nodesAdded += cache.corruption() == CorruptionOutcome.NODE_ADDED ? 1 : 0;
        }
        assertEquals(0.3, nodesAdded / (double) trials, 0.01);
    }

    @Test
    void aCacheWithNoNodeChancesNeverGainsANodeFromCorruption() {
        ModspecCaches.CacheBase plain = ModspecCaches.base("plain_cache");
        assertEquals(0f, plain.corruptNodeChance());
        assertEquals(0f, plain.twiceCorruptNodeChance());
        assertNull(ModspecCaches.base("doctrine_chip"));

        ItemStore store = new ItemStore();
        Random random = new Random(9L);
        for (int trial = 0; trial < 200; trial++) {
            Item cache = store.add(ItemDefinitions.get("plain_cache"), random.nextLong());
            ItemCorruption.corrupt(store, cache, random, definition -> true);
            assertEquals(CorruptionOutcome.NOTHING, cache.corruption());
        }
    }

    @Test
    void aCacheDropsFromFleetsOfAnyFactionAndFromSalvage() {
        FactionFleetDrops.Source fleetSource = FactionFleetDrops.source(CACHE);
        assertNotNull(fleetSource);
        assertTrue(fleetSource.anyFaction());
        assertEquals(0.5f, fleetSource.chance(), 1e-6f);
        assertEquals(0.05f, FactionFleetDrops.chance(fleetSource, Map.of("independent", 10f), Map.of("independent", 10f)), 1e-6f);
        assertNull(FactionFleetDrops.source(ALWAYS_NODE_CACHE));

        Set<String> salvaged = new HashSet<>();
        Random random = new Random(11L);
        for (int trial = 0; trial < 50; trial++) {
            SalvageSiteDrops.roll("derelict", random, ItemChances.BASE, definition -> true).forEach(item -> salvaged.add(item.definition().id()));
        }
        assertEquals(Set.of(CACHE), salvaged);
    }

    @Test
    void aCacheReadsTheIncreasedQuantityOfSubroutinesInSalvageAndFromFleets() throws Exception {
        SalvageSiteDrops.register(new JSONArray().put(new JSONObject().put("site", "wreck").put("chances", "0.4").put("hullItemUniqueChance", "0")));
        ItemChances moreSubroutines = ItemChances.BASE.plusPercent(DropType.SUBROUTINE, 50f);
        int trials = 20000;
        Random random = new Random(7L);
        int salvagedCaches = 0;
        int fleetCaches = 0;
        for (int trial = 0; trial < trials; trial++) {
            salvagedCaches += SalvageSiteDrops.roll("wreck", random, moreSubroutines, definition -> true).size();
            fleetCaches += FactionFleetDrops.roll(Map.of("independent", 10f), Map.of("independent", 10f), Map.of("independent", 20f), random,
                    definition -> CACHE.equals(definition.id())).size();
        }

        assertEquals(0.4f * 1.5f, salvagedCaches / (float) trials, 0.015f);
        assertEquals(0.1f, fleetCaches / (float) trials, 0.01f);
    }

    @Test
    void aCacheInSalvageReadsEveryHullItemQuantityBonusAddedIntoOnePercent() throws Exception {
        SalvageSiteDrops.register(new JSONArray().put(new JSONObject().put("site", "wreck").put("chances", "0.4").put("hullItemUniqueChance", "0")));
        ItemChances moreHullItems = ItemChances.BASE.plusPercent(DropType.HULL_ITEM, 50f).plusPercent(DropType.SUBROUTINE, 25f);
        int trials = 20000;
        Random random = new Random(9L);
        int salvagedCaches = 0;

        try (MockedStatic<FoundItemQuantity> found = Mockito.mockStatic(FoundItemQuantity.class)) {
            found.when(() -> FoundItemQuantity.nodePercent(DropType.HULL_ITEM)).thenReturn(25f);
            for (int trial = 0; trial < trials; trial++) {
                salvagedCaches += SalvageSiteDrops.roll("wreck", random, moreHullItems, definition -> true).size();
            }
        }

        assertEquals(0.4f * 2f, salvagedCaches / (float) trials, 0.02f);
    }

    @Test
    void belowTheHullItemDropLevelCachesDropFromNeitherSalvageNorFleets() {
        game.luna().set(HullItemDropSetting.UNLOCK_LEVEL_FIELD_ID, 5);
        HullItemDropSetting.reloadSettings();

        Random random = new Random(3L);
        for (int trial = 0; trial < 50; trial++) {
            assertTrue(SalvageSiteDrops.roll("derelict", random, ItemChances.BASE, definition -> true).isEmpty());
        }
        assertFalse(FactionFleetDrops.available(ItemDefinitions.get(CACHE)));

        game.playerLevel(5);
        assertTrue(FactionFleetDrops.available(ItemDefinitions.get(CACHE)));
    }

    @Test
    void nodesWhoseVolumeIsOffNeverRoll() {
        List<SkillNode> withoutAbyss = SkillTree.getAllNodes().values().stream().filter(node -> !node.getId().equals("abyss_notable")).toList();
        SkillTree.clearNodes();
        withoutAbyss.forEach(SkillTree::register);

        assertEquals(List.of("core_notable_a", "hegemony_notable"), SubroutineNodePools.candidates(ItemDefinitions.get(CACHE)));
        assertTrue(FactionFleetDrops.available(ItemDefinitions.get(CACHE)));
    }

    @Test
    void nodesBehindAClosedGateNeverRollWhetherGhostedOrConcealed() throws Exception {
        SkillTree.register(gatedNotable("remnant_notable", "REDACTED", "gate_remnant_fought"));
        SkillTree.register(gatedNotable("omega_notable", "omega", "gate_omega_found"));
        NodeGates.register(new JSONObject("{\"gate_remnant_fought\": {\"unlockConditions\": [{\"type\": \"remnantFought\"}]},"
                + " \"gate_omega_found\": {\"concealed\": true, \"unlockConditions\": [{\"type\": \"omegaFound\"}]}}"));
        game.sector();

        assertEquals(List.of("abyss_notable", "core_notable_a", "hegemony_notable"), SubroutineNodePools.candidates(ItemDefinitions.get(CACHE)));
    }

    @Test
    void theIntegrityCheckReportsBadCacheRows() throws Exception {
        Map<String, SkillNode> treeNodes = new LinkedHashMap<>(SkillTree.getAllNodes());
        JSONArray checkedRows = new JSONArray()
                .put(cacheRow("fine", "0.3", "0.3").put(ModspecCaches.SALVAGE_CHANCE_COLUMN, "0.1"))
                .put(cacheRow("bad_chances", "x", "1.5").put(ModspecCaches.DROP_CHANCE_COLUMN, "lots"))
                .put(cacheRow("excluding", "", "").put(ModspecCaches.EXCLUDED_NODES_COLUMN,
                                "core_notable_a; core_notable_b; hegemony_notable; abyss_notable; core_small; missing")
                        .put(ModspecCaches.DROP_CHANCE_COLUMN, "0.1"))
                .put(ItemFixtures.doctrineArchiveRow("doctrine_chip").put(ModspecCaches.SALVAGE_CHANCE_COLUMN, "0.1"));

        List<String> messages = SubroutineDataRules.checkModspecCaches(checkedRows, treeNodes).stream()
                .filter(violation -> violation.severity() == Severity.ERROR).map(Violation::message).toList();

        assertEquals(List.of(
                "bad_chances has the drop chance \"lots\"; expected a number of 0 or more",
                "bad_chances has the corrupt node chance \"x\"; expected a number of 0 or more",
                "bad_chances has a twice corrupt node chance of 1.5; it must be 1 or less",
                "excluding excludes core_small, which is not a notable",
                "excluding excludes missing, which is not in the skill tree",
                "excluding has no notable left to roll",
                "doctrine_chip fills salvage_chance, but only MODSPEC_CACHE subroutines use it"), messages);
    }
}
