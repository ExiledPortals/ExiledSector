package exiledsector.skills;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.items.drop.HullItemDropSetting;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class SkillTreeSwitchTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private final FleetMemberAPI firstMember = mock(FleetMemberAPI.class);
    private final FleetMemberAPI secondMember = mock(FleetMemberAPI.class);

    @BeforeEach
    void setUp() {
        when(game.playerFleetData().getMembersListCopy()).thenReturn(List.of(firstMember, secondMember));
    }

    private void switchTo(boolean enabled) {
        game.luna().set(SkillTreeSetting.ENABLED_FIELD_ID, enabled);
        SkillTreeSetting.reloadSettings();
    }

    @ParameterizedTest(name = "switching to {0}")
    @ValueSource(booleans = {true, false})
    void switchingMarksEveryPlayerShipForAStatUpdate(boolean target) {
        switchTo(!target);
        clearInvocations(firstMember, secondMember, game.playerFleetData());

        switchTo(target);

        assertEquals(target, SkillTreeSetting.enabled());
        verify(firstMember, atLeastOnce()).setStatUpdateNeeded(true);
        verify(secondMember, atLeastOnce()).setStatUpdateNeeded(true);
        verify(game.playerFleetData(), atLeastOnce()).setSyncNeeded();
    }

    @Test
    void reloadingTheSameValueLeavesTheFleetAlone() {
        switchTo(true);

        verify(firstMember, never()).setStatUpdateNeeded(anyBoolean());
        verify(game.playerFleetData(), never()).setSyncNeeded();
    }

    @Test
    void changingOnlyTheUnlockLevelLeavesTheFleetAlone() {
        game.luna().set(HullItemDropSetting.UNLOCK_LEVEL_FIELD_ID, 5);

        HullItemDropSetting.reloadSettings();

        assertEquals(5, HullItemDropSetting.unlockLevel());
        verify(firstMember, never()).setStatUpdateNeeded(anyBoolean());
        verify(game.playerFleetData(), never()).setSyncNeeded();
    }

    @Test
    void switchingWithoutASectorOnlyUpdatesTheSetting() {
        game.global().when(Global::getSector).thenReturn(null);

        assertDoesNotThrow(() -> switchTo(false));

        assertFalse(SkillTreeSetting.enabled());
        verify(game.playerFleetData(), never()).setSyncNeeded();
    }
}
