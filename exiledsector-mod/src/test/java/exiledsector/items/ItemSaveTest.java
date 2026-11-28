package exiledsector.items;

import com.thoughtworks.xstream.XStream;
import exiledsector.TestSaves;
import exiledsector.items.hull.HullItem;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.name.FrozenName;
import exiledsector.skills.skilleffect.EffectAliases;
import exiledsector.modifiers.ModifierSlot;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemSaveTest {

    @AfterEach
    void tearDown() {
        ItemDefinitions.clear();
    }

    @Test
    void anImmutableModifierKeepsItsSavedLockedFieldName() {
        RolledModifier immutable = RolledModifier.single(ModifierSlot.PREFIX, new RolledLine("HULL_MULT", 6f)).asImmutable();

        String xml = TestSaves.withItemAliases().toXML(immutable);
        RolledModifier loaded = (RolledModifier) TestSaves.withItemAliases().fromXML(xml);

        assertTrue(xml.contains("<locked>true</locked>"), xml);
        assertTrue(loaded.immutable());
    }

    @Test
    void anItemLoadedWhileItsDefinitionIsMissingKeepsItsModifiersForWhenTheDefinitionReturns() throws Exception {
        ItemStore store = new ItemStore();
        Item saved = store.add(HullItemRows.registerMilitary(), 5L);
        String xml = TestSaves.withItemAliases().toXML(store);
        ItemDefinitions.clear();

        Item restored = ((ItemStore) TestSaves.withItemAliases().fromXML(xml)).owned().get(0);

        assertEquals(UnresolvedItem.class, restored.getClass());
        assertEquals(saved.explicits(), restored.explicits());
        HullItemRows.registerMilitary();
        String resaved = TestSaves.withItemAliases().toXML(restored);
        assertTrue(resaved.startsWith("<exiledSector.Socketable>"), resaved);
        assertEquals(HullItem.class, TestSaves.withItemAliases().fromXML(resaved).getClass());
    }

    @Test
    void aSavedModifierWhoseEffectWasRenamedLoadsUnderTheCurrentName() throws Exception {
        ItemDefinition military = HullItemRows.registerMilitary();
        ItemStore store = new ItemStore();
        store.add(military, 1L);
        String xml = TestSaves.withItemAliases().toXML(store).replace("HULL_MULT", "OLD_HULL_MULT");
        EffectAliases.register(new JSONArray().put(new JSONObject().put("alias", "OLD_HULL_MULT").put("effect", "HULL_MULT")));
        try {
            Item restored = ((ItemStore) TestSaves.withItemAliases().fromXML(xml)).owned().get(0);

            assertTrue(restored.explicits().stream().noneMatch(modifier -> modifier.modifierId().startsWith("OLD_")), restored.explicits().toString());
            assertTrue(restored.explicits().stream().flatMap(modifier -> modifier.lines().stream()).noneMatch(line -> line.effectName().startsWith("OLD_")));
        } finally {
            EffectAliases.clear();
        }
    }

    @Test
    void theStoreSurvivesASaveAndLoadUnderStableNamesRatherThanJavaClassPaths() throws Exception {
        ItemDefinition military = HullItemRows.registerMilitary();
        ItemStore store = new ItemStore();
        Item saved = store.add(military, 99L);

        String xml = TestSaves.withItemAliases().toXML(store);
        ItemStore loaded = (ItemStore) TestSaves.withItemAliases().fromXML(xml);

        assertTrue(xml.contains("<exiledSector.SocketableStore>") && xml.contains("<exiledSector.HullItem>") && xml.contains("<exiledSector.RolledEffect>"), xml);
        assertFalse(xml.contains("exiledsector.socketables"), xml);
        Item restored = loaded.owned().get(0);
        assertEquals(ItemKind.BRIDGE, restored.kind());
        assertEquals(saved.id(), restored.id());
        assertEquals(saved.effects(), restored.effects());
        assertEquals(99L, restored.seed());
        assertEquals(saved.id().replace("1", "2"), loaded.add(military, 1L).id());
    }

    @Test
    void savesFromWhenHullItemsCouldBeFavouritedStillLoad() throws Exception {
        ItemDefinition military = HullItemRows.registerMilitary();
        ItemStore store = new ItemStore();
        Item saved = store.add(military, 1L);
        XStream gameLike = TestSaves.withItemAliases();
        gameLike.ignoreUnknownElements();

        String xml = TestSaves.withItemAliases().toXML(store).replace("</explicitModifiers>", "</explicitModifiers>\n<favourite>true</favourite>");
        ItemStore loaded = (ItemStore) gameLike.fromXML(xml);

        assertTrue(xml.contains("<favourite>true</favourite>"), xml);
        assertEquals(saved.effects(), loaded.owned().get(0).effects());
    }

    @Test
    void anItemSavedWhileItsDefinitionWasMissingLoadsAsTheTypeItsDefinitionGives() throws Exception {
        HullItemRows.registerMilitary();
        ItemStore store = new ItemStore();
        Item saved = store.add(ItemDefinitions.get(HullItemRows.MILITARY), 3L);
        String unresolvedXml = TestSaves.withItemAliases().toXML(store).replace("exiledSector.HullItem>", ItemSaveAliases.UNRESOLVED_ITEM_ALIAS + ">");

        ItemStore loaded = (ItemStore) TestSaves.withItemAliases().fromXML(unresolvedXml);

        assertTrue(unresolvedXml.contains("<" + ItemSaveAliases.UNRESOLVED_ITEM_ALIAS + ">"), unresolvedXml);
        Item restored = loaded.owned().get(0);
        assertEquals(HullItem.class, restored.getClass());
        assertEquals(saved.effects(), restored.effects());
        assertEquals(ItemKind.BRIDGE, restored.kind());
        assertTrue(TestSaves.withItemAliases().toXML(loaded).contains("<exiledSector.HullItem>"));
    }

    @Test
    void savedEffectNamesFollowARenameThroughTheAliasList() throws Exception {
        String rolledXml = TestSaves.withItemAliases().toXML(new RolledLine("HULL_MULT", 5f)).replace("HULL_MULT", "OLD_HULL_MULT");
        String nameXml = TestSaves.withItemAliases().toXML(new FrozenName("HULL_MULT", "HULL_MULT", null, null)).replace("HULL_MULT", "OLD_HULL_MULT");
        EffectAliases.register(new JSONArray().put(new JSONObject().put("alias", "OLD_HULL_MULT").put("effect", "HULL_MULT")));
        try {
            RolledLine loadedEffect = (RolledLine) TestSaves.withItemAliases().fromXML(rolledXml);
            FrozenName loadedName = (FrozenName) TestSaves.withItemAliases().fromXML(nameXml);

            assertTrue(rolledXml.contains("OLD_HULL_MULT"), rolledXml);
            assertEquals(new RolledLine("HULL_MULT", 5f), loadedEffect);
            assertEquals("HULL_MULT", loadedName.prefixModifierId());
            assertEquals("HULL_MULT", loadedName.suffixModifierId());
        } finally {
            EffectAliases.clear();
        }
    }

    @Test
    void cargoItemDataRoundTripsAndRejectsGarbage() {
        ItemData item = new ItemData("retired_item", -5L);

        assertEquals(item, ItemData.of(item.toSpecialItem()));
        assertEquals(null, ItemData.parse("no_seed"));
        assertEquals(null, ItemData.parse("id|not_a_number"));
        assertEquals(null, ItemData.parse(null));
    }
}
