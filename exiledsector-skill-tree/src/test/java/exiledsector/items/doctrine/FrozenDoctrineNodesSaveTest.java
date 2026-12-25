package exiledsector.items.doctrine;

import com.thoughtworks.xstream.XStream;
import exiledsector.TestSaves;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.TestItemRows;
import exiledsector.items.UnresolvedItem;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.subroutine.Subroutine;
import exiledsector.items.subroutine.SubroutineDefinitions;
import exiledsector.items.subroutine.SubroutineKind;
import exiledsector.items.modifier.ModifierSlot;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class FrozenDoctrineNodesSaveTest {

    private static final Path STORE_BEFORE_SHARED_BASE = Path.of("exiledsector-skill-tree/src/test/resources/saves/doctrine_items_before_shared_base.xml");
    private static final String MODSPEC_CACHE = "test_modspec_cache";
    private static final String DOCTRINE = "test_doctrine_archive";

    @BeforeEach
    void setUp() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(subroutineRow(MODSPEC_CACHE, SubroutineKind.MODSPEC_CACHE.id()))
                .put(subroutineRow(DOCTRINE, SubroutineDefinitions.DOCTRINE_ARCHIVE_KIND)));
    }

    private static JSONObject subroutineRow(String id, String kindText) throws Exception {
        return new JSONObject().put("id", id).put("name", id).put("rarity", "10").put(SubroutineDefinitions.SUBROUTINE_KIND_COLUMN, kindText);
    }

    private static FrozenDoctrineNodes frozenNodes(String notablePrefix) {
        FrozenDoctrineNodes frozenNodes = new FrozenDoctrineNodes();
        frozenNodes.freezeReplacementPool("NOTABLE", List.of(notablePrefix + "_a", notablePrefix + "_b"));
        frozenNodes.freezeAugment(notablePrefix + "_near", List.of(RolledModifier.single(ModifierSlot.PREFIX, new RolledLine("HULL_MULT", 4f))));
        frozenNodes.freezeCopySources(List.of(notablePrefix + "_copied"));
        return frozenNodes;
    }

    private static UnresolvedItem unresolved(String id, String definitionId, long seed, FrozenDoctrineNodes frozenNodes) {
        UnresolvedItem unresolved = new UnresolvedItem(id, definitionId, seed, List.of());
        unresolved.keepFrozenDoctrineNodes(frozenNodes);
        return unresolved;
    }

    private static ItemStore storeWithBoth() {
        ItemStore store = new ItemStore();
        Item archiveSlot = store.add(ItemDefinitions.get(DOCTRINE), 21L);
        Item subroutineSlot = store.add(ItemDefinitions.get(MODSPEC_CACHE), 22L);
        store.replace(archiveSlot, new DoctrineArchive(unresolved(archiveSlot.id(), DOCTRINE, 21L, frozenNodes("archive"))));
        UnresolvedItem subroutineSource = unresolved(subroutineSlot.id(), MODSPEC_CACHE, 22L, frozenNodes("subroutine"));
        subroutineSource.keepRolledNodeIds(List.of("rolled_notable"));
        store.replace(subroutineSlot, new Subroutine(subroutineSource));
        return store;
    }

    private static void assertCarries(String notablePrefix, FrozenDoctrineNodes frozenNodes) {
        assertEquals(Map.of("NOTABLE", List.of(notablePrefix + "_a", notablePrefix + "_b")), frozenNodes.replacementPools());
        assertEquals(List.of(notablePrefix + "_near"), List.copyOf(frozenNodes.augmentModifiers().keySet()));
        assertEquals(List.of(new RolledLine("HULL_MULT", 4f)), RolledModifier.lines(frozenNodes.augmentModifiers().get(notablePrefix + "_near")));
        assertEquals(List.of(notablePrefix + "_copied"), frozenNodes.copySourceNodeIds());
    }

    private static void assertHoldsBoth(ItemStore store) {
        List<Item> items = store.owned();
        assertEquals(List.of(DoctrineArchive.class, Subroutine.class), items.stream().map(Object::getClass).toList());
        assertEquals(List.of(21L, 22L), items.stream().map(Item::seed).toList());
        assertCarries("archive", ((DoctrineArchive) items.get(0)).frozenDoctrineNodes());
        Subroutine subroutine = (Subroutine) items.get(1);
        assertCarries("subroutine", subroutine.frozenDoctrineNodes());
        assertEquals(List.of("rolled_notable"), subroutine.rolledNodeIds());
    }

    @Test
    void bothItemsSaveAndLoadBackUnchanged() {
        XStream xstream = TestSaves.withItemAliases();
        String saved = xstream.toXML(storeWithBoth());

        ItemStore loaded = (ItemStore) xstream.fromXML(saved);

        assertHoldsBoth(loaded);
        assertEquals(saved, xstream.toXML(loaded));
        assertFalse(saved.contains("defined-in"), saved);
        assertFalse(saved.contains("exiledsector."), saved);
    }

    @Test
    void bothItemsSavedBeforeTheSharedBaseLoadIntoTheSameItemsAsToday() throws IOException {
        XStream xstream = TestSaves.withItemAliases();

        ItemStore loaded = (ItemStore) xstream.fromXML(Files.readString(STORE_BEFORE_SHARED_BASE, StandardCharsets.UTF_8));

        assertHoldsBoth(loaded);
        assertEquals(xstream.toXML(storeWithBoth()), xstream.toXML(loaded));
    }
}
