package exiledsector.skills.npc.identity;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShieldSpecAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcLayerBalanceTest {

    private static final float MEDIAN_ARMOUR = 1000f;
    private static final float MEDIAN_SHIELD_EFFICIENCY = 1f;

    @RegisterExtension
    final TestGame game = new TestGame();

    private static ShipHullSpecAPI cruiser(String hullId, float armour, ShieldType shieldType, float fluxPerDamage, float arc) {
        ShipHullSpecAPI hull = TestHullSpec.hullSpec().hullId(hullId).hullSize(HullSize.CRUISER).shieldType(shieldType).build();
        when(hull.getArmorRating()).thenReturn(armour);
        ShieldSpecAPI shield = mock(ShieldSpecAPI.class);
        when(shield.getType()).thenReturn(shieldType);
        when(shield.getFluxPerDamageAbsorbed()).thenReturn(fluxPerDamage);
        when(shield.getArc()).thenReturn(arc);
        when(hull.getShieldSpec()).thenReturn(shield);
        return hull;
    }

    private void loadHulls(ShipHullSpecAPI... extraHulls) {
        List<ShipHullSpecAPI> hulls = new ArrayList<>(List.of(
                cruiser("median_low", MEDIAN_ARMOUR * 0.5f, ShieldType.FRONT, MEDIAN_SHIELD_EFFICIENCY * 1.4f, 120f),
                cruiser("median", MEDIAN_ARMOUR, ShieldType.FRONT, MEDIAN_SHIELD_EFFICIENCY, 180f),
                cruiser("median_high", MEDIAN_ARMOUR * 1.5f, ShieldType.FRONT, MEDIAN_SHIELD_EFFICIENCY * 0.6f, 270f)));
        hulls.addAll(List.of(extraHulls));
        when(game.settings().getAllShipHullSpecs()).thenReturn(hulls);
    }

    @Test
    void aHullAsGoodAsTheMedianAtBothLayersIsBalanced() {
        ShipHullSpecAPI middling = cruiser("middling", MEDIAN_ARMOUR, ShieldType.FRONT, MEDIAN_SHIELD_EFFICIENCY, 180f);
        loadHulls(middling);

        assertEquals(1f, NpcLayerBalance.armourScore(middling), 0.001f);
        assertEquals(1f, NpcLayerBalance.shieldScore(middling), 0.001f);
        assertTrue(NpcLayerBalance.balanced(middling));
    }

    @Test
    void aHeavilyArmouredHullWithAnAverageShieldSplits() {
        ShipHullSpecAPI brick = cruiser("brick", MEDIAN_ARMOUR * 2.5f, ShieldType.FRONT, MEDIAN_SHIELD_EFFICIENCY, 180f);
        loadHulls(brick);

        assertEquals(2f, NpcLayerBalance.armourScore(brick), 0.001f);
        assertEquals(1f, NpcLayerBalance.shieldScore(brick), 0.001f);
        assertTrue(NpcLayerBalance.balanced(brick));
    }

    @Test
    void aHullStrongAtBothLayersDoesNotSplit() {
        ShipHullSpecAPI fortress = cruiser("fortress", MEDIAN_ARMOUR * 2.5f, ShieldType.FRONT, MEDIAN_SHIELD_EFFICIENCY * 0.5f, 180f);
        loadHulls(fortress);

        assertEquals(1.6f, NpcLayerBalance.shieldScore(fortress), 0.001f);
        assertFalse(NpcLayerBalance.balanced(fortress));
    }

    @Test
    void aShieldTooWeakToCountAsALayerDoesNotSplit() {
        ShipHullSpecAPI leaky = cruiser("leaky", MEDIAN_ARMOUR * 2.5f, ShieldType.FRONT, MEDIAN_SHIELD_EFFICIENCY * 2.5f, 180f);
        loadHulls(leaky);

        assertEquals(0.48f, NpcLayerBalance.shieldScore(leaky), 0.001f);
        assertFalse(NpcLayerBalance.balanced(leaky));
    }

    @Test
    void armourBelowItsSizesMedianDoesNotSplit() {
        ShipHullSpecAPI light = cruiser("light", MEDIAN_ARMOUR * 0.9f, ShieldType.FRONT, MEDIAN_SHIELD_EFFICIENCY, 180f);
        loadHulls(light);

        assertEquals(0.947f, NpcLayerBalance.armourScore(light), 0.001f);
        assertFalse(NpcLayerBalance.balanced(light));
    }

    @Test
    void aNarrowShieldCountsForLessThanAFullFrontArc() {
        ShipHullSpecAPI narrow = cruiser("narrow", MEDIAN_ARMOUR, ShieldType.FRONT, MEDIAN_SHIELD_EFFICIENCY, 90f);
        ShipHullSpecAPI omni = cruiser("omni", MEDIAN_ARMOUR, ShieldType.OMNI, MEDIAN_SHIELD_EFFICIENCY, 360f);
        loadHulls(narrow, omni);

        assertEquals(0.5f, NpcLayerBalance.shieldScore(narrow), 0.001f);
        assertFalse(NpcLayerBalance.balanced(narrow));
        assertEquals(1f, NpcLayerBalance.shieldScore(omni), 0.001f);
    }

    @Test
    void aHullsMainLayerIsItsPhaseCloakOrWhicheverOfArmourAndShieldBeatsItsSizesMedianByMore() {
        ShipHullSpecAPI brick = cruiser("brick", MEDIAN_ARMOUR * 1.5f, ShieldType.FRONT, MEDIAN_SHIELD_EFFICIENCY, 180f);
        ShipHullSpecAPI fortress = cruiser("fortress", MEDIAN_ARMOUR * 1.5f, ShieldType.FRONT, MEDIAN_SHIELD_EFFICIENCY * 0.5f, 180f);
        ShipHullSpecAPI middling = cruiser("middling", MEDIAN_ARMOUR, ShieldType.FRONT, MEDIAN_SHIELD_EFFICIENCY, 180f);
        ShipHullSpecAPI shieldless = cruiser("shieldless", MEDIAN_ARMOUR * 0.5f, ShieldType.NONE, 0f, 0f);
        ShipHullSpecAPI narrow = cruiser("narrow", MEDIAN_ARMOUR * 0.8f, ShieldType.FRONT, MEDIAN_SHIELD_EFFICIENCY, 60f);
        ShipHullSpecAPI phase = cruiser("phase", MEDIAN_ARMOUR, ShieldType.PHASE, 0f, 0f);
        when(phase.isPhase()).thenReturn(true);
        ShipHullSpecAPI otherDefence = cruiser("other_defence", MEDIAN_ARMOUR, ShieldType.PHASE, 0f, 0f);
        when(otherDefence.isPhase()).thenReturn(false);
        loadHulls();

        assertEquals(NpcDefenceLayer.ARMOUR, NpcLayerBalance.mainLayer(brick));
        assertEquals(NpcDefenceLayer.SHIELD, NpcLayerBalance.mainLayer(fortress));
        assertEquals(NpcDefenceLayer.SHIELD, NpcLayerBalance.mainLayer(middling));
        assertEquals(NpcDefenceLayer.ARMOUR, NpcLayerBalance.mainLayer(shieldless));
        assertEquals(NpcDefenceLayer.SHIELD, NpcLayerBalance.mainLayer(narrow), "the arc does not count");
        assertEquals(NpcDefenceLayer.PHASE, NpcLayerBalance.mainLayer(phase));
        assertEquals(NpcDefenceLayer.ARMOUR, NpcLayerBalance.mainLayer(otherDefence));
    }

    @Test
    void aShieldlessHullIsNeverBalanced() {
        ShipHullSpecAPI shieldless = cruiser("shieldless", MEDIAN_ARMOUR, ShieldType.NONE, 0f, 0f);
        loadHulls(shieldless);

        assertEquals(0f, NpcLayerBalance.shieldScore(shieldless));
        assertFalse(NpcLayerBalance.balanced(shieldless));
    }
}
