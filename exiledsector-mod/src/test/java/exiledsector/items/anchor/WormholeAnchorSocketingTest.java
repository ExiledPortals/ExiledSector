package exiledsector.items.anchor;

import exiledsector.JanusDevice;
import exiledsector.i18n.StyledText;
import exiledsector.data.CsvRows;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.custody.SocketLimits;
import exiledsector.items.custody.TreeSocketCustody;
import exiledsector.items.drop.FactionFleetDrops;
import exiledsector.skills.shiptree.AnchorLinks;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.npc.faction.TestFactionVolumes;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WormholeAnchorSocketingTest {

    private static final String HEGEMONY_ANCHOR = "wormhole_anchor_hegemony";
    private static final String ABYSS_ANCHOR = "wormhole_anchor_abyss";
    private static final String KESTEVEN_ANCHOR = "wormhole_anchor_kesteven";
    private static final String GATE_TAG = "gate_test";
    private static final String GATE_FLAG = "$test_abyssOpen";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final Map<String, Item> itemsById = new HashMap<>();
    private SkillNode root;
    private SkillNode socket;
    private SkillNode secondSocket;

    private static float chance(FactionFleetDrops.Source source, Map<String, Float> defeatedDeploymentPointsByFaction) {
        return FactionFleetDrops.chance(source, defeatedDeploymentPointsByFaction, defeatedDeploymentPointsByFaction);
    }

    private static List<ItemData> roll(Map<String, Float> defeatedDeploymentPointsByFaction, Random random, Predicate<ItemDefinition> allowed) {
        return FactionFleetDrops.roll(defeatedDeploymentPointsByFaction, defeatedDeploymentPointsByFaction, defeatedDeploymentPointsByFaction,
                random, allowed);
    }

    @BeforeEach
    void setUp() throws Exception {
        game.memory().set(JanusDevice.FLAG, true);
        NodeGates.register(new JSONObject("{\"" + GATE_TAG + "\": {\"unlockConditions\": [{\"type\": \"memoryFlag\", \"key\": \"" + GATE_FLAG + "\"}]}}"));

        SkillType exitType = new SkillType.Builder("wormhole_exit", "Wormhole Exit", "", SkillTier.WORMHOLE_EXIT).build();
        SkillType stableLocationType = new SkillType.Builder("stable_location", "Stable Location", "", SkillTier.STABLE_LOCATION).build();
        root = new SkillNode("root", new SkillType.Builder("root_type", "Root", "", SkillTier.ROOT).build(), List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of());
        socket = new SkillNode("socket", stableLocationType, List.of("root"), 0f, 0f, SkillNodeDecoration.NONE, List.of("core"));
        secondSocket = new SkillNode("socket_b", stableLocationType, List.of("root"), 0f, 0f, SkillNodeDecoration.NONE, List.of("core"));
        for (SkillNode node : List.of(root, socket, secondSocket,
                new SkillNode("hegemony_2", exitType, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of("hegemony")),
                new SkillNode("rat_abyss_wormhole_1", exitType, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of("abyss", GATE_TAG)))) {
            SkillTree.register(node);
        }
        WormholeAnchorDefinitions.register(new JSONArray()
                .put(AnchorRows.row(HEGEMONY_ANCHOR, "hegemony", "hegemony_2").put("drop_chance", "0.5"))
                .put(AnchorRows.row(ABYSS_ANCHOR, "abyss", "rat_abyss_wormhole_1")
                        .put("drop_factions", "rat_abyssals;rat_abyssals_deep").put("drop_chance", "0.1"))
                .put(AnchorRows.row(KESTEVEN_ANCHOR, "kesteven", "kesteven_wormhole1").put("drop_factions", "kesteven")
                        .put("drop_chance", "0.2")));
        TestFactionVolumes.load(game.settings(), new JSONArray("[{\"faction\": \"hegemony\", \"volume\": \"hegemony\"}]"));
        AnchorLinks.install(new AnchorLinks.ExitLookup() {
            @Override
            public String exitNodeId(String socketedItemId) {
                return itemsById.get(socketedItemId) instanceof WormholeAnchor anchor ? anchor.linkedExitNodeId() : null;
            }

            @Override
            public boolean canOpen(String socketedItemId) {
                return itemsById.get(socketedItemId) instanceof WormholeAnchor anchor && anchor.canOpen(game.sector());
            }

            @Override
            public int revision() {
                return 0;
            }
        });
    }

    private WormholeAnchor anchor(String definitionId, String itemId) {
        WormholeAnchor anchor = (WormholeAnchor) ItemData.rolled(ItemDefinitions.get(definitionId), 5L).create(itemId);
        itemsById.put(itemId, anchor);
        return anchor;
    }

    private ShipSkillData shipWithSocket() {
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root);
        ShipTrees.allocate(data, socket, 1);
        return data;
    }

    private static List<String> plain(List<StyledText> lines) {
        return lines.stream().map(StyledText::plain).toList();
    }

    @Test
    void anAnchorLinksWhileItsVolumeIsOnButOnlyOpensOnceItsGateIsMet() {
        WormholeAnchor hegemony = anchor(HEGEMONY_ANCHOR, "socketable_1");
        WormholeAnchor abyss = anchor(ABYSS_ANCHOR, "socketable_2");
        WormholeAnchor kesteven = anchor(KESTEVEN_ANCHOR, "socketable_3");

        assertTrue(hegemony.canOpen(game.sector()));
        assertEquals("rat_abyss_wormhole_1", abyss.linkedExitNodeId());
        assertEquals(WormholeAnchor.Inertness.GATED, abyss.inertness(game.sector()));
        assertFalse(abyss.canOpen(game.sector()));
        assertNull(kesteven.linkedExitNodeId());
        assertEquals(WormholeAnchor.Inertness.VOLUME_OFF, kesteven.inertness(game.sector()));

        game.memory().set(GATE_FLAG, true);

        assertTrue(abyss.canOpen(game.sector()));
    }

    @Test
    void aGatedAnchorNamesItsGateAndFallsBackToTheVolumeForAnUnknownOne() {
        WormholeAnchor abyss = anchor(ABYSS_ANCHOR, "socketable_2");

        assertEquals(List.of("Inert until the way into the Abyss volume is unlocked."), plain(abyss.statusLines()));
        assertEquals(List.of("Leads to the Abyss volume."), plain(abyss.effectLines(false)));
    }

    @Test
    void theSocketTooltipSaysWhetherTheWormholeIsOpenWaitingForASlotOrAlreadyAnchored() {
        anchor(HEGEMONY_ANCHOR, "socketable_1");
        anchor(HEGEMONY_ANCHOR, "socketable_4");
        ShipSkillData data = shipWithSocket();
        ShipTrees.allocate(data, secondSocket, 1);
        data.socketItem("socket", "socketable_1");
        data.socketItem("socket_b", "socketable_4");
        WormholeAnchor first = (WormholeAnchor) itemsById.get("socketable_1");
        WormholeAnchor second = (WormholeAnchor) itemsById.get("socketable_4");

        assertEquals("Closed: opening the wormhole to the Hegemony volume needs a free node slot.",
                plain(first.socketStatusLines(data, "socket")).get(0));

        ShipTrees.openAnchorWormholes(data, 100);

        assertEquals("The wormhole to the Hegemony volume is open. Right-click the Stable Location to travel through it.",
                plain(first.socketStatusLines(data, "socket")).get(0));
        assertEquals("Inert: another anchor on this ship already opens the Hegemony volume.",
                plain(second.socketStatusLines(data, "socket_b")).get(0));
    }

    @Test
    void aSecondAnchorForAVolumeIsRefusedButSwappingInTheSameSocketIsNot() {
        WormholeAnchor hegemony = stored(HEGEMONY_ANCHOR);
        WormholeAnchor abyss = stored(ABYSS_ANCHOR);
        WormholeAnchor secondHegemony = stored(HEGEMONY_ANCHOR);
        WormholeAnchor kesteven = stored(KESTEVEN_ANCHOR);
        Map<String, String> socketed = new LinkedHashMap<>(Map.of("socket", hegemony.id(), "socket_b", abyss.id()));

        assertFalse(SocketLimits.refusal(secondHegemony, "socket_c", socketed).allowed());
        assertTrue(SocketLimits.refusal(secondHegemony, "socket", socketed).allowed());
        assertTrue(SocketLimits.refusal(hegemony, "socket_c", socketed).allowed());
        assertTrue(SocketLimits.refusal(kesteven, "socket_c", socketed).allowed());
    }

    private static WormholeAnchor stored(String definitionId) {
        return (WormholeAnchor) ItemStore.get().add(ItemDefinitions.get(definitionId), 5L);
    }

    @Test
    void anAnchorAloneOnItsShipIsNeverRefused() {
        assertTrue(SocketLimits.refusal(anchor(HEGEMONY_ANCHOR, "socketable_1"), "socket", Map.of()).allowed());
    }

    @Test
    void theLoadSweepKeepsTheFirstAnchorPerVolumeBySocketId() {
        ItemStore store = new ItemStore();
        Item first = store.add(ItemDefinitions.get(HEGEMONY_ANCHOR), 1L);
        Item second = store.add(ItemDefinitions.get(HEGEMONY_ANCHOR), 2L);
        store.add(ItemDefinitions.get(ABYSS_ANCHOR), 3L);
        ShipSkillData data = shipWithSocket();
        ShipTrees.allocate(data, secondSocket, 1);
        data.socketItem("socket_b", first.id());
        data.socketItem("socket", second.id());

        List<Item> returned = SocketLimits.unsocketExtras(Map.of("ship", data), store);

        assertEquals(List.of(first), returned);
        assertEquals(second.id(), data.getSocketedItem("socket"));
        assertNull(data.getSocketedItem("socket_b"));
    }

    @Test
    void anInPlaceChangeUnsocketsAnAnchorThatRepeatsAVolumeAlreadyAnchoredOnItsShip() {
        WormholeAnchor first = stored(HEGEMONY_ANCHOR);
        WormholeAnchor repeated = stored(HEGEMONY_ANCHOR);
        WormholeAnchor abyss = stored(ABYSS_ANCHOR);
        ShipSkillData data = shipWithSocket();
        ShipTrees.allocate(data, secondSocket, 1);
        data.socketItem("socket", first.id());
        data.socketItem("socket_b", repeated.id());
        ShipSkillData otherShip = shipWithSocket();
        otherShip.socketItem("socket", abyss.id());

        assertFalse(TreeSocketCustody.INSTANCE.unsocketIfMisfit(otherShip, abyss));
        assertTrue(TreeSocketCustody.INSTANCE.unsocketIfMisfit(data, repeated));
        assertEquals(first.id(), data.getSocketedItem("socket"));
        assertNull(data.getSocketedItem("socket_b"));
    }

    @Test
    void anAnchorDropsPer100DeploymentPointsDefeatedFromItsVolumesFactionsAndItsExtraFactions() {
        FactionFleetDrops.Source hegemony = FactionFleetDrops.source(HEGEMONY_ANCHOR);
        FactionFleetDrops.Source abyss = FactionFleetDrops.source(ABYSS_ANCHOR);

        assertEquals(0.025f, chance(hegemony, Map.of("hegemony", 5f)), 1e-6f);
        assertEquals(FactionFleetDrops.MAX_CHANCE_PER_BATTLE, chance(hegemony, Map.of("hegemony", 900f)), 1e-6f);
        assertEquals(0f, chance(hegemony, Map.of("tritachyon", 500f)), 1e-6f);
        assertEquals(0f, chance(hegemony, Map.of("hegemony", 0f)), 1e-6f);
        assertEquals(0.15f, chance(abyss, Map.of("rat_abyssals", 100f, "rat_abyssals_deep", 50f)), 1e-6f);
    }

    @Test
    void aBeatenFactionFleetDropsItsVolumesAnchorHalfTheTime() {
        Random random = new Random(5L);
        int hegemonyDrops = 0;
        int trials = 2000;
        for (int trial = 0; trial < trials; trial++) {
            for (ItemData dropped : roll(Map.of("hegemony", 900f), random, definition -> true)) {
                hegemonyDrops += HEGEMONY_ANCHOR.equals(dropped.definitionId()) ? 1 : 0;
            }
        }

        assertEquals(0.5f, FactionFleetDrops.MAX_CHANCE_PER_BATTLE);
        assertEquals(0.5, hegemonyDrops / (double) trials, 0.03);
    }

    @Test
    void aBadDropChanceKeepsTheAnchorButNeverDropsIt() throws Exception {
        WormholeAnchorDefinitions.register(new JSONArray()
                .put(AnchorRows.row(HEGEMONY_ANCHOR, "hegemony", "hegemony_2").put("drop_chance", "6%"))
                .put(AnchorRows.row(ABYSS_ANCHOR, "abyss", "rat_abyss_wormhole_1").put("drop_chance", "-1")));

        assertEquals("hegemony_2", WormholeAnchorDefinitions.exitNodeId(HEGEMONY_ANCHOR));
        assertEquals(0f, FactionFleetDrops.source(HEGEMONY_ANCHOR).chance());
        assertEquals(0f, FactionFleetDrops.source(ABYSS_ANCHOR).chance());
        assertFalse(CsvRows.isValidChance("6%"));
        assertTrue(CsvRows.isValidChance(""));
    }

    @Test
    void aRolledDropRespectsTheAllowedCheckSoAnAnchorWhoseVolumeIsOffNeverDrops() {
        Random random = new Random(7L);
        int kestevenDrops = 0;
        int hegemonyDrops = 0;
        for (int trial = 0; trial < 200; trial++) {
            for (ItemData dropped : roll(Map.of("kesteven", 10000f, "hegemony", 10000f), random, FactionFleetDrops::available)) {
                if (KESTEVEN_ANCHOR.equals(dropped.definitionId())) {
                    kestevenDrops++;
                } else if (HEGEMONY_ANCHOR.equals(dropped.definitionId())) {
                    hegemonyDrops++;
                }
            }
        }

        assertEquals(0, kestevenDrops);
        assertTrue(hegemonyDrops > 50 && hegemonyDrops < 150, String.valueOf(hegemonyDrops));
        assertEquals(Set.of(), Set.copyOf(roll(Map.of(), random, definition -> true)));
    }
    @Test
    void eachFactionThatLostAShipRollsItsOwnAnchorAndOneThatLostNothingRollsNone() {
        Random random = new Random(11L);
        int hegemonyDrops = 0;
        int abyssDrops = 0;
        int trials = 2000;
        for (int trial = 0; trial < trials; trial++) {
            for (ItemData dropped : roll(Map.of("hegemony", 20f, "rat_abyssals", 300f, "kesteven", 0f), random,
                    definition -> true)) {
                hegemonyDrops += HEGEMONY_ANCHOR.equals(dropped.definitionId()) ? 1 : 0;
                abyssDrops += ABYSS_ANCHOR.equals(dropped.definitionId()) ? 1 : 0;
                assertFalse(KESTEVEN_ANCHOR.equals(dropped.definitionId()));
            }
        }

        assertEquals(0.1, hegemonyDrops / (double) trials, 0.03);
        assertEquals(0.3, abyssDrops / (double) trials, 0.04);
    }
    @Test
    void onlyMarketsOfAnAnchorsFactionsStockItAtItsMarketChanceAndPrice() throws Exception {
        WormholeAnchorDefinitions.register(new JSONArray()
                .put(AnchorRows.row(HEGEMONY_ANCHOR, "hegemony", "hegemony_2").put("market_chance", "0.25").put("price", "120000"))
                .put(AnchorRows.row(ABYSS_ANCHOR, "abyss", "rat_abyss_wormhole_1").put("drop_factions", "rat_abyssals")));
        Random random = new Random(4L);
        int hegemonyStock = 0;
        int trials = 4000;
        for (int trial = 0; trial < trials; trial++) {
            hegemonyStock += WormholeAnchorDefinitions.rollMarketStock("hegemony", 1f, random).size();
            assertTrue(WormholeAnchorDefinitions.rollMarketStock("tritachyon", 1f, random).isEmpty());
            assertTrue(WormholeAnchorDefinitions.rollMarketStock("rat_abyssals", 1f, random).isEmpty());
        }

        assertEquals(0.25, hegemonyStock / (double) trials, 0.03);
        assertEquals(120000, WormholeAnchorDefinitions.market(HEGEMONY_ANCHOR).price());
        assertEquals(WormholeAnchorDefinitions.DEFAULT_PRICE, WormholeAnchorDefinitions.market(ABYSS_ANCHOR).price());
        assertEquals(0f, WormholeAnchorDefinitions.market(ABYSS_ANCHOR).chance());
    }

    @Test
    void aBadMarketChanceOrPriceFallsBackToNeverSoldAndTheDefaultPrice() throws Exception {
        WormholeAnchorDefinitions.register(new JSONArray()
                .put(AnchorRows.row(HEGEMONY_ANCHOR, "hegemony", "hegemony_2").put("market_chance", "often").put("price", "-3")));

        assertEquals(0f, WormholeAnchorDefinitions.market(HEGEMONY_ANCHOR).chance());
        assertEquals(WormholeAnchorDefinitions.DEFAULT_PRICE, WormholeAnchorDefinitions.market(HEGEMONY_ANCHOR).price());
    }
}
