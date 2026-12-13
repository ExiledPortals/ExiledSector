package exiledsector.compat;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetInflater;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import exiledsector.testkit.TestFleet;
import org.junit.jupiter.api.Test;
import variants_lib.data.CommonStrings;
import variants_lib.scripts.VariantsLibFleetInflater;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class VariantsLibCompatTest {

    private static CampaignFleetAPI fleetInflatedBy(FleetInflater inflater) {
        CampaignFleetAPI fleet = TestFleet.fleet().build();
        when(fleet.getInflater()).thenReturn(inflater);
        return fleet;
    }

    @Test
    void aFleetLeftAloneCarriesTheKeyVariantsLibSkipsEditedFleetsBy() {
        CampaignFleetAPI fleet = TestFleet.fleet().build();

        VariantsLibCompat.leaveFleetAlone(fleet);

        assertTrue(fleet.getMemoryWithoutUpdate().contains(CommonStrings.FLEET_EDITED_MEMKEY));
    }

    @Test
    void theKeysMatchTheOnesVariantsLibDeclares() {
        assertEquals(List.of(), VariantsLibCompat.missingFeatures(VariantsLibCompatTest.class.getClassLoader()));
    }

    @Test
    void aVariantsLibWithoutTheKeysIsReported() {
        List<String> missing = VariantsLibCompat.missingFeatures(new ClassLoader(null) {
        });

        assertEquals(2, missing.size());
        assertTrue(missing.get(0).contains(VariantsLibCompat.FLEET_EDITED_KEY), missing.get(0));
        assertTrue(missing.get(1).contains(VariantsLibCompat.NO_AUTOFIT_APPLIED_KEY), missing.get(1));
    }

    @Test
    void aFleetHoldingAVariantsLibInflaterFitsWithoutAutofit() {
        assertTrue(VariantsLibCompat.fitsWithoutAutofit(fleetInflatedBy(new VariantsLibFleetInflater())));
    }

    @Test
    void aFleetVariantsLibMarkedAsFittedWithoutAutofitFitsWithoutAutofit() {
        CampaignFleetAPI fleet = fleetInflatedBy(null);
        fleet.getMemoryWithoutUpdate().set(CommonStrings.NO_AUTOFIT_APPLIED, true);

        assertTrue(VariantsLibCompat.fitsWithoutAutofit(fleet));
    }

    @Test
    void anyOtherFleetIsAutofit() {
        assertFalse(VariantsLibCompat.fitsWithoutAutofit(fleetInflatedBy(new DefaultFleetInflater(new DefaultFleetInflaterParams()))));
        assertFalse(VariantsLibCompat.fitsWithoutAutofit(fleetInflatedBy(null)));
    }
}
