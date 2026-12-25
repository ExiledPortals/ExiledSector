package exiledsector.effectsource;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.i18n.Style;
import exiledsector.i18n.StyledText;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.TestTrees;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.npc.build.NpcTreeRoots;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkillTreeGrantedNodeEffectsTest {

    private static final String GRANTED_NODE = "granted_charge_1";
    private static final String MOD_ID_PREFIX = "test_grant_";

    @BeforeEach
    void setUp() {
        TestTrees.node(GRANTED_NODE, TestTrees.registered(TestTrees.type("granted_charge", "Granted Charge", SkillTier.NOTABLE)
                .effects(List.of(new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 10f),
                        new SkillTypeEffect(DefenseSkillEffect.RECOVERED_HULL_AND_CR_FLAT, 10f)))
                .flavour("A granted charge.").build()));
    }

    private static ShipVariantAPI destroyer() {
        return TestVariant.of(TestHullSpec.hullSpec("test_destroyer").hullSize(HullSize.DESTROYER).shieldType(ShieldType.FRONT).build());
    }

    private static List<EffectContribution> grantTo(ShipSkillData shipData, String... nodeIds) {
        ShipEffectContext context = new ShipEffectContext(shipData, null, destroyer(), HullSize.DESTROYER);
        return SkillTreeGrantedNodeEffects.INSTANCE.withoutTree(List.of(nodeIds), context, MOD_ID_PREFIX);
    }

    private static void registerGrant(String nodeId, List<String> exclusiveTypeIds) {
        SkillType type = TestTrees.registered(TestTrees.type(nodeId + "_type", nodeId, SkillTier.NOTABLE)
                .effects(SkillTree.get(GRANTED_NODE).getType().getEffects()).exclusiveSkillTypeIds(exclusiveTypeIds).build());
        TestTrees.node(nodeId, type);
    }

    private static ShipSkillData npcTreeHolding(String nodeId) {
        ShipSkillData shipData = NpcTreeRoots.emptyTree();
        ShipTrees.allocateFleetGrant(shipData, SkillTree.get(nodeId));
        return shipData;
    }

    @Test
    void aShipWithoutATreeGetsTheNodesOwnEffectsUnscaled() {
        List<EffectContribution> contributions = grantTo(new ShipSkillData(), GRANTED_NODE);

        assertEquals(1, contributions.size());
        EffectContribution contribution = contributions.get(0);
        List<SkillTypeEffect> expected = SkillTree.get(GRANTED_NODE).getType().effectsFor(HullSize.DESTROYER).stream()
                .filter(effect -> effect.effect().appliesToNpcShips()).toList();
        assertEquals(expected, contribution.effects());
        assertEquals(MOD_ID_PREFIX + GRANTED_NODE + "_", contribution.modIdPrefix());
        assertEquals(new GrantedNodeOrigin(GRANTED_NODE, "granted_charge", true), contribution.origin());
        assertEquals(false, contribution.bonusScaled());
    }

    @Test
    void aTreeThatAlreadyHoldsTheNodeAppliesItItself() {
        assertTrue(grantTo(npcTreeHolding(GRANTED_NODE), GRANTED_NODE).isEmpty());
    }

    @Test
    void withTheSkillTreeSwitchedOffOnlyTheEffectsFlowThrough() {
        SkillTreeSetting.setEnabledForTests(false);

        assertEquals(1, grantTo(npcTreeHolding(GRANTED_NODE), GRANTED_NODE).size());
    }

    @Test
    void anUnknownNodeGrantsNothing() {
        assertTrue(grantTo(new ShipSkillData(), "no_such_node").isEmpty());
    }

    @Test
    void theDescriptionListsTheNodesEffectsThenItsFlavour() {
        List<StyledText> lines = SkillTreeGrantedNodeEffects.INSTANCE.descriptionLines(GRANTED_NODE);
        SkillType type = SkillTree.get(GRANTED_NODE).getType();

        assertEquals(SkillNode.describeMechanics(type, null).all().size() + 1, lines.size());
        assertEquals(StyledText.styled(type.getFlavourText(), Style.MUTED), lines.get(lines.size() - 1));
        assertTrue(SkillTreeGrantedNodeEffects.INSTANCE.descriptionLines("no_such_node").isEmpty());
    }

    @Test
    void ofTwoConflictingGrantsOnlyTheFirstApplies() {
        registerGrant("grant_first", List.of("grant_second_type"));
        registerGrant("grant_second", List.of());

        List<EffectContribution> contributions = grantTo(new ShipSkillData(), "grant_first", "grant_second", "grant_first");

        assertEquals(List.of(new GrantedNodeOrigin("grant_first", "grant_first_type", true)), contributions.stream().map(EffectContribution::origin).toList());
    }
}
