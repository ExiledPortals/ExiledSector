package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import exiledsector.skills.skilleffect.CombatEngineExtension;
import exiledsector.skills.skilleffect.CombatTestShips;
import exiledsector.skills.skilleffect.CombatTestShips.ShipBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuxiliaryScreenFieldTest {

    private static final float EPSILON = 1e-4f;

    @RegisterExtension
    final CombatEngineExtension combat = new CombatEngineExtension();

    private static AuxiliaryScreenListener source(HullSize hullSize, float reductionPercent) {
        return source(hullSize, reductionPercent, 0f);
    }

    private static AuxiliaryScreenListener source(HullSize hullSize, float reductionPercent, float rangeBonus) {
        ShipAPI ship = shipAt(new Vector2f(), 0, hullSize);
        DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);
        when(ship.getMutableStats().getDynamic()).thenReturn(dynamic);
        when(dynamic.getValue(AuxiliaryScreenListener.DAMAGE_TAKEN_PERCENT_KEY, 0f)).thenReturn(reductionPercent);
        when(dynamic.getValue(AuxiliaryScreenListener.RANGE_FLAT_KEY, 0f)).thenReturn(rangeBonus);
        return new AuxiliaryScreenListener(ship);
    }

    private static ShipAPI shipAt(Vector2f location, int owner, HullSize hullSize) {
        ShipBuilder ship = CombatTestShips.ship().alive().owner(owner).at(location).hullSize(hullSize);
        MutableShipStatsAPI stats = ship.stats();
        when(stats.getHullDamageTakenMult()).thenReturn(new MutableStat(1f));
        when(stats.getArmorDamageTakenMult()).thenReturn(new MutableStat(1f));
        when(stats.getShieldDamageTakenMult()).thenReturn(new MutableStat(1f));
        return ship.build();
    }

    private static AuraField.ShipsNear among(List<ShipAPI> ships) {
        return (sourceShip, radius, filter) -> ships.stream().filter(filter).toList();
    }

    @Test
    void smallerAlliesInRangeGetTheStrongestReductionOnly() {
        ShipAPI frigate = shipAt(new Vector2f(300f, 0f), 0, HullSize.FRIGATE);
        ShipAPI destroyer = shipAt(new Vector2f(300f, 0f), 0, HullSize.DESTROYER);
        ShipAPI farFrigate = shipAt(new Vector2f(AuxiliaryScreenField.RANGE + 100f, 0f), 0, HullSize.FRIGATE);
        ShipAPI cruiserAlly = shipAt(new Vector2f(300f, 0f), 0, HullSize.CRUISER);
        ShipAPI enemyFrigate = shipAt(new Vector2f(300f, 0f), 1, HullSize.FRIGATE);
        ShipAPI fighter = shipAt(new Vector2f(300f, 0f), 0, HullSize.FIGHTER);
        when(fighter.isFighter()).thenReturn(true);

        Map<ShipAPI, Float> reductions = AuxiliaryScreenField.reductionPerAlly(
                List.of(source(HullSize.CRUISER, 10f), source(HullSize.CAPITAL_SHIP, 15f)),
                among(List.of(frigate, destroyer, farFrigate, cruiserAlly, enemyFrigate, fighter)));

        assertEquals(15f, reductions.get(frigate), EPSILON);
        assertEquals(15f, reductions.get(destroyer), EPSILON);
        assertFalse(reductions.containsKey(farFrigate));
        assertEquals(15f, reductions.get(cruiserAlly), EPSILON);
        assertFalse(reductions.containsKey(enemyFrigate));
        assertEquals(15f, reductions.get(fighter), EPSILON);
    }

    @Test
    void aRangeBonusReachesAlliesOnlyForThatSource() {
        ShipAPI farFrigate = shipAt(new Vector2f(AuxiliaryScreenField.RANGE + 100f, 0f), 0, HullSize.FRIGATE);

        Map<ShipAPI, Float> reductions = AuxiliaryScreenField.reductionPerAlly(
                List.of(source(HullSize.CRUISER, 10f, 400f), source(HullSize.CAPITAL_SHIP, 15f)), among(List.of(farFrigate)));

        assertEquals(10f, reductions.get(farFrigate), EPSILON);
    }

    @Test
    void auraRangeScalesTheRangeAfterItsFlatBonusAndAuraEffectScalesTheReduction() {
        AuxiliaryScreenListener scaledSource = source(HullSize.CRUISER, 10f, 400f);
        DynamicStatsAPI dynamic = scaledSource.source().getMutableStats().getDynamic();
        when(dynamic.getValue(AuraSourceListener.AURA_AREA_OF_EFFECT_PERCENT_KEY, 0f)).thenReturn(25f);
        when(dynamic.getValue(AuraSourceListener.AURA_EFFECT_PERCENT_KEY, 0f)).thenReturn(50f);
        float scaledRange = (AuxiliaryScreenField.RANGE + 400f) * 1.25f;
        ShipAPI frigateInRange = shipAt(new Vector2f(scaledRange - 10f, 0f), 0, HullSize.FRIGATE);
        ShipAPI frigateBeyondRange = shipAt(new Vector2f(scaledRange + 10f, 0f), 0, HullSize.FRIGATE);

        Map<ShipAPI, Float> reductions = AuxiliaryScreenField.reductionPerAlly(List.of(scaledSource), among(List.of(frigateInRange, frigateBeyondRange)));

        assertEquals(scaledRange, scaledSource.range(), EPSILON);
        assertEquals(scaledRange, AuxiliaryScreenListener.range(400f, 25f), EPSILON);
        assertEquals(15f, reductions.get(frigateInRange), EPSILON);
        assertFalse(reductions.containsKey(frigateBeyondRange));
    }

    @Test
    void anAllyOfTheSameSizeAsEverySourceIsNotScreened() {
        ShipAPI cruiser = shipAt(new Vector2f(300f, 0f), 0, HullSize.CRUISER);

        assertTrue(AuxiliaryScreenField.reductionPerAlly(List.of(source(HullSize.CRUISER, 10f)), among(List.of(cruiser))).isEmpty());
    }

    @Test
    void theFieldLowersDamageTakenAndRestoresItWhenTheAllyLeaves() {
        Vector2f allyLocation = new Vector2f(300f, 0f);
        ShipAPI frigate = shipAt(allyLocation, 0, HullSize.FRIGATE);
        combat.shipGridOver(List.of(frigate));
        AuxiliaryScreenField field = new AuxiliaryScreenField();
        field.sources.add(source(HullSize.CRUISER, 10f));

        field.update(0.25f);
        MutableShipStatsAPI stats = frigate.getMutableStats();
        assertEquals(0.9f, stats.getHullDamageTakenMult().getModifiedValue(), EPSILON);
        assertEquals(0.9f, stats.getArmorDamageTakenMult().getModifiedValue(), EPSILON);
        assertEquals(0.9f, stats.getShieldDamageTakenMult().getModifiedValue(), EPSILON);

        allyLocation.set(AuxiliaryScreenField.RANGE + 100f, 0f);
        field.update(0.25f);
        assertEquals(1f, stats.getHullDamageTakenMult().getModifiedValue(), EPSILON);
        assertEquals(1f, stats.getShieldDamageTakenMult().getModifiedValue(), EPSILON);
    }
}
