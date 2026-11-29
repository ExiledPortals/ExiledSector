package exiledsector.ui;

import exiledsector.ExiledSectorModPlugin;
import exiledsector.compat.SecretsOfTheFrontierVolumes;
import exiledsector.ui.cargo.ItemAnimationSetting;
import exiledsector.charts.StarChartSettings;
import exiledsector.i18n.I18n;
import exiledsector.i18n.LanguageSetting;
import exiledsector.i18n.PseudoLeaks;
import exiledsector.i18n.PseudoLocale;
import exiledsector.i18n.RealCatalogue;
import exiledsector.skills.IntegrationCostSetting;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.npc.NpcTreeConfig;
import exiledsector.skills.npc.NpcTreeSize;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.tags.VolumeToggles;
import exiledsector.items.hull.HullUpgradesSetting;
import exiledsector.items.subroutine.UniqueSubroutinesSetting;
import exiledsector.ui.inspect.NpcInspectConfig;
import exiledsector.ui.refit.RefitButtonConfig;
import lunalib.lunaSettings.LunaSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;

class ExiledSectorSettingsTest {

    private MockedStatic<LunaSettings.SettingsCreator> settingsCreatorMock;
    private MockedStatic<LunaSettings> lunaSettingsMock;
    private final List<String> registeredTexts = new ArrayList<>();
    private final Map<String, List<String>> headersByTab = new LinkedHashMap<>();

    @BeforeEach
    void setUp() {
        lunaSettingsMock = Mockito.mockStatic(LunaSettings.class, invocation -> null);
        settingsCreatorMock = Mockito.mockStatic(LunaSettings.SettingsCreator.class, invocation -> {
            int argumentCount = invocation.getArguments().length;
            if (argumentCount > 1 && !invocation.getMethod().getName().equals("refresh")) {
                List<String> tabHeaders = headersByTab.computeIfAbsent(invocation.getArgument(argumentCount - 1), tab -> new ArrayList<>());
                if (invocation.getMethod().getName().equals("addHeader")) {
                    tabHeaders.add(invocation.getArgument(1));
                }
            }
            for (Object argument : invocation.getArguments()) {
                if (argument instanceof String text) {
                    registeredTexts.add(text);
                }
            }
            return Mockito.RETURNS_DEFAULTS.answer(invocation);
        });
        ExiledSectorSettings.registerLanguage();
        ExiledSectorSettings.register(ExiledSectorModPlugin.DOMAINS);
    }

    @AfterEach
    void tearDown() {
        settingsCreatorMock.close();
        lunaSettingsMock.close();
    }

