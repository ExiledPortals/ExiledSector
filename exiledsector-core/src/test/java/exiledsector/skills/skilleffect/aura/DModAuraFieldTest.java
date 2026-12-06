package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.when;

class DModAuraFieldTest {

    private static final float EPSILON = 1e-4f;
    private static final int MOST_DMODS = 8;

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() {
        game.dMods(IntStream.range(0, MOST_DMODS).mapToObj(i -> "dmod_" + i).toArray(String[]::new));
    }

    private static ShipAPI ship(int owner, Vector2f location, int dMods, float armorPercentPerDMod) {
        return ship(owner, location, dMods, armorPercentPerDMod, 0f);
    }

    private static ShipAPI ship(int owner, Vector2f location, int dMods, float armorPercentPerDMod, float topSpeedPercentPerDMod) {
        String[] dModIds = IntStream.range(0, dMods).mapToObj(i -> "dmod_" + i).toArray(String[]::new);
        return TestShip.ship().owner(owner).at(location)
                .dynamic(DModAuraListener.ARMOR_PERCENT_PER_DMOD_KEY, armorPercentPerDMod)
                .dynamic(DModAuraListener.TOP_SPEED_PERCENT_PER_DMOD_KEY, topSpeedPercentPerDMod)
                .variant(TestVariant.variant().mods(dModIds).build())
                .build();
    }

    private static DModAuraListener auraSource(ShipAPI ship) {
        return new DModAuraListener(ship);
    }

    @Test
    void eachDModOnTheSourceCountsUpToTheCap() {
        assertEquals(3f, auraSource(ship(0, new Vector2f(), 3, 1f)).armorDamageTakenReductionPercent(), EPSILON);
        assertEquals(SkillEffectSupport.MAX_COUNTED_DMODS * 2f, auraSource(ship(0, new Vector2f(), 8, 2f)).armorDamageTakenReductionPercent(), EPSILON);
        assertEquals(0f, auraSource(ship(0, new Vector2f(), 0, 1f)).armorDamageTakenReductionPercent(), EPSILON);
        assertEquals(SkillEffectSupport.MAX_COUNTED_DMODS * 2f, auraSource(ship(0, new Vector2f(), 8, 1f, 2f)).topSpeedPercent(), EPSILON);
    }

    @Test
    void aRetreatingSourceStopsCoveringItsAllies() {
        ShipAPI source = ship(0, new Vector2f(), 3, 1f, 2f);
        when(source.isRetreating()).thenReturn(true);

        assertEquals(0f, auraSource(source).armorDamageTakenReductionPercent(), EPSILON);
        assertEquals(0f, auraSource(source).topSpeedPercent(), EPSILON);
    }

    @Test
    void onlyTheStrongestSourceAppliesToEachAllyInRange() {
        ShipAPI strongSource = ship(0, new Vector2f(), 4, 1f);
        ShipAPI weakSource = ship(0, new Vector2f(), 2, 1f);
        ShipAPI ally = ship(0, new Vector2f(DModAuraField.RANGE, 0f), 0, 0f);
        ShipAPI distantAlly = ship(0, new Vector2f(DModAuraField.RANGE + 1f, 0f), 0, 0f);
        ShipAPI enemy = ship(1, new Vector2f(), 0, 0f);
        ShipAPI fighter = ship(0, new Vector2f(), 0, 0f);
        when(fighter.isFighter()).thenReturn(true);
        List<ShipAPI> everyone = List.of(strongSource, weakSource, ally, distantAlly, enemy, fighter);
        AuraField.ShipsNear near = (source, radius, filter) -> everyone.stream().filter(filter).toList();

        Map<ShipAPI, Float> reductions = DModAuraField.strongestArmorReductionPerAlly(List.of(auraSource(weakSource), auraSource(strongSource)), near);

        assertEquals(4f, reductions.get(ally), EPSILON);
        assertEquals(4f, reductions.get(weakSource), EPSILON);
        assertEquals(2f, reductions.get(strongSource), EPSILON);
        assertFalse(reductions.containsKey(distantAlly));
        assertFalse(reductions.containsKey(enemy));
        assertFalse(reductions.containsKey(fighter));
    }

