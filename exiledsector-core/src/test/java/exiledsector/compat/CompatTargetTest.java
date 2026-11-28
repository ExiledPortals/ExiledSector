package exiledsector.compat;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CompatTargetTest {

    private static final String FLAG = "$someone_dead";

    @Test
    void aSectorFlagIsReadFromSectorMemory() {
        SectorAPI sector = mock(SectorAPI.class);
        MemoryAPI memory = mock(MemoryAPI.class);
        when(sector.getMemoryWithoutUpdate()).thenReturn(memory);
        when(memory.getBoolean(FLAG)).thenReturn(true);

        assertTrue(CompatTarget.sectorFlag(sector, FLAG));
        assertFalse(CompatTarget.sectorFlag(sector, "$other_flag"));
    }

    @Test
    void aMissingSectorOrMemoryReadsAsUnset() {
        assertFalse(CompatTarget.sectorFlag(null, FLAG));
        assertFalse(CompatTarget.sectorFlag(mock(SectorAPI.class), FLAG));
    }
}
