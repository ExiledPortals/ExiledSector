package exiledsector.items.anchor;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import exiledsector.TestSaves;
import exiledsector.i18n.StyledText;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemRows;
import exiledsector.items.ItemFixtures;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTraits;
import exiledsector.items.ItemType;
import exiledsector.items.ItemTypes;
import exiledsector.items.ItemUnlock;
import exiledsector.items.NodeSocketable;
import exiledsector.items.UnresolvedItem;
import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.crafting.ItemCrafting;
import exiledsector.items.crafting.ItemDisassembly;
import exiledsector.items.crafting.material.CraftingMaterialFamilies;
import exiledsector.items.crafting.material.CraftingMaterialFamily;
import exiledsector.items.crafting.material.TestCraftingMaterials;
import exiledsector.items.crafting.material.MaterialItems;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.items.custody.TreeSocketCustody;
import exiledsector.items.drop.DroppableDefinitions;
import exiledsector.items.drop.HullItemDrops;
import exiledsector.items.drop.ItemChances;
import exiledsector.items.drop.SalvageSiteDrops;
import exiledsector.items.hull.HullItem;
import exiledsector.items.hull.ShipSection;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.loot.Loot;
import exiledsector.loot.LootMultipliers;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.testkit.TestGame;
import exiledsector.ui.cargo.AnchorLook;
import exiledsector.ui.cargo.AnimatedItemIcons;
import exiledsector.ui.cargo.CargoIconLook;
import exiledsector.ui.cargo.CargoIconLooks;
import exiledsector.items.TestItems;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.Mockito;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WormholeAnchorTest {

    private static final String HEGEMONY_ANCHOR = "wormhole_anchor_hegemony";
    private static final String ABYSS_ANCHOR = "wormhole_anchor_abyss";
    private static final String BEACON = "wormhole_anchor_exotech";

    @RegisterExtension
    final TestGame game = new TestGame();

    private final CargoAPI cargo = mock(CargoAPI.class);
    private SkillNode socket;
    private SkillNode stableLocation;

    @BeforeEach
    void setUp() throws Exception {
        game.luna().set(AnchorJanusGate.ALLOW_BEFORE_JANUS_FIELD_ID, true);
        socket = TestTrees.node("socket", SkillTier.SOCKET);
        stableLocation = TestTrees.node("stable", SkillTier.STABLE_LOCATION);
        SkillType wormholeType = new SkillType.Builder("wormhole_exit_type", "Wormhole Exit", "", SkillTier.WORMHOLE_EXIT).build();
        SkillTree.register(new SkillNode("hegemony_2", wormholeType, List.of(), 100f, 0f, SkillNodeDecoration.NONE, List.of("hegemony")));
        SkillTree.register(new SkillNode("exoship", wormholeType, List.of(), 200f, 0f, SkillNodeDecoration.NONE, List.of("exotech")));
        TestItemRows.register(new JSONArray().put(ItemFixtures.subroutineRow(ItemFixtures.SUBROUTINE)));
        WormholeAnchorDefinitions.register(new JSONArray()
                .put(AnchorRows.row(HEGEMONY_ANCHOR, "hegemony", "hegemony_2"))
                .put(AnchorRows.row(ABYSS_ANCHOR, "abyss", "rat_abyss_wormhole_1"))
                .put(AnchorRows.row(BEACON, "exotech", "exoship").put("unlock", ItemUnlock.RAT_PLAYER_EXOSHIP.id())));
    }

    private static Item anchor(String definitionId) {
        return ItemData.rolled(ItemDefinitions.get(definitionId), 5L).create("socketable_9");
    }

    @Test
    void anchorDefinitionsLoadAsTheirOwnTypeOutsideTheShipItemList() {
        ItemDefinition hegemony = ItemDefinitions.get(HEGEMONY_ANCHOR);

        assertEquals(ItemType.WORMHOLE_ANCHOR, hegemony.type());
        assertNull(hegemony.kind());
        assertFalse(hegemony.unique());
        assertTrue(hegemony.pool().isEmpty());
        assertEquals(3, ItemDefinitions.ofType(ItemType.WORMHOLE_ANCHOR).size());
        assertTrue(ItemDefinitions.all().stream().noneMatch(definition -> definition.type() == ItemType.WORMHOLE_ANCHOR));
        assertEquals("hegemony", WormholeAnchorDefinitions.volume(HEGEMONY_ANCHOR));
        assertEquals("hegemony_2", WormholeAnchorDefinitions.exitNodeId(HEGEMONY_ANCHOR));
        assertEquals(ItemUnlock.RAT_PLAYER_EXOSHIP.id(), ItemDefinitions.get(BEACON).unlock());
    }

    @Test
    void anAnchorCarriesItsFactionColourAndCrestAndFramesInThatColour() throws Exception {
        WormholeAnchorDefinitions.register(new JSONArray()
                .put(AnchorRows.row(HEGEMONY_ANCHOR, "hegemony", "hegemony_2").put("color", "#F5961E").put("crest_faction", "hegemony"))
                .put(AnchorRows.row(BEACON, "exotech", "exoship").put("color", "orange")));

        WormholeAnchor hegemony = assertInstanceOf(WormholeAnchor.class, anchor(HEGEMONY_ANCHOR));
        WormholeAnchor beacon = assertInstanceOf(WormholeAnchor.class, anchor(BEACON));

        assertEquals(new Color(245, 150, 30), hegemony.color());
        assertEquals(hegemony.color(), hegemony.frameColor());
        assertEquals("hegemony", hegemony.crestFactionId());
        assertEquals(WormholeAnchorDefinitions.DEFAULT_COLOR, beacon.color());
        assertNull(beacon.crestFactionId());
        assertEquals(WormholeAnchorDefinitions.DEFAULT_COLOR, WormholeAnchorDefinitions.style("missing_anchor").color());
        CargoIconLook look = CargoIconLooks.forItem(hegemony);
        assertEquals(hegemony.color(), look.color());
        assertEquals("hegemony", ((AnchorLook) look.art()).crestFactionId());
        assertTrue(look.framed());
        assertEquals(look.art(), look.unframed().art());
        assertFalse(CargoIconLooks.forItem(anchor(ItemFixtures.SUBROUTINE)).art() instanceof AnchorLook);
    }

    @Test
    void anAnchorWithAnAnimatedIconKeepsThatIconsOwnLook() throws Exception {
        WormholeAnchorDefinitions.register(new JSONArray()
                .put(AnchorRows.row(BEACON, "exotech", "exoship").put("icon", AnimatedItemIcons.BEACON_PATH).put("color", "#FCBE12")
                        .put("crest_faction", "rat_exotech")));

        CargoIconLook look = CargoIconLooks.forItem(anchor(BEACON));

        assertFalse(look.art() instanceof AnchorLook);
        assertEquals(ItemRarity.UNIQUE.color(), look.color());
    }

    @Test
    void theLoaderSkipsRowsWithABadVolumeASecondAnchorForAVolumeOrATakenId() throws Exception {
        WormholeAnchorDefinitions.register(new JSONArray()
                .put(AnchorRows.row("core_anchor", "core", "core_exit"))
                .put(AnchorRows.row("made_up_anchor", "nowhere", "exit"))
                .put(AnchorRows.row("first_hegemony", "hegemony", "hegemony_2"))
                .put(AnchorRows.row("second_hegemony", "hegemony", "hegemony_2"))
                .put(AnchorRows.row("no_exit", "pirate", ""))
                .put(AnchorRows.row(ItemFixtures.SUBROUTINE, "luddic", "luddic_2")));

        assertEquals(List.of("first_hegemony"), ItemDefinitions.ofType(ItemType.WORMHOLE_ANCHOR).stream().map(ItemDefinition::id).toList());
        assertEquals(ItemType.SUBROUTINE, ItemDefinitions.get(ItemFixtures.SUBROUTINE).type());
    }

    @Test
    void anAnchorRollsNothingAndIgnoresStoredTraits() {
        ItemData rolled = ItemData.rolled(ItemDefinitions.get(HEGEMONY_ANCHOR), 5L);
        Item anchor = rolled.withTraits(new ItemTraits(1, 0, CorruptionOutcome.NOTHING, null, true)).create("socketable_3");

        assertInstanceOf(WormholeAnchor.class, anchor);
        assertEquals(List.of(), rolled.explicits());
        assertEquals(List.of(), anchor.explicits());
        assertEquals(List.of(), anchor.implicits());
        assertEquals(List.of(), anchor.skillEffects());
        assertFalse(anchor.corrupted());
        assertFalse(anchor.mirrored());
        assertEquals(ItemRarity.UNIQUE, anchor.rarity());
        assertFalse(anchor.definition().unique());
        assertEquals(HEGEMONY_ANCHOR + " name", anchor.name());
        assertNull(anchor.displayName().baseName());
    }

    @Test
    void anAnchorSurvivesTheCargoCodec() {
        SpecialItemData special = ItemData.rolled(ItemDefinitions.get(HEGEMONY_ANCHOR), 5L).toSpecialItem();

        assertEquals(ItemData.ITEM_ID, special.getId());
        ItemData decoded = ItemData.of(special);
        assertEquals(HEGEMONY_ANCHOR, decoded.definitionId());
        assertEquals(5L, decoded.seed());
        assertInstanceOf(WormholeAnchor.class, decoded.preview());
    }

    @Test
    void aSavedAnchorLoadsUnderItsOwnAliasAndComesBackAfterItsDefinitionWasMissing() throws Exception {
        ItemStore store = new ItemStore();
        Item stored = store.add(ItemDefinitions.get(HEGEMONY_ANCHOR), 5L);
        assertInstanceOf(WormholeAnchor.class, stored);

        String xml = TestSaves.withItemAliases().toXML(store);
        assertTrue(xml.contains("<exiledSector.WormholeAnchor>"), xml);
        Item restored = ((ItemStore) TestSaves.withItemAliases().fromXML(xml)).owned().get(0);
        assertInstanceOf(WormholeAnchor.class, restored);
        assertEquals(stored.id(), restored.id());

        WormholeAnchorDefinitions.register(new JSONArray());
        Item orphaned = ((ItemStore) TestSaves.withItemAliases().fromXML(xml)).owned().get(0);
        assertInstanceOf(UnresolvedItem.class, orphaned);
        String orphanXml = TestSaves.withItemAliases().toXML(orphaned);
        WormholeAnchorDefinitions.register(new JSONArray().put(AnchorRows.row(HEGEMONY_ANCHOR, "hegemony", "hegemony_2")));
        assertInstanceOf(WormholeAnchor.class, TestSaves.withItemAliases().fromXML(orphanXml));
    }

    @Test
    void noCraftingItemCanBeUsedOnAnAnchorEvenOneExtendedToAnchors() {
        Item anchor = anchor(HEGEMONY_ANCHOR);
        ItemStore store = new ItemStore();
        for (CraftingMaterialFamily craftingItem : CraftingMaterialFamilies.all()) {
            when(cargo.getQuantity(CargoAPI.CargoItemType.SPECIAL, MaterialItems.data(craftingItem.itemId()))).thenReturn(5f);
            assertFalse(ItemCrafting.canUse(craftingItem, anchor, definition -> true), craftingItem.key());
            assertNull(ItemCrafting.use(craftingItem, anchor, TestCraftingMaterials.cargoOnly(cargo), store, new Random(1L), definition -> true, Set.of()),
                    craftingItem.key());
        }
        assertTrue(CraftingMaterialFamilies.extend(Nanoswarm.REPLICATION, ItemType.WORMHOLE_ANCHOR));
        try {
            assertFalse(ItemCrafting.canUse(Nanoswarm.REPLICATION, anchor, definition -> true));
        } finally {
            CraftingMaterialFamilies.retract(Nanoswarm.REPLICATION, ItemType.WORMHOLE_ANCHOR);
        }
        verify(cargo, never()).removeItems(Mockito.any(), Mockito.any(), anyFloat());
        assertTrue(CraftingMaterialFamilies.forType(ItemType.WORMHOLE_ANCHOR).isEmpty());
        assertFalse(ItemTypes.takesCraftingItem(ItemType.WORMHOLE_ANCHOR));
    }

    @Test
    void anAnchorDisassemblesIntoParts() {
        ItemStore store = new ItemStore();
        Item stored = store.add(ItemDefinitions.get(HEGEMONY_ANCHOR), 5L);
        Map<String, ShipSkillData> ships = new HashMap<>();

        int parts = ItemDisassembly.disassemble(stored, TestCraftingMaterials.cargoOnly(cargo), store, ships);

        assertEquals(stored.rarity().disassemblyFeedstock(), parts);
        assertNull(store.find(stored.id()));
    }

    @Test
    void anAnchorFitsAStableLocationOnlyWhileItsExitIsInTheActiveTreeAndNeverASubroutineSocket() {
        Item hegemony = anchor(HEGEMONY_ANCHOR);
        Item abyss = anchor(ABYSS_ANCHOR);
        SkillNode exit = SkillTree.get("hegemony_2");

        assertTrue(NodeSocketable.fits(hegemony, stableLocation));
        assertFalse(NodeSocketable.fits(hegemony, socket));
        assertFalse(NodeSocketable.fits(hegemony, exit));
        assertFalse(NodeSocketable.fits(hegemony, null));
        assertFalse(HullItem.fits(hegemony, ShipSection.BRIDGE));
        assertFalse(NodeSocketable.fits(abyss, stableLocation), "the abyss exit is not in the active tree, as when its volume is off");
        assertTrue(TreeSocketCustody.fitsTreeSocket(hegemony));
        assertTrue(TreeSocketCustody.fitsTreeSocket(abyss));
    }

    @Test
    void anAnchorWhoseVolumeIsOffExplainsWhyItCannotBeInstalled() {
        WormholeAnchor hegemony = (WormholeAnchor) anchor(HEGEMONY_ANCHOR);
        WormholeAnchor abyss = (WormholeAnchor) anchor(ABYSS_ANCHOR);

        assertTrue(hegemony.socketRefusal().allowed());
        assertEquals(ABYSS_ANCHOR + " name can't be installed: it is inert while the Abyss volume is turned off.", abyss.socketRefusal().text(abyss.name()));
        assertEquals(List.of(), hegemony.statusLines());
        assertEquals(List.of("Leads to the Hegemony volume."), hegemony.effectLines(false).stream().map(StyledText::plain).toList());
        assertEquals(1, abyss.statusLines().size());
        assertEquals("wormhole anchor", abyss.kindName());
    }

    @Test
    void theTooltipNamesTheVolumeAndWhyAnAnchorIsInert() {
        List<String> hegemonyLines = TestItems.tooltipLines(anchor(HEGEMONY_ANCHOR)).stream().map(StyledText::plain).toList();
        List<String> abyssLines = TestItems.tooltipLines(anchor(ABYSS_ANCHOR)).stream().map(StyledText::plain).toList();
        List<String> beaconLines = TestItems.tooltipLines(anchor(BEACON)).stream().map(StyledText::plain).toList();

        assertEquals(List.of("Opens a wormhole.", "Leads to the Hegemony volume."), hegemonyLines);
        assertTrue(abyssLines.get(1).startsWith("Inert while the Abyss volume is turned off."), abyssLines.get(1));
        assertTrue(beaconLines.contains("Inert until you recover or own the Exoship."), beaconLines.toString());
    }

    @Test
    void dropPickersNeverPickAnAnchor() throws Exception {
        ItemDefinitions.register(List.of(ItemDefinitions.get(HEGEMONY_ANCHOR), ItemDefinitions.get(ItemFixtures.SUBROUTINE)));
        SalvageSiteDrops.register(new JSONArray().put(new JSONObject().put("site", "station").put("chances", "1;1;1").put("hullItemUniqueChance", "1").put("subroutineUniqueChance", "1")));
        Random random = new Random(3L);
        Set<String> anchorIds = Set.of(HEGEMONY_ANCHOR, ABYSS_ANCHOR, BEACON);

        for (int trial = 0; trial < 200; trial++) {
            assertNotAnchor(DroppableDefinitions.pickUnique(random, definition -> true), anchorIds);
            assertNotAnchor(DroppableDefinitions.pickHullItemBasic(random), anchorIds);
            assertNotAnchor(DroppableDefinitions.pickOfType(random, ItemType.STAR_CHART, definition -> true), anchorIds);
            List<ItemData> dropped = new ArrayList<>(SalvageSiteDrops.rollSite("station", random, LootMultipliers.NONE).items());
            dropped.addAll(rollHullItemLoot("station", random, ItemChances.BASE).items());
            for (ItemData item : dropped) {
                assertFalse(anchorIds.contains(item.definitionId()), item.definitionId());
            }
        }
    }

    private static void assertNotAnchor(ItemDefinition picked, Set<String> anchorIds) {
        assertTrue(picked == null || !anchorIds.contains(picked.id()) && picked.type() != ItemType.WORMHOLE_ANCHOR,
                picked == null ? "" : picked.id());
    }

    private static Loot rollHullItemLoot(String siteId, Random random, ItemChances chances) {
        return HullItemDrops.rollHullItemLoot(siteId, random, chances, definition -> ItemUnlock.canDrop(definition, Global.getSector()));
    }
}
