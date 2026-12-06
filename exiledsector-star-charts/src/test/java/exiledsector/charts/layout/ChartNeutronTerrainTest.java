package exiledsector.charts.layout;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.impl.campaign.terrain.BaseTerrain;
import com.fs.starfarer.api.impl.campaign.terrain.FlareManager;
import com.fs.starfarer.api.impl.campaign.terrain.StarCoronaTerrainPlugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.lwjgl.util.vector.Vector2f;

import java.lang.reflect.Field;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChartNeutronTerrainTest {

    private interface IntensityRead {
        void verifyReadAt(BaseTerrain terrain, Vector2f point);
    }

    static Stream<Arguments> neutronTerrains() {
        return Stream.of(
                arguments("pulsar beam", (Function<Float, BaseTerrain>) ChartNeutronTerrainTest::beam,
                        (IntensityRead) (terrain, point) -> verify((ChartPulsarBeamTerrainPlugin) terrain).getIntensityAtPoint(point)),
                arguments("neutron corona", (Function<Float, BaseTerrain>) ChartNeutronTerrainTest::corona,
                        (IntensityRead) (terrain, point) -> verify((ChartCoronaTerrainPlugin) terrain, atLeastOnce()).getIntensityAtPoint(point)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("neutronTerrains")
    void theTerrainLeavesEveryFleetButThePlayersAlone(String name, Function<Float, BaseTerrain> terrainAt, IntensityRead intensityRead) {
        CampaignFleetAPI enemy = fleet(false);

        terrainAt.apply(1f).applyEffect(enemy, 1f);

        verify(enemy, never()).getFleetData();
        verify(enemy, never()).setVelocity(anyFloat(), anyFloat());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("neutronTerrains")
    void theTerrainStillReachesThePlayerFleet(String name, Function<Float, BaseTerrain> terrainAt, IntensityRead intensityRead) {
        BaseTerrain terrain = terrainAt.apply(0f);
        CampaignFleetAPI player = fleet(true);

        terrain.applyEffect(player, 1f);

        intensityRead.verifyReadAt(terrain, player.getLocation());
    }

    @Test
    void entitiesThatAreNotFleetsAreIgnored() {
        ChartPulsarBeamTerrainPlugin beam = spy(new ChartPulsarBeamTerrainPlugin());

        beam.applyEffect(mock(SectorEntityToken.class), 1f);

        verify(beam, never()).getIntensityAtPoint(any());
    }

    private static ChartPulsarBeamTerrainPlugin beam(float intensity) {
        ChartPulsarBeamTerrainPlugin beam = spy(new ChartPulsarBeamTerrainPlugin());
        doReturn(intensity).when(beam).getIntensityAtPoint(any());
        return beam;
    }

    private static ChartCoronaTerrainPlugin corona(float intensity) {
        ChartCoronaTerrainPlugin corona = spy(new ChartCoronaTerrainPlugin());
        try {
            Field flares = StarCoronaTerrainPlugin.class.getDeclaredField("flareManager");
            flares.setAccessible(true);
            flares.set(corona, mock(FlareManager.class));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        doReturn(intensity).when(corona).getIntensityAtPoint(any());
        return corona;
    }

    private static CampaignFleetAPI fleet(boolean player) {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        when(fleet.isPlayerFleet()).thenReturn(player);
        when(fleet.getLocation()).thenReturn(new Vector2f(100f, 0f));
        when(fleet.getVelocity()).thenReturn(new Vector2f());
        return fleet;
    }
}
