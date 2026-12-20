package exiledsector.items.anchor;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import exiledsector.effects.SkillTreeLootSource;
import exiledsector.items.HullItemType;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.drop.FactionFleetDrops;
import exiledsector.items.drop.NpcItems;
import exiledsector.skills.AnchorLinks;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.npc.faction.TestFactionVolumes;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.unlock.SkillTypeUnlockStatus;
import exiledsector.skills.unlock.UnlockCondition;
import exiledsector.skills.unlock.UnlockConditionType;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AnchorJanusGateTest {

    private static final String HEGEMONY_ANCHOR = "wormhole_anchor_hegemony";
    private static final String BEACON = "wormhole_anchor_exotech";
    private static final String OMEGA_ANCHOR = "wormhole_anchor_omega";

    @RegisterExtension
    final TestGame game = new TestGame();

    private final Map<String, Item> itemsById = new HashMap<>();
    private MemoryAPI sectorMemory;
    private SkillNode root;
    private SkillNode socket;

    @BeforeEach
    void setUp() throws Exception {
        sectorMemory = mock(MemoryAPI.class);
        when(game.sector().getMemoryWithoutUpdate()).thenReturn(sectorMemory);

        SkillType exitType = TestTrees.type("wormhole_exit", "Wormhole Exit", SkillTier.WORMHOLE_EXIT).build();
        SkillType socketType = TestTrees.type("socket", "Socket", SkillTier.SOCKET).build();
        root = TestTrees.unregistered("root", TestTrees.type("root_type", "Root", SkillTier.ROOT).build());
        socket = new SkillNode("socket", socketType, List.of("root"), 0f, 0f, SkillNodeDecoration.NONE, List.of("core"));
        for (SkillNode node : List.of(root, socket,
                new SkillNode("hegemony_2", exitType, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of("hegemony")),
                new SkillNode("exoship", exitType, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of(SkillTags.EXOTECH_VOLUME)))) {
            SkillTree.register(node);
        }
        WormholeAnchorDefinitions.register(new JSONArray()
                .put(AnchorRows.row(HEGEMONY_ANCHOR, "hegemony", "hegemony_2").put("drop_chance", "1").put("market_chance", "1"))
                .put(AnchorRows.row(BEACON, SkillTags.EXOTECH_VOLUME, "exoship").put("drop_factions", "rat_exotech")
                        .put("drop_chance", "1").put("market_chance", "1")));
        TestFactionVolumes.load(game.settings(), new JSONArray("[{\"faction\": \"hegemony\", \"volume\": \"hegemony\"}]"));
        AnchorLinks.install(new AnchorLinks.ExitLookup() {
            @Override
            public String exitNodeId(String socketedItemId) {
                return itemsById.get(socketedItemId) instanceof WormholeAnchor anchor ? anchor.linkedExitNodeId() : null;
            }

            @Override
            public boolean canOpen(String socketedItemId) {
                return itemsById.get(socketedItemId) instanceof WormholeAnchor anchor && anchor.canOpen(Global.getSector());
            }

            @Override
            public int revision() {
                return 0;
            }
        });
    }

    private void janusObtained(boolean obtained) {
        when(sectorMemory.getBoolean(JanusDevice.FLAG)).thenReturn(obtained);
    }

    private WormholeAnchor anchor(String definitionId, String itemId) {
        WormholeAnchor anchor = (WormholeAnchor) ItemData.rolled(ItemDefinitions.get(definitionId), 5L).create(itemId);
        itemsById.put(itemId, anchor);
        return anchor;
    }

    private ShipSkillData shipWithSocketed(WormholeAnchor anchor) {
        ShipSkillData data = new ShipSkillData();
        ShipTrees.chooseStartingRoot(data, root);
        ShipTrees.allocate(data, socket, 1);
        data.socketItem(socket.getId(), anchor.id());
        return data;
    }

    private static Set<String> droppedIds(Map<String, Float> defeated) {
        Random random = new Random(3L);
        Set<String> droppedIds = new HashSet<>();
        for (int battle = 0; battle < 50; battle++) {
            FactionFleetDrops.roll(defeated, defeated, defeated, random, FactionFleetDrops::available).forEach(item -> droppedIds.add(item.definition().id()));
        }
        return droppedIds;
    }

    @Test
    void theGateOpensWithTheJanusDeviceOrTheToggle() {
        SectorAPI sector = Global.getSector();
        assertFalse(AnchorJanusGate.open(sector));

        janusObtained(true);
        assertTrue(AnchorJanusGate.open(sector));

        janusObtained(false);
        game.luna().set(AnchorJanusGate.ALLOW_BEFORE_JANUS_FIELD_ID, true);
        assertTrue(AnchorJanusGate.open(sector));
    }

    @Test
    void stableLocationsStaySensorGhostsUntilJanusTheToggleOrOwningAnAnchorThatWorksWithoutJanus() {
        SectorAPI sector = Global.getSector();
        List<UnlockCondition> revealed = List.of(UnlockCondition.modGate(UnlockConditionType.STABLE_LOCATIONS_REVEALED));
        assertFalse(AnchorJanusGate.revealsStableLocations(sector));
        assertTrue(SkillTypeUnlockStatus.isLocked(revealed, null));

        ItemStore.get().add(ItemDefinitions.get(HEGEMONY_ANCHOR), 1L);
        assertFalse(AnchorJanusGate.revealsStableLocations(sector));

        ItemStore.get().add(ItemDefinitions.get(BEACON), 2L);
        assertTrue(AnchorJanusGate.revealsStableLocations(sector));
        assertFalse(SkillTypeUnlockStatus.isLocked(revealed, null));
    }

    @Test
    void stableLocationsStayRevealedOnceAnAnchorThatWorksWithoutJanusWasFound() {
        when(sectorMemory.getBoolean("$exiledSector_anchorFound_" + SkillTags.OMEGA_VOLUME)).thenReturn(true);

        assertTrue(AnchorJanusGate.revealsStableLocations(Global.getSector()));
    }

    @Test
    void theJanusDeviceOrTheToggleRevealsStableLocations() {
        janusObtained(true);
        assertTrue(AnchorJanusGate.revealsStableLocations(Global.getSector()));

        janusObtained(false);
        game.luna().set(AnchorJanusGate.ALLOW_BEFORE_JANUS_FIELD_ID, true);
        assertTrue(AnchorJanusGate.revealsStableLocations(Global.getSector()));
    }

    @Test
    void theOmegaAnchorDropsAndWorksBeforeJanusSoBeatingOmegaEarlyIsNeverWasted() throws Exception {
        WormholeAnchorDefinitions.register(new JSONArray()
                .put(AnchorRows.row(HEGEMONY_ANCHOR, "hegemony", "hegemony_2"))
                .put(AnchorRows.row(OMEGA_ANCHOR, SkillTags.OMEGA_VOLUME, "hegemony_2").put("guaranteed_drop", "true")));

        assertFalse(AnchorJanusGate.applies(OMEGA_ANCHOR));
        assertFalse(AnchorJanusGate.withholds(OMEGA_ANCHOR, Global.getSector()));
        assertTrue(AnchorJanusGate.withholds(HEGEMONY_ANCHOR, Global.getSector()));
    }

    @Test
    void anchorsNeitherDropNorStockBeforeJanusButTheBeaconStillDoes() {
        Map<String, Float> defeated = Map.of("hegemony", 10000f, "rat_exotech", 10000f);

        assertFalse(FactionFleetDrops.available(ItemDefinitions.get(HEGEMONY_ANCHOR)));
        assertTrue(FactionFleetDrops.available(ItemDefinitions.get(BEACON)));
        assertEquals(Set.of(BEACON), droppedIds(defeated));
        assertTrue(WormholeAnchorDefinitions.rollMarketStock("hegemony", 1f, new Random(3L)).isEmpty());
        assertEquals(List.of(ItemDefinitions.get(BEACON)), WormholeAnchorDefinitions.rollMarketStock("rat_exotech", 1f, new Random(3L)));

        janusObtained(true);

        assertTrue(FactionFleetDrops.available(ItemDefinitions.get(HEGEMONY_ANCHOR)));
        assertEquals(Set.of(BEACON, HEGEMONY_ANCHOR), droppedIds(defeated));
        assertEquals(List.of(ItemDefinitions.get(HEGEMONY_ANCHOR)), WormholeAnchorDefinitions.rollMarketStock("hegemony", 1f, new Random(3L)));
    }

    @Test
    void replacedAnomalousShipsDropTheirOwnFactionsAnchorOnlyPastTheJanusGateAndNeverByAnotherFactionsGuarantee() throws Exception {
        String redactedAnchor = "wormhole_anchor_redacted";
        String guaranteedAnchor = "wormhole_anchor_kesteven";
        WormholeAnchorDefinitions.register(new JSONArray()
                .put(AnchorRows.row(redactedAnchor, "REDACTED", "hegemony_2").put("drop_chance", "1"))
                .put(AnchorRows.row(guaranteedAnchor, "kesteven", "hegemony_2").put("drop_factions", "dweller").put("drop_chance", "0.01")
                        .put("guaranteed_drop", "true")));
        TestFactionVolumes.load(game.settings(), new JSONArray("[{\"faction\": \"remnant\", \"volume\": \"REDACTED\"}]"));
        Map<String, Float> byShip = Map.of("remnant", 100f, "dweller", 20f, "exiledSector_dormant", 200f);
        Map<String, Float> byFleet = Map.of("exiledSector_dormant", 320f);

        assertTrue(rolledIds(byShip, byFleet, 50).isEmpty());

        janusObtained(true);

        Map<String, Integer> drops = new HashMap<>();
        Random random = new Random(5L);
        int battles = 400;
        for (int battle = 0; battle < battles; battle++) {
            FactionFleetDrops.roll(byShip, byFleet, byShip, random, FactionFleetDrops::available).forEach(item -> drops.merge(item.definition().id(), 1, Integer::sum));
        }
        assertTrue(drops.getOrDefault(redactedAnchor, 0) > battles * 0.4, String.valueOf(drops));
        assertTrue(drops.getOrDefault(guaranteedAnchor, 0) < battles * 0.05, String.valueOf(drops));
        assertEquals(Set.of(guaranteedAnchor), rolledIds(Map.of("dweller", 5f), Map.of("dweller", 5f), 1));
        assertTrue(rolledIds(byFleet, byFleet, 50).isEmpty());
    }

    private static Set<String> rolledIds(Map<String, Float> byShip, Map<String, Float> byFleet, int battles) {
        Random random = new Random(3L);
        Set<String> droppedIds = new HashSet<>();
        for (int battle = 0; battle < battles; battle++) {
            FactionFleetDrops.roll(byShip, byFleet, byShip, random, FactionFleetDrops::available).forEach(item -> droppedIds.add(item.definition().id()));
        }
        return droppedIds;
    }

    @Test
    void aHalvedMarketChanceStocksAboutHalfTheRestocks() {
        janusObtained(true);
        Random random = new Random(3L);
        int fullStocked = 0;
        int halvedStocked = 0;
        for (int restock = 0; restock < 1000; restock++) {
            fullStocked += WormholeAnchorDefinitions.rollMarketStock("hegemony", 1f, random).size();
            halvedStocked += WormholeAnchorDefinitions.rollMarketStock("hegemony", 0.5f, random).size();
        }

        assertEquals(1000, fullStocked);
        assertTrue(halvedStocked > 420 && halvedStocked < 580, "halved restocks stocked " + halvedStocked);
    }

    @Test
    void showcaseSalvageOffersOnlyTheBeaconBeforeJanus() {
        CargoAPI loot = mock(CargoAPI.class);
        ArgumentCaptor<SpecialItemData> added = ArgumentCaptor.forClass(SpecialItemData.class);

        SkillTreeLootSource.INSTANCE.addShowcaseLoot(loot, null, new Random(3L));

        verify(loot, atLeastOnce()).addSpecial(added.capture(), anyFloat());
        List<String> anchorDefinitionIds = added.getAllValues().stream()
                .map(ItemData::of)
                .filter(item -> item != null && item.definition() != null && item.definition().type() == ItemType.WORMHOLE_ANCHOR)
                .map(item -> item.definition().id()).toList();
        assertEquals(List.of(BEACON), anchorDefinitionIds);
    }

    @Test
    void aHeldAnchorIsInertUntilJanusAndTheBeaconNeverIs() {
        WormholeAnchor hegemony = anchor(HEGEMONY_ANCHOR, "socketable_1");
        WormholeAnchor beacon = anchor(BEACON, "socketable_2");
        SectorAPI sector = Global.getSector();

        assertEquals(WormholeAnchor.Inertness.JANUS, hegemony.inertness(sector));
        assertFalse(hegemony.canOpen(sector));
        assertNull(beacon.inertness(sector));

        janusObtained(true);

        assertNull(hegemony.inertness(sector));
        assertTrue(hegemony.canOpen(sector));
    }

    @Test
    void noWormholeOpensBeforeJanusAndAnOpenOneStaysOpen() {
        ShipSkillData data = shipWithSocketed(anchor(HEGEMONY_ANCHOR, "socketable_1"));

        assertEquals(List.of(), ShipTrees.openAnchorWormholes(data, 100));
        assertFalse(data.isAllocated("hegemony_2"));

        janusObtained(true);
        assertEquals(List.of("hegemony_2"), ShipTrees.openAnchorWormholes(data, 100));

        janusObtained(false);
        assertEquals(List.of(), ShipTrees.openAnchorWormholes(data, 100));
        assertTrue(data.isAllocated("hegemony_2"));
    }

    @Test
    void npcTreesStillTakeTheirVolumesAnchorBeforeJanus() {
        assertNotNull(NpcItems.anchorFor("hegemony"));
    }

    @Test
    void theConsoleAndOtherItemTypesAreUnaffected() {
        game.playerLevel(1);
        ItemDefinition subroutine = mock(ItemDefinition.class);
        when(subroutine.rarity()).thenReturn(10f);
        when(subroutine.type()).thenReturn(ItemType.HULL_ITEM);
        when(subroutine.hullItemType()).thenReturn(HullItemType.SUBROUTINE);
        when(subroutine.id()).thenReturn("some_subroutine");

        assertTrue(FactionFleetDrops.available(subroutine));
        verify(sectorMemory, Mockito.never()).getBoolean(any());
    }
}
