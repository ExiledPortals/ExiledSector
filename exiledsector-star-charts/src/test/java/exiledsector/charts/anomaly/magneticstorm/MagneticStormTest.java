package exiledsector.charts.anomaly.magneticstorm;

import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.impl.campaign.ids.Terrain;
import exiledsector.charts.anomaly.AnomalyLayoutSite;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MagneticStormTest {

    private static PlanetAPI star(boolean blackHole) {
        PlanetAPI star = mock(PlanetAPI.class);
        when(star.isBlackHole()).thenReturn(blackHole);
        return star;
    }

    private static StarSystemAPI systemWithFourWorlds(PlanetAPI star) {
        StarSystemAPI system = mock(StarSystemAPI.class);
        when(star.isStar()).thenReturn(true);
        when(star.getRadius()).thenReturn(500f);
        List<PlanetAPI> planets = new ArrayList<>(List.of(star));
        for (int world = 0; world < 4; world++) {
            PlanetAPI planet = mock(PlanetAPI.class);
            when(planet.getRadius()).thenReturn(120f);
            planets.add(planet);
        }
        when(system.getPlanets()).thenReturn(planets);
        return system;
    }

    @Test
    void theStarFieldRingsTheFirstStarThatIsNotABlackHole() {
        PlanetAPI blackHole = star(true);
        PlanetAPI companion = star(false);

        assertSame(companion, MagneticStorm.fieldStar(List.of(blackHole, companion)));
    }

    @Test
    void aBlackHoleOrAnEmptyCentreGetsNoStarField() {
        assertNull(MagneticStorm.fieldStar(List.of(star(true))));
        assertNull(MagneticStorm.fieldStar(List.of()));
    }

    @Test
    void aMagneticStormWrapsTheStarAndUpToThreeWorlds() {
        PlanetAPI star = mock(PlanetAPI.class);
        StarSystemAPI system = systemWithFourWorlds(star);
        List<String> terrainAdded = new ArrayList<>();
        when(system.addTerrain(anyString(), any())).thenAnswer(invocation -> {
            terrainAdded.add(invocation.getArgument(0));
            return mock(SectorEntityToken.class);
        });

        MagneticStorm.INSTANCE.shape(new AnomalyLayoutSite(system, List.of(star), new Random(4)));

        assertEquals(1 + MagneticStorm.MAX_WORLDS, terrainAdded.size());
        assertTrue(terrainAdded.stream().allMatch(Terrain.MAGNETIC_FIELD::equals));
    }

    @Test
    void aMagneticStormInAMultiStarSystemFollowsThePrimaryStarNotTheCentre() {
        PlanetAPI star = mock(PlanetAPI.class);
        StarSystemAPI system = systemWithFourWorlds(star);
        List<SectorEntityToken> fields = new ArrayList<>();
        when(system.addTerrain(eq(Terrain.MAGNETIC_FIELD), any())).thenAnswer(invocation -> {
            SectorEntityToken field = mock(SectorEntityToken.class);
            fields.add(field);
            return field;
        });

        MagneticStorm.INSTANCE.shape(new AnomalyLayoutSite(system, List.of(star, mock(PlanetAPI.class)), new Random(4)));

        verify(fields.get(0)).setCircularOrbit(star, 0, 0, 100);
    }
}
