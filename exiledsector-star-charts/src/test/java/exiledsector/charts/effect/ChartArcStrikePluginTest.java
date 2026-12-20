package exiledsector.charts.effect;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class ChartArcStrikePluginTest {

    private static final float EMP = 800f;

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private CombatEngineAPI engine;
    private ShipAPI playerShip;

    @BeforeEach
    void setUp() {
        engine = game.engine();
        playerShip = ship(ChartBattlePlugin.PLAYER_OWNER);
        game.combat().inCampaign().add(ship(ChartBattlePlugin.ENEMY_OWNER), playerShip);
    }

    @Test
    void everyIntervalAShieldPiercingEmpOnlyArcStrikesAPlayerSideShip() {
        ionize();
        ChartArcStrikePlugin plugin = initialised();

        plugin.advance(ChartArcStrikePlugin.INTERVAL_SECONDS - 1f, List.of());
        verifyStrikes(0);
        plugin.advance(1f, List.of());
        plugin.advance(ChartArcStrikePlugin.INTERVAL_SECONDS, List.of());
        verifyStrikes(2);
        verify(engine, never()).spawnEmpArc(any(), any(), any(), any(), any(), anyFloat(), anyFloat(), anyFloat(), anyString(), anyFloat(), any(), any());
    }

    @Test
    void noArcsStrikeOutsideAnIonizedChart() {
        ChartArcStrikePlugin outside = initialised();
        outside.advance(ChartArcStrikePlugin.INTERVAL_SECONDS * 2f, List.of());

        verifyStrikes(0);
    }

    private static void ionize() {
        ChartPlayerModifiers.setBattleRules(new ChartBattleRules(0, false, false, EMP, 0f, 0f));
    }

    @Test
    void onlyPlayerSideShipsThatAreNotShuttlePodsAreTargets() {
        ShipAPI enemy = ship(ChartBattlePlugin.ENEMY_OWNER);
        ShipAPI shuttlePod = ship(ChartBattlePlugin.PLAYER_OWNER);
        when(shuttlePod.isShuttlePod()).thenReturn(true);

        assertTrue(ChartArcStrikePlugin.canBeStruck(playerShip));
        assertFalse(ChartArcStrikePlugin.canBeStruck(enemy));
        assertFalse(ChartArcStrikePlugin.canBeStruck(shuttlePod));
        assertSame(playerShip, ChartArcStrikePlugin.pickTarget(List.of(enemy, shuttlePod, playerShip), new Random(1L)));
    }

    private void verifyStrikes(int strikes) {
        verify(engine, times(strikes)).spawnEmpArcPierceShields(isNull(), any(Vector2f.class), isNull(), eq((CombatEntityAPI) playerShip),
                eq(DamageType.ENERGY), eq(0f), eq(EMP), anyFloat(), anyString(), anyFloat(), any(Color.class), any(Color.class));
    }

    private ChartArcStrikePlugin initialised() {
        ChartArcStrikePlugin plugin = new ChartArcStrikePlugin(new Random(1L));
        plugin.init(engine);
        return plugin;
    }

    private static ShipAPI ship(int owner) {
        return TestShip.ship().owner(owner).build();
    }
}
