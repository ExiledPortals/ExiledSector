package exiledsector.ui;

import exiledsector.ExiledSectorModPlugin;
import exiledsector.testkit.TestGame;
import exiledsector.ui.cargo.ItemAnimationSetting;
import exiledsector.charts.StarChartSettings;
import exiledsector.i18n.I18n;
import exiledsector.i18n.LanguageSetting;
import exiledsector.i18n.PseudoLeaks;
import exiledsector.i18n.PseudoLocale;
import exiledsector.i18n.RealCatalogue;
import exiledsector.skills.IntegrationCostSetting;
import exiledsector.skills.IntegrationHoldSetting;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.skills.npc.level.NpcTreeSize;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.tags.VolumeToggle;
import exiledsector.skills.tags.VolumeToggles;
import exiledsector.items.hull.HullUpgradesSetting;
import exiledsector.items.subroutine.UniqueSubroutinesSetting;
import exiledsector.ui.inspect.NpcInspectConfig;
import exiledsector.ui.refit.RefitButtonConfig;
import lunalib.lunaSettings.LunaSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExiledSectorSettingsTest {

    private static final Supplier<String> MAIN_TAB = () -> ExiledSectorSettings.MAIN_TAB;
    private static final Supplier<String> SKILL_TREE_TAB = SkillTreeSettings::skillTreeTab;
    private static final Supplier<String> NPC_TAB = SkillTreeSettings::npcTab;
    private static final Supplier<String> ITEMS_TAB = ExiledSectorSettings::itemsTab;
    private static final Supplier<String> STAR_CHARTS_TAB = StarChartSettings::settingsTab;

    @RegisterExtension
    final TestGame game = new TestGame();

    private MockedStatic<LunaSettings.SettingsCreator> settingsCreatorMock;
    private final List<String> registeredTexts = new ArrayList<>();
    private final Map<String, List<String>> headersByTab = new LinkedHashMap<>();
    private final Map<String, Registration> registrationsByFieldId = new HashMap<>();

    private record Registration(String method, Object[] arguments) {

        Object defaultValue() {
            return arguments[4];
        }

        String tab() {
            return (String) arguments[arguments.length - 1];
        }
    }

    @BeforeEach
    void setUp() {
        settingsCreatorMock = Mockito.mockStatic(LunaSettings.SettingsCreator.class, invocation -> {
            int argumentCount = invocation.getArguments().length;
            String method = invocation.getMethod().getName();
            if (argumentCount > 1 && !method.equals("refresh")) {
                List<String> tabHeaders = headersByTab.computeIfAbsent(invocation.getArgument(argumentCount - 1), tab -> new ArrayList<>());
                if (method.equals("addHeader")) {
                    tabHeaders.add(invocation.getArgument(1));
                } else if (argumentCount > 5) {
                    registrationsByFieldId.put(invocation.getArgument(1), new Registration(method, invocation.getArguments()));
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
    }

    static Stream<Arguments> settings() {
        Stream<Arguments> listed = Stream.of(
                Arguments.of(NpcTreeSize.MIN_PERCENT_FIELD_ID, NpcTreeSize.DEFAULT_MIN_PERCENT, NPC_TAB),
                Arguments.of(NpcTreeSize.MAX_PERCENT_FIELD_ID, NpcTreeSize.DEFAULT_MAX_PERCENT, NPC_TAB),
                Arguments.of(NpcTreeConfig.ENABLED_FIELD_ID, NpcTreeConfig.DEFAULT_ENABLED, NPC_TAB),
                Arguments.of(NpcTreeConfig.OFFICERED_SHIPS_FIELD_ID, NpcTreeConfig.DEFAULT_OFFICERED_SHIPS, NPC_TAB),
                Arguments.of(NpcTreeConfig.FLAGSHIP_FIELD_ID, NpcTreeConfig.DEFAULT_FLAGSHIP, NPC_TAB),
                Arguments.of(NpcTreeConfig.OTHER_SHIP_CHANCE_FIELD_ID, NpcTreeConfig.DEFAULT_OTHER_SHIP_CHANCE_PERCENT, NPC_TAB),
                Arguments.of(NpcTreeConfig.STATIONS_FIELD_ID, NpcTreeConfig.DEFAULT_STATIONS, NPC_TAB),
                Arguments.of(NpcTreeConfig.LEVEL_MODE_FIELD_ID, NpcTreeConfig.YOUR_SHIPS, NPC_TAB),
                Arguments.of(NpcTreeConfig.FIXED_MIN_PERCENT_FIELD_ID, NpcTreeConfig.DEFAULT_FIXED_MIN_PERCENT, NPC_TAB),
                Arguments.of(NpcTreeConfig.RECOVERED_START_BLANK_FIELD_ID, NpcTreeConfig.DEFAULT_RECOVERED_START_BLANK, NPC_TAB),
                Arguments.of(NpcInspectConfig.KEYBIND_FIELD_ID, NpcInspectConfig.DEFAULT_KEY, NPC_TAB),
                Arguments.of(ShipLevelConfig.XP_DIFFICULTY_STRENGTH_FIELD_ID, (double) ShipLevelConfig.DEFAULT_XP_DIFFICULTY_STRENGTH, SKILL_TREE_TAB),
                Arguments.of(ShipLevelConfig.XP_DIFFICULTY_MAX_MULTIPLIER_FIELD_ID, (double) ShipLevelConfig.DEFAULT_XP_DIFFICULTY_MAX_MULTIPLIER, SKILL_TREE_TAB),
                Arguments.of(ShipLevelConfig.XP_GROWTH_RAMP_START_LEVEL_FIELD_ID, ShipLevelConfig.DEFAULT_XP_GROWTH_RAMP_START_LEVEL, SKILL_TREE_TAB),
                Arguments.of(ShipLevelConfig.XP_GROWTH_RAMP_PERCENT_FIELD_ID, (double) ShipLevelConfig.DEFAULT_XP_GROWTH_RAMP_PERCENT, SKILL_TREE_TAB),
                Arguments.of(SkillTreeSetting.ENABLED_FIELD_ID, SkillTreeSetting.DEFAULT_ENABLED, SKILL_TREE_TAB),
                Arguments.of(UniqueSubroutinesSetting.UNLOCK_LEVEL_FIELD_ID, UniqueSubroutinesSetting.DEFAULT_UNLOCK_LEVEL, SKILL_TREE_TAB),
                Arguments.of(VolumeToggle.LOST_SECTOR.fieldId(), VolumeToggles.AUTO, SKILL_TREE_TAB),
                Arguments.of(VolumeToggle.RANDOM_ASSORTMENT.fieldId(), VolumeToggles.AUTO, SKILL_TREE_TAB),
                Arguments.of(VolumeToggle.NIGHTCROSS.fieldId(), VolumeToggles.AUTO, SKILL_TREE_TAB),
                Arguments.of(VolumeToggle.TANIA.fieldId(), VolumeToggles.AUTO, SKILL_TREE_TAB),
                Arguments.of(VolumeToggle.IX_BATTLEGROUP.fieldId(), VolumeToggles.AUTO, SKILL_TREE_TAB),
                Arguments.of(VolumeToggle.SECRETS_OF_THE_FRONTIER.fieldId(), VolumeToggles.AUTO, SKILL_TREE_TAB),
                Arguments.of(IntegrationCostSetting.FIELD_ID, IntegrationCostSetting.EXPONENTIAL, SKILL_TREE_TAB),
                Arguments.of(IntegrationHoldSetting.FIELD_ID, (double) IntegrationHoldSetting.DEFAULT_SECONDS, SKILL_TREE_TAB),
                Arguments.of(ShipCycle.PREVIOUS_KEYBIND_FIELD_ID, ShipCycle.DEFAULT_PREVIOUS_KEY, SKILL_TREE_TAB),
                Arguments.of(ShipCycle.NEXT_KEYBIND_FIELD_ID, ShipCycle.DEFAULT_NEXT_KEY, SKILL_TREE_TAB),
                Arguments.of(ShipCycle.NEXT_UNUSED_KEYBIND_FIELD_ID, ShipCycle.DEFAULT_NEXT_UNUSED_KEY, SKILL_TREE_TAB),
                Arguments.of(HullUpgradesSetting.ENABLED_FIELD_ID, HullUpgradesSetting.DEFAULT_ENABLED, ITEMS_TAB),
                Arguments.of(HullUpgradesSetting.UNLOCK_LEVEL_FIELD_ID, HullUpgradesSetting.DEFAULT_UNLOCK_LEVEL, ITEMS_TAB),
                Arguments.of(StarChartSettings.ENABLED_FIELD_ID, StarChartSettings.DEFAULT_ENABLED, STAR_CHARTS_TAB),
                Arguments.of(StarChartSettings.DEBUG_TOOLS_FIELD_ID, StarChartSettings.DEFAULT_DEBUG_TOOLS, STAR_CHARTS_TAB),
                Arguments.of(RefitButtonConfig.FIELD_ID, RefitButtonConfig.DEFAULT, MAIN_TAB),
                Arguments.of(LanguageSetting.fieldId(), LanguageSetting.AUTO, MAIN_TAB));
        Stream<Arguments> chartEntries = StarChartSettings.ENTRIES.stream()
                .map(entries -> Arguments.of(entries.fieldId(), entries.defaultEntries(), STAR_CHARTS_TAB));
        return Stream.concat(listed, chartEntries);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("settings")
    void registersTheSettingWithItsDefaultOnItsTab(String fieldId, Object defaultValue, Supplier<String> tab) {
        Registration registration = registrationsByFieldId.get(fieldId);

        assertNotNull(registration, fieldId);
        assertEquals(defaultValue, registration.defaultValue());
        assertEquals(tab.get(), registration.tab());
    }

    @Test
    void everySliderDefaultSitsInsideItsRangeAndEveryRadioDefaultIsAnOption() {
        for (Registration registration : registrationsByFieldId.values()) {
            Object[] arguments = registration.arguments();
            switch (registration.method()) {
                case "addInt", "addDouble" -> {
                    double defaultValue = ((Number) arguments[4]).doubleValue();
                    assertTrue(((Number) arguments[5]).doubleValue() <= defaultValue && defaultValue <= ((Number) arguments[6]).doubleValue(),
                            () -> arguments[1] + " defaults outside its range");
                }
                case "addRadio" -> assertTrue(Arrays.asList(((String) arguments[5]).split(",")).contains(arguments[4]),
                        () -> arguments[1] + " defaults to a missing option");
                default -> {
                }
            }
        }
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
        I18n.install(RealCatalogue.of(PseudoLocale.LOCALE), RealCatalogue.of(PseudoLocale.LOCALE));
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
    void refreshesAfterTheLanguageChoiceAndAgainAfterEverythingElse() {
        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.refresh("exiledSector"), Mockito.times(2));
    }

    @Test
    void ordersTheTabsGeneralThenEachDomainThenItemsAndCombat() {
        assertEquals(List.of(ExiledSectorSettings.MAIN_TAB, SkillTreeSettings.skillTreeTab(), SkillTreeSettings.npcTab(),
                ExiledSectorSettings.itemsTab(), StarChartSettings.settingsTab(), ExiledSectorSettings.combatTab()),
                List.copyOf(headersByTab.keySet()));
    }

    @Test
    void everyTabHasAHeader() {
        headersByTab.forEach((tab, headers) -> assertFalse(headers.isEmpty(), tab));
    }
}
