package exiledsector.charts.anomaly.convoy;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.CampaignClockAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.comm.IntelManagerAPI;
import exiledsector.charts.ChartIds;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConvoyScriptTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private ConvoySystem convoySystem;
    private CampaignClockAPI clock;
    private CampaignFleetAPI playerFleet;
    private IntelManagerAPI intelManager;
    private float elapsedDays;

    @BeforeEach
    void setUp() {
        convoySystem = new ConvoySystem(5);
        clock = game.clock();
        when(clock.convertToDays(anyFloat())).thenAnswer(invocation -> invocation.getArgument(0));
        when(clock.getTimestamp()).thenReturn(1000L);
        when(clock.getElapsedDaysSince(anyLong())).thenAnswer(invocation -> elapsedDays);
        when(clock.getSecondsPerDay()).thenReturn(10f);
        intelManager = game.intelManager();
        when(game.sector().getStarSystem(ChartIds.systemId(ConvoySystem.RUN_ID))).thenReturn(convoySystem.system);
        playerFleet = game.playerFleet();
        ChartRuns.store(new ChartRun(ConvoySystem.RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1));
        SupplyConvoy.INSTANCE.generate(convoySystem.site(ChartGenContext.none()));
    }

    private ConvoyState convoy() {
        return convoySystem.script().convoys().get(0);
    }

    @Test
    void anInterdictionPulseThatReachesTheConvoyHoldsItAndTurnsItHostile() {
        ConvoyScript script = convoySystem.script();
        CampaignFleetAPI convoyFleet = convoySystem.fleet(convoy());
        SettingsAPI settings = game.settings();
        when(settings.getMaxSensorRange()).thenReturn(3000);
        StatBonus sensorRange = mock(StatBonus.class);
        when(sensorRange.computeEffective(anyFloat())).thenReturn(1000f);
        when(playerFleet.getSensorRangeMod()).thenReturn(sensorRange);
        when(convoyFleet.getSensorRangeMod()).thenReturn(sensorRange);
        MemoryAPI playerMemory = new Memory();
        when(playerFleet.getMemoryWithoutUpdate()).thenReturn(playerMemory);
        when(playerFleet.getContainingLocation()).thenReturn(convoySystem.system);
        Vector2f convoyFleetAt = convoyFleet.getLocation();
        when(playerFleet.getLocation()).thenReturn(new Vector2f(convoyFleetAt.x + 5000f, convoyFleetAt.y));

        playerMemory.set(MemFlags.JUST_DID_INTERDICTION_PULSE, true);
        script.check(game.sector());
        assertFalse(convoy().isHostile(), "a pulse out of range is no attack");

        elapsedDays = 1f;
        when(playerFleet.getLocation()).thenReturn(new Vector2f(convoyFleetAt.x + 100f, convoyFleetAt.y));
        script.check(game.sector());
        assertTrue(convoy().isHostile());
        script.advance(0.1f);
        verify(convoyFleet).goSlowOneFrame(true);
    }
}
