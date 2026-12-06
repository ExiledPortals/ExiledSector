package exiledsector.compat;

import exiledsector.skills.unlock.SkillTypeUnlockStatus;
import exiledsector.skills.unlock.UnlockCondition;
import exiledsector.skills.unlock.UnlockConditionOverrides;
import exiledsector.skills.unlock.UnlockConditionType;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;

class ModGateUnlockTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    static Stream<Arguments> modGates() {
        return Stream.of(
                Arguments.of(UnlockCondition.modGate(UnlockConditionType.RAT_PLAYER_EXOSHIP), RandomAssortmentCompat.MOD_ID),
                Arguments.of(UnlockCondition.modGate(UnlockConditionType.RAT_SINGULARITY_DEFEATED), RandomAssortmentCompat.MOD_ID),
                Arguments.of(UnlockCondition.modGate(UnlockConditionType.NIGHTCROSS_EXISTENTIAL_THREAT_DEFEATED), NightcrossCompat.MOD_ID),
                Arguments.of(UnlockCondition.modGate(UnlockConditionType.NIGHTCROSS_ANCIENT_PROTOTYPE_FOUND), NightcrossCompat.MOD_ID),
                Arguments.of(UnlockCondition.modGate(UnlockConditionType.LOST_SECTOR_FROZEN_HEART_VISITED), LostSectorCompat.MOD_IDS.get(0)),
                Arguments.of(UnlockCondition.modGate(UnlockConditionType.TANIA_BLOOD_TRAIL_DEFEATED), TaniaCompat.MOD_ID),
                Arguments.of(UnlockCondition.modGate(UnlockConditionType.TANIA_FROST_FIRE_DEFEATED), TaniaCompat.MOD_ID),
                Arguments.of(UnlockCondition.modGate(UnlockConditionType.TANIA_LAST_STRIVE_COMPLETED), TaniaCompat.MOD_ID),
                Arguments.of(UnlockCondition.anchorFound("nightcross"), NightcrossCompat.MOD_ID));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("modGates")
    void withoutItsModInstalledAModGateIsOpen(UnlockCondition gate, String modId) {
        assertFalse(game.modManager().isModEnabled(modId));
        assertFalse(SkillTypeUnlockStatus.isLocked(List.of(gate), null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("modGates")
    void theGameStateOverrideOpensAModGateWhileItsModIsInstalled(UnlockCondition gate, String modId) {
        game.enableMods(modId);
        game.luna().set(UnlockConditionOverrides.DISABLE_MEMORY_FLAG_FIELD_ID, true);

        assertFalse(SkillTypeUnlockStatus.isLocked(List.of(gate), null));
    }
}
