package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import exiledsector.skills.skilleffect.weapon.HelixBeams;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.plugins.MagicFakeBeamPlugin;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class SplitBeamDronesTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private static ShipAPI shieldedShipAtOrigin(float shieldRadius) {
        ShipAPI ship = mock(ShipAPI.class);
        ShieldAPI shield = mock(ShieldAPI.class);
        when(ship.getShieldCenterEvenIfNoShield()).thenReturn(new Vector2f(0f, 0f));
        when(ship.getShield()).thenReturn(shield);
        when(shield.isOn()).thenReturn(true);
        when(shield.getRadius()).thenReturn(shieldRadius);
        return ship;
    }

    private static ShipAPI liveFiringShip(float timeMult) {
        ShipAPI firingShip = mock(ShipAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(firingShip.isAlive()).thenReturn(true);
        when(firingShip.getMutableStats().getTimeMult().getModifiedValue()).thenReturn(timeMult);
        return firingShip;
    }

    private static ShipAPI liveTarget(Vector2f location) {
        ShipAPI target = mock(ShipAPI.class);
        when(target.isAlive()).thenReturn(true);
        when(target.getLocation()).thenReturn(location);
        return target;
    }

    private static ShipAPI droneWith(WeaponAPI droneWeapon) {
        ShipAPI drone = mock(ShipAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(drone.getLocation()).thenReturn(new Vector2f());
        when(drone.getAllWeapons()).thenReturn(List.of(droneWeapon));
        return drone;
    }

    private static AdvanceableListener selfTickingListenerOn(ShipAPI drone) {
        ArgumentCaptor<Object> added = ArgumentCaptor.forClass(Object.class);
        verify(drone, Mockito.atLeastOnce()).addListener(added.capture());
        return added.getAllValues().stream().filter(AdvanceableListener.class::isInstance)
                .map(AdvanceableListener.class::cast).findFirst().orElseThrow();
    }

    @Test
    void drawsTheVisibleBeamFromThePrimaryImpactPointWhileTheDroneFiresFromBeyondThePrimary() {
        CombatEngineAPI engine = game.engine();
        ShipAPI firingShip = liveFiringShip(1f);
        ShipAPI primary = shieldedShipAtOrigin(100f);
        ShipAPI splitTarget = liveTarget(new Vector2f(-500f, 0f));
        WeaponAPI droneWeapon = mock(WeaponAPI.class);
        ShipAPI drone = droneWith(droneWeapon);
        BeamAPI droneBeam = mock(BeamAPI.class);
        when(droneWeapon.getBeams()).thenReturn(List.of(droneBeam));
        when(droneBeam.getBrightness()).thenReturn(1f);
        when(droneBeam.getWidth()).thenReturn(12f);
        when(droneBeam.getCoreColor()).thenReturn(java.awt.Color.WHITE);
        when(droneBeam.getFringeColor()).thenReturn(java.awt.Color.CYAN);
        WeaponAPI primaryWeapon = mock(WeaponAPI.class);

        try (MockedStatic<WeaponDroneFactory> factory = Mockito.mockStatic(WeaponDroneFactory.class);
             MockedStatic<MagicFakeBeamPlugin> fakeBeams = Mockito.mockStatic(MagicFakeBeamPlugin.class)) {
            factory.when(() -> WeaponDroneFactory.create(Mockito.eq(firingShip), Mockito.eq(primaryWeapon), any())).thenReturn(drone);
            new LionsGazeDrones(firingShip).refresh(primaryWeapon, primary, splitTarget, new Vector2f(100f, 0f), 0.5f);

            selfTickingListenerOn(drone).advance(0.016f);

            assertEquals(-110f, drone.getLocation().x, 0.01f);
            fakeBeams.verify(() -> MagicFakeBeamPlugin.addBeam(
                    Mockito.eq(0f), Mockito.eq(0f), Mockito.eq(12f), Mockito.eq(new Vector2f(100f, 0f)),
                    Mockito.anyFloat(), Mockito.anyFloat(), any(), any()));
        }
    }

    @Test
    void stopsFiringAndRemovesItselfSoonAfterTheSplitStopsRefreshing() {
        CombatEngineAPI engine = game.engine();
        ShipAPI firingShip = liveFiringShip(1f);
        WeaponAPI droneWeapon = mock(WeaponAPI.class);
        ShipAPI drone = droneWith(droneWeapon);
        WeaponAPI primaryWeapon = mock(WeaponAPI.class);

        try (MockedStatic<WeaponDroneFactory> factory = Mockito.mockStatic(WeaponDroneFactory.class)) {
            factory.when(() -> WeaponDroneFactory.create(Mockito.eq(firingShip), Mockito.eq(primaryWeapon), any())).thenReturn(drone);
            new LionsGazeDrones(firingShip).refresh(primaryWeapon, shieldedShipAtOrigin(100f), liveTarget(new Vector2f(500f, 0f)),
                    new Vector2f(100f, 0f), 0.5f);
            AdvanceableListener split = selfTickingListenerOn(drone);

            split.advance(0.2f);
            verify(droneWeapon).setForceFireOneFrame(true);
            verify(engine, never()).removeEntity(drone);

            split.advance(0.2f);
            verify(engine).removeEntity(drone);
        }
    }

    @Test
    void reflectionDronesFightForTheReflectingShipWithTheStatsOfTheShipThatFiredTheBeam() {
        game.engine();
        ShipAPI reflecting = liveFiringShip(1f);
        ShipAPI beamOwner = liveFiringShip(1f);
        WeaponAPI beamWeapon = mock(WeaponAPI.class);
        when(beamWeapon.getShip()).thenReturn(beamOwner);
        ShipAPI drone = droneWith(mock(WeaponAPI.class));

        try (MockedStatic<WeaponDroneFactory> factory = Mockito.mockStatic(WeaponDroneFactory.class)) {
            factory.when(() -> WeaponDroneFactory.createReflection(Mockito.eq(reflecting), Mockito.eq(beamOwner), Mockito.eq(beamWeapon), any()))
                    .thenReturn(drone);
            LionsGazeDrones.reflections(reflecting).refresh(beamWeapon, shieldedShipAtOrigin(100f), liveTarget(new Vector2f(500f, 0f)),
                    new Vector2f(100f, 0f), 0.3f);
            Mockito.clearInvocations(reflecting, beamOwner);

            selfTickingListenerOn(drone).advance(0.26f);

            factory.verify(() -> WeaponDroneFactory.create(any(), any(), any()), never());
            verify(beamOwner, Mockito.atLeastOnce()).getMutableStats();
            verify(reflecting, never()).getMutableStats();
        }
    }

    private static float shareDealtBy(DamageDealtModifier shareListener) {
        DamageAPI beamHit = mock(DamageAPI.class);
        MutableStat modifier = new MutableStat(1f);
        when(beamHit.getModifier()).thenReturn(modifier);
        shareListener.modifyDamageDealt(mock(BeamAPI.class), mock(CombatEntityAPI.class), beamHit, new Vector2f(), true);
        return modifier.getModifiedValue();
    }

    private static List<DamageDealtModifier> shareListenersCreatedFor(MockedStatic<WeaponDroneFactory> factory, ShipAPI firingShip,
                                                                      WeaponAPI primaryWeapon) {
        ArgumentCaptor<DamageDealtModifier> shareListeners = ArgumentCaptor.forClass(DamageDealtModifier.class);
        factory.verify(() -> WeaponDroneFactory.create(Mockito.eq(firingShip), Mockito.eq(primaryWeapon), shareListeners.capture()),
                Mockito.atLeastOnce());
        return shareListeners.getAllValues();
    }

    @Test
    void aDroneDealsNoDamageOnceTheSplitStopsRefreshing() {
        CombatEngineAPI engine = game.engine();
        ShipAPI firingShip = liveFiringShip(1f);
        WeaponAPI droneWeapon = mock(WeaponAPI.class);
        ShipAPI drone = droneWith(droneWeapon);
        WeaponAPI primaryWeapon = mock(WeaponAPI.class);

        try (MockedStatic<WeaponDroneFactory> factory = Mockito.mockStatic(WeaponDroneFactory.class)) {
            factory.when(() -> WeaponDroneFactory.create(Mockito.eq(firingShip), Mockito.eq(primaryWeapon), any())).thenReturn(drone);
            new LionsGazeDrones(firingShip).refresh(primaryWeapon, shieldedShipAtOrigin(100f), liveTarget(new Vector2f(500f, 0f)),
                    new Vector2f(100f, 0f), 0.5f);
            DamageDealtModifier shareListener = shareListenersCreatedFor(factory, firingShip, primaryWeapon).get(0);
            AdvanceableListener split = selfTickingListenerOn(drone);

            split.advance(0.2f);
            assertEquals(0.5f, shareDealtBy(shareListener), 1e-6f);

            split.advance(0.2f);
            verify(droneWeapon, Mockito.times(1)).setForceFireOneFrame(true);
            assertEquals(0f, shareDealtBy(shareListener), 1e-6f);
        }
    }

    @Test
    void aHitThatNoLongerSplitsToATargetStopsThatDronesDamageAtOnceWhileTheOthersKeepTheirShare() {
        CombatEngineAPI engine = game.engine();
        ShipAPI firingShip = liveFiringShip(1f);
        ShipAPI firstDrone = droneWith(mock(WeaponAPI.class));
        ShipAPI secondDrone = droneWith(mock(WeaponAPI.class));
        WeaponAPI primaryWeapon = mock(WeaponAPI.class);
        ShipAPI keptTarget = liveTarget(new Vector2f(500f, 0f));
        ShipAPI droppedTarget = liveTarget(new Vector2f(-500f, 0f));

        try (MockedStatic<WeaponDroneFactory> factory = Mockito.mockStatic(WeaponDroneFactory.class)) {
            factory.when(() -> WeaponDroneFactory.create(Mockito.eq(firingShip), Mockito.eq(primaryWeapon), any()))
                    .thenReturn(firstDrone, secondDrone);
            LionsGazeDrones drones = new LionsGazeDrones(firingShip);
            drones.refresh(primaryWeapon, shieldedShipAtOrigin(100f), keptTarget, new Vector2f(100f, 0f), 1f / 3f);
            drones.refresh(primaryWeapon, shieldedShipAtOrigin(100f), droppedTarget, new Vector2f(100f, 0f), 1f / 3f);
            List<DamageDealtModifier> shareListeners = shareListenersCreatedFor(factory, firingShip, primaryWeapon);

            drones.claim(beamOf(mock(WeaponAPI.class)), List.of());
            assertEquals(1f / 3f, shareDealtBy(shareListeners.get(1)), 1e-6f);

            drones.claim(beamOf(primaryWeapon), List.of(keptTarget));

            assertEquals(1f / 3f, shareDealtBy(shareListeners.get(0)), 1e-6f);
            assertEquals(0f, shareDealtBy(shareListeners.get(1)), 1e-6f);
        }
    }

    @Test
    void anotherBeamOfTheSameWeaponMissingDoesNotStopADroneAFreshBeamStillSplitsTo() {
        CombatEngineAPI engine = game.engine();
        ShipAPI firingShip = liveFiringShip(1f);
        ShipAPI drone = droneWith(mock(WeaponAPI.class));
        WeaponAPI paladin = mock(WeaponAPI.class);
        ShipAPI splitTarget = liveTarget(new Vector2f(500f, 0f));
        BeamAPI firstRay = beamOf(paladin);
        BeamAPI secondRay = beamOf(paladin);

        try (MockedStatic<WeaponDroneFactory> factory = Mockito.mockStatic(WeaponDroneFactory.class)) {
            factory.when(() -> WeaponDroneFactory.create(Mockito.eq(firingShip), Mockito.eq(paladin), any())).thenReturn(drone);
            LionsGazeDrones drones = new LionsGazeDrones(firingShip);
            drones.claim(firstRay, List.of(splitTarget));
            drones.refresh(paladin, shieldedShipAtOrigin(100f), splitTarget, new Vector2f(100f, 0f), 0.5f);
            DamageDealtModifier shareListener = shareListenersCreatedFor(factory, firingShip, paladin).get(0);

            drones.claim(secondRay, List.of());
            assertEquals(0.5f, shareDealtBy(shareListener), 1e-6f);

            when(engine.getTotalElapsedTime(false)).thenReturn(1f);
            drones.claim(secondRay, List.of());
            assertEquals(0f, shareDealtBy(shareListener), 1e-6f);
        }
    }

    private static BeamAPI beamOf(WeaponAPI weapon) {
        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getWeapon()).thenReturn(weapon);
        return beam;
    }

    private interface SplitScenario {
        void run(LionsGazeDrones drones, CombatEngineAPI engine);
    }

    private void withDrones(ShipAPI firingShip, WeaponAPI primaryWeapon, SplitScenario scenario, ShipAPI... drones) {
        CombatEngineAPI engine = game.engine();
        try (MockedStatic<WeaponDroneFactory> factory = Mockito.mockStatic(WeaponDroneFactory.class)) {
            factory.when(() -> WeaponDroneFactory.create(Mockito.eq(firingShip), Mockito.eq(primaryWeapon), any()))
                    .thenReturn(drones[0], java.util.Arrays.copyOfRange(drones, 1, drones.length));
            scenario.run(new LionsGazeDrones(firingShip), engine);
            factory.verify(() -> WeaponDroneFactory.create(Mockito.eq(firingShip), Mockito.eq(primaryWeapon), any()),
                    Mockito.times(drones.length));
        }
    }

    private static void split(LionsGazeDrones drones, WeaponAPI primaryWeapon, ShipAPI splitTarget) {
        drones.refresh(primaryWeapon, shieldedShipAtOrigin(100f), splitTarget, new Vector2f(100f, 0f), 0.5f);
    }

    @Test
    void aSplitFromAHelixWeaponIsOneDroneThatFiresItsOwnHelix() {
        ShipAPI firingShip = liveFiringShip(1f);
        ShipAPI drone = droneWith(mock(WeaponAPI.class));
        game.combat().add(drone);
        WeaponAPI helixWeapon = mock(WeaponAPI.class);
        ShipAPI splitTarget = liveTarget(new Vector2f(500f, 0f));

        try (MockedStatic<HelixBeams> helix = Mockito.mockStatic(HelixBeams.class)) {
            helix.when(() -> HelixBeams.firesHelix(helixWeapon)).thenReturn(true);
            withDrones(firingShip, helixWeapon, (drones, engine) -> {
                split(drones, helixWeapon, splitTarget);
                split(drones, helixWeapon, splitTarget);
            }, drone);
            helix.verify(() -> HelixBeams.apply(drone));
        }
    }

    @Test
    void aSplitFromAPlainBeamKeepsItsDronePlain() {
        ShipAPI firingShip = liveFiringShip(1f);
        ShipAPI drone = droneWith(mock(WeaponAPI.class));
        WeaponAPI plainWeapon = mock(WeaponAPI.class);

        try (MockedStatic<HelixBeams> helix = Mockito.mockStatic(HelixBeams.class)) {
            withDrones(firingShip, plainWeapon, (drones, engine) -> split(drones, plainWeapon, liveTarget(new Vector2f(500f, 0f))), drone);
            helix.verify(() -> HelixBeams.apply(any()), never());
        }
    }

    @Test
    void aDroneStopsAndRemovesItselfOnceItsFiringShipIsGoneEvenThoughThatShipNoLongerTicks() {
        ShipAPI firingShip = liveFiringShip(1f);
        WeaponAPI droneWeapon = mock(WeaponAPI.class);
        ShipAPI drone = droneWith(droneWeapon);
        WeaponAPI primaryWeapon = mock(WeaponAPI.class);

        withDrones(firingShip, primaryWeapon, (drones, engine) -> {
            split(drones, primaryWeapon, liveTarget(new Vector2f(500f, 0f)));
            when(firingShip.isAlive()).thenReturn(false);

            selfTickingListenerOn(drone).advance(0.016f);

            verify(droneWeapon, never()).setForceFireOneFrame(true);
            verify(engine).removeEntity(drone);
        }, drone);
    }

    @Test
    void aDroneCopiesTheFiringShipsMarkerHullModsOnceOnItsFirstTick() {
        ShipAPI firingShip = liveFiringShip(1f);
        ShipAPI drone = droneWith(mock(WeaponAPI.class));
        WeaponAPI primaryWeapon = mock(WeaponAPI.class);
        CombatEngineAPI engine = game.engine();

        try (MockedStatic<WeaponDroneFactory> factory = Mockito.mockStatic(WeaponDroneFactory.class)) {
            factory.when(() -> WeaponDroneFactory.create(Mockito.eq(firingShip), Mockito.eq(primaryWeapon), any())).thenReturn(drone);
            new LionsGazeDrones(firingShip).refresh(primaryWeapon, shieldedShipAtOrigin(100f), liveTarget(new Vector2f(500f, 0f)),
                    new Vector2f(100f, 0f), 0.5f);
            factory.verify(() -> WeaponDroneFactory.mirrorMarkerHullMods(any(), any()), never());
            AdvanceableListener tick = selfTickingListenerOn(drone);

            tick.advance(0.016f);
            tick.advance(0.016f);

            factory.verify(() -> WeaponDroneFactory.mirrorMarkerHullMods(firingShip, drone), Mockito.times(1));
        }
    }

    @Test
    void aDroneWaitsForItsBeamToFinishFadingBeforeRemovingItself() {
        ShipAPI firingShip = liveFiringShip(1f);
        WeaponAPI droneWeapon = mock(WeaponAPI.class);
        ShipAPI drone = droneWith(droneWeapon);
        WeaponAPI primaryWeapon = mock(WeaponAPI.class);
        when(droneWeapon.isFiring()).thenReturn(true);

        withDrones(firingShip, primaryWeapon, (drones, engine) -> {
            split(drones, primaryWeapon, liveTarget(new Vector2f(500f, 0f)));
            AdvanceableListener tick = selfTickingListenerOn(drone);

            tick.advance(2f);
            verify(engine, never()).removeEntity(drone);
            verify(droneWeapon).setForceFireOneFrame(false);

            when(droneWeapon.isFiring()).thenReturn(false);
            tick.advance(0.016f);
            tick.advance(0.016f);
            verify(engine, Mockito.times(1)).removeEntity(drone);
        }, drone);
    }

    @Test
    void theDroneRunsAtTheFiringShipsTimeRateAndFollowsItsChanges() {
        ShipAPI firingShip = liveFiringShip(1f);
        MutableStat firingTimeMult = new MutableStat(1f);
        firingTimeMult.modifyMult("temporal_shell", 3f);
        when(firingShip.getMutableStats().getTimeMult()).thenReturn(firingTimeMult);
        WeaponAPI droneWeapon = mock(WeaponAPI.class);
        ShipAPI drone = droneWith(droneWeapon);
        MutableStat droneTimeMult = new MutableStat(1f);
        when(drone.getMutableStats().getTimeMult()).thenReturn(droneTimeMult);
        WeaponAPI primaryWeapon = mock(WeaponAPI.class);

        withDrones(firingShip, primaryWeapon, (drones, engine) -> {
            split(drones, primaryWeapon, liveTarget(new Vector2f(500f, 0f)));
            assertEquals(3f, droneTimeMult.getModifiedValue(), 1e-6f);

            firingTimeMult.unmodify("temporal_shell");
            selfTickingListenerOn(drone).advance(0.05f);

            assertEquals(1f, droneTimeMult.getModifiedValue(), 1e-6f);
        }, drone);
    }

    @Test
    void theSplitWindowCountsTheDronesOwnTimeBecauseTheEngineAlreadyRunsItOnTheFiringShipsClock() {
        ShipAPI firingShip = liveFiringShip(0.5f);
        WeaponAPI droneWeapon = mock(WeaponAPI.class);
        ShipAPI drone = droneWith(droneWeapon);
        WeaponAPI primaryWeapon = mock(WeaponAPI.class);

        withDrones(firingShip, primaryWeapon, (drones, engine) -> {
            split(drones, primaryWeapon, liveTarget(new Vector2f(500f, 0f)));

            selfTickingListenerOn(drone).advance(0.2f);

            verify(engine, never()).removeEntity(drone);
            verify(droneWeapon).setForceFireOneFrame(true);
        }, drone);
    }

    @Test
    void aDroneStillInPlayIsReusedForTheSameWeaponAndTarget() {
        ShipAPI firingShip = liveFiringShip(1f);
        ShipAPI drone = droneWith(mock(WeaponAPI.class));
        WeaponAPI primaryWeapon = mock(WeaponAPI.class);
        ShipAPI splitTarget = liveTarget(new Vector2f(500f, 0f));

        withDrones(firingShip, primaryWeapon, (drones, engine) -> {
            when(engine.isEntityInPlay(drone)).thenReturn(true);
            split(drones, primaryWeapon, splitTarget);
            split(drones, primaryWeapon, splitTarget);
        }, drone);
    }

    @Test
    void aDroneThatRemovedItselfIsReplacedByAFreshOneOnTheNextSplit() {
        ShipAPI firingShip = liveFiringShip(1f);
        ShipAPI first = droneWith(mock(WeaponAPI.class));
        ShipAPI second = droneWith(mock(WeaponAPI.class));
        WeaponAPI primaryWeapon = mock(WeaponAPI.class);
        ShipAPI splitTarget = liveTarget(new Vector2f(500f, 0f));

        withDrones(firingShip, primaryWeapon, (drones, engine) -> {
            when(engine.isEntityInPlay(first)).thenReturn(true);
            split(drones, primaryWeapon, splitTarget);
            selfTickingListenerOn(first).advance(2f);
            verify(engine).removeEntity(first);

            split(drones, primaryWeapon, splitTarget);

            selfTickingListenerOn(second);
        }, first, second);
    }

    @Test
    void aDroneRemovedBySomethingElseIsReplacedInsteadOfBlockingThatSplitForTheRestOfTheBattle() {
        ShipAPI firingShip = liveFiringShip(1f);
        ShipAPI first = droneWith(mock(WeaponAPI.class));
        ShipAPI second = droneWith(mock(WeaponAPI.class));
        WeaponAPI primaryWeapon = mock(WeaponAPI.class);
        ShipAPI splitTarget = liveTarget(new Vector2f(500f, 0f));

        withDrones(firingShip, primaryWeapon, (drones, engine) -> {
            split(drones, primaryWeapon, splitTarget);
            when(engine.isEntityInPlay(first)).thenReturn(false);

            split(drones, primaryWeapon, splitTarget);

            selfTickingListenerOn(second);
        }, first, second);
    }

    @Test
    void droneShareListenerScalesOnlyBeamHitsAndHandsItsModifierBackToTheEngine() {
        DamageDealtModifier shareListener = new LionsGazeDrones.ShareListener();
        DamageAPI beamHit = mock(DamageAPI.class, Answers.RETURNS_DEEP_STUBS);
        DamageAPI projectileHit = mock(DamageAPI.class, Answers.RETURNS_DEEP_STUBS);

        String beamResult = shareListener.modifyDamageDealt(mock(BeamAPI.class),
                mock(CombatEntityAPI.class), beamHit, new Vector2f(), true);
        String projectileResult = shareListener.modifyDamageDealt(new Object(), mock(CombatEntityAPI.class),
                projectileHit, new Vector2f(), true);

        assertEquals("exiledSector_splitBeamDroneShare", beamResult);
        verify(beamHit.getModifier()).modifyMult("exiledSector_splitBeamDroneShare", 1f);
        assertEquals(null, projectileResult);
    }
}
