package exiledsector.items.subroutine;

import exiledsector.TestSaves;
import exiledsector.i18n.StyledText;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemRows;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTypes;
import exiledsector.items.UnresolvedItem;
import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.crafting.ItemCrafting;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.items.doctrine.DoctrineArchive;
import exiledsector.items.drop.NpcItems;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.modifier.SlottedLine;
import exiledsector.skills.DescriptionLine;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.TestTrees;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static exiledsector.items.ItemFixtures.doctrineArchiveRow;
import static exiledsector.items.ItemFixtures.subroutineRow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubroutineCreationRollsTest {

    private static final String VOLUME = "volume_sub";
    private static final String BYPASS = "bypass_sub";
    private static final String DOCTRINE = "doctrine_sub";
    private static final String UNIQUE = "unique_sub";
    private static final List<String> FIRST_POOL = List.of("notable_c", "notable_a", "notable_b", "notable_d");
    private static final List<String> SECOND_POOL = List.of("notable_x", "notable_y");

    private final ItemStore store = new ItemStore();

    @BeforeEach
    void setUp() throws Exception {
        registerDefinitions();
    }

    private static void registerDefinitions() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(subroutineRow(VOLUME, SubroutineKind.MODSPEC_CACHE))
                .put(subroutineRow(BYPASS, SubroutineKind.BYPASS))
                .put(doctrineArchiveRow(DOCTRINE))
                .put(subroutineRow(UNIQUE, SubroutineKind.UNIQUE).put("unique", "true")));
    }

    private Subroutine stored(String definitionId, long seed) {
        return (Subroutine) storedItem(definitionId, seed);
    }

    private Item storedItem(String definitionId, long seed) {
        return store.add(ItemDefinitions.get(definitionId), seed);
    }

    private static List<String> plainLines(Item item) {
        return item.headerLines().stream().map(StyledText::plain).toList();
    }

    private static List<String> explicitLines(Item item) {
        return item.effectLines(false).stream().map(StyledText::plain).toList();
    }

    @Test
    void bypassSubroutinesAreBornCorruptedOnEveryCreationPath() {
        for (String definitionId : List.of(BYPASS)) {
            List<Item> created = new ArrayList<>();
            created.add(stored(definitionId, 3L));
            created.add(Item.create("loose", definitionId, 4L, List.of()));
            created.add(ItemData.rolled(ItemDefinitions.get(definitionId), 5L).preview());
            created.add(ItemData.of(new ItemData(definitionId, 6L).toSpecialItem()).preview());
            created.add(NpcItems.resolve(NpcItems.id(definitionId, 7L)));
            created.add(store.add(NpcItems.item(NpcItems.id(definitionId, 8L))));
            created.add(new Subroutine(new UnresolvedItem("converted", definitionId, 9L, List.of())));

            for (Item item : created) {
                assertTrue(item.corrupted(), definitionId + " " + item.id());
                assertSame(CorruptionOutcome.INNATE, item.corruption(), definitionId + " " + item.id());
            }
        }
    }

    @Test
    void doctrineUniqueAndCacheSubroutinesAreNotBornCorrupted() {
        for (String definitionId : List.of(DOCTRINE, UNIQUE, VOLUME)) {
            assertFalse(storedItem(definitionId, 3L).corrupted(), definitionId);
            assertFalse(NpcItems.resolve(NpcItems.id(definitionId, 7L)).corrupted(), definitionId);
            assertFalse(ItemTypes.supportOf(ItemDefinitions.get(definitionId)).convert(new UnresolvedItem("converted", definitionId, 9L, List.of())).corrupted(),
                    definitionId);
        }
    }

    @Test
    void doctrineArchivesAreUniqueAndShowTheirPerShipLimit() {
        Item doctrine = storedItem(DOCTRINE, 3L);
        Item volume = storedItem(VOLUME, 3L);

        assertEquals(ItemRarity.UNIQUE, doctrine.rarity());
        assertFalse(doctrine.definition().unique());
        assertEquals("Limited to 1 doctrine archive", doctrine.limitLine().plain());
        assertNull(volume.limitLine());
        assertTrue(ItemCrafting.canUse(Nanoswarm.CORRUPTION, doctrine, definition -> true));
    }

    @Test
    void aBornCorruptedSubroutineRefusesEveryCraftingItemThatAnUncorruptedOneTakes() {
        Item doctrine = storedItem(DOCTRINE, 3L);
        assertTrue(ItemCrafting.canUse(Nanoswarm.CORRUPTION, doctrine, definition -> true));
        assertTrue(ItemCrafting.canUse(Nanoswarm.REPLICATION, doctrine, definition -> true));

        for (String definitionId : List.of(BYPASS)) {
            Item bornCorrupted = stored(definitionId, 3L);
            for (Nanoswarm craftingItem : Nanoswarm.values()) {
                assertFalse(ItemCrafting.canUse(craftingItem, bornCorrupted, definition -> true), craftingItem + " on " + definitionId);
            }
        }
    }

    @Test
    void theTooltipSaysCorrupted() {
        List<String> lines = plainLines(stored(BYPASS, 3L));

        assertTrue(lines.contains("Corrupted"), lines.toString());
        assertFalse(plainLines(stored(VOLUME, 3L)).contains("Corrupted"));
    }

    @Test
    void theNodePickIsDeterministicAndIgnoresCandidateOrder() {
        List<String> reversed = new ArrayList<>(FIRST_POOL);
        Collections.reverse(reversed);
        Set<String> seen = new HashSet<>();
        for (long seed = -20; seed < 20; seed++) {
            List<String> picked = SubroutineNodePools.pick(FIRST_POOL, seed, 1);
            assertEquals(picked, SubroutineNodePools.pick(reversed, seed, 1));
            assertEquals(picked, SubroutineNodePools.pick(FIRST_POOL, seed, 1));
            assertEquals(picked, SubroutineNodePools.pick(List.of("notable_a", "notable_b", "notable_a", "notable_c", "notable_d", " "), seed, 1));
            seen.addAll(picked);
        }
        assertEquals(Set.copyOf(FIRST_POOL), seen);
        assertEquals(List.of("notable_c", "notable_b", "notable_x"), List.of(SubroutineNodePools.pick(FIRST_POOL, 42L, 1).get(0),
                SubroutineNodePools.pick(FIRST_POOL, -7L, 1).get(0), SubroutineNodePools.pick(SECOND_POOL, 42L, 1).get(0)),
                "NPC item ids decode to these nodes, so the pick must never change");
        assertEquals(List.of(), SubroutineNodePools.pick(List.of(), 1L, 1));
        assertEquals(List.of(), SubroutineNodePools.pick(null, 1L, 1));
    }

    @Test
    void withoutAPoolANodeRollingKindLeavesTheNodeEmptyAndDoesNotCrash() {
        Subroutine volume = stored(VOLUME, 3L);
        SubroutineNodePools.use(SubroutineKind.BYPASS, definition -> List.of());

        assertEquals(List.of(), volume.rolledNodeIds());
        assertEquals(List.of(), stored(BYPASS, 3L).rolledNodeIds());
        assertTrue(explicitLines(volume).stream().noneMatch(line -> line.startsWith("Allocates")), explicitLines(volume).toString());
    }

    @Test
    void aBrokenPoolRollsNoNodeInsteadOfCrashing() {
        SubroutineNodePools.use(SubroutineKind.MODSPEC_CACHE, definition -> {
            throw new IllegalStateException("tree not ready");
        });

        assertEquals(List.of(), stored(VOLUME, 3L).rolledNodeIds());
    }

    @Test
    void onlyKindsThatRollANodeGetOneAndEachPathAgreesOnIt() {
        SubroutineNodePools.use(SubroutineKind.MODSPEC_CACHE, definition -> FIRST_POOL);
        List<String> expected = SubroutineNodePools.pick(FIRST_POOL, 42L, 1);

        assertEquals(expected, stored(VOLUME, 42L).rolledNodeIds());
        assertEquals(expected, ((Subroutine) NpcItems.resolve(NpcItems.id(VOLUME, 42L))).rolledNodeIds());
        assertEquals(expected, ((Subroutine) store.add(NpcItems.item(NpcItems.id(VOLUME, 42L)))).rolledNodeIds());
        assertEquals(expected, ((Subroutine) ItemData.of(new ItemData(VOLUME, 42L).toSpecialItem()).preview()).rolledNodeIds());
        assertInstanceOf(DoctrineArchive.class, storedItem(DOCTRINE, 42L));
        assertEquals(List.of(), stored(UNIQUE, 42L).rolledNodeIds());
    }

    @Test
    void theRolledNodeIsFrozenThroughCopiesAndSavesWhenThePoolChanges() {
        SubroutineNodePools.use(SubroutineKind.BYPASS, definition -> FIRST_POOL);
        Subroutine original = stored(BYPASS, 11L);
        List<String> rolledNodeIds = original.rolledNodeIds();
        assertEquals(1, rolledNodeIds.size());
        String xml = TestSaves.withItemAliases().toXML(store);

        SubroutineNodePools.use(SubroutineKind.BYPASS, definition -> SECOND_POOL);
        Subroutine reloaded = (Subroutine) ((ItemStore) TestSaves.withItemAliases().fromXML(xml)).owned().get(0);
        Subroutine mirror = (Subroutine) store.addMirrorOf(original);
        Subroutine converted = new Subroutine(original);

        assertTrue(xml.contains("<rolledNodeIds>") && xml.contains("<string>" + rolledNodeIds.get(0) + "</string>"), xml);
        assertEquals(rolledNodeIds, reloaded.rolledNodeIds());
        assertEquals(CorruptionOutcome.INNATE, reloaded.corruption());
        assertEquals(rolledNodeIds, mirror.rolledNodeIds());
        assertEquals(rolledNodeIds, converted.rolledNodeIds());
        assertTrue(SECOND_POOL.containsAll(stored(BYPASS, 11L).rolledNodeIds()), "a new item rolls from the current pool");
    }

    @Test
    void theRolledNodeSurvivesALoadWhileTheDefinitionIsMissing() throws Exception {
        SubroutineNodePools.use(SubroutineKind.MODSPEC_CACHE, definition -> FIRST_POOL);
        List<String> rolledNodeIds = stored(VOLUME, 12L).rolledNodeIds();
        String xml = TestSaves.withItemAliases().toXML(store);

        ItemDefinitions.register(Map.of());
        Item unresolved = ((ItemStore) TestSaves.withItemAliases().fromXML(xml)).owned().get(0);
        assertEquals(UnresolvedItem.class, unresolved.getClass());
        String resaved = TestSaves.withItemAliases().toXML(unresolved);

        SubroutineNodePools.use(SubroutineKind.MODSPEC_CACHE, definition -> SECOND_POOL);
        registerDefinitions();
        Item restored = (Item) TestSaves.withItemAliases().fromXML(resaved);

        assertEquals(Subroutine.class, restored.getClass());
        assertEquals(rolledNodeIds, ((Subroutine) restored).rolledNodeIds());
        assertNull(restored.corruption());
    }

    @Test
    void theTooltipNamesTheRolledNodeAndCopesWithANodeThatIsGone() {
        TestTrees.node("notable_a", TestTrees.type("test_keystone", "Safety Overrides", SkillTier.KEYSTONE).build());
        SubroutineNodePools.use(SubroutineKind.MODSPEC_CACHE, definition -> List.of("notable_a"));
        Subroutine known = stored(VOLUME, 1L);
        SubroutineNodePools.use(SubroutineKind.MODSPEC_CACHE, definition -> List.of("removed_node"));
        Subroutine orphaned = stored(VOLUME, 2L);

        assertTrue(explicitLines(known).contains("Allocates Safety Overrides"), explicitLines(known).toString());
        assertTrue(plainLines(known).stream().noneMatch(line -> line.startsWith("Allocates")), plainLines(known).toString());
        assertEquals(List.of("removed_node"), orphaned.rolledNodeIds());
        assertTrue(explicitLines(orphaned).contains("Allocates an unknown node (no longer in the skill tree)"), explicitLines(orphaned).toString());
    }

    @Test
    void eachAllocatedNodeIsAnExplicitLineWhoseDetailsAreOnlyThatNodesEffects() {
        SkillType keystone = TestTrees.type("test_keystone", "Safety Overrides", SkillTier.KEYSTONE)
                .effects(List.of(new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 10f))).flavour("Crew notes").build();
        TestTrees.node("notable_a", keystone);
        SubroutineNodePools.use(SubroutineKind.MODSPEC_CACHE, definition -> List.of("notable_a", "removed_node"));
        Subroutine volume = stored(VOLUME, 1L);
        List<String> effectLines = SkillNode.describeEffects(keystone, null).stream().map(DescriptionLine::plain).toList();

        List<SlottedLine> explicit = volume.slottedEffectLines(false, null);
        List<String> expandedLines = volume.effectLines(true).stream().map(StyledText::plain).toList();
        List<String> idleLines = volume.effectLines(false, null, List.of(NodeGrantStatus.of("notable_a", NodeGrantStatus.State.BY_PATH)))
                .stream().map(StyledText::plain).toList();

        assertEquals(List.of("Allocates Safety Overrides"),
                explicit.stream().map(line -> line.text().plain()).toList());
        assertEquals("Safety Overrides", explicit.get(0).detailTitle());
        assertEquals(effectLines, explicit.get(0).details().stream().map(StyledText::plain).toList());
        assertFalse(effectLines.isEmpty());
        assertTrue(expandedLines.containsAll(effectLines.stream().map(line -> "- " + line).toList()), expandedLines.toString());
        assertTrue(expandedLines.stream().noneMatch(line -> line.contains("Crew notes")), expandedLines.toString());
        assertEquals("Allocates Safety Overrides (idle: already allocated)", idleLines.get(0));
        assertTrue(explicitLines(stored(BYPASS, 1L)).stream().noneMatch(line -> line.startsWith("Allocates")));
    }

    @Test
    void aSubroutineFitsATreeSocketOnlyWhileItsDefinitionHasAKind() {
        SkillNode socket = TestTrees.unregistered("socket", TestTrees.type("socket_type", SkillTier.SOCKET).build());
        SkillNode notable = TestTrees.unregistered("notable", TestTrees.type("notable_type", SkillTier.NOTABLE).build());
        Subroutine unique = stored(UNIQUE, 1L);
        Subroutine withoutDefinition = new Subroutine(new UnresolvedItem("orphan", "not_loaded", 1L, List.of()));

        assertTrue(unique.canSocketInto(socket));
        assertFalse(unique.canSocketInto(notable));
        assertFalse(withoutDefinition.canSocketInto(socket));
    }
}
