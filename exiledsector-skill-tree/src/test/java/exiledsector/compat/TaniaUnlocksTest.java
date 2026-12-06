package exiledsector.compat;

import exiledsector.skills.unlock.SkillTypeUnlockStatus;
import exiledsector.skills.unlock.UnlockCondition;
import exiledsector.skills.unlock.UnlockConditionOverrides;
import exiledsector.skills.unlock.UnlockConditionType;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class TaniaUnlocksTest {

    private static final List<UnlockCondition> BLOOD_TRAIL_GATE = List.of(UnlockCondition.modGate(UnlockConditionType.TANIA_BLOOD_TRAIL_DEFEATED));
    private static final List<UnlockCondition> FROST_FIRE_GATE = List.of(UnlockCondition.modGate(UnlockConditionType.TANIA_FROST_FIRE_DEFEATED));
    private static final List<UnlockCondition> LAST_STRIVE_GATE = List.of(UnlockCondition.modGate(UnlockConditionType.TANIA_LAST_STRIVE_COMPLETED));
    private static final List<List<UnlockCondition>> ALL_GATES = List.of(BLOOD_TRAIL_GATE, FROST_FIRE_GATE, LAST_STRIVE_GATE);

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() {
        game.enableMods(TaniaCompat.MOD_ID);
    }

    @Test
    void eachNodeStaysLockedUntilItsOwnMissionIsDone() {
        ALL_GATES.forEach(gate -> assertTrue(SkillTypeUnlockStatus.isLocked(gate, null)));

        game.memory().set(TaniaUnlocks.BLOOD_TRAIL_DEFEATED_FLAG, true);
        assertFalse(SkillTypeUnlockStatus.isLocked(BLOOD_TRAIL_GATE, null));
        assertTrue(SkillTypeUnlockStatus.isLocked(FROST_FIRE_GATE, null));
        assertTrue(SkillTypeUnlockStatus.isLocked(LAST_STRIVE_GATE, null));

        game.memory().set(TaniaUnlocks.FROST_FIRE_DEFEATED_FLAG, true);
        assertFalse(SkillTypeUnlockStatus.isLocked(FROST_FIRE_GATE, null));
        assertTrue(SkillTypeUnlockStatus.isLocked(LAST_STRIVE_GATE, null));

        game.memory().set(TaniaUnlocks.LAST_STRIVE_COMPLETED_FLAG, true);
        assertFalse(SkillTypeUnlockStatus.isLocked(LAST_STRIVE_GATE, null));
    }

    @Test
    void withoutTaniaInstalledEveryMissionGateIsOpen() {
        when(game.modManager().isModEnabled(TaniaCompat.MOD_ID)).thenReturn(false);

        ALL_GATES.forEach(gate -> assertFalse(SkillTypeUnlockStatus.isLocked(gate, null)));
    }

    @Test
    void theGameStateUnlockSettingOpensEveryMissionGate() {
        game.luna().set(UnlockConditionOverrides.DISABLE_MEMORY_FLAG_FIELD_ID, true);

        ALL_GATES.forEach(gate -> assertFalse(SkillTypeUnlockStatus.isLocked(gate, null)));
    }
}
