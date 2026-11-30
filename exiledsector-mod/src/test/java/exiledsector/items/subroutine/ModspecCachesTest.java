package exiledsector.items.subroutine;

import exiledsector.MockSector;
import exiledsector.items.HullItemRows;
import exiledsector.items.ItemDataIntegrity.Severity;
import exiledsector.items.ItemDataIntegrity.Violation;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemFixtures;
import exiledsector.items.ItemStore;
import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.drop.FactionFleetDrops;
import exiledsector.items.drop.ItemChances;
import exiledsector.items.drop.SalvageSiteDrops;
import exiledsector.loot.DropType;
import exiledsector.skills.ClearedSkillTreeExtension;
import exiledsector.skills.ResearchStationNodes;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.unlock.NodeGates;
import lunalib.lunaSettings.LunaSettings;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;

@ExtendWith(ClearedSkillTreeExtension.class)
class ModspecCachesTest {

    private static final String CACHE = "cache";
    private static final String TRIPLE_CACHE = "triple_cache";

    private MockedStatic<LunaSettings> lunaSettings;

    @BeforeEach
    void setUp() throws Exception {
        lunaSettings = Mockito.mockStatic(LunaSettings.class);
        lunaSettings.when(() -> LunaSettings.getBoolean(anyString(), anyString())).thenReturn(null);
        for (SkillNode node : List.of(node("core_notable_a", SkillTier.NOTABLE, "core", List.of()), node("core_notable_b", SkillTier.NOTABLE, "core", List.of()),
                node("core_choice", SkillTier.NOTABLE, "core", List.of("core_notable_a_type")), node("core_small", SkillTier.SMALL, "core", List.of()),
                node("hegemony_notable", SkillTier.NOTABLE, "hegemony", List.of()), node("hegemony_keystone", SkillTier.KEYSTONE, "hegemony", List.of()),
                node("abyss_notable", SkillTier.NOTABLE, "abyss", List.of()))) {
            SkillTree.register(node);
        }
        JSONArray rows = new JSONArray()
                .put(cacheRow(CACHE, "0.9;0.09;0.01").put(ModspecCaches.EXCLUDED_NODES_COLUMN, "core_notable_b")
                        .put(ModspecCaches.SALVAGE_CHANCE_COLUMN, "1").put(ModspecCaches.DROP_CHANCE_COLUMN, "0.5"))
                .put(cacheRow(TRIPLE_CACHE, "0;0;1"))
                .put(cacheRow("broken_cache", "0;0"))
                .put(ItemFixtures.subroutineRow("doctrine_chip", SubroutineKind.DOCTRINE));
        ItemDefinitions.register(rows);
        ModspecCaches.register(rows);
        SalvageSiteDrops.register(new JSONArray().put(new JSONObject().put("site", "derelict").put("chances", "1").put("hullItemUniqueChance", "0")));
    }

    @AfterEach
    void tearDown() {
        lunaSettings.close();
        ModspecCaches.clear();
        SalvageSiteDrops.clear();
        ItemDefinitions.clear();
    }

    private static JSONObject cacheRow(String id, String nodeCountChances) throws Exception {
        return ItemFixtures.subroutineRow(id, SubroutineKind.MODSPEC_CACHE).put(ModspecCaches.NODE_COUNT_CHANCES_COLUMN, nodeCountChances);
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
        assertFalse(rolled.rolledNodeIds().isEmpty());
        assertEquals(CorruptionOutcome.INNATE, rolled.corruption());
    }

    @Test
    void stationSubsystemsAndTheirStationNeverRoll() {
        SkillType station = new SkillType.Builder(ResearchStationNodes.STATION_TYPE_ID, "station", "a.png", SkillTier.NOTABLE).effects(List.of())
                .build();
        SkillType subsystem = new SkillType.Builder("subsystem_type", "subsystem", "a.png", SkillTier.NOTABLE).effects(List.of())
                .tags(List.of(SkillTags.STATION_SUBSYSTEM)).build();
        SkillTree.register(new SkillNode("station_notable", station, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of("core")));
        SkillTree.register(new SkillNode("subsystem_notable", subsystem, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of("core")));

        assertEquals(List.of("abyss_notable", "core_notable_a", "hegemony_notable"), SubroutineNodePools.candidates(ItemDefinitions.get(CACHE)));
    }

    @Test
    void aCacheRollsDistinctNodesUpToItsNodeCount() {
        Subroutine triple = assertInstanceOf(Subroutine.class, new ItemStore().add(ItemDefinitions.get(TRIPLE_CACHE), 7L));
        assertEquals(3, triple.rolledNodeIds().size());
        assertEquals(3, new HashSet<>(triple.rolledNodeIds()).size());
        assertTrue(List.of("abyss_notable", "core_notable_a", "core_notable_b", "hegemony_notable").containsAll(triple.rolledNodeIds()));
    }

    @Test
    void theNodeCountFollowsTheChances() {
        ModspecCaches.CacheBase base = ModspecCaches.base(CACHE);
        int[] counts = new int[4];
        Random random = new Random(3L);
        int trials = 100_000;
        for (int trial = 0; trial < trials; trial++) {
            counts[base.nodeCount(random.nextLong())]++;
        }
        assertEquals(0, counts[0]);
        assertEquals(0.9, counts[1] / (double) trials, 0.01);
        assertEquals(0.09, counts[2] / (double) trials, 0.005);
        assertEquals(0.01, counts[3] / (double) trials, 0.002);
        assertEquals(3, ModspecCaches.base(TRIPLE_CACHE).nodeCount(1L));
    }

