package exiledsector.skills.unlock;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CharacterDataAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import exiledsector.compat.NightcrossCompat;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

class SkillTypeUnlockStatusTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private SectorAPI sector;
    private CharacterDataAPI playerCharacter;

    @BeforeEach
    void setUp() {
        sector = game.sector();
        playerCharacter = mock(CharacterDataAPI.class);
        when(sector.getCharacterData()).thenReturn(playerCharacter);
    }

    private static SkillType typeWithConditions(UnlockCondition... conditions) {
        return TestTrees.type("t", "T", SkillTier.NOTABLE).unlockConditions(List.of(conditions)).build();
    }

    private static ShipSkillData dataAtLevel(int level) {
        ShipSkillData data = new ShipSkillData();
        for (int i = 0; i < level; i++) {
            data.incrementLevel();
        }
        return data;
    }

    @Test
    void nodeWithNoConditionsIsNeverLocked() {
        SkillType type = typeWithConditions();

        assertFalse(SkillTypeUnlockStatus.isLocked(type, new ShipSkillData()));
        game.global().verify(Global::getSector, never());
    }

    @Test
    void aNodeBlueprintLocksTheNodeUntilThePlayerLearnsIt() {
        SkillType type = typeWithConditions(UnlockCondition.blueprint(BlueprintCategory.NODE, "rationing"));

        assertTrue(SkillTypeUnlockStatus.isLocked(type, new ShipSkillData()));
        game.memory().set("$exiledSector_nodeBlueprint_rationing", true);
        assertFalse(SkillTypeUnlockStatus.isLocked(type, new ShipSkillData()));
    }

    @Test
    void aNodeBlueprintNeverChecksHullModKnowledge() {
        SkillType type = typeWithConditions(UnlockCondition.blueprint(BlueprintCategory.NODE, "rationing"));
        when(playerCharacter.knowsHullMod("rationing")).thenReturn(true);

        assertTrue(SkillTypeUnlockStatus.isLocked(type, new ShipSkillData()));
    }

    @Test
    void aBlueprintFromAModThatIsNotInstalledNeverLocks() {
        game.hullMod("escort_package");
        SkillType missingMod = typeWithConditions(UnlockCondition.blueprint(BlueprintCategory.HULLMOD, "mhmods_hullfoam"));
        SkillType loadedMod = typeWithConditions(UnlockCondition.blueprint(BlueprintCategory.HULLMOD, "escort_package"));

        assertFalse(SkillTypeUnlockStatus.isLocked(missingMod, new ShipSkillData()));
        assertTrue(SkillTypeUnlockStatus.isLocked(loadedMod, new ShipSkillData()));
    }

    private void stubCharacterStat(String statId, float flatBonus) {
        PersonAPI person = mock(PersonAPI.class);
        MutableCharacterStatsAPI stats = mock(MutableCharacterStatsAPI.class);
        DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);
        StatBonus mod = mock(StatBonus.class);
        when(playerCharacter.getPerson()).thenReturn(person);
        when(person.getStats()).thenReturn(stats);
        when(stats.getDynamic()).thenReturn(dynamic);
        when(dynamic.getMod(statId)).thenReturn(mod);
        when(mod.getFlatBonus()).thenReturn(flatBonus);
    }

    static Stream<Arguments> conditionKinds() {
        BiConsumer<SkillTypeUnlockStatusTest, Boolean> knowsBlueprint =
                (test, satisfied) -> when(test.playerCharacter.knowsHullMod("escort_package")).thenReturn(satisfied);
        BiConsumer<SkillTypeUnlockStatusTest, Boolean> hasStat = (test, satisfied) -> test.stubCharacterStat("has_neural_link", satisfied ? 1f : 0f);
        BiConsumer<SkillTypeUnlockStatusTest, Boolean> hasFlag = (test, satisfied) -> test.game.memory().set("$playerCanUseGates", satisfied);
        return Stream.of(
                Arguments.of("hull mod blueprint known", UnlockCondition.blueprint(BlueprintCategory.HULLMOD, "escort_package"), knowsBlueprint, true),
                Arguments.of("hull mod blueprint unknown", UnlockCondition.blueprint(BlueprintCategory.HULLMOD, "escort_package"), knowsBlueprint, false),
                Arguments.of("character stat active", UnlockCondition.characterStat("has_neural_link"), hasStat, true),
                Arguments.of("character stat inactive", UnlockCondition.characterStat("has_neural_link"), hasStat, false),
                Arguments.of("memory flag set", UnlockCondition.memoryFlag("$playerCanUseGates"), hasFlag, true),
                Arguments.of("memory flag unset", UnlockCondition.memoryFlag("$playerCanUseGates"), hasFlag, false));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("conditionKinds")
    void aConditionUnlocksTheNodeOnlyWhileItIsSatisfied(String caseName, UnlockCondition condition,
                                                        BiConsumer<SkillTypeUnlockStatusTest, Boolean> satisfy, boolean satisfied) {
        SkillType type = typeWithConditions(condition);
        satisfy.accept(this, satisfied);

        assertEquals(!satisfied, SkillTypeUnlockStatus.isLocked(type, new ShipSkillData()));
    }

    @Test
    void minShipLevelUnlocksOnceTheShipReachesThatLevel() {
        SkillType type = typeWithConditions(UnlockCondition.minShipLevel(3));

        assertTrue(SkillTypeUnlockStatus.isLocked(type, dataAtLevel(2)));
        assertFalse(SkillTypeUnlockStatus.isLocked(type, dataAtLevel(3)));
        assertFalse(SkillTypeUnlockStatus.isLocked(type, dataAtLevel(4)));
    }

    @Test
    void multipleConditionsAreOrredTogether() {
        SkillType type = typeWithConditions(
                UnlockCondition.blueprint(BlueprintCategory.HULLMOD, "neural_interface"),
                UnlockCondition.characterStat("has_neural_link"));
        when(playerCharacter.knowsHullMod("neural_interface")).thenReturn(false);
        stubCharacterStat("has_neural_link", 1f);

        assertFalse(SkillTypeUnlockStatus.isLocked(type, new ShipSkillData()));
    }

    @Test
    void lockedWhenNoneOfSeveralConditionsAreSatisfied() {
        SkillType type = typeWithConditions(
                UnlockCondition.blueprint(BlueprintCategory.HULLMOD, "neural_interface"),
                UnlockCondition.characterStat("has_neural_link"));
        when(playerCharacter.knowsHullMod("neural_interface")).thenReturn(false);
        stubCharacterStat("has_neural_link", 0f);

        assertTrue(SkillTypeUnlockStatus.isLocked(type, new ShipSkillData()));
    }

    @Test
    void failsClosedForTheFailingConditionWhenLookupThrows() {
        SkillType type = typeWithConditions(UnlockCondition.blueprint(BlueprintCategory.HULLMOD, "escort_package"));
        when(sector.getCharacterData()).thenThrow(new RuntimeException("boom"));

        assertTrue(SkillTypeUnlockStatus.isLocked(type, new ShipSkillData()));
    }

    @Test
    void aFailingConditionDoesNotPreventAnotherConditionFromUnlockingTheNode() {
        SkillType type = typeWithConditions(
                UnlockCondition.blueprint(BlueprintCategory.HULLMOD, "escort_package"),
                UnlockCondition.memoryFlag("$playerCanUseGates"));
        when(playerCharacter.knowsHullMod("escort_package")).thenThrow(new RuntimeException("boom"));
        game.memory().set("$playerCanUseGates", true);

        assertFalse(SkillTypeUnlockStatus.isLocked(type, new ShipSkillData()));
    }

    @Test
    void disablingABlueprintOverrideUnlocksTheNodeWithoutQueryingTheRealBlueprint() {
        SkillType type = typeWithConditions(UnlockCondition.blueprint(BlueprintCategory.HULLMOD, "escort_package"));
        game.luna().set("exiledSector_disableBlueprintUnlock", true);

        assertFalse(SkillTypeUnlockStatus.isLocked(type, new ShipSkillData()));
        game.global().verify(Global::getSector, never());
    }

    @Test
    void disablingOneConditionTypesOverrideDoesNotAffectAnother() {
        SkillType type = typeWithConditions(UnlockCondition.characterStat("has_neural_link"));
        game.luna().set("exiledSector_disableBlueprintUnlock", true);
        stubCharacterStat("has_neural_link", 0f);

        assertTrue(SkillTypeUnlockStatus.isLocked(type, new ShipSkillData()));
    }

    @Test
    void isHiddenIsFalseForAnUnlockedNode() {
        SkillType type = typeWithConditions(UnlockCondition.blueprint(BlueprintCategory.HULLMOD, "escort_package"));
        when(playerCharacter.knowsHullMod("escort_package")).thenReturn(true);

        assertFalse(SkillTypeUnlockStatus.isHidden(type, new ShipSkillData()));
    }

    @Test
    void isHiddenIsTrueForALockedNodeByDefault() {
        SkillType type = typeWithConditions(UnlockCondition.blueprint(BlueprintCategory.HULLMOD, "escort_package"));
        when(playerCharacter.knowsHullMod("escort_package")).thenReturn(false);

        assertTrue(SkillTypeUnlockStatus.isHidden(type, new ShipSkillData()));
    }

    @Test
    void isHiddenIsFalseForALockedNodeWhenShowHiddenNodesByDefaultIsEnabled() {
        SkillType type = typeWithConditions(UnlockCondition.blueprint(BlueprintCategory.HULLMOD, "escort_package"));
        when(playerCharacter.knowsHullMod("escort_package")).thenReturn(false);
        game.luna().set("exiledSector_showHiddenNodesByDefault", true);

        assertFalse(SkillTypeUnlockStatus.isHidden(type, new ShipSkillData()));
        assertTrue(SkillTypeUnlockStatus.isLocked(type, new ShipSkillData()));
    }

    @Test
    void aModGateThatFailsToCheckFallsBackOpenButAVanillaConditionStaysLocked() {
        game.enableMods(NightcrossCompat.MOD_ID);
        when(sector.getMemoryWithoutUpdate()).thenThrow(new IllegalStateException("memory gone"));

        assertFalse(SkillTypeUnlockStatus.isLocked(typeWithConditions(UnlockCondition.modGate(UnlockConditionType.NIGHTCROSS_EXISTENTIAL_THREAT_DEFEATED)), null));
        assertFalse(SkillTypeUnlockStatus.isLocked(typeWithConditions(UnlockCondition.anchorFound("nightcross")), null));
        assertTrue(SkillTypeUnlockStatus.isLocked(typeWithConditions(UnlockCondition.memoryFlag("someFlag")), null));
    }

    @Test
    void everyModGateFailsOpenAndEveryConditionHasAnOverride() {
        for (UnlockConditionType type : UnlockConditionType.values()) {
            assertNotNull(type.overrideFieldId(), type.name());
            assertEquals(type.isModGate(), type.failsOpen(), type.name());
            if (type.isModGate() && !type.takesVolume()) {
                assertSame(type, UnlockCondition.modGate(type).getType());
            }
        }
        assertThrows(IllegalArgumentException.class, () -> UnlockCondition.modGate(UnlockConditionType.MEMORY_FLAG));
        assertThrows(IllegalArgumentException.class, () -> UnlockCondition.modGate(UnlockConditionType.ANCHOR_FOUND));
        assertSame(UnlockConditionType.ANCHOR_FOUND, UnlockCondition.anchorFound("nightcross").getType());
    }
}
