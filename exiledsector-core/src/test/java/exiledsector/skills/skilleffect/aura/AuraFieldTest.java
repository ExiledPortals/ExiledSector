package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuraFieldTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();
    private CombatEngineAPI engine;

    private static final class RecordingSource implements AuraField.Source {
        private final ShipAPI ship;

        private RecordingSource(ShipAPI ship) {
            this.ship = ship;
        }

        @Override
        public ShipAPI source() {
            return ship;
        }
    }

    private static final class RecordingField extends AuraField<RecordingSource> {
        private final List<Float> updates = new ArrayList<>();
        private int frames;

        private RecordingField(boolean updatesOnFirstFrame) {
            super(updatesOnFirstFrame);
        }

        @Override
        void everyFrame(CombatEngineAPI engine) {
            frames++;
        }

        @Override
        void update(float elapsedSeconds) {
            updates.add(elapsedSeconds);
        }
    }

    @BeforeEach
    void setUp() {
        engine = game.engine();
    }

    private static ShipAPI liveShip() {
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.isAlive()).thenReturn(true);
        return ship;
    }

    @Test
    void aFieldThatUpdatesOnTheFirstFrameRunsAtOnceAndThenEveryQuarterSecond() {
        RecordingField field = new RecordingField(true);

        field.advance(0.1f, List.of());
        field.advance(0.1f, List.of());
        field.advance(0.2f, List.of());

        assertEquals(List.of(0.35f, 0.3f), roundedUpdates(field));
        assertEquals(3, field.frames);
    }

    @Test
    void aRepairStyleFieldWaitsAQuarterSecondAndPassesTheSecondsSinceItsLastUpdate() {
        RecordingField field = new RecordingField(false);

        field.advance(0.2f, List.of());
        field.advance(0.1f, List.of());

        assertEquals(List.of(0.3f), roundedUpdates(field));
    }

    @Test
    void aPausedBattleSkipsEveryFrameWorkAndTheTimer() {
        RecordingField field = new RecordingField(true);
        when(engine.isPaused()).thenReturn(true);

        field.advance(1f, List.of());

        assertEquals(0, field.frames);
        assertEquals(List.of(), field.updates);
    }

    @Test
    void sourcesThatDiedOrLeftTheBattleArePrunedBeforeTheUpdate() {
        RecordingField field = new RecordingField(true);
        ShipAPI alive = liveShip();
        ShipAPI dead = mock(ShipAPI.class);
        ShipAPI gone = liveShip();
        when(engine.isEntityInPlay(alive)).thenReturn(true);
        when(engine.isEntityInPlay(dead)).thenReturn(true);
        RecordingSource kept = new RecordingSource(alive);
        field.sources.addAll(List.of(kept, new RecordingSource(dead), new RecordingSource(gone)));

        field.advance(0.25f, List.of());

        assertEquals(List.of(kept), field.sources);
    }

    @Test
    void appliedValuesRemoveLeaversAndReapplyOnlyWhatTheirChangeRuleAllows() {
        ShipAPI first = mock(ShipAPI.class);
        ShipAPI second = mock(ShipAPI.class);
        Map<ShipAPI, List<Float>> applied = new HashMap<>();
        List<ShipAPI> removed = new ArrayList<>();
        AppliedAuraValues exact = new AppliedAuraValues(Aura.DISCIPLINE, AppliedAuraValues.Change.EXACT);
        AppliedAuraValues loose = new AppliedAuraValues(Aura.DISCIPLINE, AppliedAuraValues.Change.beyond(0.01f));
        AppliedAuraValues always = new AppliedAuraValues(Aura.DISCIPLINE, (appliedValue, wantedValue) -> true);
        AppliedAuraValues.Apply recordApplied = (target, value) -> applied.computeIfAbsent(target, ignored -> new ArrayList<>()).add(value);
        for (AppliedAuraValues values : List.of(exact, loose, always)) {
            values.update(Map.of(first, 1f, second, 2f), removed::add, recordApplied);
            values.update(Map.of(first, 1.005f), removed::add, recordApplied);
        }

        assertEquals(List.of(second, second, second), removed);
        assertEquals(List.of(1f, 1.005f, 1f, 1f, 1.005f), applied.get(first));
    }

    @Test
    void eachAuraCoveringAShipCountsOnceHoweverManyOfItsStatsReachIt() {
        ShipAPI covered = TestShip.ship("covered").build();
        AppliedAuraValues dModArmor = new AppliedAuraValues(Aura.DMOD, AppliedAuraValues.Change.EXACT);
        AppliedAuraValues dModSpeed = new AppliedAuraValues(Aura.DMOD, AppliedAuraValues.Change.EXACT);
        AppliedAuraValues discipline = new AppliedAuraValues(Aura.DISCIPLINE, AppliedAuraValues.Change.EXACT);
        AppliedAuraValues.Apply ignoreApply = (target, value) -> {
        };

        dModArmor.update(Map.of(covered, 5f), target -> {
        }, ignoreApply);
        dModSpeed.update(Map.of(covered, 3f), target -> {
        }, ignoreApply);
        discipline.update(Map.of(covered, 10f), target -> {
        }, ignoreApply);
        assertEquals(2, AuraCoverage.friendlyAuraCount(covered));

        dModArmor.update(Map.of(), target -> {
        }, ignoreApply);
        assertEquals(2, AuraCoverage.friendlyAuraCount(covered));
        dModSpeed.update(Map.of(), target -> {
        }, ignoreApply);
        assertEquals(1, AuraCoverage.friendlyAuraCount(covered));
    }

    @Test
    void enemyDebuffAurasNeverCountAsFriendlyAurasCoveringAShip() {
        ShipAPI covered = TestShip.ship("covered").build();

        for (Aura enemyDebuff : List.of(Aura.TERRIFYING_PRESENCE, Aura.RATE_OF_FIRE, Aura.DISABLED_ENEMY_DAMAGE, Aura.MALFUNCTION, Aura.GRAVITY_DRAG)) {
            new AppliedAuraValues(enemyDebuff, AppliedAuraValues.Change.EXACT).coverOnly(Map.of(covered, 5f));
        }
        new AppliedAuraValues(Aura.DISCIPLINE, AppliedAuraValues.Change.EXACT).coverOnly(Map.of(covered, 10f));

        assertEquals(1, AuraCoverage.friendlyAuraCount(covered));
    }

    @Test
    void anActiveRepairCoordinatorCoversEveryAllyInItsRange() {
        ShipAPI coordinatorShip = TestShip.ship("coordinator").flux(0f, 1000f)
                .dynamic(RepairCoordinatorListener.ARMOR_REPAIR_PERCENT_KEY, 2f).build();
        ShipAPI ally = TestShip.ship("ally").at(RepairCoordinatorField.RANGE / 2f, 0f).build();
        ShipAPI enemy = TestShip.ship("enemy").enemy().at(RepairCoordinatorField.RANGE / 2f, 0f).build();
        ShipAPI distantAlly = TestShip.ship("distantAlly").at(RepairCoordinatorField.RANGE * 2f, 0f).build();
        game.combat().add(coordinatorShip, ally, enemy, distantAlly).shipGrid();
        RepairCoordinatorField field = new RepairCoordinatorField();
        field.sources.add(new RepairCoordinatorListener(coordinatorShip));

        field.update(AuraField.UPDATE_INTERVAL_SECONDS);

        assertEquals(1, AuraCoverage.friendlyAuraCount(ally));
        assertEquals(0, AuraCoverage.friendlyAuraCount(enemy));
        assertEquals(0, AuraCoverage.friendlyAuraCount(distantAlly));
        assertEquals(0, AuraCoverage.friendlyAuraCount(coordinatorShip));
    }

    @Test
    void everySharedStatBelongsToAnAura() {
        for (SharedStat stat : SharedStat.values()) {
            assertTrue(Aura.withMagnitudeKey(stat.magnitudeKey()).magnitudeKeys().contains(stat.magnitudeKey()), stat.name());
        }
    }

    private static List<Float> roundedUpdates(RecordingField field) {
        return field.updates.stream().map(seconds -> Math.round(seconds * 100f) / 100f).toList();
    }
}
