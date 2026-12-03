package exiledsector.compat;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.effects.PhantomHullModVisual;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.awt.Color;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmergentThreatsVisualsTest {

    private MockedStatic<Global> global;
    private SettingsAPI settings;

    @BeforeEach
    void setUp() {
        settings = mock(SettingsAPI.class);
        global = Mockito.mockStatic(Global.class);
        global.when(Global::getSettings).thenReturn(settings);
    }

    @AfterEach
    void tearDown() {
        global.close();
    }

    private static ShipAPI ship(String hullId) {
        ShipAPI ship = mock(ShipAPI.class, RETURNS_DEEP_STUBS);
        when(ship.isAlive()).thenReturn(true);
        when(ship.isPhased()).thenReturn(false);
        when(ship.getHullSpec().getHullId()).thenReturn(hullId);
        return ship;
    }

    private SpriteAPI sprite(String spriteId, int textureId) {
        SpriteAPI sprite = mock(SpriteAPI.class);
        when(sprite.getTextureId()).thenReturn(textureId);
        when(settings.getSprite(EmergentThreatsVisuals.SPRITE_CATEGORY, spriteId)).thenReturn(sprite);
        return sprite;
    }

    @Test
    void phaseCoilsAndTemporalShellShimmerUnderTheHullOnlyWhileAliveAndUnphased() {
        ShipAPI coilsShip = ship("radiant");
        ShipAPI shellShip = ship("radiant");

        PhantomHullModVisual.forHullMod("vice_adaptive_phase_coils").advanceInCombat(coilsShip, 0.02f);
        PhantomHullModVisual.forHullMod("vice_adaptive_temporal_shell").advanceInCombat(shellShip, 0.02f);

        verify(coilsShip).setJitterUnder(coilsShip, EmergentThreatsVisuals.PHASE_COILS_SHIMMER, 1f, 10, 12f);
        verify(shellShip).setJitterUnder(shellShip, EmergentThreatsVisuals.TEMPORAL_SHELL_SHIMMER, 1f, 10, 12f);

        ShipAPI phasedShip = ship("radiant");
        when(phasedShip.isPhased()).thenReturn(true);
        ShipAPI deadShip = ship("radiant");
        when(deadShip.isAlive()).thenReturn(false);
        PhantomHullModVisual.forHullMod("vice_adaptive_phase_coils").advanceInCombat(phasedShip, 0.02f);
        PhantomHullModVisual.forHullMod("vice_adaptive_temporal_shell").advanceInCombat(deadShip, 0.02f);

        verify(phasedShip, never()).setJitterUnder(any(), any(Color.class), anyFloat(), anyInt(), anyFloat());
        verify(deadShip, never()).setJitterUnder(any(), any(Color.class), anyFloat(), anyInt(), anyFloat());
    }

    @Test
    void flightCommandSwapsAResplendentToItsSpriteKeepingPositionAngleAlphaAndColour() {
        ShipAPI resplendent = ship("vice_resplendent");
        SpriteAPI original = mock(SpriteAPI.class);
        when(original.getTextureId()).thenReturn(1);
        when(original.getCenterX()).thenReturn(40f);
        when(original.getCenterY()).thenReturn(55f);
        when(original.getAlphaMult()).thenReturn(0.8f);
        when(original.getAngle()).thenReturn(90f);
        when(original.getColor()).thenReturn(Color.gray);
        SpriteAPI swapped = sprite("resplendent_adaptive_flight_command", 2);
        when(resplendent.getSpriteAPI()).thenReturn(original, swapped);

        PhantomHullModVisual.forHullMod("vice_adaptive_flight_command").afterShipCreation(resplendent);

        verify(resplendent).setSprite(EmergentThreatsVisuals.SPRITE_CATEGORY, "resplendent_adaptive_flight_command");
        verify(swapped).setCenter(40f, 55f);
        verify(swapped).setAlphaMult(0.8f);
        verify(swapped).setAngle(90f);
        verify(swapped).setColor(Color.gray);
    }

    @Test
    void aConvertedBridgeKeepsTheResplendentSpriteForGravityDriveButNotDroneBayOnABrilliant() {
        ShipAPI bridgedResplendent = ship("vice_resplendent_default_d");
        when(bridgedResplendent.getVariant().hasHullMod(EmergentThreatsVisuals.CONVERTED_BRIDGE_HULL_MOD_ID)).thenReturn(true);
        sprite("resplendent_adaptive_gravity_drive", 2);

        PhantomHullModVisual.forHullMod("vice_adaptive_gravity_drive").afterShipCreation(bridgedResplendent);
        verify(bridgedResplendent, never()).setSprite(anyString(), anyString());

        ShipAPI bridgedBrilliant = ship("brilliant_default_D");
        when(bridgedBrilliant.getVariant().hasHullMod(EmergentThreatsVisuals.CONVERTED_BRIDGE_HULL_MOD_ID)).thenReturn(true);
        when(bridgedBrilliant.getSpriteAPI().getTextureId()).thenReturn(1);
        sprite("brilliant_carrier", 2);

        PhantomHullModVisual.forHullMod("vice_adaptive_drone_bay").afterShipCreation(bridgedBrilliant);
        verify(bridgedBrilliant).setSprite(EmergentThreatsVisuals.SPRITE_CATEGORY, "brilliant_carrier");
    }

    @Test
    void otherHullsAndAlreadySwappedSpritesAreLeftAlone() {
        ShipAPI otherHull = ship("radiant");
        PhantomHullModVisual.forHullMod("vice_adaptive_drone_bay").afterShipCreation(otherHull);
        verify(otherHull, never()).setSprite(anyString(), anyString());

        ShipAPI alreadySwapped = ship("brilliant");
        when(alreadySwapped.getSpriteAPI().getTextureId()).thenReturn(2);
        sprite("brilliant_carrier", 2);
        PhantomHullModVisual.forHullMod("vice_adaptive_drone_bay").afterShipCreation(alreadySwapped);
        verify(alreadySwapped, never()).setSprite(anyString(), anyString());
    }

    @Test
    void hullModsWithoutAnOriginalVisualGetNone() {
        assertSame(PhantomHullModVisual.NONE, PhantomHullModVisual.forHullMod("vice_adaptive_reactor_chamber"));
        assertSame(PhantomHullModVisual.NONE, PhantomHullModVisual.forHullMod("safetyoverrides"));
        assertSame(PhantomHullModVisual.NONE, PhantomHullModVisual.forHullMod(null));
    }
}
