package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.KillWatch;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class EngramHitListenersTest {

    private static ShipAPI ship(int owner, String key, float value) {
        TestShip builder = TestShip.ship().owner(owner).stat(MutableShipStatsAPI::getMaxSpeed, 100f);
        if (key != null) {
            builder.dynamic(key, value);
        }
        return builder.build();
    }

    private static <T> T addedListener(ShipAPI target, Class<T> type) {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(target).addListener(captor.capture());
        return type.cast(captor.getValue());
    }

    @Test
    void aBeamShieldHitRaisesShieldDamageTakenUntilTheDisruptionLapses() {
        ShipAPI shooter = ship(0, BeamShieldDisruptionListener.SHIELD_DAMAGE_PERCENT_KEY, 10f);
        ShipAPI target = ship(1, null, 0f);
        BeamShieldDisruptionListener listener = new BeamShieldDisruptionListener(shooter);

        listener.modifyDamageDealt(mock(BeamAPI.class), target, mock(DamageAPI.class), new Vector2f(), false);
        verify(target, never()).addListener(any());
        listener.modifyDamageDealt(mock(BeamAPI.class), target, mock(DamageAPI.class), new Vector2f(), true);

        TimedTargetDebuff disruption = addedListener(target, TimedTargetDebuff.class);
        assertEquals(1.1f, target.getMutableStats().getShieldDamageTakenMult().getModifiedValue(), 1e-4f);
        disruption.advance(BeamShieldDisruptionListener.DISRUPTION_SECONDS + 0.01f);
        assertEquals(1f, target.getMutableStats().getShieldDamageTakenMult().getModifiedValue(), 1e-4f);
        verify(target).removeListener(disruption);
    }

    @Test
    void missileHitsSlowAnEnemyShipForAFewSeconds() {
        ShipAPI shooter = ship(0, MissileSnareListener.TOP_SPEED_PERCENT_KEY, 20f);
        ShipAPI target = ship(1, null, 0f);
        ShipAPI ally = ship(0, null, 0f);
        MissileSnareListener listener = new MissileSnareListener(shooter);

        listener.modifyDamageDealt(mock(MissileAPI.class), ally, mock(DamageAPI.class), new Vector2f(), false);
        verify(ally, never()).addListener(any());
        listener.modifyDamageDealt(mock(MissileAPI.class), target, mock(DamageAPI.class), new Vector2f(), true);

        TimedTargetDebuff snare = addedListener(target, TimedTargetDebuff.class);
        assertEquals(80f, target.getMutableStats().getMaxSpeed().getModifiedValue(), 1e-3f);
        snare.advance(MissileSnareListener.SNARE_SECONDS - 0.5f);
        assertEquals(80f, target.getMutableStats().getMaxSpeed().getModifiedValue(), 1e-3f);
        snare.advance(1f);
        assertEquals(100f, target.getMutableStats().getMaxSpeed().getModifiedValue(), 1e-3f);
    }

    @Test
    void aSnareAndADisruptionOnOneShipShareOneListenerAndLapseSeparately() {
        ShipAPI target = ship(1, null, 0f);
        List<TimedTargetDebuff> attached = new ArrayList<>();
        when(target.getListeners(TimedTargetDebuff.class)).thenReturn(attached);
        doAnswer(invocation -> attached.add(invocation.getArgument(0))).when(target).addListener(any(TimedTargetDebuff.class));

        TimedTargetDebuff.refresh(target, MissileSnareListener.SNARE, 50f);
        TimedTargetDebuff.refresh(target, BeamShieldDisruptionListener.DISRUPTION, 20f);
        TimedTargetDebuff.refresh(target, MissileSnareListener.SNARE, 10f);

        assertEquals(1, attached.size());
        assertEquals(50f, target.getMutableStats().getMaxSpeed().getModifiedValue(), 1e-3f);
        assertEquals(1.2f, target.getMutableStats().getShieldDamageTakenMult().getModifiedValue(), 1e-4f);
        attached.get(0).advance(BeamShieldDisruptionListener.DISRUPTION_SECONDS + 0.01f);
        assertEquals(50f, target.getMutableStats().getMaxSpeed().getModifiedValue(), 1e-3f);
        assertEquals(1f, target.getMutableStats().getShieldDamageTakenMult().getModifiedValue(), 1e-4f);
        verify(target, never()).removeListener(any());
        attached.get(0).advance(MissileSnareListener.SNARE_SECONDS);
        assertEquals(100f, target.getMutableStats().getMaxSpeed().getModifiedValue(), 1e-3f);
        verify(target).removeListener(attached.get(0));
    }

    @Test
    void weakerHitsNeverStretchAStrongerSnarePastItsOwnSeconds() {
        ShipAPI target = ship(1, null, 0f);
        List<TimedTargetDebuff> attached = new ArrayList<>();
        when(target.getListeners(TimedTargetDebuff.class)).thenReturn(attached);
        doAnswer(invocation -> attached.add(invocation.getArgument(0))).when(target).addListener(any(TimedTargetDebuff.class));
        float halfSnare = MissileSnareListener.SNARE_SECONDS / 2f;

        TimedTargetDebuff.refresh(target, MissileSnareListener.SNARE, 50f);
        attached.get(0).advance(halfSnare);
        TimedTargetDebuff.refresh(target, MissileSnareListener.SNARE, 10f);
        assertEquals(50f, target.getMutableStats().getMaxSpeed().getModifiedValue(), 1e-3f);
        attached.get(0).advance(halfSnare + 0.01f);

        assertEquals(90f, target.getMutableStats().getMaxSpeed().getModifiedValue(), 1e-3f);
        TimedTargetDebuff.refresh(target, MissileSnareListener.SNARE, 30f);
        assertEquals(70f, target.getMutableStats().getMaxSpeed().getModifiedValue(), 1e-3f);
        attached.get(0).advance(MissileSnareListener.SNARE_SECONDS);
        assertEquals(100f, target.getMutableStats().getMaxSpeed().getModifiedValue(), 1e-3f);
        verify(target).removeListener(attached.get(0));
    }

    @Test
    void theKillingBlowVentsTheKillersFluxOnce() {
        ShipAPI killer = ship(0, KillFluxVentListener.MAX_FLUX_PERCENT_KEY, 20f);
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        when(flux.getMaxFlux()).thenReturn(5000f);
        when(killer.getFluxTracker()).thenReturn(flux);
        ShipAPI victim = ship(1, null, 0f);
        when(victim.getListeners(KillWatch.class)).thenReturn(List.of());
        KillFluxVentListener vent = new KillFluxVentListener(killer);
        when(killer.getListeners(KillWatch.KillReaction.class)).thenReturn(List.of(vent));

        vent.modifyDamageDealt(mock(MissileAPI.class), victim, mock(DamageAPI.class), new Vector2f(), false);
        KillWatch watch = addedListener(victim, KillWatch.class);

        watch.reportDamageApplied(killer, victim, null);
        verify(flux, never()).decreaseFlux(anyFloat());
        when(victim.getHitpoints()).thenReturn(0f);
        watch.reportDamageApplied(killer, victim, null);
        watch.reportDamageApplied(killer, victim, null);
        verify(flux).decreaseFlux(1000f);
    }

    @Test
    void strikecraftAndStationModulesAreNotKills() {
        ShipAPI killer = ship(0, null, 0f);
        ShipAPI fighter = ship(1, null, 0f);
        when(fighter.isFighter()).thenReturn(true);
        ShipAPI module = ship(1, null, 0f);
        ShipAPI station = ship(1, null, 0f);
        when(module.getParentStation()).thenReturn(station);

        assertEquals(false, KillWatch.countsAsKill(killer, fighter));
        assertEquals(false, KillWatch.countsAsKill(killer, module));
        assertEquals(true, KillWatch.countsAsKill(killer, ship(1, null, 0f)));
    }
}