    @Test
    void registersTheNpcTreeSizePercentagesOnTheNpcTab() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addInt(eq("exiledSector"),
                eq(NpcTreeSize.MIN_PERCENT_FIELD_ID), anyString(), anyString(),
                eq(NpcTreeSize.DEFAULT_MIN_PERCENT), eq(NpcTreeSize.LOWEST_PERCENT), eq(NpcTreeSize.HIGHEST_PERCENT),
                eq(SkillTreeSettings.npcTab())));
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addInt(eq("exiledSector"),
                eq(NpcTreeSize.MAX_PERCENT_FIELD_ID), anyString(), anyString(),
                eq(NpcTreeSize.DEFAULT_MAX_PERCENT), eq(NpcTreeSize.LOWEST_PERCENT), eq(NpcTreeSize.HIGHEST_PERCENT),
                eq(SkillTreeSettings.npcTab())));
    }

    @Test
    void registersTheNpcTreeTogglesOnTheNpcTab() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addBoolean(eq("exiledSector"),
                eq(NpcTreeConfig.ENABLED_FIELD_ID), anyString(), anyString(), eq(true), eq(SkillTreeSettings.npcTab())));
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addBoolean(eq("exiledSector"),
                eq(NpcTreeConfig.OFFICERED_SHIPS_FIELD_ID), anyString(), anyString(), eq(true), eq(SkillTreeSettings.npcTab())));
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addBoolean(eq("exiledSector"),
                eq(NpcTreeConfig.FLAGSHIP_FIELD_ID), anyString(), anyString(), eq(true), eq(SkillTreeSettings.npcTab())));
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addInt(eq("exiledSector"),
                eq(NpcTreeConfig.OTHER_SHIP_CHANCE_FIELD_ID), anyString(), anyString(), eq(30), eq(0), eq(100),
                eq(SkillTreeSettings.npcTab())));
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addBoolean(eq("exiledSector"),
                eq(NpcTreeConfig.STATIONS_FIELD_ID), anyString(), anyString(), eq(true), eq(SkillTreeSettings.npcTab())));
    }

    @Test
    void registersTheNpcLevelModeAndRecoveryFallbacksOnTheNpcTab() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addRadio(eq("exiledSector"), eq(NpcTreeConfig.LEVEL_MODE_FIELD_ID),
                anyString(), anyString(), eq(NpcTreeConfig.YOUR_SHIPS), eq("Your Ships,Fixed Range"), eq(SkillTreeSettings.npcTab())));
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addInt(eq("exiledSector"),
                eq(NpcTreeConfig.FIXED_MIN_PERCENT_FIELD_ID), anyString(), anyString(), eq(50), eq(0), eq(100),
                eq(SkillTreeSettings.npcTab())));
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addBoolean(eq("exiledSector"),
                eq(NpcTreeConfig.RECOVERED_START_BLANK_FIELD_ID), anyString(), anyString(), eq(false), eq(SkillTreeSettings.npcTab())));
    }

    @Test
    void registersTheBattleDifficultyXpSettingsSwitchedOffWithVanillasCap() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addDouble(eq("exiledSector"),
                eq(ShipLevelConfig.XP_DIFFICULTY_STRENGTH_FIELD_ID), anyString(), anyString(), eq(0.0), eq(0.0), eq(5.0), eq(SkillTreeSettings.skillTreeTab())));
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addDouble(eq("exiledSector"),
                eq(ShipLevelConfig.XP_DIFFICULTY_MAX_MULTIPLIER_FIELD_ID), anyString(), anyString(), eq(6.0), eq(1.0), eq(20.0), eq(SkillTreeSettings.skillTreeTab())));
    }

    @Test
    void registersTheXpGrowthRampSettingsStartingAtLevel35() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addInt(eq("exiledSector"),
                eq(ShipLevelConfig.XP_GROWTH_RAMP_START_LEVEL_FIELD_ID), anyString(), anyString(), eq(35), eq(1), eq(200), eq(SkillTreeSettings.skillTreeTab())));
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addDouble(eq("exiledSector"),
                eq(ShipLevelConfig.XP_GROWTH_RAMP_PERCENT_FIELD_ID), anyString(), anyString(), eq(0.75), eq(0.0), eq(10.0), eq(SkillTreeSettings.skillTreeTab())));
    }

    @Test
    void registersTheSkillTreeToggleSwitchedOnByDefault() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addBoolean(eq("exiledSector"),
                eq(SkillTreeSetting.ENABLED_FIELD_ID), anyString(), anyString(), eq(true), eq(SkillTreeSettings.skillTreeTab())));
    }

    @Test
    void registersTheHullUpgradesToggleSwitchedOnByDefault() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addBoolean(eq("exiledSector"),
                eq(HullUpgradesSetting.ENABLED_FIELD_ID), anyString(), anyString(), eq(true), eq(ExiledSectorSettings.itemsTab())));
    }

    @Test
    void registersTheHullUpgradeAndUniqueSubroutineLevelsDefaultingToFifteen() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addInt(eq("exiledSector"),
                eq(HullUpgradesSetting.UNLOCK_LEVEL_FIELD_ID), anyString(), anyString(), eq(15), eq(1), eq(15), eq(ExiledSectorSettings.itemsTab())));
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addInt(eq("exiledSector"),
                eq(UniqueSubroutinesSetting.UNLOCK_LEVEL_FIELD_ID), anyString(), anyString(), eq(15), eq(1), eq(15), eq(SkillTreeSettings.skillTreeTab())));
    }

    @Test
    void registersTheStarChartsToggleSwitchedOnByDefault() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addBoolean(eq("exiledSector"),
                eq(StarChartSettings.ENABLED_FIELD_ID), anyString(), anyString(), eq(true), eq(StarChartSettings.settingsTab())));
    }

    @Test
    void registersTheLostSectorVolumeToggleDefaultingToAuto() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addRadio(eq("exiledSector"),
                eq(VolumeToggles.LOST_SECTOR_FIELD_ID), anyString(), anyString(), eq(VolumeToggles.AUTO),
                eq(String.join(",", VolumeToggles.OPTIONS)), eq(SkillTreeSettings.skillTreeTab())));
    }

    @Test
    void registersTheRandomAssortmentVolumeToggleDefaultingToAuto() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addRadio(eq("exiledSector"),
                eq(VolumeToggles.RANDOM_ASSORTMENT_FIELD_ID), anyString(), anyString(), eq(VolumeToggles.AUTO),
                eq(String.join(",", VolumeToggles.REQUIRED_MOD_OPTIONS)), eq(SkillTreeSettings.skillTreeTab())));
    }

    @Test
    void registersTheNightcrossVolumeToggleDefaultingToAuto() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addRadio(eq("exiledSector"),
                eq(VolumeToggles.NIGHTCROSS_FIELD_ID), anyString(), anyString(), eq(VolumeToggles.AUTO),
                eq(String.join(",", VolumeToggles.OPTIONS)), eq(SkillTreeSettings.skillTreeTab())));
    }

    @Test
    void registersTheTaniaAreaToggleDefaultingToAuto() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addRadio(eq("exiledSector"),
                eq(VolumeToggles.TANIA_FIELD_ID), anyString(), anyString(), eq(VolumeToggles.AUTO),
                eq(String.join(",", VolumeToggles.REQUIRED_MOD_OPTIONS)), eq(SkillTreeSettings.skillTreeTab())));
    }

    @Test
    void registersTheIxBattlegroupAreaToggleDefaultingToAuto() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addRadio(eq("exiledSector"),
                eq(VolumeToggles.IX_BATTLEGROUP_FIELD_ID), anyString(), anyString(), eq(VolumeToggles.AUTO),
                eq(String.join(",", VolumeToggles.REQUIRED_MOD_OPTIONS)), eq(SkillTreeSettings.skillTreeTab())));
    }

    @Test
    void hidesTheSecretsOfTheFrontierAreaToggleUntilPermission() {
        assumeTrue(SecretsOfTheFrontierVolumes.HIDDEN_UNTIL_PERMISSION);

        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addRadio(anyString(), eq(VolumeToggles.SECRETS_OF_THE_FRONTIER_FIELD_ID),
                anyString(), anyString(), anyString(), anyString(), anyString()), never());
    }

    @Test
    void registersTheSecretsOfTheFrontierAreaToggleDefaultingToAuto() {
        assumeFalse(SecretsOfTheFrontierVolumes.HIDDEN_UNTIL_PERMISSION);

        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addRadio(eq("exiledSector"),
                eq(VolumeToggles.SECRETS_OF_THE_FRONTIER_FIELD_ID), anyString(), anyString(), eq(VolumeToggles.AUTO),
                eq(String.join(",", VolumeToggles.REQUIRED_MOD_OPTIONS)), eq(SkillTreeSettings.skillTreeTab())));
    }

    @Test
    void registersTheRefitButtonToggleDefaultingToTheButtonUnderTheHullMods() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addBoolean(eq("exiledSector"),
                eq(RefitButtonConfig.FIELD_ID), anyString(), anyString(), eq(true), eq("")));
    }

    @Test
    void registersTheStarChartEntriesOfEachTierGroupWithTheirDefaults() {
        List<Integer> defaults = StarChartSettings.ENTRIES.stream().map(StarChartSettings.WormholeEntries::defaultEntries).toList();
        assertEquals(List.of(6, 3, 1), defaults);
        for (StarChartSettings.WormholeEntries entries : StarChartSettings.ENTRIES) {
            settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addInt(eq("exiledSector"), eq(entries.fieldId()), anyString(), anyString(),
                    eq(entries.defaultEntries()), eq(StarChartSettings.MIN_ENTRIES), eq(StarChartSettings.MAX_ENTRIES), eq(StarChartSettings.settingsTab())));
        }
    }

    @Test
    void registersTheStarChartDebugToolsOffByDefault() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addBoolean(eq("exiledSector"),
                eq(StarChartSettings.DEBUG_TOOLS_FIELD_ID), anyString(), anyString(), eq(false), eq(StarChartSettings.settingsTab())));
    }

    @Test
    void noSettingTextContainsAPercentSignBecauseLunaLibFormatsItBeforeDisplaying() {
        assertFalse(registeredTexts.isEmpty());
        for (String text : registeredTexts) {
            assertFalse(text.contains("%"), () -> "LunaLib passes this through String.format: " + text);
        }
    }

    @Test
    void everySettingsTextComesFromTheCatalogue() {
        I18n.install(RealCatalogue.of(PseudoLocale.LOCALE));
        registeredTexts.clear();
        ExiledSectorSettings.registerLanguage();
        ExiledSectorSettings.register(ExiledSectorModPlugin.DOMAINS);
        String options = String.join(",", LanguageSetting.OPTIONS);
        String areaOptions = String.join(",", VolumeToggles.OPTIONS);
        for (String text : registeredTexts) {
            boolean untranslated = text.isEmpty() || text.startsWith("exiledSector") || text.equals(options)
                    || LanguageSetting.OPTIONS.contains(text) || text.equals(areaOptions) || text.equals(String.join(",", VolumeToggles.REQUIRED_MOD_OPTIONS))
                    || VolumeToggles.OPTIONS.contains(text) || ItemAnimationSetting.OPTIONS.contains(text)
                    || text.equals(String.join(",", ItemAnimationSetting.OPTIONS)) || HullUpgradesSetting.POINTS_OPTIONS.contains(text)
                    || text.equals(String.join(",", HullUpgradesSetting.POINTS_OPTIONS)) || NpcTreeConfig.LEVEL_MODE_OPTIONS.contains(text)
                    || text.equals(String.join(",", NpcTreeConfig.LEVEL_MODE_OPTIONS))
                    || IntegrationCostSetting.OPTIONS.contains(text) || text.equals(String.join(",", IntegrationCostSetting.OPTIONS));
            assertFalse(!untranslated && PseudoLeaks.hasLeak(text), () -> "Hardcoded settings text: " + text);
        }
    }

    @Test
    void offersTheIntegrationCostModesAsARadioDefaultingToExponential() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addRadio(eq("exiledSector"), eq(IntegrationCostSetting.FIELD_ID),
                anyString(), anyString(), eq(IntegrationCostSetting.EXPONENTIAL), eq("Exponential,Additive,Static"),
                eq(SkillTreeSettings.skillTreeTab())));
    }

    @Test
    void refreshesAfterTheLanguageChoiceAndAgainAfterEverythingElse() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.refresh("exiledSector"), Mockito.times(2));
    }

    @Test
    void offersTheLanguageChoiceAsARadioDefaultingToAuto() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addRadio(eq("exiledSector"), eq(LanguageSetting.fieldId()),
                anyString(), anyString(), eq(LanguageSetting.AUTO), eq("Auto,English,Simplified Chinese"), eq("")));
    }

    @Test
    void ordersTheTabsGeneralThenEachDomainThenItemsAndCombat() {
        assertEquals(List.of(ExiledSectorSettings.MAIN_TAB, SkillTreeSettings.skillTreeTab(), SkillTreeSettings.npcTab(),
                ExiledSectorSettings.itemsTab(), StarChartSettings.settingsTab(), ExiledSectorSettings.combatTab()),
                List.copyOf(headersByTab.keySet()));
    }

    @Test
    void groupsEachTabUnderItsOwnHeaders() {
        assertEquals(List.of("exiledSector_header"), headersByTab.get(ExiledSectorSettings.MAIN_TAB));
        assertEquals(List.of("exiledSector_skillTreeHeader", "exiledSector_treeScreenHeader", "exiledSector_levelHeader", "exiledSector_opCostHeader",
                "exiledSector_modulesHeader", "exiledSector_unlockConditionsHeader", "exiledSector_treeItemsHeader", "exiledSector_areasHeader"),
                headersByTab.get(SkillTreeSettings.skillTreeTab()));
        assertEquals(List.of("exiledSector_npcTreesHeader", "exiledSector_npcTreeSizeHeader", "exiledSector_npcLevelCapsHeader",
                "exiledSector_npcBonusScaleHeader"),
                headersByTab.get(SkillTreeSettings.npcTab()));
        assertEquals(List.of("exiledSector_hullUpgradesHeader", "exiledSector_socketStorageHeader", "exiledSector_craftingHeader"),
                headersByTab.get(ExiledSectorSettings.itemsTab()));
        assertEquals(List.of("exiledSector_starChartsHeader", "exiledSector_sectorAnomaliesHeader"), headersByTab.get(StarChartSettings.settingsTab()));
        assertEquals(List.of("exiledSector_combatEffectsHeader", "exiledSector_diminishingHeader"),
                headersByTab.get(ExiledSectorSettings.combatTab()));
    }

    @Test
    void registersTheInspectKeybindOnTheNpcTab() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addKeybind(eq("exiledSector"),
                eq(NpcInspectConfig.KEYBIND_FIELD_ID), anyString(), anyString(), eq(NpcInspectConfig.DEFAULT_KEY),
                eq(SkillTreeSettings.npcTab())));
    }

    @Test
    void registersTheShipCycleKeybindsOnTheSkillTreeTab() {
        verifyKeybind(ShipCycle.PREVIOUS_KEYBIND_FIELD_ID, ShipCycle.DEFAULT_PREVIOUS_KEY);
        verifyKeybind(ShipCycle.NEXT_KEYBIND_FIELD_ID, ShipCycle.DEFAULT_NEXT_KEY);
        verifyKeybind(ShipCycle.NEXT_UNUSED_KEYBIND_FIELD_ID, ShipCycle.DEFAULT_NEXT_UNUSED_KEY);
    }

    private void verifyKeybind(String fieldId, int defaultKey) {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.addKeybind(eq("exiledSector"), eq(fieldId), anyString(), anyString(),
                eq(defaultKey), eq(SkillTreeSettings.skillTreeTab())));
    }
}
