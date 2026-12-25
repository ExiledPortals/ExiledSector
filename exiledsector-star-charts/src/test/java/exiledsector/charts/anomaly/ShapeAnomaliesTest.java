package exiledsector.charts.anomaly;

import com.fs.starfarer.api.campaign.StarSystemAPI;
import exiledsector.charts.anomaly.magneticstorm.MagneticStorm;
import exiledsector.charts.anomaly.stellarflares.StellarFlares;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class ShapeAnomaliesTest {

    @Test
    void stellarFlaresRefuseASystemWithNoVisibleStar() {
        StarSystemAPI system = mock(StarSystemAPI.class);

        assertThrows(IllegalStateException.class,
                () -> StellarFlares.INSTANCE.shape(new AnomalyLayoutSite(system, List.of(), new Random(4))));
    }

    @Test
    void starAnomaliesForceTheirStarOrSystemTypeAndShapeAnomaliesDoNot() {
        assertEquals("black_hole", StarAnomalies.BLACK_HOLE.primaryStar());
        assertEquals("star_neutron", StarAnomalies.NEUTRON_STAR.primaryStar());
        assertEquals(com.fs.starfarer.api.impl.campaign.procgen.StarSystemGenerator.StarSystemType.NEBULA, DenseNebula.INSTANCE.systemType());
        assertNull(ChartAnomalies.role(StellarFlares.ANOMALY_ID, StarRule.class));
        assertNull(ChartAnomalies.role(MagneticStorm.ANOMALY_ID, StarRule.class));
        assertSame(StarAnomalies.BLACK_HOLE, ChartAnomalies.role(StarAnomalies.BLACK_HOLE.id(), StarRule.class));
    }
}