    @Test
    void auraEffectAndAuraRangeScaleBothBuffsAndTheirReach() {
        ShipAPI source = ship(0, new Vector2f(), 4, 1f, 2f);
        TestShip.setDynamic(source, AuraSourceListener.AURA_EFFECT_PERCENT_KEY, 50f);
        TestShip.setDynamic(source, AuraSourceListener.AURA_AREA_OF_EFFECT_PERCENT_KEY, 20f);
        ShipAPI allyBeyondBaseRange = ship(0, new Vector2f(DModAuraField.RANGE * 1.15f, 0f), 0, 0f);
        ShipAPI allyBeyondScaledRange = ship(0, new Vector2f(DModAuraField.RANGE * 1.25f, 0f), 0, 0f);
        List<ShipAPI> everyone = List.of(allyBeyondBaseRange, allyBeyondScaledRange);
        AuraField.ShipsNear near = (field, radius, filter) -> everyone.stream().filter(filter).toList();
        DModAuraListener listener = auraSource(source);

        Map<ShipAPI, Float> reductions = DModAuraField.strongestArmorReductionPerAlly(List.of(listener), near);
        Map<ShipAPI, Float> bonuses = DModAuraField.strongestTopSpeedBonusPerAlly(List.of(listener), near);

        assertEquals(6f, reductions.get(allyBeyondBaseRange), EPSILON);
        assertEquals(12f, bonuses.get(allyBeyondBaseRange), EPSILON);
        assertFalse(reductions.containsKey(allyBeyondScaledRange));
        assertFalse(bonuses.containsKey(allyBeyondScaledRange));
    }

    @Test
    void onlyTheStrongestTopSpeedBonusAppliesAndSourcesWithoutItGrantNone() {
        ShipAPI integratedSource = ship(0, new Vector2f(), 3, 1f, 2f);
        ShipAPI strongerIntegratedSource = ship(0, new Vector2f(), 5, 1f, 2f);
        ShipAPI normalSource = ship(0, new Vector2f(), 5, 1f);
        ShipAPI ally = ship(0, new Vector2f(DModAuraField.RANGE, 0f), 0, 0f);
        List<ShipAPI> everyone = List.of(integratedSource, strongerIntegratedSource, normalSource, ally);
        AuraField.ShipsNear near = (source, radius, filter) -> everyone.stream().filter(filter).toList();

        Map<ShipAPI, Float> bonuses = DModAuraField.strongestTopSpeedBonusPerAlly(
                List.of(auraSource(integratedSource), auraSource(strongerIntegratedSource), auraSource(normalSource)), near);

        assertEquals(10f, bonuses.get(ally), EPSILON);
        assertEquals(10f, bonuses.get(normalSource), EPSILON);
        assertEquals(6f, bonuses.get(strongerIntegratedSource), EPSILON);
    }

    @Test
    void theReductionAddsToTheAllysOtherArmorDamageTakenPercentsAndClearsAgain() {
        ShipAPI ally = TestShip.create();
        MutableStat armorDamageTaken = ally.getMutableStats().getArmorDamageTakenMult();
        armorDamageTaken.modifyPercent("other", -10f);

        DModAuraField.applyArmor(ally, 5f);

        assertEquals(0.85f, armorDamageTaken.getModifiedValue(), EPSILON);

        DModAuraField.removeArmor(ally);

        assertEquals(0.9f, armorDamageTaken.getModifiedValue(), EPSILON);
    }

    @Test
    void theTopSpeedBonusAddsToTheAllysOtherTopSpeedPercentsAndClearsAgain() {
        ShipAPI ally = TestShip.ship().stat(MutableShipStatsAPI::getMaxSpeed, 100f).build();
        MutableStat topSpeed = ally.getMutableStats().getMaxSpeed();
        topSpeed.modifyPercent("other", 10f);

        DModAuraField.applyTopSpeed(ally, 6f);

        assertEquals(116f, topSpeed.getModifiedValue(), EPSILON);

        DModAuraField.removeTopSpeed(ally);

        assertEquals(110f, topSpeed.getModifiedValue(), EPSILON);
    }
}
