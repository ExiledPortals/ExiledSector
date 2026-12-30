package exiledsector.items;

import com.thoughtworks.xstream.XStream;
import exiledsector.TestSaves;
import exiledsector.items.drop.NpcItems;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.name.FrozenName;
import exiledsector.items.name.ItemNames;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static exiledsector.items.HullItemRows.row;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemFreezingTest {

    private static final String BEFORE_PREFIXES = "FIGHTER_ARMOR_PERCENT:10:15; FLUX_DISSIPATION_MULT:4:6";
    private static final String BEFORE_SUFFIXES = "HULL_MULT:4:6; ARMOR_PERCENT:6:9";
    private static final List<RolledLine> COMMON = List.of(new RolledLine("FIGHTER_ARMOR_PERCENT", 12f), new RolledLine("HULL_MULT", 5f));
    private static final List<RolledLine> RARE = List.of(new RolledLine("FIGHTER_ARMOR_PERCENT", 12f),
            new RolledLine("FLUX_DISSIPATION_MULT", 5f), new RolledLine("ARMOR_PERCENT", 7f));

    @BeforeEach
    void setUp() throws Exception {
        registerBridge(BEFORE_PREFIXES, BEFORE_SUFFIXES);
        registerWords("Askonia", "Corvus");
        HullItemRows.registerModifierNames("FIGHTER_ARMOR_PERCENT,prefix,FIGHTER_ARMOR_PERCENT:10:15,Plated",
                "HULL_MULT,suffix,HULL_MULT:4:6,Fortitude");
    }

    private static void registerBridge(String prefixes, String suffixes) throws Exception {
        TestItemRows.register(new JSONArray().put(row("sub", "bridge", prefixes, suffixes)
                .put("name", "Military-grade Bridge")));
    }

    private static void registerWords(String... first) throws Exception {
        ItemNames.registerWords(new JSONObject().put("sub", new JSONObject().put("style", "codename")
                .put("first", new JSONArray(List.of(first))).put("second", new JSONArray(List.of("Doctrine")))));
    }

    private static ItemData frozen(List<RolledLine> effects) {
        ItemDefinition definition = ItemDefinitions.get("sub");
        List<RolledModifier> modifiers = TestItems.explicits(definition, effects);
        return new ItemData("sub", 42L, modifiers, ItemNames.freeze(definition, 42L, modifiers));
    }

    private static void rebalance() throws Exception {
        registerBridge("FLUX_DISSIPATION_MULT:8:10", "ARMOR_PERCENT:10:12");
        registerWords("Zagan", "Thule", "Eos", "Magec", "Duzahk");
    }

    private static String withoutElement(String xml, String element) {
        String opening = "<" + element + ">";
        String closing = "</" + element + ">";
        StringBuilder remaining = new StringBuilder(xml);
        int start = remaining.indexOf(opening);
        while (start >= 0) {
            remaining.delete(start, remaining.indexOf(closing, start) + closing.length());
            start = remaining.indexOf(opening, start);
        }
        return remaining.toString();
    }

    @Test
    void aRebalanceLeavesFrozenCargoItemsAndTheirNamesAlone() throws Exception {
        ItemData common = frozen(COMMON);
        ItemData rare = frozen(RARE);
        String commonName = common.preview().name();
        String rareName = rare.preview().name();

        rebalance();
        ItemStore store = new ItemStore();
        Item claimedCommon = store.add(ItemData.of(common.toSpecialItem()));
        Item claimedRare = store.add(ItemData.of(rare.toSpecialItem()));

        assertEquals("Plated command suite of Fortitude", commonName);
        assertEquals(COMMON, RolledModifier.lines(claimedCommon.explicits()));
        assertEquals(commonName, claimedCommon.name());
        assertEquals(RARE, RolledModifier.lines(claimedRare.explicits()));
        assertEquals(rareName, claimedRare.name());
    }

    @Test
    void frozenNamesAreSavedAndOlderSavesWithoutThemFreezeOnLoad() throws Exception {
        ItemStore store = new ItemStore();
        Item saved = store.add(frozen(RARE));
        XStream xstream = TestSaves.withItemAliases();

        String xml = xstream.toXML(store);
        String olderXml = withoutElement(xml, "frozenName");
        rebalance();
        ItemStore loaded = (ItemStore) xstream.fromXML(xml);

        assertTrue(xml.contains("<exiledSector.FrozenName") || xml.contains("<frozenName>"), xml);
        assertEquals(saved.name(), loaded.owned().get(0).name());
        ItemStore older = (ItemStore) xstream.fromXML(olderXml);
        older.freezeNames();
        String frozenOnLoad = older.owned().get(0).name();
        registerWords("Valhalla");
        assertEquals(frozenOnLoad, older.owned().get(0).name());
    }

    @Test
    void npcItemsCarryTheirRollsInTheirIdAndOldIdsStillResolve() throws Exception {
        ItemData item = frozen(RARE);
        String id = "npc:sub/42/" + ItemCodec.modifiers(item.explicits());

        rebalance();
        ItemData parsed = NpcItems.item(id);

        assertEquals(RARE, RolledModifier.lines(parsed.explicits()));
        assertEquals(RARE, RolledModifier.lines(ItemStore.lookup(id).explicits()));
        ItemData legacy = NpcItems.item("npc:sub/42");
        assertEquals(new ItemData("sub", 42L), legacy);
        assertNull(NpcItems.item("npc:sub/42/BROKEN"));
    }
}
