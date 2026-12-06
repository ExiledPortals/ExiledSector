package exiledsector.items.hull;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HullUpgradesSwitchTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private final FleetMemberAPI firstMember = mock(FleetMemberAPI.class);
    private final FleetMemberAPI secondMember = mock(FleetMemberAPI.class);

    @BeforeEach
    void setUp() {
        when(game.playerFleetData().getMembersListCopy()).thenReturn(List.of(firstMember, secondMember));
    }

    private void switchTo(Boolean enabled) {
        game.luna().set(HullUpgradesSetting.ENABLED_FIELD_ID, enabled);
        HullUpgradesSetting.reloadSettings();
    }

    @Test
    void switchingOffMarksEveryPlayerShipForAStatUpdate() {
        switchTo(false);

        assertFalse(HullUpgradesSetting.enabled());
        verify(firstMember).setStatUpdateNeeded(true);
        verify(secondMember).setStatUpdateNeeded(true);
        verify(game.playerFleetData()).setSyncNeeded();
    }

    @Test
    void switchingBackOnMarksEveryPlayerShipForAStatUpdate() {
        switchTo(false);
        clearInvocations(firstMember, secondMember, game.playerFleetData());

        switchTo(true);

        assertTrue(HullUpgradesSetting.enabled());
        verify(firstMember).setStatUpdateNeeded(true);
        verify(secondMember).setStatUpdateNeeded(true);
        verify(game.playerFleetData()).setSyncNeeded();
    }

    @Test
    void reloadingTheSameValueLeavesTheFleetAlone() {
        switchTo(true);

        verify(firstMember, never()).setStatUpdateNeeded(anyBoolean());
        verify(game.playerFleetData(), never()).setSyncNeeded();
    }

    @Test
    void changingOnlyTheUnlockLevelLeavesTheFleetAlone() {
        game.luna().set(HullUpgradesSetting.UNLOCK_LEVEL_FIELD_ID, 5);

        switchTo(null);

        assertEquals(5, HullUpgradesSetting.unlockLevel());
        verify(firstMember, never()).setStatUpdateNeeded(anyBoolean());
        verify(game.playerFleetData(), never()).setSyncNeeded();
    }

    @Test
    void switchingWithoutASectorOnlyUpdatesTheSetting() {
        game.global().when(Global::getSector).thenReturn(null);

        assertDoesNotThrow(() -> switchTo(false));

        assertFalse(HullUpgradesSetting.enabled());
        verify(game.playerFleetData(), never()).setSyncNeeded();
    }
}
