package exiledsector.skills.unlock;

import exiledsector.skills.allocation.NodeEligibility;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.testkit.TestGame;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NodeGatesTest {

    private static final String GATE_TAG = "gate_test";
    private static final String FLAG = "$test_gateOpen";
    private static final SkillType SMALL = TestTrees.type("small", "Small", SkillTier.SMALL).build();

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() throws Exception {
        NodeGates.register(new JSONObject("{\"" + GATE_TAG + "\": {\"unlockConditions\": [{\"type\": \"memoryFlag\", \"key\": \"" + FLAG + "\"}]}}"));
    }

    private static SkillNode node(String... tags) {
        return TestTrees.unregistered("node", SMALL, List.of(tags));
    }

    @Test
    void aGatedNodeIsALockedSensorGhostUntilItsConditionIsMet() {
        SkillNode gated = node("abyss", GATE_TAG);

        assertTrue(NodeGates.isLocked(gated, null));
        assertTrue(NodeGates.isHidden(gated, null));

        game.memory().set(FLAG, true);

        assertFalse(NodeGates.isLocked(gated, null));
        assertFalse(NodeGates.isHidden(gated, null));
    }

    @Test
    void aNodeWithTwoGatesStaysHiddenUntilBothAreOpen() throws Exception {
        String secondFlag = "$test_secondGateOpen";
        NodeGates.register(new JSONObject("{\"" + GATE_TAG + "\": {\"unlockConditions\": [{\"type\": \"memoryFlag\", \"key\": \"" + FLAG
                + "\"}]}, \"gate_second\": {\"unlockConditions\": [{\"type\": \"memoryFlag\", \"key\": \"" + secondFlag + "\"}]}}"));
        SkillNode twiceGated = node("stargazer", GATE_TAG, "gate_second");

        game.memory().set(FLAG, true);
        assertTrue(NodeGates.isHidden(twiceGated, null));

        game.memory().set(FLAG, false);
        game.memory().set(secondFlag, true);
        assertTrue(NodeGates.isHidden(twiceGated, null));

        game.memory().set(FLAG, true);
        assertFalse(NodeGates.isHidden(twiceGated, null));
    }

    @Test
    void nodesWithoutAGateTagAreNeverGated() {
        assertFalse(NodeGates.isLocked(node("abyss"), null));
        assertFalse(NodeGates.isLocked(node("abyss", "gate_without_config"), null));
    }

    @Test
    void theShowHiddenNodesSettingRevealsAGatedNodeButKeepsItLocked() {
        game.luna().set("exiledSector_showHiddenNodesByDefault", true);
        SkillNode gated = node("abyss", GATE_TAG);

        assertTrue(NodeGates.isLocked(gated, null));
        assertFalse(NodeGates.isHidden(gated, null));
    }

    @Test
    void onlyAClosedConcealedGateKeepsItsNodesFromBeingDrawnAtAll() throws Exception {
        NodeGates.register(new JSONObject("{\"" + GATE_TAG + "\": {\"concealed\": true, \"unlockConditions\": [{\"type\": \"memoryFlag\", \"key\": \""
                + FLAG + "\"}]}, \"gate_ghost\": {\"unlockConditions\": [{\"type\": \"memoryFlag\", \"key\": \"" + FLAG + "\"}]}}"));
        SkillNode concealed = node("omega", GATE_TAG);

        assertTrue(NodeGates.gate(GATE_TAG).concealed());
        assertTrue(NodeGates.isConcealed(concealed, null));
        assertFalse(NodeGates.isConcealed(node("threat", "gate_ghost"), null));
        assertTrue(NodeGates.isHidden(node("threat", "gate_ghost"), null));

        game.memory().set(FLAG, true);
        assertFalse(NodeGates.isConcealed(concealed, null));
    }

    @Test
    void anAllocatedNodeIsShownEvenWhileItsGateOrUnlockIsStillClosed() throws Exception {
        NodeGates.register(new JSONObject("{\"" + GATE_TAG + "\": {\"concealed\": true, \"unlockConditions\": [{\"type\": \"memoryFlag\", \"key\": \""
                + FLAG + "\"}]}}"));
        SkillType lockedType = TestTrees.type("locked", "Locked", SkillTier.NOTABLE)
                .unlockConditions(List.of(UnlockCondition.memoryFlag(FLAG))).build();
        SkillNode lockedNode = TestTrees.unregistered("node", lockedType);
        SkillNode concealed = node("omega", GATE_TAG);
        ShipSkillData recovered = new ShipSkillData();

        assertTrue(NodeGates.isUnseen(lockedNode, recovered));
        assertTrue(NodeGates.isConcealed(concealed, recovered));

        recovered.getAllocatedNodeIds().add("node");

        assertFalse(NodeGates.isUnseen(lockedNode, recovered));
        assertFalse(NodeGates.isUnseen(concealed, recovered));
        assertFalse(NodeGates.isConcealed(concealed, recovered));
        assertTrue(SkillTypeUnlockStatus.isLocked(lockedType, recovered));
    }

    @Test
    void theShowHiddenNodesSettingAlsoRevealsAConcealedNode() throws Exception {
        game.luna().set("exiledSector_showHiddenNodesByDefault", true);
        NodeGates.register(new JSONObject("{\"" + GATE_TAG + "\": {\"concealed\": true, \"unlockConditions\": [{\"type\": \"memoryFlag\", \"key\": \""
                + FLAG + "\"}]}}"));

        assertFalse(NodeGates.isConcealed(node("omega", GATE_TAG), null));
    }

    @Test
    void aGatedNodeCannotBeAllocatedEvenWhenItsTypeIsUnlocked() {
        SkillNode gated = node("abyss", GATE_TAG);
        ShipSkillData shipData = new ShipSkillData();
        NodeEligibility.Context context = new NodeEligibility.Context(List.of(), null, null, type -> false, null, null,
                node -> NodeGates.isLocked(node, shipData), null);

        assertEquals(NodeEligibility.Kind.LOCKED, NodeEligibility.check(gated, null, context).kind());
    }

    @Test
    void npcTreesBuiltWithoutAGateCheckIgnoreThePlayersGates() {
        SkillNode gated = node("abyss", GATE_TAG);
        NodeEligibility.Context npcContext = new NodeEligibility.Context(List.of(), null, null, type -> false, null);

        assertTrue(NodeGates.isLocked(gated, null));
        assertNull(npcContext.gated());
    }

    @Test
    void aGateWithholdsItsAnchorsByDefaultAndCanHandThemOutFreely() throws Exception {
        NodeGates.register(new JSONObject("{\"" + GATE_TAG + "\": {\"unlockConditions\": [{\"type\": \"memoryFlag\", \"key\": \"" + FLAG
                + "\"}]}, \"gate_free\": {\"anchors\": \"free\", \"rewardAnchor\": true, \"unlockConditions\": [{\"type\": \"memoryFlag\", \"key\": \""
                + FLAG + "\"}]}, \"gate_typo\": {\"anchors\": \"sometimes\", \"unlockConditions\": []}}"));

        assertEquals(NodeGates.AnchorRule.WITHHELD, NodeGates.gate(GATE_TAG).anchorRule());
        assertFalse(NodeGates.gate(GATE_TAG).rewardAnchor());
        assertEquals(NodeGates.AnchorRule.FREE, NodeGates.gate("gate_free").anchorRule());
        assertTrue(NodeGates.gate("gate_free").rewardAnchor());
        assertEquals(NodeGates.AnchorRule.WITHHELD, NodeGates.gate("gate_typo").anchorRule());
        assertNull(NodeGates.gate("gate_missing"));
    }

    @Test
    void onlyAClosedWithheldGateOnTheExitHoldsItsAnchorBack() throws Exception {
        NodeGates.register(new JSONObject("{\"" + GATE_TAG + "\": {\"unlockConditions\": [{\"type\": \"memoryFlag\", \"key\": \"" + FLAG
                + "\"}]}, \"gate_free\": {\"anchors\": \"free\", \"unlockConditions\": [{\"type\": \"memoryFlag\", \"key\": \"" + FLAG + "\"}]}}"));

        assertTrue(NodeGates.withholdsAnchor(node("abyss", GATE_TAG)));
        assertFalse(NodeGates.withholdsAnchor(node("nightcross", "gate_free")));
        assertFalse(NodeGates.withholdsAnchor(node("hegemony")));
        assertFalse(NodeGates.withholdsAnchor(null));

        game.memory().set(FLAG, true);

        assertFalse(NodeGates.withholdsAnchor(node("abyss", GATE_TAG)));
    }

    @Test
    void registeringReplacesEveryPreviousGate() throws Exception {
        NodeGates.register(new JSONObject("{\"gate_other\": {\"unlockConditions\": []}}"));

        assertEquals(Map.of("gate_other", List.of()), NodeGates.all());
        assertFalse(NodeGates.isLocked(node(GATE_TAG), new ShipSkillData()));
    }

    @Test
    void aMalformedGateIsSkippedWithoutOpeningTheOthers() throws Exception {
        NodeGates.register(new JSONObject("{\"gate_broken\": {\"unlockConditions\": [{\"type\": \"noSuchCondition\"}]}, \"" + GATE_TAG
                + "\": {\"unlockConditions\": [{\"type\": \"memoryFlag\", \"key\": \"" + FLAG + "\"}]}}"));

        assertNull(NodeGates.gate("gate_broken"));
        assertTrue(NodeGates.isLocked(node(GATE_TAG), null));
    }
}
