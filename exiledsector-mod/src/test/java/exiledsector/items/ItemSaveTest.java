package exiledsector.items;

import exiledsector.TestCsv;
import exiledsector.TestSaves;
import exiledsector.items.hull.HullItem;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.skills.skilleffect.EffectAliases;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemSaveTest {

    @Test
    void anItemLoadedWhileItsDefinitionIsMissingKeepsItsModifiersForWhenTheDefinitionReturns() throws Exception {
        ItemStore store = new ItemStore();
        Item saved = store.add(HullItemRows.registerMilitary(), 5L);
        String xml = TestSaves.withItemAliases().toXML(store);
        ItemDefinitions.register(Map.of());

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
        TestCsv.load("alias", EffectAliases.dataPath(), new JSONArray().put(new JSONObject().put("alias", "OLD_HULL_MULT").put("effect", "HULL_MULT")), EffectAliases::load);
        Item restored = ((ItemStore) TestSaves.withItemAliases().fromXML(xml)).owned().get(0);

        assertTrue(restored.explicits().stream().noneMatch(modifier -> modifier.modifierId().startsWith("OLD_")), restored.explicits().toString());
        assertTrue(restored.explicits().stream().flatMap(modifier -> modifier.lines().stream()).noneMatch(line -> line.effectName().startsWith("OLD_")));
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
        assertEquals(RolledModifier.lines(saved.explicits()), RolledModifier.lines(restored.explicits()));
        assertEquals(99L, restored.seed());
        assertEquals(saved.id().replace("1", "2"), loaded.add(military, 1L).id());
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
        assertEquals(RolledModifier.lines(saved.explicits()), RolledModifier.lines(restored.explicits()));
        assertEquals(ItemKind.BRIDGE, restored.kind());
        assertTrue(TestSaves.withItemAliases().toXML(loaded).contains("<exiledSector.HullItem>"));
    }
}
