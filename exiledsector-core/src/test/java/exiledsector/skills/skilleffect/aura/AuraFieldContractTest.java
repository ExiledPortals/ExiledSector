package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuraFieldContractTest {

    private static final float EPSILON = 1e-4f;
    private static final String SOURCE_DMOD = "dmod_0";
    private static final SharedStat SHARED_STAT = SharedStat.BALLISTIC_WEAPON_DAMAGE;

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() {
        game.dMods(SOURCE_DMOD);
    }

    private record Field(String name, String magnitudeKey, float baseRange, boolean coversAllies, boolean coversSource, boolean coversStrikecraft,
                         Function<ShipAPI, AuraSourceListener> listener, BiFunction<List<AuraSourceListener>, List<ShipAPI>, Map<ShipAPI, Float>> perShip) {
        @Override
        public String toString() {
            return name;
        }

        int coveredSide() {
            return coversAllies ? 0 : 1;
        }

        int otherSide() {
            return 1 - coveredSide();
        }
    }

    @SuppressWarnings("unchecked")
    private static <L extends AuraSourceListener> List<L> as(List<AuraSourceListener> sources) {
        return (List<L>) (List<?>) sources;
    }

    private static AuraField.ShipsNear among(List<ShipAPI> ships) {
        return (source, radius, filter) -> ships.stream().filter(filter).toList();
    }

    private static final Field DMOD_ARMOR = new Field("d-mod armor", DModAuraListener.ARMOR_PERCENT_PER_DMOD_KEY, DModAuraField.RANGE,
            true, false, false, DModAuraListener::new, (sources, ships) -> DModAuraField.strongestArmorReductionPerAlly(as(sources), among(ships)));
    private static final Field DMOD_TOP_SPEED = new Field("d-mod top speed", DModAuraListener.TOP_SPEED_PERCENT_PER_DMOD_KEY, DModAuraField.RANGE,
            true, false, false, DModAuraListener::new, (sources, ships) -> DModAuraField.strongestTopSpeedBonusPerAlly(as(sources), among(ships)));
    private static final Field RATE_OF_FIRE = new Field("rate of fire", RateOfFireAuraListener.RATE_OF_FIRE_PERCENT_KEY, RateOfFireAuraField.RANGE,
            false, false, true, RateOfFireAuraListener::new, (sources, ships) -> RateOfFireAuraField.strongestPerTarget(as(sources), among(ships)));
    private static final Field MALFUNCTION = new Field("malfunction", MalfunctionAuraListener.MALFUNCTION_PERCENT_KEY, MalfunctionAuraField.RANGE,
            false, false, true, MalfunctionAuraListener::new, (sources, ships) -> MalfunctionAuraField.strongestPerTarget(as(sources), among(ships)));
    private static final Field DISABLED_ENEMY_DAMAGE = new Field("disabled enemy damage", DisabledEnemyDamageListener.DAMAGE_TAKEN_PERCENT_KEY,
            DisabledEnemyDamageField.RANGE, false, false, false, DisabledEnemyDamageListener::new,
            (sources, ships) -> DisabledEnemyDamageField.strongestPerTarget(as(sources), among(ships)));
    private static final Field SHARED_STAT_FIELD = new Field("shared stat", SHARED_STAT.magnitudeKey(), SharedStatAuraListener.RANGE,
            true, true, true, SharedStatAuraListener::new,
            (sources, ships) -> SharedStatAuraField.strongestPerCoveredShip(as(sources), among(ships), SHARED_STAT));
    private static final Field HARMONIC_TUNING = new Field("harmonic tuning", HarmonicTuningListener.UPKEEP_PERCENT_KEY, AuraSourceListener.WHOLE_BATTLE,
            true, true, true, HarmonicTuningListener::new,
            (sources, ships) -> HarmonicTuningField.strongestPerTarget(as(sources), withSierra(ships)));
    private static final Field TERRIFYING_PRESENCE = new Field("terrifying presence", TerrifyingPresenceListener.ACCURACY_PENALTY_PERCENT_KEY,
            TerrifyingPresenceField.RANGE, false, false, false, TerrifyingPresenceListener::new,
            (sources, ships) -> TerrifyingPresenceField.penaltyPerTarget(as(sources), among(ships)));
    private static final Field GRAVITY_DRAG = new Field("gravity drag", GravityDragListener.TIMEFLOW_PERCENT_KEY, GravityDragField.RANGE,
            false, false, false, GravityDragListener::new, (sources, ships) -> GravityDragField.reductionsFrom(as(sources), among(ships)));

    static Stream<Field> strongestSourceFields() {
        return Stream.of(DMOD_ARMOR, DMOD_TOP_SPEED, RATE_OF_FIRE, MALFUNCTION, DISABLED_ENEMY_DAMAGE, SHARED_STAT_FIELD);
    }

    static Stream<Field> strikecraftFields() {
        return Stream.of(DMOD_ARMOR, DMOD_TOP_SPEED, RATE_OF_FIRE, MALFUNCTION, SHARED_STAT_FIELD, HARMONIC_TUNING);
    }

    static Stream<Field> everyField() {
        return Stream.concat(strongestSourceFields(), Stream.of(HARMONIC_TUNING, TERRIFYING_PRESENCE, GRAVITY_DRAG));
    }

    private static List<ShipAPI> withSierra(List<ShipAPI> ships) {
        ShipAPI sierra = TestShip.ship().owner(0).build();
        PersonAPI captain = mock(PersonAPI.class);
        when(captain.getId()).thenReturn(SecretsOfTheFrontierCompat.SIERRA_PERSON_ID);
        when(sierra.getCaptain()).thenReturn(captain);
        List<ShipAPI> withSierra = new ArrayList<>(ships);
        withSierra.add(sierra);
        return withSierra;
    }

    private static ShipAPI sourceShip(Map<String, Float> magnitudes) {
        return TestShip.ship().owner(0).dynamic(magnitudes).variant(TestVariant.variant().mods(SOURCE_DMOD).build()).build();
    }

    private static ShipAPI target(int owner, float distance) {
        ShipAPI target = TestShip.ship().owner(owner).at(distance, 0f).collisionRadius(0f).build();
        WeaponAPI disabledWeapon = mock(WeaponAPI.class);
        when(disabledWeapon.isDisabled()).thenReturn(true);
        when(target.getAllWeapons()).thenReturn(List.of(disabledWeapon));
        return target;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("strongestSourceFields")
    void onlyTheStrongestSourceAppliesToEachShipInRange(Field field) {
        ShipAPI strongShip = sourceShip(Map.of(field.magnitudeKey(), 10f));
        ShipAPI weakShip = sourceShip(Map.of(field.magnitudeKey(), 6f));
        ShipAPI inRange = target(field.coveredSide(), field.baseRange());
        ShipAPI outOfRange = target(field.coveredSide(), field.baseRange() + 1f);
        ShipAPI otherSide = target(field.otherSide(), 0f);
        ShipAPI stationModule = target(field.coveredSide(), 0f);
        when(stationModule.isStationModule()).thenReturn(true);
        List<ShipAPI> ships = new ArrayList<>(List.of(inRange, outOfRange, otherSide));
        if (field.coversAllies()) {
            ships.addAll(List.of(strongShip, weakShip, stationModule));
        }

        Map<ShipAPI, Float> strongest = field.perShip().apply(List.of(field.listener().apply(weakShip), field.listener().apply(strongShip)), ships);

        assertEquals(10f, strongest.get(inRange), EPSILON);
        assertFalse(strongest.containsKey(outOfRange));
        assertFalse(strongest.containsKey(otherSide));
        if (field.coversAllies()) {
            assertEquals(10f, strongest.get(weakShip), EPSILON);
            assertEquals(field.coversSource() ? 10f : 6f, strongest.get(strongShip), EPSILON);
            assertFalse(strongest.containsKey(stationModule));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("strongestSourceFields")
    void auraEffectAndFlatAndIncreasedAreaOfEffectScaleStrengthAndReach(Field field) {
        ShipAPI scaledShip = sourceShip(Map.of(field.magnitudeKey(), 10f, AuraSourceListener.AURA_EFFECT_PERCENT_KEY, 50f,
                AuraSourceListener.AURA_AREA_OF_EFFECT_FLAT_KEY, 200f, AuraSourceListener.AURA_AREA_OF_EFFECT_PERCENT_KEY, 50f));
        float scaledRange = (field.baseRange() + 200f) * 1.5f;
        ShipAPI reached = target(field.coveredSide(), scaledRange);
        ShipAPI unreached = target(field.coveredSide(), scaledRange + 1f);

        Map<ShipAPI, Float> strongest = field.perShip().apply(List.of(field.listener().apply(scaledShip)), List.of(reached, unreached));

        assertEquals(15f, strongest.get(reached), EPSILON);
        assertFalse(strongest.containsKey(unreached));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("strikecraftFields")
    void strikecraftOfTheCoveredSideAreCoveredOnlyWhereTheAuraReachesThem(Field field) {
        ShipAPI source = sourceShip(Map.of(field.magnitudeKey(), 10f));
        ShipAPI fighter = target(field.coveredSide(), 0f);
        when(fighter.isFighter()).thenReturn(true);
        ShipAPI drone = target(field.coveredSide(), 0f);
        when(drone.isDrone()).thenReturn(true);
        ShipAPI otherSideFighter = target(field.otherSide(), 0f);
        when(otherSideFighter.isFighter()).thenReturn(true);

        Map<ShipAPI, Float> covered = field.perShip().apply(List.of(field.listener().apply(source)), List.of(fighter, drone, otherSideFighter));

        if (field.coversStrikecraft()) {
            assertEquals(10f, covered.get(fighter), EPSILON);
            assertEquals(10f, covered.get(drone), EPSILON);
        } else {
            assertFalse(covered.containsKey(fighter));
            assertFalse(covered.containsKey(drone));
        }
        assertFalse(covered.containsKey(otherSideFighter));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("everyField")
    void aRetreatingSourceCoversNoOne(Field field) {
        ShipAPI retreating = sourceShip(Map.of(field.magnitudeKey(), 10f));
        when(retreating.isRetreating()).thenReturn(true);

        Map<ShipAPI, Float> covered = field.perShip().apply(List.of(field.listener().apply(retreating)), List.of(target(field.coveredSide(), 0f)));

        assertTrue(covered.isEmpty());
    }

    private static Function<MutableShipStatsAPI, Float> stat(Function<MutableShipStatsAPI, MutableStat> getter) {
        return stats -> getter.apply(stats).getModifiedValue();
    }

    private static Function<MutableShipStatsAPI, Float> bonus(Function<MutableShipStatsAPI, StatBonus> getter) {
        return stats -> getter.apply(stats).computeEffective(1f);
    }

    private static Arguments shared(SharedStat sharedStat, float percent, float expected, List<Function<MutableShipStatsAPI, Float>> readers) {
        return Arguments.of(sharedStat.name(), (BiConsumer<ShipAPI, Float>) sharedStat::apply, (Consumer<ShipAPI>) sharedStat::remove, percent,
                expected, readers);
    }

    static Stream<Arguments> appliedStats() {
        return Stream.of(
                shared(SharedStat.FLUX_CAPACITY, 10f, 1.1f, List.of(stat(MutableShipStatsAPI::getFluxCapacity))),
                shared(SharedStat.ARMOR_DAMAGE_TAKEN, 10f, 0.9f, List.of(stat(MutableShipStatsAPI::getArmorDamageTakenMult))),
                shared(SharedStat.HULL_DAMAGE_TAKEN, 20f, 0.8f, List.of(stat(MutableShipStatsAPI::getHullDamageTakenMult))),
                shared(SharedStat.PHASE_CLOAK_ACTIVATION_COST, 20f, 0.8f, List.of(bonus(MutableShipStatsAPI::getPhaseCloakActivationCostBonus))),
                shared(SharedStat.PHASE_CLOAK_UPKEEP_COST, 20f, 0.8f, List.of(bonus(MutableShipStatsAPI::getPhaseCloakUpkeepCostBonus))),
                shared(SharedStat.TOP_SPEED, 10f, 1.1f, List.of(stat(MutableShipStatsAPI::getMaxSpeed))),
                shared(SharedStat.MANEUVERABILITY, 10f, 1.1f, List.of(stat(MutableShipStatsAPI::getAcceleration),
                        stat(MutableShipStatsAPI::getDeceleration), stat(MutableShipStatsAPI::getMaxTurnRate))),
                shared(SharedStat.ENERGY_DAMAGE_TAKEN, 5f, 0.95f, List.of(stat(MutableShipStatsAPI::getEnergyDamageTakenMult),
                        stat(MutableShipStatsAPI::getEnergyShieldDamageTakenMult))),
                Arguments.of("rate of fire field", (BiConsumer<ShipAPI, Float>) RateOfFireAuraField::apply, (Consumer<ShipAPI>) RateOfFireAuraField::remove,
                        10f, 0.9f, List.of(stat(MutableShipStatsAPI::getBallisticRoFMult), stat(MutableShipStatsAPI::getEnergyRoFMult),
                                stat(MutableShipStatsAPI::getMissileRoFMult))),
                Arguments.of("harmonic tuning field", (BiConsumer<ShipAPI, Float>) HarmonicTuningField::apply,
                        (Consumer<ShipAPI>) HarmonicTuningField::remove, 15f, 0.85f,
                        List.of(stat(MutableShipStatsAPI::getShieldUpkeepMult), bonus(MutableShipStatsAPI::getPhaseCloakUpkeepCostBonus))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("appliedStats")
    void anAppliedAuraValueChangesItsStatsAndClearsAgain(String name, BiConsumer<ShipAPI, Float> apply, Consumer<ShipAPI> remove, float input,
                                                         float expected, List<Function<MutableShipStatsAPI, Float>> readers) {
        ShipAPI covered = TestShip.ship().stat(MutableShipStatsAPI::getFluxCapacity, 1f).stat(MutableShipStatsAPI::getMaxSpeed, 1f)
                .stat(MutableShipStatsAPI::getAcceleration, 1f).stat(MutableShipStatsAPI::getDeceleration, 1f)
                .stat(MutableShipStatsAPI::getMaxTurnRate, 1f).build();
        MutableShipStatsAPI stats = covered.getMutableStats();

        apply.accept(covered, input);
        List<Float> applied = readers.stream().map(reader -> reader.apply(stats)).toList();
        remove.accept(covered);
        List<Float> restored = readers.stream().map(reader -> reader.apply(stats)).toList();

        applied.forEach(value -> assertEquals(expected, value, EPSILON));
        restored.forEach(value -> assertEquals(1f, value, EPSILON));
    }
}
