package exiledsector.items.subroutine.doctrine;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.TestSaves;
import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemRows;
import exiledsector.items.UnresolvedItem;
import exiledsector.items.ItemFixtures;
import exiledsector.items.ItemStore;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.subroutine.SocketTreeFixture;
import exiledsector.items.subroutine.Subroutine;
import exiledsector.items.subroutine.SubroutineKind;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.ShipFactsFixture;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.effects.DoctrineRevertRelease;
import exiledsector.skills.AllocationCheck;
import exiledsector.skills.IntegratedEffects;
import exiledsector.skills.IntegratedNodes;
import exiledsector.skills.NodeEligibility;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Set;

import static exiledsector.skills.TestTrees.placed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DoctrineOverridesTest {

    private static final String REWRITE = "doctrine_transform";
    private static final String AUGMENT = "doctrine_augment";
    private static final String NARROW = "doctrine_narrow";
    private static final String UNIQUE_RELIC = "relic";
    private static final List<String> NOTABLE_POOL = List.of("faction_a", "faction_b", "faction_c");

    @RegisterExtension
    final SocketTreeFixture socketTree = new SocketTreeFixture();

    private SkillNode socket;
    private SkillNode nearNotable;
    private SkillNode otherNearNotable;
    private SkillNode nearSmall;
    private SkillNode nearKeystone;
    private SkillNode farNotable;

    @BeforeEach
    void setUp() throws Exception {
        registerType(type("original", SkillTier.NOTABLE, "HULL_MULT", 5f).build());
        registerType(type("original_two", SkillTier.NOTABLE, "HULL_MULT", 6f).build());
        registerType(type("small_hull", SkillTier.SMALL, "HULL_MULT", 2f).build());
        registerType(type("old_keystone", SkillTier.KEYSTONE, "HULL_MULT", 10f).build());
        registerType(type("faction_a", SkillTier.NOTABLE, "ARMOR_PERCENT", 10f).build());
        registerType(type("faction_b", SkillTier.NOTABLE, "ARMOR_PERCENT", 11f).build());
        registerType(type("faction_c", SkillTier.NOTABLE, "ARMOR_PERCENT", 12f).build());
        registerType(type("faction_keystone", SkillTier.KEYSTONE, "ARMOR_PERCENT", 30f).build());
        registerType(new SkillType.Builder("plain", "Plain", "a.png", SkillTier.SMALL).build());
        registerType(new SkillType.Builder("socket_type", "Socket", "a.png", SkillTier.SOCKET).build());
        socket = placed("socket", "socket_type", 0f, 0f);
        nearNotable = placed("near_notable", "original", 100f, 0f);
        otherNearNotable = placed("other_near_notable", "original_two", 0f, 100f);
        nearSmall = placed("near_small", "small_hull", -100f, 0f);
        nearKeystone = placed("near_keystone", "old_keystone", 0f, -100f);
        farNotable = placed("far_notable", "original", 5000f, 0f);
        ItemModifiers.register(new JSONArray()
                .put(HullItemRows.modifierRow("ARMOR_PERCENT_TEST_DOCTRINE", "prefix", "doctrine", "ARMOR_PERCENT:2:4", ""))
                .put(HullItemRows.modifierRow("HULL_PERCENT_TEST_DOCTRINE", "prefix", "doctrine", "HULL_PERCENT:1:3", "")));
        TestItemRows.register(new JSONArray()
                .put(ItemFixtures.subroutineRow(REWRITE, SubroutineKind.DOCTRINE))
                .put(ItemFixtures.subroutineRow(AUGMENT, SubroutineKind.DOCTRINE))
                .put(ItemFixtures.subroutineRow(NARROW, SubroutineKind.DOCTRINE))
                .put(ItemFixtures.subroutineRow(UNIQUE_RELIC, SubroutineKind.UNIQUE).put("unique", "true").put("lines", "HULL_MULT:1:1")
                        .put("source", "faction:pirates")));
        DoctrineArchives.register(new JSONArray()
                .put(archiveRow(REWRITE, "REWRITE", "large").put("notables", String.join("; ", NOTABLE_POOL))
                        .put("keystones", "faction_keystone").put("small_nodes", "plain"))
                .put(archiveRow(AUGMENT, "AUGMENT", "large").put("modifiers", "@ARMOR_PERCENT_TEST_DOCTRINE; @HULL_PERCENT_TEST_DOCTRINE")
                        .put("min_lines", "1").put("max_lines", "2"))
                .put(archiveRow(NARROW, "REWRITE", "large").put("notables", "original_two")));
    }

    private static SkillType.Builder type(String id, SkillTier tier, String effectName, float magnitude) {
        return new SkillType.Builder(id, id, "a.png", tier).effects(List.of(new SkillTypeEffect(SkillEffect.byName(effectName), magnitude)));
    }

    private static void registerType(SkillType type) {
        SkillTree.registerType(type);
    }

    private static JSONObject archiveRow(String id, String behaviour, String radius) throws Exception {
        return new JSONObject().put("id", id).put("behaviour", behaviour).put("radius", radius);
    }

    private ShipSkillData shipWith(String definitionId, long seed, SkillNode... allocated) {
        ShipSkillData data = new ShipSkillData();
        ShipTrees.allocate(data, socket, 0);
        for (SkillNode node : allocated) {
            ShipTrees.allocate(data, node, 0);
        }
        Item doctrine = ItemStore.get().add(ItemData.rolled(ItemDefinitions.get(definitionId), seed));
        data.socketItem(socket.getId(), doctrine.id());
        return data;
    }

    @Test
    void aNodeRewrittenIntoAnIntegrableReplacementCanBeIntegratedAndKeepsItThroughRevertAndLoad() {
        for (String typeId : NOTABLE_POOL) {
            registerType(integrable(typeId, "ARMOR_PERCENT", 10f, 15f));
        }
        ShipSkillData data = shipWith(REWRITE, 9L, nearNotable, nearSmall);
        String doctrineItemId = data.getSocketedItems().get(socket.getId());
        String replacementId = nearNotable.resolveEffectiveType(data).getId();

        assertTrue(IntegratedNodes.canIntegrate(data, nearNotable));
        data.integrate(nearNotable.getId());
        data.integrate(nearSmall.getId());
        assertEquals(List.of(effect("ARMOR_PERCENT", 15f)), currentEffects(data, nearNotable));
        assertEquals(2, IntegratedNodes.forgetInapplicable(data, SkillTree.getDeclaredNodes()));
        assertEquals(Set.of(nearNotable.getId()), data.getIntegratedNodeIds());

        data.unsocketItem(socket.getId());
        assertEquals(List.of(effect("HULL_MULT", 5f)), currentEffects(data, nearNotable));
        assertEquals(0, IntegratedNodes.forgetInapplicable(data, SkillTree.getDeclaredNodes()));

        data.socketItem(socket.getId(), doctrineItemId);
        assertEquals(replacementId, nearNotable.resolveEffectiveType(data).getId());
        assertEquals(List.of(effect("ARMOR_PERCENT", 15f)), currentEffects(data, nearNotable));
    }

    private static SkillType integrable(String id, String effectName, float normalMagnitude, float integratedMagnitude) {
        return type(id, SkillTier.NOTABLE, effectName, normalMagnitude)
                .integratedEffects(new IntegratedEffects(List.of(effect(effectName, integratedMagnitude)), List.of(), List.of()))
                .build();
    }

    private static SkillTypeEffect effect(String effectName, float magnitude) {
        return new SkillTypeEffect(SkillEffect.byName(effectName), magnitude);
    }

    private static List<SkillTypeEffect> currentEffects(ShipSkillData data, SkillNode node) {
        return IntegratedNodes.effectsFor(data, node.getId(), node.resolveEffectiveType(data), HullSize.CRUISER);
    }

    @Test
    void replacementsSurviveANewTypeEnteringThePool() throws Exception {
        registerType(type("faction_new", SkillTier.NOTABLE, "ARMOR_PERCENT", 13f).build());
        List<String> widerPool = List.of("faction_a", "faction_b", "faction_c", "faction_new");
        long seed = seedWhereFirstChoiceIs("faction_new", nearNotable, widerPool);
        ShipSkillData data = shipWith(REWRITE, seed, nearNotable, otherNearNotable);
        String nearPick = nearNotable.resolveEffectiveType(data).getId();
        String otherPick = otherNearNotable.resolveEffectiveType(data).getId();

        registerRewriteArchive(widerPool);

        assertEquals(nearPick, nearNotable.resolveEffectiveType(data).getId());
        assertEquals(otherPick, otherNearNotable.resolveEffectiveType(data).getId());
        assertEquals("faction_new", nearNotable.resolveEffectiveType(shipWith(REWRITE, seed, nearNotable)).getId(),
                "an archive first seen after the change takes the new type");
    }

    @Test
    void frozenAugmentLinesSurviveNewModifiersAndRollRangeChanges() throws Exception {
        ShipSkillData data = shipWith(AUGMENT, 5L, nearNotable);
        List<SkillTypeEffect> before = DoctrineOverrides.addedEffects(data, nearNotable, HullSize.CRUISER);

        ItemModifiers.register(new JSONArray()
                .put(HullItemRows.modifierRow("ARMOR_PERCENT_TEST_DOCTRINE", "prefix", "doctrine", "ARMOR_PERCENT:20:40", ""))
                .put(HullItemRows.modifierRow("HULL_PERCENT_TEST_DOCTRINE", "prefix", "doctrine", "HULL_PERCENT:10:30", ""))
                .put(HullItemRows.modifierRow("HULL_MULT_TEST_DOCTRINE", "prefix", "doctrine", "HULL_MULT:7:7", "")));
        DoctrineArchives.register(new JSONArray().put(archiveRow(AUGMENT, "AUGMENT", "large")
                .put("modifiers", "@HULL_MULT_TEST_DOCTRINE:1000; @ARMOR_PERCENT_TEST_DOCTRINE; @HULL_PERCENT_TEST_DOCTRINE")
                .put("min_lines", "1").put("max_lines", "2")));

        assertEquals(before, DoctrineOverrides.addedEffects(data, nearNotable, HullSize.CRUISER));
        ShipSkillData fresh = shipWith(AUGMENT, 5L, nearNotable);
        assertNotEquals(before, DoctrineOverrides.addedEffects(fresh, nearNotable, HullSize.CRUISER));
    }

    @Test
    void frozenNodesSurviveASaveAMirrorAndTheSkillTreeBeingSwitchedOff() {
        for (String definitionId : List.of(REWRITE, AUGMENT)) {
            ShipSkillData data = shipWith(definitionId, 31L, nearNotable);
            nearNotable.resolveEffectiveType(data);
            DoctrineOverrides.addedEffects(data, nearNotable, HullSize.CRUISER);
            Subroutine doctrine = doctrineOf(data);
            assertFalse(doctrine.frozenDoctrineNodes().isEmpty(), definitionId);

            String xml = TestSaves.withItemAliases().toXML(doctrine);
            Subroutine loaded = (Subroutine) TestSaves.withItemAliases().fromXML(xml);
            Subroutine mirror = (Subroutine) doctrine.mirrorAs("mirror");
            Subroutine switchedBackOn = new Subroutine(new UnresolvedItem(doctrine));

            assertFalse(xml.contains("exiledsector.items.subroutine.doctrine"), xml);
            for (Subroutine copy : List.of(loaded, mirror, switchedBackOn)) {
                assertEquals(doctrine.frozenDoctrineNodes().replacementPools(), copy.frozenDoctrineNodes().replacementPools(), definitionId);
                assertEquals(RolledModifier.lines(doctrine.frozenDoctrineNodes().augmentModifiers().getOrDefault(nearNotable.getId(), List.of())),
                        RolledModifier.lines(copy.frozenDoctrineNodes().augmentModifiers().getOrDefault(nearNotable.getId(), List.of())), definitionId);
            }
        }
    }

    private Subroutine doctrineOf(ShipSkillData data) {
        return (Subroutine) ItemStore.lookup(data.getSocketedItems().get(socket.getId()));
    }

    private static long seedWhereFirstChoiceIs(String typeId, SkillNode node, List<String> pool) {
        for (long seed = 0; seed < 1000; seed++) {
            if (DoctrineRewriter.candidateOrder(seed, node.getId(), pool).get(0).equals(typeId)) {
                return seed;
            }
        }
        throw new AssertionError("no seed ranks " + typeId + " first");
    }

    private static void registerRewriteArchive(List<String> notablePool) throws Exception {
        DoctrineArchives.register(new JSONArray().put(archiveRow(REWRITE, "REWRITE", "large").put("notables", String.join("; ", notablePool))
                .put("keystones", "faction_keystone").put("small_nodes", "plain")));
    }

    private AllocationCheck frigateGate(ShipSkillData data) {
        ShipFacts frigate = ShipFactsFixture.of(HullSize.FRIGATE, ShieldType.FRONT).baseArmor(100f).build();
        DoctrineOverrides.bindShipFacts(data, () -> frigate);
        return new AllocationCheck(data, SkillTree.topology(), socket.getId(), new AllocationCheck.Budget(100, 1, 100),
                NodeEligibility.Context.of(data, frigate, null, null));
    }

    @Test
    void twoRevertedOriginalsThatExcludeEachOtherReleaseOnlyOne() {
        registerType(new SkillType.Builder("rival_a", "A", "a.png", SkillTier.NOTABLE).exclusiveSkillTypeIds(List.of("rival_b")).build());
        registerType(new SkillType.Builder("rival_b", "B", "a.png", SkillTier.NOTABLE).exclusiveSkillTypeIds(List.of("rival_a")).build());
        SkillNode first = placed("a_rival_node", "rival_a", 100f, 100f);
        SkillNode second = placed("b_rival_node", "rival_b", -100f, 100f);
        ShipSkillData data = shipWith(REWRITE, 14L);
        frigateGate(data);
        ShipTrees.allocate(data, first, null, 0);
        ShipTrees.allocate(data, second, null, 0);
        assertEquals(Set.of(first.getId(), second.getId()), data.getReplacementAllocatedNodeIds());
        ShipFacts frigate = ShipFactsFixture.of(HullSize.FRIGATE, ShieldType.FRONT).baseArmor(100f).build();

        data.unsocketItem(socket.getId());

        assertEquals(List.of(first.getId()), DoctrineRevertRelease.release(data, frigate, SkillTree.topology(), socket.getId()).nodeIds());
        assertTrue(data.isAllocated(second.getId()));
    }
}