    @Test
    void aRowWithoutAnyNodeCountChanceIsNotACache() {
        assertNull(ModspecCaches.base("broken_cache"));
        assertNull(ModspecCaches.base("doctrine_chip"));
        assertTrue(ModspecCaches.isValidNodeCountChances("0.9;0.09;0.01"));
        assertFalse(ModspecCaches.isValidNodeCountChances("0;0"));
        assertFalse(ModspecCaches.isValidNodeCountChances("1;;1"));
        assertFalse(ModspecCaches.isValidNodeCountChances("-1;2"));
        assertFalse(ModspecCaches.isValidNodeCountChances(""));
    }

    @Test
    void aCacheDropsFromFleetsOfAnyFactionAndFromSalvage() {
        FactionFleetDrops.Source fleetSource = FactionFleetDrops.source(CACHE);
        assertNotNull(fleetSource);
        assertTrue(fleetSource.anyFaction());
        assertEquals(0.5f, fleetSource.chance(), 1e-6f);
        assertEquals(0.05f, FactionFleetDrops.chance(fleetSource, Map.of("independent", 10f)), 1e-6f);
        assertNull(FactionFleetDrops.source(TRIPLE_CACHE));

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
        ItemChances moreSubroutines = ItemChances.increasedBy(DropType.SUBROUTINE, 50f);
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
    void nodesWhoseVolumeIsOffNeverRoll() {
        SkillTree.unregister("abyss_notable");

        assertEquals(List.of("core_notable_a", "hegemony_notable"), SubroutineNodePools.candidates(ItemDefinitions.get(CACHE)));
        assertTrue(FactionFleetDrops.available(ItemDefinitions.get(CACHE)));
    }

    @Test
    void nodesBehindAClosedGateNeverRollWhetherGhostedOrConcealed() throws Exception {
        SkillTree.register(gatedNotable("remnant_notable", "REDACTED", "gate_remnant_fought"));
        SkillTree.register(gatedNotable("omega_notable", "omega", "gate_omega_found"));
        NodeGates.register(new JSONObject("{\"gate_remnant_fought\": {\"unlockConditions\": [{\"type\": \"remnantFought\"}]},"
                + " \"gate_omega_found\": {\"concealed\": true, \"unlockConditions\": [{\"type\": \"omegaFound\"}]}}"));
        try (MockSector mockSector = new MockSector()) {
            assertEquals(List.of("abyss_notable", "core_notable_a", "hegemony_notable"), SubroutineNodePools.candidates(ItemDefinitions.get(CACHE)));
        } finally {
            NodeGates.register(new JSONObject("{}"));
        }
    }

    @Test
    void theIntegrityCheckReportsBadCacheRows() throws Exception {
        Map<String, SkillNode> treeNodes = new LinkedHashMap<>(SkillTree.getAllNodes());
        JSONArray checkedRows = new JSONArray()
                .put(cacheRow("fine", "1").put(ModspecCaches.SALVAGE_CHANCE_COLUMN, "0.1"))
                .put(cacheRow("bad_chances", "1;x").put(ModspecCaches.DROP_CHANCE_COLUMN, "lots"))
                .put(cacheRow("excluding", "1").put(ModspecCaches.EXCLUDED_NODES_COLUMN,
                                "core_notable_a; core_notable_b; hegemony_notable; abyss_notable; core_small; missing")
                        .put(ModspecCaches.DROP_CHANCE_COLUMN, "0.1"))
                .put(ItemFixtures.subroutineRow("doctrine_chip", SubroutineKind.DOCTRINE).put(ModspecCaches.SALVAGE_CHANCE_COLUMN, "0.1"));

        List<String> messages = SubroutineDataRules.checkModspecCaches(checkedRows, treeNodes).stream()
                .filter(violation -> violation.severity() == Severity.ERROR).map(Violation::message).toList();

        assertEquals(List.of(
                "bad_chances has the node count chances \"1;x\"; expected numbers of 0 or more separated by ;, at least one above 0",
                "bad_chances has the drop chance \"lots\"; expected a number of 0 or more",
                "excluding excludes core_small, which is not a notable",
                "excluding excludes missing, which is not in the skill tree",
                "excluding has no notable left to roll",
                "doctrine_chip fills salvage_chance, but only MODSPEC_CACHE subroutines use it"), messages);
    }

    @Test
    void theShippedCacheIsValidAndHasNotablesToRoll() throws Exception {
        ModspecCaches.clear();
        ItemDefinitions.clear();
        RealSkillData.load();
        ItemFixtures.registerShippedItems();
        JSONArray shippedRows = HullItemRows.shippedRows(SubroutineDefinitions.dataPath());
        ModspecCaches.register(shippedRows);

        assertEquals(List.of(), SubroutineDataRules.checkModspecCaches(shippedRows, SkillTree.getDeclaredNodes()));
        assertEquals(1, ModspecCaches.bases().size());
        ModspecCaches.CacheBase base = ModspecCaches.bases().iterator().next();
        ItemDefinition definition = ItemDefinitions.get(base.definitionId());
        assertTrue(definition.unique());
        assertFalse(SubroutineNodePools.candidates(definition).isEmpty());
        assertEquals(List.of(0.9f, 0.09f, 0.01f), base.nodeCountChances());
        assertTrue(base.dropChance() > 0f);
        assertTrue(base.salvageChance() > 0f);
    }
}
