package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEngineLayers;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.motes.MoteKind;
import exiledsector.motes.Motes;
import exiledsector.skills.skilleffect.weapon.HelixBeams;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class StardustMoteListenerTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private static ShipAPI ship(String id, int owner, Map<String, Float> magnitudes) {
        return TestShip.ship(id).owner(owner).dynamic(magnitudes).at(new Vector2f()).build();
    }

    @Test
    void corrosionBeamLaunchesAMoteForEachStretchOfArmorOrHullContact() {
        ShipAPI ship = ship("corrosion", 0, Map.of(StardustMoteListener.MOTE_DAMAGE_KEY, 200f));
        ShipAPI enemy = ship("enemy", 1, Map.of());
        StardustMoteListener corrosion = new StardustMoteListener(ship, new Random(1));
        BeamAPI beam = mock(BeamAPI.class);
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getLocation()).thenReturn(new Vector2f());
        when(beam.getWeapon()).thenReturn(weapon);
        DamageAPI tick = mock(DamageAPI.class);
        when(tick.isDps()).thenReturn(true);
        when(tick.getDpsDuration()).thenReturn(0.1f);
        CombatEngineAPI engine = game.engine();
        MissileAPI mote = mock(MissileAPI.class, RETURNS_DEEP_STUBS);
        when(mote.getActiveLayers()).thenReturn(EnumSet.noneOf(CombatEngineLayers.class));
        when(engine.spawnProjectile(any(), any(), anyString(), any(), anyFloat(), any())).thenReturn(mote);
        int ticksPerMote = Math.round(StardustMoteListener.CONTACT_SECONDS_PER_MOTE / 0.1f);

        for (int ticks = 0; ticks < ticksPerMote - 1; ticks++) {
            corrosion.modifyDamageDealt(beam, enemy, tick, new Vector2f(), false);
        }
        verify(engine, never()).spawnProjectile(any(), any(), anyString(), any(), anyFloat(), any());

        for (int ticks = 0; ticks < 2; ticks++) {
            corrosion.modifyDamageDealt(beam, enemy, tick, new Vector2f(), false);
        }
        verify(engine).spawnProjectile(eq(ship), eq(null), eq(MoteKind.STARDUST.launcherWeaponId()), any(), anyFloat(), any());
        verify(mote.getDamage()).setDamage(200f);
        verify(mote.getDamage()).setFluxComponent(200f);

        corrosion.modifyDamageDealt(beam, ship("ally", 0, Map.of()), tick, new Vector2f(), false);
        corrosion.modifyDamageDealt(new Object(), enemy, tick, new Vector2f(), false);
        corrosion.modifyDamageDealt(beam, enemy, tick, new Vector2f(), true);
        for (int ticks = 0; ticks < 17; ticks++) {
            corrosion.modifyDamageDealt(beam, enemy, tick, new Vector2f(), false);
        }
        verify(engine, times(1)).spawnProjectile(any(), any(), anyString(), any(), anyFloat(), any());

        for (int ticks = 0; ticks < 3; ticks++) {
            corrosion.modifyDamageDealt(beam, enemy, tick, new Vector2f(), false);
        }
        verify(engine, times(2)).spawnProjectile(any(), any(), anyString(), any(), anyFloat(), any());
    }

    @Test
    void eachBeamOfASplitChamberHelixNeedsTwiceTheContactPerMote() {
        ShipAPI ship = ship("corrosion", 0, Map.of(StardustMoteListener.MOTE_DAMAGE_KEY, 200f));
        ShipAPI enemy = ship("enemy", 1, Map.of());
        StardustMoteListener corrosion = new StardustMoteListener(ship, new Random(1));
        BeamAPI strand = mock(BeamAPI.class);
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getLocation()).thenReturn(new Vector2f());
        when(strand.getWeapon()).thenReturn(weapon);
        DamageAPI tick = mock(DamageAPI.class);
        when(tick.isDps()).thenReturn(true);
        when(tick.getDpsDuration()).thenReturn(0.125f);
        CombatEngineAPI engine = game.engine();
        MissileAPI mote = mock(MissileAPI.class, RETURNS_DEEP_STUBS);
        when(mote.getActiveLayers()).thenReturn(EnumSet.noneOf(CombatEngineLayers.class));
        when(engine.spawnProjectile(any(), any(), anyString(), any(), anyFloat(), any())).thenReturn(mote);
        int plainTicksPerMote = Math.round(StardustMoteListener.CONTACT_SECONDS_PER_MOTE / 0.125f);

        try (MockedStatic<HelixBeams> helix = Mockito.mockStatic(HelixBeams.class)) {
            helix.when(() -> HelixBeams.strandOf(strand)).thenReturn(new HelixBeams.Strand(1, 0.5f));
            for (int ticks = 0; ticks < 2 * plainTicksPerMote - 1; ticks++) {
                corrosion.modifyDamageDealt(strand, enemy, tick, new Vector2f(), false);
            }
            verify(engine, never()).spawnProjectile(any(), any(), anyString(), any(), anyFloat(), any());

            corrosion.modifyDamageDealt(strand, enemy, tick, new Vector2f(), false);
        }

        verify(engine).spawnProjectile(any(), any(), anyString(), any(), anyFloat(), any());
    }

    @Test
    void extraMotesInFlightRaiseTheCapOnTopOfTheBase() {
        ShipAPI normal = ship("normal", 0, Map.of(StardustMoteListener.MOTE_DAMAGE_KEY, 200f));
        ShipAPI integrated = ship("integrated", 0, Map.of(StardustMoteListener.MOTE_DAMAGE_KEY, 200f,
                StardustMoteListener.EXTRA_MOTES_IN_FLIGHT_KEY, 1f));

        assertEquals(Motes.MAX_LIVE_MOTES_PER_SOURCE, new StardustMoteListener(normal).maxMotesInFlight());
        assertEquals(Motes.MAX_LIVE_MOTES_PER_SOURCE + 1, new StardustMoteListener(integrated).maxMotesInFlight());
    }

    @Test
    void corrosionCountsEachBeamOfAMultiBeamWeaponSeparately() {
        ShipAPI ship = ship("corrosion", 0, Map.of(StardustMoteListener.MOTE_DAMAGE_KEY, 200f));
        ShipAPI enemy = ship("enemy", 1, Map.of());
        StardustMoteListener corrosion = new StardustMoteListener(ship, new Random(1));
        WeaponAPI weapon = mock(WeaponAPI.class);
        BeamAPI left = mock(BeamAPI.class);
        BeamAPI right = mock(BeamAPI.class);
        when(left.getWeapon()).thenReturn(weapon);
        when(right.getWeapon()).thenReturn(weapon);
        when(weapon.getBeams()).thenReturn(List.of(left, right));
        when(weapon.getLocation()).thenReturn(new Vector2f());
        DamageAPI tick = mock(DamageAPI.class);
        when(tick.isDps()).thenReturn(true);
        when(tick.getDpsDuration()).thenReturn(0.1f);
        CombatEngineAPI engine = game.engine();
        MissileAPI mote = mock(MissileAPI.class, RETURNS_DEEP_STUBS);
        when(mote.getActiveLayers()).thenReturn(EnumSet.noneOf(CombatEngineLayers.class));
        when(engine.spawnProjectile(any(), any(), anyString(), any(), anyFloat(), any())).thenReturn(mote);

        for (int ticks = 0; ticks < 15; ticks++) {
            corrosion.modifyDamageDealt(left, enemy, tick, new Vector2f(), false);
            corrosion.modifyDamageDealt(right, enemy, tick, new Vector2f(), false);
        }
        verify(engine, never()).spawnProjectile(any(), any(), anyString(), any(), anyFloat(), any());

        for (int ticks = 0; ticks < 6; ticks++) {
            corrosion.modifyDamageDealt(left, enemy, tick, new Vector2f(), false);
        }
        verify(engine, times(1)).spawnProjectile(any(), any(), anyString(), any(), anyFloat(), any());
    }
}
