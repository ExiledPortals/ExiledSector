package exiledsector.compat;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import exiledsector.charts.content.FakeChartContentEngine;
import org.junit.jupiter.api.Test;
import variants_lib.data.CommonStrings;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VariantsLibCompatTest {

    @Test
    void aFleetLeftAloneCarriesTheKeyVariantsLibSkipsEditedFleetsBy() {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        MemoryAPI memory = FakeChartContentEngine.memory();
        when(fleet.getMemoryWithoutUpdate()).thenReturn(memory);

        VariantsLibCompat.leaveFleetAlone(fleet);

        assertTrue(memory.contains(CommonStrings.FLEET_EDITED_MEMKEY));
    }

    @Test
    void theKeyMatchesTheOneVariantsLibDeclares() {
        assertEquals(List.of(), VariantsLibCompat.missingFeatures(VariantsLibCompatTest.class.getClassLoader()));
    }

    @Test
    void aVariantsLibWithoutTheKeyIsReported() {
        List<String> missing = VariantsLibCompat.missingFeatures(new ClassLoader(null) {
        });

        assertEquals(1, missing.size());
        assertTrue(missing.get(0).contains(VariantsLibCompat.FLEET_EDITED_KEY), missing.get(0));
    }
}
