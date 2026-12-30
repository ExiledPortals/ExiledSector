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
import org.junit.jupiter.api.function.Executable;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExiledSectorSettingsTest {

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

    /*
     * @sps settings.defaults
     * @what Check the default and tab of each expected setting against one captured registration pass.
     * @params none
     * @sideEffects Reads the mocked LunaLib registrations captured during setup.
     */
    @Test
    void registersSettingsWithTheirDefaultsOnTheExpectedTabs() {
        List<Executable> checks = new ArrayList<>();

        String npc = SkillTreeSettings.npcTab();
        checks.add(setting(npc, NpcTreeSize.MIN_PERCENT_FIELD_ID, NpcTreeSize.DEFAULT_MIN_PERCENT));
        checks.add(setting(npc, NpcTreeSize.MAX_PERCENT_FIELD_ID, NpcTreeSize.DEFAULT_MAX_PERCENT));
        checks.add(setting(npc, NpcTreeConfig.ENABLED_FIELD_ID, NpcTreeConfig.DEFAULT_ENABLED));
        checks.add(setting(npc, NpcTreeConfig.OFFICERED_SHIPS_FIELD_ID, NpcTreeConfig.DEFAULT_OFFICERED_SHIPS));
        checks.add(setting(npc, NpcTreeConfig.FLAGSHIP_FIELD_ID, NpcTreeConfig.DEFAULT_FLAGSHIP));
        checks.add(setting(npc, NpcTreeConfig.OTHER_SHIP_CHANCE_FIELD_ID, NpcTreeConfig.DEFAULT_OTHER_SHIP_CHANCE_PERCENT));
        checks.add(setting(npc, NpcTreeConfig.STATIONS_FIELD_ID, NpcTreeConfig.DEFAULT_STATIONS));
        checks.add(setting(npc, NpcTreeConfig.LEVEL_MODE_FIELD_ID, NpcTreeConfig.YOUR_SHIPS));
        checks.add(setting(npc, NpcTreeConfig.FIXED_MIN_PERCENT_FIELD_ID, NpcTreeConfig.DEFAULT_FIXED_MIN_PERCENT));
        checks.add(setting(npc, NpcTreeConfig.RECOVERED_START_BLANK_FIELD_ID, NpcTreeConfig.DEFAULT_RECOVERED_START_BLANK));
        checks.add(setting(npc, NpcInspectConfig.KEYBIND_FIELD_ID, NpcInspectConfig.DEFAULT_KEY));

        String tree = SkillTreeSettings.skillTreeTab();
        checks.add(setting(tree, ShipLevelConfig.XP_DIFFICULTY_STRENGTH_FIELD_ID, (double) ShipLevelConfig.DEFAULT_XP_DIFFICULTY_STRENGTH));
        checks.add(setting(tree, ShipLevelConfig.XP_DIFFICULTY_MAX_MULTIPLIER_FIELD_ID, (double) ShipLevelConfig.DEFAULT_XP_DIFFICULTY_MAX_MULTIPLIER));
        checks.add(setting(tree, ShipLevelConfig.XP_GROWTH_RAMP_START_LEVEL_FIELD_ID, ShipLevelConfig.DEFAULT_XP_GROWTH_RAMP_START_LEVEL));
        checks.add(setting(tree, ShipLevelConfig.XP_GROWTH_RAMP_PERCENT_FIELD_ID, (double) ShipLevelConfig.DEFAULT_XP_GROWTH_RAMP_PERCENT));
        checks.add(setting(tree, SkillTreeSetting.ENABLED_FIELD_ID, SkillTreeSetting.DEFAULT_ENABLED));
        checks.add(setting(tree, UniqueSubroutinesSetting.UNLOCK_LEVEL_FIELD_ID, UniqueSubroutinesSetting.DEFAULT_UNLOCK_LEVEL));
        checks.add(setting(tree, IntegrationCostSetting.FIELD_ID, IntegrationCostSetting.EXPONENTIAL));
        checks.add(setting(tree, IntegrationHoldSetting.FIELD_ID, (double) IntegrationHoldSetting.DEFAULT_SECONDS));
        checks.add(setting(tree, ShipCycle.PREVIOUS_KEYBIND_FIELD_ID, ShipCycle.DEFAULT_PREVIOUS_KEY));
        checks.add(setting(tree, ShipCycle.NEXT_KEYBIND_FIELD_ID, ShipCycle.DEFAULT_NEXT_KEY));
        checks.add(setting(tree, ShipCycle.NEXT_UNUSED_KEYBIND_FIELD_ID, ShipCycle.DEFAULT_NEXT_UNUSED_KEY));
        for (VolumeToggle toggle : VolumeToggle.values()) {
            checks.add(setting(tree, toggle.fieldId(), VolumeToggles.AUTO));
        }

        String items = ExiledSectorSettings.itemsTab();
        checks.add(setting(items, HullUpgradesSetting.ENABLED_FIELD_ID, HullUpgradesSetting.DEFAULT_ENABLED));
        checks.add(setting(items, HullUpgradesSetting.UNLOCK_LEVEL_FIELD_ID, HullUpgradesSetting.DEFAULT_UNLOCK_LEVEL));

        String charts = StarChartSettings.settingsTab();
        checks.add(setting(charts, StarChartSettings.ENABLED_FIELD_ID, StarChartSettings.DEFAULT_ENABLED));
        checks.add(setting(charts, StarChartSettings.DEBUG_TOOLS_FIELD_ID, StarChartSettings.DEFAULT_DEBUG_TOOLS));
        for (var entries : StarChartSettings.ENTRIES) {
            checks.add(setting(charts, entries.fieldId(), entries.defaultEntries()));
        }

        String main = ExiledSectorSettings.MAIN_TAB;
        checks.add(setting(main, RefitButtonConfig.FIELD_ID, RefitButtonConfig.DEFAULT));
        checks.add(setting(main, LanguageSetting.fieldId(), LanguageSetting.AUTO));

        assertAll(checks);
    }

    /*
     * @sps settings.field
     * @what Prepare a check for a registered field and label any mismatches with its ID.
     * @params tab - Expected localized tab name.
     * @params fieldId - LunaLib setting identifier.
     * @params defaultValue - Expected default with its registered type.
     * @returns A deferred check against this fixture's registrations.
     * @sideEffects none
     */
    private Executable setting(String tab, String fieldId, Object defaultValue) {
        return () -> {
            Registration registration = registrationsByFieldId.get(fieldId);
            assertNotNull(registration, fieldId);
            assertAll(fieldId,
                    () -> assertEquals(defaultValue, registration.defaultValue(), "default"),
                    () -> assertEquals(tab, registration.tab(), "tab"));
        };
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
}
