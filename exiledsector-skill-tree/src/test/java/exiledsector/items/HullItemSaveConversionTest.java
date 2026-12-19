package exiledsector.items;

import exiledsector.TestSaves;
import exiledsector.items.doctrine.DoctrineArchive;
import exiledsector.items.doctrine.FrozenDoctrineNodes;
import exiledsector.items.hull.SectionItem;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.subroutine.Subroutine;
import exiledsector.items.subroutine.SubroutineDefinitions;
import exiledsector.items.subroutine.SubroutineKind;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HullItemSaveConversionTest {

    private static final String MODSPEC_CACHE = "test_modspec_cache";
    private static final String DOCTRINE = "test_doctrine_archive";

    private static final String OLD_SECTION_ITEM = """
            <exiledSector.HullItem>
              <id>socketable_1</id>
              <definitionId>military_bridge</definitionId>
              <seed>11</seed>
              <explicitModifiers>
                <exiledSector.RolledModifier>
                  <modifierId>HULL_MULT</modifierId>
                  <slot>SUFFIX</slot>
                  <lines>
                    <exiledSector.RolledEffect>
                      <effectName>HULL_MULT</effectName>
                      <magnitude>5.0</magnitude>
                    </exiledSector.RolledEffect>
                  </lines>
                  <locked>false</locked>
                </exiledSector.RolledModifier>
              </explicitModifiers>
              <frozenName>
                <product>false</product>
              </frozenName>
              <mirrored>false</mirrored>
            </exiledSector.HullItem>""";

    private static final String OLD_SUBROUTINE = """
            <exiledSector.Subroutine>
              <id>socketable_2</id>
              <definitionId>test_modspec_cache</definitionId>
              <seed>12</seed>
              <explicitModifiers/>
              <frozenName reference="../../exiledSector.HullItem/frozenName"/>
              <mirrored>false</mirrored>
              <rolledNodeIds>
                <string>rolled_notable</string>
              </rolledNodeIds>
            </exiledSector.Subroutine>""";

    private static final String OLD_DOCTRINE_ARCHIVE = """
            <exiledSector.Subroutine>
              <id>socketable_3</id>
              <definitionId>test_doctrine_archive</definitionId>
              <seed>13</seed>
              <explicitModifiers/>
              <frozenName>
                <product>false</product>
              </frozenName>
              <mirrored>false</mirrored>
              <frozenDoctrineNodes>
                <replacementPools class="linked-hash-map">
                  <entry>
                    <string>NOTABLE</string>
                    <list>
                      <string>frozen_notable_a</string>
                      <string>frozen_notable_b</string>
                    </list>
                  </entry>
                </replacementPools>
                <augmentModifiers class="linked-hash-map"/>
                <copySourceNodeIds>
                  <string>copied_notable</string>
                </copySourceNodeIds>
              </frozenDoctrineNodes>
            </exiledSector.Subroutine>""";

    private static final String OLD_STORE = """
            <exiledSector.SocketableStore>
              <owned>
            %s
            %s
            %s
                <exiledSector.Subroutine>
                  <id>socketable_4</id>
                  <definitionId>test_modspec_cache</definitionId>
                  <seed>14</seed>
                  <explicitModifiers/>
                  <frozenName reference="../../exiledSector.Subroutine[2]/frozenName"/>
                  <mirrored>false</mirrored>
                </exiledSector.Subroutine>
              </owned>
              <nextId>5</nextId>
              <holdsStarCharts>false</holdsStarCharts>
            </exiledSector.SocketableStore>""".formatted(OLD_SECTION_ITEM, OLD_SUBROUTINE, OLD_DOCTRINE_ARCHIVE);

    @BeforeEach
    void setUp() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(HullItemRows.row(HullItemRows.MILITARY, HullItemRows.MILITARY_SECTION, HullItemRows.MILITARY_PREFIXES, HullItemRows.MILITARY_SUFFIXES))
                .put(subroutineRow(MODSPEC_CACHE, SubroutineKind.MODSPEC_CACHE.id()))
                .put(subroutineRow(DOCTRINE, SubroutineDefinitions.DOCTRINE_ARCHIVE_KIND)));
    }

    private static JSONObject subroutineRow(String id, String kindText) throws Exception {
        return new JSONObject().put("id", id).put("name", id).put("rarity", "10").put(SubroutineDefinitions.SUBROUTINE_KIND_COLUMN, kindText);
    }

    private static Item load(String xml) {
        return (Item) TestSaves.withItemAliases().fromXML(xml);
    }

    private static void assertKeepsTheFrozenNodes(FrozenDoctrineNodes frozenNodes) {
        assertEquals(Map.of("NOTABLE", List.of("frozen_notable_a", "frozen_notable_b")), frozenNodes.replacementPools());
        assertEquals(List.of("copied_notable"), frozenNodes.copySourceNodeIds());
    }

    @Test
    void anOldHullItemLoadsAsASectionItem() {
        Item loaded = load(OLD_SECTION_ITEM);

        assertEquals(SectionItem.class, loaded.getClass());
        assertEquals(HullItemType.BRIDGE, loaded.hullItemType());
        assertEquals(List.of(5f), RolledModifier.lines(loaded.explicits()).stream().map(line -> line.magnitude()).toList());
    }

    @Test
    void anOldSubroutineStaysASubroutine() {
        Item loaded = load(OLD_SUBROUTINE.replace(" reference=\"../../exiledSector.HullItem/frozenName\"/>", "/>"));

        assertEquals(Subroutine.class, loaded.getClass());
        assertEquals(HullItemType.SUBROUTINE, loaded.hullItemType());
        assertEquals(List.of("rolled_notable"), ((Subroutine) loaded).rolledNodeIds());
    }

    @Test
    void anOldDoctrineArchiveSavedAsASubroutineLoadsAsADoctrineArchiveWithItsFrozenNodes() {
        Item loaded = load(OLD_DOCTRINE_ARCHIVE);

        assertEquals(DoctrineArchive.class, loaded.getClass());
        assertEquals(HullItemType.DOCTRINE_ARCHIVE, loaded.hullItemType());
        assertEquals("socketable_3", loaded.id());
        assertEquals(13L, loaded.seed());
        assertKeepsTheFrozenNodes(((DoctrineArchive) loaded).frozenDoctrineNodes());
    }

    @Test
    void aConvertedDoctrineArchiveSavesUnderItsOwnNameAndLoadsBackUnchanged() {
        DoctrineArchive converted = (DoctrineArchive) load(OLD_DOCTRINE_ARCHIVE);

        String resaved = TestSaves.withItemAliases().toXML(converted);
        Item reloaded = load(resaved);

        assertTrue(resaved.startsWith("<exiledSector.DoctrineArchive>"), resaved);
        assertFalse(resaved.contains("exiledsector.items"), resaved);
        assertEquals(DoctrineArchive.class, reloaded.getClass());
        assertKeepsTheFrozenNodes(((DoctrineArchive) reloaded).frozenDoctrineNodes());
    }

    @Test
    void anOldStoreHoldingAllThreeLoadsEachAsItsOwnClassAndReferencesIntoTheConvertedArchiveStillResolve() {
        ItemStore loaded = (ItemStore) TestSaves.withItemAliases().fromXML(OLD_STORE);

        List<Item> items = loaded.owned();
        assertEquals(List.of(SectionItem.class, Subroutine.class, DoctrineArchive.class, Subroutine.class), items.stream().map(Object::getClass).toList());
        assertEquals(List.of("socketable_1", "socketable_2", "socketable_3", "socketable_4"), items.stream().map(Item::id).toList());
        assertKeepsTheFrozenNodes(((DoctrineArchive) items.get(2)).frozenDoctrineNodes());
        assertSame(items.get(2).frozenName(), items.get(3).frozenName());
        ItemStore reloaded = (ItemStore) TestSaves.withItemAliases().fromXML(TestSaves.withItemAliases().toXML(loaded));
        assertEquals(List.of(SectionItem.class, Subroutine.class, DoctrineArchive.class, Subroutine.class), reloaded.owned().stream().map(Object::getClass).toList());
        assertKeepsTheFrozenNodes(((DoctrineArchive) reloaded.owned().get(2)).frozenDoctrineNodes());
        assertEquals("socketable_5", reloaded.add(ItemDefinitions.get(MODSPEC_CACHE), 1L).id());
    }
}
