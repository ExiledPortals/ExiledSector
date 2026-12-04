package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.EmpArcEntityAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.awt.Color;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SideArcsTest {

    private static final SideArcs.Style STYLE = new SideArcs.Style(500f, null, 12f, Color.BLUE, Color.WHITE);

    @Test
    void aStrikeSpawnsAnEnergyArcInItsStyle() {
        CombatEngineAPI engine = mock(CombatEngineAPI.class);
        ShipAPI source = mock(ShipAPI.class);
        ShipAPI target = mock(ShipAPI.class);
        Vector2f from = new Vector2f(1f, 2f);
        EmpArcEntityAPI spawned = mock(EmpArcEntityAPI.class);
        when(engine.spawnEmpArc(eq(source), eq(from), eq(source), eq(target), eq(DamageType.ENERGY), eq(30f), eq(60f), eq(500f), any(),
                eq(12f), eq(Color.BLUE), eq(Color.WHITE))).thenReturn(spawned);

        try (MockedStatic<Global> global = Mockito.mockStatic(Global.class)) {
            global.when(Global::getCombatEngine).thenReturn(engine);

            assertSame(spawned, SideArcs.strike(source, from, source, target, 30f, 60f, STYLE));
        }
    }

    @Test
    void aShieldPiercingStrikeSpawnsAShieldPiercingArc() {
        CombatEngineAPI engine = mock(CombatEngineAPI.class);
        ShipAPI source = mock(ShipAPI.class);
        ShipAPI target = mock(ShipAPI.class);
        Vector2f from = new Vector2f();
        EmpArcEntityAPI spawned = mock(EmpArcEntityAPI.class);
        when(engine.spawnEmpArcPierceShields(eq(source), eq(from), eq(target), eq(target), eq(DamageType.ENERGY), eq(1f), eq(150f), eq(500f),
                any(), eq(12f), eq(Color.BLUE), eq(Color.WHITE))).thenReturn(spawned);

        try (MockedStatic<Global> global = Mockito.mockStatic(Global.class)) {
            global.when(Global::getCombatEngine).thenReturn(engine);

            assertSame(spawned, SideArcs.strikeThroughShields(source, from, target, target, 1f, 150f, STYLE));
        }
    }

    @Test
    void outsideCombatNothingIsSpawned() {
        try (MockedStatic<Global> global = Mockito.mockStatic(Global.class)) {
            global.when(Global::getCombatEngine).thenReturn(null);

            assertNull(SideArcs.strike(mock(ShipAPI.class), new Vector2f(), null, mock(ShipAPI.class), 1f, 1f, STYLE));
        }
    }
}
