package exiledsector.ui.node;

import exiledsector.i18n.Catalogue;
import exiledsector.i18n.I18n;
import exiledsector.i18n.RealCatalogue;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.aura.AuraReservations;
import exiledsector.skills.skilleffect.aura.AuraSkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.items.subroutine.doctrine.DoctrineOverrides;
import exiledsector.skills.LogisticsNodes;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class NodeSearchTest {

    private final NodeAllocator.Snapshot tree = snapshotHiding();

    private static NodeAllocator.Snapshot snapshotHiding(String... hiddenNodeIds) {
        return new NodeAllocator.Snapshot(mock(ShipSkillData.class), null, 0, Set.of(hiddenNodeIds), Set.of(), null, null);
    }

    private static SkillNode node(String id, String name) {
        return TestTrees.unregistered(id + "_1", TestTrees.type(id, name, SkillTier.SMALL).build());
    }

    @Test
    void inAnotherLanguageSearchAlsoMatchesTheEnglishNameAndTheId() {
        Catalogue chinese = new Catalogue("zh_CN", Map.of("skillType.armor.name", "重型装甲"));
        I18n.install(chinese, chinese);
        NodeSearch search = new NodeSearch(null);
        SkillNode armor = node("armor", "Heavy Armor");

        search.setQuery("重型");
        assertTrue(search.matches(armor, tree));
        search.setQuery("heavy");
        assertTrue(search.matches(armor, tree));
        search.setQuery("armor");
        assertTrue(search.matches(armor, tree));
        assertEquals("重型装甲", armor.getType().getDisplayName());
        assertEquals("Heavy Armor", armor.getType().getSourceName());
    }

    @Test
    void anEmptyQueryMatchesNothingAndDimsNothing() {
        NodeSearch search = new NodeSearch(null);
        SkillNode armor = node("armor", "Heavy Armor");

        assertFalse(search.isActive());
        assertFalse(search.matches(armor, tree));
        assertEquals(1f, search.nodeAlpha(armor, tree));
        assertEquals(1f, search.backgroundAlpha());
    }

    @Test
    void aSingleCharacterMatchesNamesContainingItIgnoringCase() {
        NodeSearch search = new NodeSearch(null);
        SkillNode armor = node("armor", "Heavy Armor");
        SkillNode flux = node("flux", "Flux Coil");

        search.setQuery("H");

        assertTrue(search.matches(armor, tree));
        assertFalse(search.matches(flux, tree));
        assertEquals(1f, search.nodeAlpha(armor, tree));
        assertEquals(NodeSearch.DIM_ALPHA, search.nodeAlpha(flux, tree));
        assertEquals(NodeSearch.DIM_ALPHA, search.backgroundAlpha());
    }

    @Test
    void aHiddenNodeNeverMatchesAndStaysDimmed() {
        NodeSearch search = new NodeSearch(null);
        SkillNode armor = node("armor", "Heavy Armor");
        NodeAllocator.Snapshot hidingArmor = snapshotHiding("armor_1");

        search.setQuery("armor");

        assertFalse(search.matches(armor, hidingArmor));
        assertEquals(NodeSearch.DIM_ALPHA, search.nodeAlpha(armor, hidingArmor));
    }

    @Test
    void connectorsStayBrightOnlyWhenBothEndsMatch() {
        NodeSearch search = new NodeSearch(null);
        SkillNode armor = node("armor", "Heavy Armor");
        SkillNode plating = node("plating", "Armor Plating");
        SkillNode flux = node("flux", "Flux Coil");

        search.setQuery("armor");

        assertEquals(1f, search.connectorAlpha(armor, plating, tree));
        assertEquals(NodeSearch.DIM_ALPHA, search.connectorAlpha(armor, flux, tree));
    }

    @Test
    void aHoveredStatLightsOnlyTheNodesBehindItOverAnyQuery() {
        NodeSearch search = new NodeSearch(null);
        SkillNode armor = node("armor", "Heavy Armor");
        SkillNode flux = node("flux", "Flux Coil");
        search.setQuery("armor");

        search.setStatFocus(Set.of("flux_1"));

        assertTrue(search.matches(flux, tree));
        assertFalse(search.matches(armor, tree));
        assertEquals(NodeSearch.DIM_ALPHA, search.nodeAlpha(armor, tree));

        search.setStatFocus(Set.of());

        assertTrue(search.matches(armor, tree));
        assertFalse(search.matches(flux, tree));
    }

    @Test
    void theLogisticsFocusLightsOnlyLogisticsNotablesOverAnyQuery() {
        SkillNode logistics = TestTrees.unregistered("ground_support_1", TestTrees.type("ground_support", "Ground Support", SkillTier.NOTABLE)
                .tags(List.of(LogisticsNodes.TAG))
                .build());
        SkillNode armor = node("armor", "Heavy Armor");
        NodeSearch search = new NodeSearch(null);
        search.setQuery("armor");

        search.setLogisticsFocus(true);

        assertTrue(search.matches(logistics, tree));
        assertFalse(search.matches(armor, tree));

        search.setLogisticsFocus(false);

        assertTrue(search.matches(armor, tree));
        assertFalse(search.matches(logistics, tree));
    }

    @Test
    void effectLinesMatchButTheDescriptionTextDoesNot() {
        I18n.install(RealCatalogue.english(), RealCatalogue.english());
        SkillType type = TestTrees.type("bulkheads", "Bulkheads", SkillTier.SMALL)
                .effects(List.of(new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 10f)))
                .flavour("The crew welded spare plating everywhere.")
                .build();
        SkillNode node = TestTrees.unregistered("bulkheads_1", type);
        NodeSearch search = new NodeSearch(null);

        search.setQuery("Hull Points");
        assertTrue(search.matches(node, tree));
        search.setQuery("welded");
        assertFalse(search.matches(node, tree));
    }

    @Test
    void anAurasFluxReservationIsLeftOutOfTheSearchedText() throws Exception {
        I18n.install(RealCatalogue.english(), RealCatalogue.english());
        AuraReservations.register(new JSONArray().put(new JSONObject().put("aura", "rate_of_fire").put("percent", "15")));
        SkillNode aura = TestTrees.unregistered("lions_roar_1", TestTrees.typeWithEffect("lions_roar", "Lion's Roar", SkillTier.NOTABLE,
                AuraSkillEffect.RATE_OF_FIRE_AURA_MULT, 10f));
        SkillNode armor = node("armor", "Heavy Armor");
        NodeSearch search = new NodeSearch(null);

        search.setQuery("rate of fire");
        assertTrue(search.matches(aura, tree));
        search.setQuery("flux capacity");
        assertFalse(search.matches(aura, tree));

        try (MockedStatic<DoctrineOverrides> doctrines = Mockito.mockStatic(DoctrineOverrides.class)) {
            doctrines.when(() -> DoctrineOverrides.addedEffects(tree.skillData(), armor, null))
                    .thenReturn(List.of(new SkillTypeEffect(AuraSkillEffect.RATE_OF_FIRE_AURA_MULT, 10f)));

            assertFalse(search.matches(armor, tree));
            search.setQuery("rate of fire");
            assertTrue(search.matches(armor, tree));
        }
    }

    @Test
    void effectsAnInstalledDoctrineAddsToANodeMatch() {
        I18n.install(RealCatalogue.english(), RealCatalogue.english());
        SkillNode armor = node("armor", "Heavy Armor");
        NodeSearch search = new NodeSearch(null);
        search.setQuery("hull points");

        try (MockedStatic<DoctrineOverrides> doctrines = Mockito.mockStatic(DoctrineOverrides.class)) {
            doctrines.when(() -> DoctrineOverrides.addedEffects(tree.skillData(), armor, null))
                    .thenReturn(List.of(new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 10f)));

            assertTrue(search.matches(armor, tree));
        }
        search.setQuery("hull points");
        assertFalse(search.matches(armor, tree));
    }

    @Test
    void choiceNodesMatchOnAnyOfTheirOptionNames() {
        TestTrees.registered(TestTrees.type("shields", "Shield Upgrade", SkillTier.NOTABLE).build());
        SkillNode node = TestTrees.unregistered("pick_1", TestTrees.type("pick", "Pick One", SkillTier.NOTABLE)
                .choiceOptionIds(List.of("shields"))
                .build());
        NodeSearch search = new NodeSearch(null);
        search.setQuery("shield");

        assertTrue(search.matches(node, tree));
    }

    @Test
    void nextMatchCyclesThroughMatchesInTreeOrderSkippingTheRest() {
        NodeSearch search = new NodeSearch(null);
        SkillNode armor = node("armor", "Heavy Armor");
        SkillNode flux = node("flux", "Flux Coil");
        SkillNode plating = node("plating", "Armor Plating");
        List<SkillNode> nodes = List.of(armor, flux, plating);
        search.setQuery("armor");

        assertEquals(armor, search.nextMatch(nodes, tree));
        assertEquals(plating, search.nextMatch(nodes, tree));
        assertEquals(armor, search.nextMatch(nodes, tree));
    }

    @Test
    void changingTheQueryRestartsFromTheFirstMatch() {
        NodeSearch search = new NodeSearch(null);
        SkillNode armor = node("armor", "Heavy Armor");
        SkillNode plating = node("plating", "Armor Plating");
        List<SkillNode> nodes = List.of(armor, plating);
        search.setQuery("armor");
        search.nextMatch(nodes, tree);

        search.setQuery("armo");

        assertEquals(armor, search.nextMatch(nodes, tree));
    }

    @Test
    void nextMatchIsNullWithoutAQueryOrAnyMatch() {
        NodeSearch search = new NodeSearch(null);
        List<SkillNode> nodes = List.of(node("armor", "Heavy Armor"));

        assertNull(search.nextMatch(nodes, tree));
        search.setQuery("flux");
        assertNull(search.nextMatch(nodes, tree));
    }
}
