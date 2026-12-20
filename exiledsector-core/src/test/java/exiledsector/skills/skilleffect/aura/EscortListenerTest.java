package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class EscortListenerTest {

    private static final String MANEUVER_BONUS_KEY = "exiledSector_escortManeuverBonusPercent";

    private static final String SPEED_BONUS_KEY = "exiledSector_escortSpeedBonusPercent";

    private static final String WEAPON_RANGE_BONUS_KEY = "exiledSector_escortWeaponRangeBonusPercent";

    private static final String ESCORT_BONUS_MOD_ID = "exiledSector_escortBonus";

    private final List<ShipAPI> ships = new ArrayList<>();

    private final List<Object> gridShips = new ArrayList<>();

    private final List<Object> gridAsteroids = new ArrayList<>();

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private CombatEngineAPI engine;

    @BeforeEach
    void setUp() {
        engine = game.engine();
        when(engine.getShips()).thenReturn(ships);
        game.combat().shipGridOver(gridShips);
        game.combat().asteroidGridOver(gridAsteroids);
    }

    private static ShipAPI ship(float x, float y, Map<String, Float> dynamicValues) {
        return TestShip.ship().dynamic(dynamicValues).at(x, y).build();
    }

    private static <T> T attachedListener(SkillEffect effect, ShipAPI ship, Class<T> type) {
        effect.applyAfterShipCreation(ship, "mod_id", 0f);
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(ship).addListener(captor.capture());
        return type.cast(captor.getValue());
    }

    private record EscortStats(MutableStat acceleration, MutableStat deceleration, MutableStat maxTurnRate,
                               MutableStat turnAcceleration, MutableStat maxSpeed, StatBonus ballisticRange, StatBonus energyRange) {
    }

    private static EscortStats escortStats(ShipAPI ship) {
        MutableShipStatsAPI stats = ship.getMutableStats();
        EscortStats escort = new EscortStats(mock(MutableStat.class), mock(MutableStat.class), mock(MutableStat.class),
                mock(MutableStat.class), mock(MutableStat.class), mock(StatBonus.class), mock(StatBonus.class));
        when(stats.getAcceleration()).thenReturn(escort.acceleration());
        when(stats.getDeceleration()).thenReturn(escort.deceleration());
        when(stats.getMaxTurnRate()).thenReturn(escort.maxTurnRate());
        when(stats.getTurnAcceleration()).thenReturn(escort.turnAcceleration());
        when(stats.getMaxSpeed()).thenReturn(escort.maxSpeed());
        when(stats.getBallisticWeaponRangeBonus()).thenReturn(escort.ballisticRange());
        when(stats.getEnergyWeaponRangeBonus()).thenReturn(escort.energyRange());
        return escort;
    }

    private void deploy(ShipAPI... deployed) {
        ships.addAll(List.of(deployed));
        gridShips.addAll(List.of(deployed));
    }

    private ShipAPI escortAt(float x, HullSize size) {
        ShipAPI escort = ship(x, 0f, Map.of(MANEUVER_BONUS_KEY, 20f, SPEED_BONUS_KEY, 10f, WEAPON_RANGE_BONUS_KEY, 15f));
        when(escort.getHullSize()).thenReturn(size);
        when(escort.getShieldCenterEvenIfNoShield()).thenReturn(new Vector2f(x, 0f));
        when(escort.getShieldRadiusEvenIfNoShield()).thenReturn(100f);
        return escort;
    }

    private ShipAPI friendlyAt(float x, HullSize size) {
        ShipAPI friendly = ship(x, 0f, Map.of());
        when(friendly.getHullSize()).thenReturn(size);
        when(friendly.getShieldCenterEvenIfNoShield()).thenReturn(new Vector2f(x, 0f));
        when(friendly.getShieldRadiusEvenIfNoShield()).thenReturn(100f);
        return friendly;
    }

    @Test
    void anEscortCloseToALargerFriendlyShipGetsItsFullBonuses() {
        ShipAPI escort = escortAt(0f, HullSize.FRIGATE);
        EscortStats stats = escortStats(escort);
        deploy(escort, friendlyAt(500f, HullSize.CRUISER));
        AdvanceableListener listener = attachedListener(AuraSkillEffect.ESCORT_MANEUVER_BONUS_PERCENT, escort, AdvanceableListener.class);

        listener.advance(2f);

        verify(stats.acceleration()).modifyPercent(ESCORT_BONUS_MOD_ID, 20f);
        verify(stats.deceleration()).modifyPercent(ESCORT_BONUS_MOD_ID, 20f);
        verify(stats.maxTurnRate()).modifyPercent(ESCORT_BONUS_MOD_ID, 20f);
        verify(stats.turnAcceleration()).modifyPercent(ESCORT_BONUS_MOD_ID, 40f);
        verify(stats.maxSpeed()).modifyPercent(ESCORT_BONUS_MOD_ID, 10f);
        verify(stats.ballisticRange()).modifyPercent(ESCORT_BONUS_MOD_ID, 15f);
        verify(stats.energyRange()).modifyPercent(ESCORT_BONUS_MOD_ID, 15f);
    }

    @Test
    void theBonusesFadeOutOverTheFadeDistancePastTheEscortRange() {
        ShipAPI escort = escortAt(0f, HullSize.FRIGATE);
        when(escort.getShieldRadiusEvenIfNoShield()).thenReturn(0f);
        EscortStats stats = escortStats(escort);
        ShipAPI cruiser = friendlyAt(EscortListener.ESCORT_RANGE + EscortListener.PROXIMITY_FADE_DISTANCE / 2f, HullSize.CRUISER);
        when(cruiser.getShieldRadiusEvenIfNoShield()).thenReturn(0f);
        deploy(escort, cruiser);
        AdvanceableListener listener = attachedListener(AuraSkillEffect.ESCORT_MANEUVER_BONUS_PERCENT, escort, AdvanceableListener.class);

        listener.advance(2f);

        verify(stats.acceleration()).modifyPercent(ESCORT_BONUS_MOD_ID, 10f);
        verify(stats.maxSpeed()).modifyPercent(ESCORT_BONUS_MOD_ID, 5f);
    }

    @Test
    void aDestroyerEscortingACapitalGetsDoubleBonuses() {
        ShipAPI escort = escortAt(0f, HullSize.DESTROYER);
        when(escort.isDestroyer()).thenReturn(true);
        EscortStats stats = escortStats(escort);
        ShipAPI capital = friendlyAt(500f, HullSize.CAPITAL_SHIP);
        when(capital.isCapital()).thenReturn(true);
        deploy(escort, capital);
        AdvanceableListener listener = attachedListener(AuraSkillEffect.ESCORT_MANEUVER_BONUS_PERCENT, escort, AdvanceableListener.class);

        listener.advance(2f);

        verify(stats.acceleration()).modifyPercent(ESCORT_BONUS_MOD_ID, 40f);
    }

    @Test
    void anEscortTakesTheLargerShipThatGivesTheBiggestBonusRatherThanTheNearestOne() {
        ShipAPI escort = escortAt(0f, HullSize.DESTROYER);
        when(escort.isDestroyer()).thenReturn(true);
        EscortStats stats = escortStats(escort);
        ShipAPI capital = friendlyAt(1100f, HullSize.CAPITAL_SHIP);
        when(capital.isCapital()).thenReturn(true);
        deploy(escort, friendlyAt(1000f, HullSize.CRUISER), capital);
        AdvanceableListener listener = attachedListener(AuraSkillEffect.ESCORT_MANEUVER_BONUS_PERCENT, escort, AdvanceableListener.class);

        listener.advance(2f);

        verify(stats.acceleration()).modifyPercent(ESCORT_BONUS_MOD_ID, 20f);
    }

    @Test
    void withoutALargerFriendlyShipTheBonusesAreRemoved() {
        ShipAPI escort = escortAt(0f, HullSize.CRUISER);
        EscortStats stats = escortStats(escort);
        ShipAPI enemyCapital = friendlyAt(300f, HullSize.CAPITAL_SHIP);
        when(enemyCapital.getOwner()).thenReturn(1);
        deploy(escort, friendlyAt(300f, HullSize.FRIGATE), enemyCapital);
        AdvanceableListener listener = attachedListener(AuraSkillEffect.ESCORT_MANEUVER_BONUS_PERCENT, escort, AdvanceableListener.class);

        listener.advance(2f);

        verify(stats.acceleration()).unmodify(ESCORT_BONUS_MOD_ID);
        verify(stats.maxSpeed()).unmodify(ESCORT_BONUS_MOD_ID);
        verify(stats.ballisticRange()).unmodify(ESCORT_BONUS_MOD_ID);
        verify(stats.acceleration(), never()).modifyPercent(anyString(), anyFloat());
    }

    @Test
    void theEscortOnlyReevaluatesAboutOnceASecond() {
        ShipAPI escort = escortAt(0f, HullSize.FRIGATE);
        EscortStats stats = escortStats(escort);
        deploy(escort, friendlyAt(500f, HullSize.CRUISER));
        AdvanceableListener listener = attachedListener(AuraSkillEffect.ESCORT_MANEUVER_BONUS_PERCENT, escort, AdvanceableListener.class);

        listener.advance(0.5f);

        verify(stats.acceleration(), never()).modifyPercent(anyString(), anyFloat());
        verify(stats.acceleration(), never()).unmodify(anyString());
    }

    private static List<Float> recordedRangePercents(EscortStats stats) {
        List<Float> percents = new ArrayList<>();
        doAnswer(call -> percents.add(call.getArgument(1))).when(stats.energyRange()).modifyPercent(eq(ESCORT_BONUS_MOD_ID), anyFloat());
        return percents;
    }

    private static void advanceFrames(AdvanceableListener listener, int frames) {
        for (int frame = 0; frame < frames; frame++) {
            listener.advance(0.1f);
        }
    }

    private static void assertPercents(List<Float> expected, List<Float> actual) {
        assertEquals(expected.size(), actual.size(), "percents " + actual);
        for (int i = 0; i < expected.size(); i++) {
            assertEquals(expected.get(i), actual.get(i), 0.01f, "percents " + actual);
        }
    }

    @Test
    void theRangeBonusGrowsOverHalfASecondSoBeamsLengthenSmoothly() {
        ShipAPI escort = escortAt(0f, HullSize.FRIGATE);
        EscortStats stats = escortStats(escort);
        List<Float> percents = recordedRangePercents(stats);
        deploy(escort, friendlyAt(500f, HullSize.CRUISER));
        AdvanceableListener listener = attachedListener(AuraSkillEffect.ESCORT_MANEUVER_BONUS_PERCENT, escort, AdvanceableListener.class);

        advanceFrames(listener, 17);

        assertPercents(List.of(3f, 6f, 9f, 12f, 15f), percents);
    }

    @Test
    void theRangeBonusShrinksOverHalfASecondBeforeItIsRemoved() {
        ShipAPI escort = escortAt(0f, HullSize.FRIGATE);
        EscortStats stats = escortStats(escort);
        List<Float> percents = recordedRangePercents(stats);
        deploy(escort, friendlyAt(500f, HullSize.CRUISER));
        AdvanceableListener listener = attachedListener(AuraSkillEffect.ESCORT_MANEUVER_BONUS_PERCENT, escort, AdvanceableListener.class);
        advanceFrames(listener, 17);
        percents.clear();
        gridShips.clear();
        gridShips.add(escort);

        advanceFrames(listener, 9);

        assertPercents(List.of(12f, 9f, 6f, 3f), percents);
        verify(stats.energyRange(), times(1)).unmodify(ESCORT_BONUS_MOD_ID);
    }

    private static ShipAPI damageTakenEscortAt(float x, HullSize size) {
        ShipAPI escort = ship(x, 0f, Map.of(EscortListener.DAMAGE_TAKEN_KEY, -10f));
        when(escort.getHullSize()).thenReturn(size);
        when(escort.isDestroyer()).thenReturn(size == HullSize.DESTROYER);
        when(escort.getShieldCenterEvenIfNoShield()).thenReturn(new Vector2f(x, 0f));
        when(escort.getShieldRadiusEvenIfNoShield()).thenReturn(0f);
        return escort;
    }

    private ShipAPI capitalAt(float x) {
        ShipAPI capital = friendlyAt(x, HullSize.CAPITAL_SHIP);
        when(capital.isCapital()).thenReturn(true);
        when(capital.getShieldRadiusEvenIfNoShield()).thenReturn(0f);
        return capital;
    }

    private static float escortDamageTakenMultAfterRetarget(ShipAPI escort) {
        AdvanceableListener listener = attachedListener(AuraSkillEffect.ESCORT_SHIELD_AND_ARMOR_DAMAGE_TAKEN_MULT, escort, AdvanceableListener.class);
        listener.advance(2f);
        return escort.getMutableStats().getShieldDamageTakenMult().getModifiedValue();
    }

    @Test
    void anyEscortHullSizeTakesLessDamageOnItsShieldsAndArmorAsALessMultiplier() {
        ShipAPI escort = damageTakenEscortAt(0f, HullSize.FRIGATE);
        when(escort.getShieldRadiusEvenIfNoShield()).thenReturn(100f);
        MutableShipStatsAPI stats = escort.getMutableStats();
        MutableStat shieldDamageTaken = stats.getShieldDamageTakenMult();
        MutableStat armorDamageTaken = stats.getArmorDamageTakenMult();
        armorDamageTaken.modifyMult("other", 0.9f);
        deploy(escort, friendlyAt(500f, HullSize.CRUISER));
        AdvanceableListener listener = attachedListener(AuraSkillEffect.ESCORT_SHIELD_AND_ARMOR_DAMAGE_TAKEN_MULT, escort, AdvanceableListener.class);

        listener.advance(2f);

        assertEquals(0.9f, shieldDamageTaken.getModifiedValue(), 1e-4f);
        assertEquals(0.81f, armorDamageTaken.getModifiedValue(), 1e-4f);
        assertTrue(shieldDamageTaken.getPercentMods().isEmpty());
        assertTrue(armorDamageTaken.getPercentMods().isEmpty());
    }

    @Test
    void aDestroyerEscortingACapitalInFullRangeTakesTwentyPercentLessDamage() {
        ShipAPI escort = damageTakenEscortAt(0f, HullSize.DESTROYER);
        deploy(escort, capitalAt(EscortListener.ESCORT_RANGE / 2f));

        assertEquals(0.8f, escortDamageTakenMultAfterRetarget(escort), 1e-4f);
        assertEquals(0.8f, escort.getMutableStats().getArmorDamageTakenMult().getModifiedValue(), 1e-4f);
    }

    @Test
    void aDestroyerHalfwayThroughTheFadeFromACapitalTakesTenPercentLessDamage() {
        ShipAPI escort = damageTakenEscortAt(0f, HullSize.DESTROYER);
        deploy(escort, capitalAt(EscortListener.ESCORT_RANGE + EscortListener.PROXIMITY_FADE_DISTANCE / 2f));

        assertEquals(0.9f, escortDamageTakenMultAfterRetarget(escort), 1e-4f);
    }
}
