package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ViewportAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.BeamWeaponSpecAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class HelixBeamsTest {

    private static final float EPSILON = 1e-4f;
    private static final float MOUNT_ANGLE = 5f;
    private static final float BEAM_LENGTH = 400f;
    private static final Color FRINGE = new Color(255, 80, 40, 200);
    private static final Color CORE = new Color(255, 230, 200, 255);

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    @Test
    void splittingAContinuousBeamAddsASecondBeamOnEveryMountPointWithItsOwnFullDamage() {
        BeamWeaponSpecAPI spec = beamSpec(false);
        WeaponAPI weapon = beamWeapon(spec, true);

        HelixBeamWeapon helix = HelixBeams.split(weapon, 0f);

        assertTrue(helix != null);
        verify(weapon).ensureClonedSpec();
        assertEquals(2, spec.getTurretFireOffsets().size());
        assertEquals(spec.getTurretFireOffsets().get(0), spec.getTurretFireOffsets().get(1));
        assertNotSame(spec.getTurretFireOffsets().get(0), spec.getTurretFireOffsets().get(1));
        assertEquals(List.of(MOUNT_ANGLE, MOUNT_ANGLE), spec.getTurretAngleOffsets());
        assertEquals(2, spec.getHardpointFireOffsets().size());
        assertEquals(2, spec.getHiddenFireOffsets().size());
        assertEquals(2, spec.getHardpointAngleOffsets().size());
        assertEquals(2, spec.getHiddenAngleOffsets().size());
        verify(spec).setDamagePerSecond(600f);
        verify(spec, never()).setEMPPerSecond(anyFloat());
    }

    @Test
    void splittingABurstBeamGivesEachBeamTheFullDamage() {
        BeamWeaponSpecAPI spec = beamSpec(true);

        HelixBeams.split(beamWeapon(spec, true), 0f);

        verify(spec).setDamagePerSecond(600f);
        verify(spec, never()).setEMPPerSecond(anyFloat());
    }

    @Test
    void weaponsThatAreNotBeamsAreLeftAlone() {
        WeaponAPI weapon = beamWeapon(beamSpec(false), true);
        when(weapon.isBeam()).thenReturn(false);

        assertNull(HelixBeams.split(weapon, 0f));
        verify(weapon, never()).ensureClonedSpec();
    }

    @Test
    void decorativeSlotsAreLeftAlone() {
        WeaponAPI weapon = beamWeapon(beamSpec(false), true);
        when(weapon.getSlot().isDecorative()).thenReturn(true);

        assertNull(HelixBeams.split(weapon, 0f));
        verify(weapon, never()).ensureClonedSpec();
    }

    @Test
    void applyingTwiceSplitsEachBeamOnlyOnce() {
        BeamWeaponSpecAPI spec = beamSpec(false);
        WeaponAPI weapon = beamWeapon(spec, true);
        ShipAPI ship = TestShip.create();
        when(ship.getAllWeapons()).thenReturn(List.of(weapon));

        HelixBeams.apply(ship);
        HelixBeams.apply(ship);

        assertEquals(2, spec.getTurretFireOffsets().size());
        assertTrue(ship.hasListenerOfClass(HelixBeamSweep.class));
        verify(spec, times(1)).setDamagePerSecond(anyFloat());
    }

    @Test
    void strandsSwingToOppositeSidesOfTheMountWhileHittingAShip() {
        BeamWeaponSpecAPI spec = beamSpec(false);
        WeaponAPI weapon = beamWeapon(spec, true);
        HelixBeamWeapon helix = HelixBeams.split(weapon, 0f);
        firing(weapon, TestShip.cruiser().build());

        helix.sweep(1f, 0f);

        float amplitude = Math.max(HelixBeamWeapon.MIN_AMPLITUDE, 20f * HelixBeamWeapon.AMPLITUDE_PER_BEAM_WIDTH);
        float wavelength = amplitude * HelixBeamWeapon.WAVELENGTH_PER_AMPLITUDE;
        float lateral = amplitude * (float) Math.sin(2.0 * Math.PI * BEAM_LENGTH / wavelength);
        float expectedSwing = (float) Math.toDegrees(Math.atan2(lateral, BEAM_LENGTH));
        assertNotEquals(0f, expectedSwing, EPSILON);
        assertEquals(MOUNT_ANGLE + expectedSwing, spec.getTurretAngleOffsets().get(0), EPSILON);
        assertEquals(MOUNT_ANGLE - expectedSwing, spec.getTurretAngleOffsets().get(1), EPSILON);
    }

    @Test
    void strandsMeetOnStrikecraftAndMissilesSoBothStillHit() {
        BeamWeaponSpecAPI spec = beamSpec(false);
        WeaponAPI weapon = beamWeapon(spec, true);
        HelixBeamWeapon helix = HelixBeams.split(weapon, 0f);
        firing(weapon, TestShip.fighter().build());

        helix.sweep(1f, 0f);

        assertEquals(0f, helix.openShare(0), EPSILON);
        assertEquals(List.of(MOUNT_ANGLE, MOUNT_ANGLE), spec.getTurretAngleOffsets());
    }

    @Test
    void convergingBeamsNeverSweepAndKeepTheEngineDrawing() {
        BeamWeaponSpecAPI spec = beamSpec(false);
        when(spec.isConvergeOnPoint()).thenReturn(true);
        WeaponAPI weapon = beamWeapon(spec, true);
        HelixBeamWeapon helix = HelixBeams.split(weapon, 0f);
        List<BeamAPI> beams = firing(weapon, TestShip.cruiser().build());

        helix.sweep(1f, 0f);
        helix.hide();

        assertEquals(List.of(MOUNT_ANGLE, MOUNT_ANGLE), spec.getTurretAngleOffsets());
        assertEquals(FRINGE, beams.get(0).getFringeColor());
    }

    @Test
    void darkCoreBeamsNeverSweepSinceTheyAreDrawnStraight() {
        BeamWeaponSpecAPI spec = beamSpec(false);
        when(spec.isDarkCore()).thenReturn(true);
        WeaponAPI weapon = beamWeapon(spec, true);
        HelixBeamWeapon helix = HelixBeams.split(weapon, 0f);
        firing(weapon, TestShip.cruiser().build());

        helix.sweep(1f, 0f);

        assertEquals(List.of(MOUNT_ANGLE, MOUNT_ANGLE), spec.getTurretAngleOffsets());
    }

    @Test
    void beamsOfADeadShipAreLeftToTheEngineWhichStopsDrawingThem() {
        BeamWeaponSpecAPI spec = beamSpec(false);
        WeaponAPI weapon = beamWeapon(spec, true);
        ShipAPI deadShip = TestShip.create();
        when(deadShip.isAlive()).thenReturn(false);
        when(weapon.getShip()).thenReturn(deadShip);
        HelixBeamWeapon helix = HelixBeams.split(weapon, 0f);
        List<BeamAPI> beams = firing(weapon, null);

        helix.hide();

        assertEquals(FRINGE, beams.get(0).getFringeColor());
    }

    @Test
    void hardpointsSweepTheirOwnAngleOffsets() {
        BeamWeaponSpecAPI spec = beamSpec(false);
        WeaponAPI weapon = beamWeapon(spec, false);
        HelixBeamWeapon helix = HelixBeams.split(weapon, 0f);
        firing(weapon, TestShip.cruiser().build());

        helix.sweep(1f, 0f);

        assertNotEquals(MOUNT_ANGLE, spec.getHardpointAngleOffsets().get(0), EPSILON);
        assertEquals(List.of(MOUNT_ANGLE, MOUNT_ANGLE), spec.getTurretAngleOffsets());
    }

    @Test
    void anglesReturnToTheMountOnceTheWeaponStopsFiring() {
        BeamWeaponSpecAPI spec = beamSpec(false);
        WeaponAPI weapon = beamWeapon(spec, true);
        HelixBeamWeapon helix = HelixBeams.split(weapon, 0f);
        firing(weapon, TestShip.cruiser().build());
        helix.sweep(1f, 0f);

        when(weapon.getBeams()).thenReturn(List.of());
        helix.sweep(0.016f, 0.016f);

        assertEquals(List.of(MOUNT_ANGLE, MOUNT_ANGLE), spec.getTurretAngleOffsets());
    }

    @Test
    void eachBeamKnowsItsHelixStrandAndBurstStrandsCarryHalfTheDamageWhilePerBeamEffectsAlwaysHalve() {
        ShipAPI ship = TestShip.create();
        WeaponAPI continuous = beamWeapon(beamSpec(false), true);
        WeaponAPI burst = beamWeapon(beamSpec(true), true);
        when(continuous.getShip()).thenReturn(ship);
        when(burst.getShip()).thenReturn(ship);
        when(ship.getAllWeapons()).thenReturn(List.of(continuous, burst));
        HelixBeams.apply(ship);
        List<BeamAPI> continuousBeams = firing(continuous, null);
        List<BeamAPI> burstBeams = firing(burst, null);
        continuousBeams.forEach(beam -> when(beam.getWeapon()).thenReturn(continuous));
        burstBeams.forEach(beam -> when(beam.getWeapon()).thenReturn(burst));

        assertEquals(new HelixBeams.Strand(0, 0.5f), HelixBeams.strandOf(continuousBeams.get(0)));
        assertEquals(new HelixBeams.Strand(1, 0.5f), HelixBeams.strandOf(continuousBeams.get(1)));
        assertEquals(new HelixBeams.Strand(1, 0.5f), HelixBeams.strandOf(burstBeams.get(1)));
    }

    @Test
    void beamsOfShipsWithoutTheHelixAreOneUnsplitStrand() {
        ShipAPI ship = TestShip.create();
        WeaponAPI weapon = beamWeapon(beamSpec(false), true);
        when(weapon.getShip()).thenReturn(ship);
        BeamAPI beam = beam(null);
        when(beam.getWeapon()).thenReturn(weapon);

        assertSame(HelixBeams.Strand.PLAIN, HelixBeams.strandOf(beam));
    }

    @Test
    void hiddenBeamsGetTheirColoursBackEvenWhenARestoreWasMissed() {
        WeaponAPI weapon = beamWeapon(beamSpec(false), true);
        HelixBeamWeapon helix = HelixBeams.split(weapon, 0f);
        List<BeamAPI> beams = firing(weapon, null);

        helix.hide();
        assertEquals(0, beams.get(0).getFringeColor().getAlpha());
        assertEquals(0, beams.get(1).getCoreColor().getAlpha());
        helix.hide();
        helix.restore();

        assertEquals(FRINGE, beams.get(0).getFringeColor());
        assertEquals(CORE, beams.get(1).getCoreColor());
    }

    @Test
    void darkCoreBeamsKeepTheEngineDrawing() {
        BeamWeaponSpecAPI spec = beamSpec(false);
        when(spec.isDarkCore()).thenReturn(true);
        WeaponAPI weapon = beamWeapon(spec, true);
        HelixBeamWeapon helix = HelixBeams.split(weapon, 0f);
        List<BeamAPI> beams = firing(weapon, null);

        helix.hide();

        assertEquals(FRINGE, beams.get(0).getFringeColor());
    }

    @Test
    void strandsUseTheWeaponsOwnTexturesOrThePlainBeam() {
        BeamWeaponSpecAPI textured = beamSpec(false);
        when(textured.getFringeTex()).thenReturn("graphics/fx/beam_weave_fringe.png");
        when(textured.getCoreTex()).thenReturn("graphics/fx/beam_weave_core.png");

        assertEquals(new HelixBeamWeapon.Textures("graphics/fx/beam_weave_fringe.png", "graphics/fx/beam_weave_core.png"),
                HelixBeamWeapon.textures(textured));
        assertEquals(new HelixBeamWeapon.Textures(HelixBeamWeapon.DEFAULT_FRINGE_TEXTURE, HelixBeamWeapon.DEFAULT_CORE_TEXTURE),
                HelixBeamWeapon.textures(beamSpec(false)));
    }

    @Test
    void theFirstSweepStartsOneRendererForTheBattle() {
        CombatEngineAPI engine = game.engine();
        ShipAPI ship = TestShip.create();
        game.combat().add(ship);
        WeaponAPI weapon = beamWeapon(beamSpec(false), true);
        when(weapon.getShip()).thenReturn(ship);
        HelixBeamSweep sweep = new HelixBeamSweep(List.of(HelixBeams.split(weapon, 0f)));

        sweep.advance(0.016f);
        sweep.advance(0.016f);

        HelixBeamRenderer renderer = (HelixBeamRenderer) engine.getCustomData().get(HelixBeamRenderer.CUSTOM_DATA_KEY);
        verify(engine, times(1)).addLayeredRenderingPlugin(renderer);
        assertSame(sweep.weapons().get(0), renderer.tracked().get(0));
        assertEquals(1, renderer.tracked().size());
    }

    @Test
    void theRendererHidesBeamsBeforeTheyAreDrawnAndRestoresThemAfterwards() {
        CombatEngineAPI engine = game.engine();
        WeaponAPI weapon = beamWeapon(beamSpec(false), true);
        List<BeamAPI> beams = firing(weapon, null);
        HelixBeamRenderer renderer = HelixBeamRenderer.in(engine);
        renderer.track(List.of(HelixBeams.split(weapon, 0f)));
        ViewportAPI viewport = mock(ViewportAPI.class);

        renderer.render(HelixBeamRenderer.HIDE_LAYER, viewport);
        assertEquals(0, beams.get(0).getFringeColor().getAlpha());
        renderer.render(HelixBeamRenderer.RESTORE_LAYER, viewport);

        assertEquals(FRINGE, beams.get(0).getFringeColor());
    }

    @Test
    void theRendererDropsWeaponsWhoseShipLeftTheBattle() {
        CombatEngineAPI engine = game.engine();
        WeaponAPI weapon = beamWeapon(beamSpec(false), true);
        ShipAPI shipOutOfPlay = TestShip.create();
        when(weapon.getShip()).thenReturn(shipOutOfPlay);
        HelixBeamRenderer renderer = HelixBeamRenderer.in(engine);
        renderer.track(List.of(HelixBeams.split(weapon, 0f)));

        renderer.advance(0.016f);

        assertTrue(renderer.tracked().isEmpty());
    }

    private static BeamWeaponSpecAPI beamSpec(boolean burst) {
        BeamWeaponSpecAPI spec = mock(BeamWeaponSpecAPI.class);
        when(spec.getTurretFireOffsets()).thenReturn(new ArrayList<>(List.of(new Vector2f(10f, 0f))));
        when(spec.getTurretAngleOffsets()).thenReturn(new ArrayList<>(List.of(MOUNT_ANGLE)));
        when(spec.getHardpointFireOffsets()).thenReturn(new ArrayList<>(List.of(new Vector2f(12f, 0f))));
        when(spec.getHardpointAngleOffsets()).thenReturn(new ArrayList<>(List.of(MOUNT_ANGLE)));
        when(spec.getHiddenFireOffsets()).thenReturn(new ArrayList<>(List.of(new Vector2f(0f, 0f))));
        when(spec.getHiddenAngleOffsets()).thenReturn(new ArrayList<>(List.of(MOUNT_ANGLE)));
        when(spec.isBurstBeam()).thenReturn(burst);
        when(spec.getDamagePerSecond()).thenReturn(300f);
        when(spec.getEMPPerSecond()).thenReturn(100f);
        when(spec.getWidth()).thenReturn(20f);
        when(spec.getCoreWidthMult()).thenReturn(1f);
        return spec;
    }

    private static WeaponAPI beamWeapon(BeamWeaponSpecAPI spec, boolean turret) {
        WeaponSlotAPI slot = mock(WeaponSlotAPI.class);
        when(slot.isTurret()).thenReturn(turret);
        when(slot.isHardpoint()).thenReturn(!turret);
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.isBeam()).thenReturn(true);
        when(weapon.getSlot()).thenReturn(slot);
        when(weapon.getSpec()).thenReturn(spec);
        return weapon;
    }

    private static List<BeamAPI> firing(WeaponAPI weapon, ShipAPI target) {
        List<BeamAPI> beams = List.of(beam(target), beam(target));
        when(weapon.getBeams()).thenReturn(beams);
        return beams;
    }

    private static BeamAPI beam(ShipAPI target) {
        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getLength()).thenReturn(BEAM_LENGTH);
        when(beam.getDamageTarget()).thenReturn(target);
        AtomicReference<Color> fringe = new AtomicReference<>(FRINGE);
        AtomicReference<Color> core = new AtomicReference<>(CORE);
        when(beam.getFringeColor()).thenAnswer(call -> fringe.get());
        when(beam.getCoreColor()).thenAnswer(call -> core.get());
        doAnswer(call -> {
            fringe.set(call.getArgument(0));
            return null;
        }).when(beam).setFringeColor(any());
        doAnswer(call -> {
            core.set(call.getArgument(0));
            return null;
        }).when(beam).setCoreColor(any());
        return beam;
    }
}
