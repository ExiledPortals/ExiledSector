package exiledsector.skills.integration;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IntegrationHoldSettingTest {

    @Test
    void holdTimeNeverDropsBelowOneSecond() {
        assertEquals(1f, IntegrationHoldSetting.clamp(0.2f));
        assertEquals(1f, IntegrationHoldSetting.clamp(-5f));
        assertEquals(4.5f, IntegrationHoldSetting.clamp(4.5f));
        assertEquals(IntegrationHoldSetting.DEFAULT_SECONDS, IntegrationHoldSetting.clamp(Float.NaN));
    }
}
