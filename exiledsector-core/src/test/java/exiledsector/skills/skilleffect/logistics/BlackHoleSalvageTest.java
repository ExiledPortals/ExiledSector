package exiledsector.skills.skilleffect.logistics;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BlackHoleSalvageTest {

    @Test
    void aMissingFleetHasNoBonus() {
        assertEquals(0f, BlackHoleSalvage.hullItemPercent((CampaignFleetAPI) null));
    }
}
