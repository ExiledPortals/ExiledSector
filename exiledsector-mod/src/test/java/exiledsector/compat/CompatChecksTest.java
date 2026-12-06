package exiledsector.compat;

import exiledsector.ExiledSectorModPlugin;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.econ.CommoditySpecAPI;
import com.fs.starfarer.api.characters.SkillSpecAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.impl.campaign.procgen.SalvageEntityGenDataSpec;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CompatChecksTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private SettingsAPI settings;

    @BeforeEach
    void setUp() {
        settings = game.settings();
    }

    private static CompatTarget target(List<String> missing) {
        return new CompatTarget("Example", List.of("example", "example.next"), List.of("1.0"), () -> missing);
    }

    private static List<CompatChecks.Finding> check(CompatTarget target, Map<String, String> installed) {
        return CompatChecks.check(target, installed::get);
    }

    @Test
    void anEngineThatStillHasEveryMethodLogsOneReassuringLine() {
        List<CompatChecks.Finding> findings = CompatChecks.checkEngine(
                List.of(ApiMember.instanceMethod("java.util.ArrayList", "subList", "java.util.List", ApiMember.INT, ApiMember.INT)),
                CompatChecksTest.class.getClassLoader());

        assertEquals(1, findings.size());
        assertEquals(CompatChecks.Level.INFO, findings.get(0).level());
    }

    @Test
    void anEngineMissingAMethodOrClassWarnsAboutEachOne() {
        List<CompatChecks.Finding> findings = CompatChecks.checkEngine(List.of(
                ApiMember.instanceMethod("java.util.ArrayList", "getAllEverDeployed", "java.util.List"),
                ApiMember.instanceMethod("com.fs.starfarer.combat.RenamedFleetManager", "getAllEverDeployed", "java.util.List")),
                CompatChecksTest.class.getClassLoader());

        assertEquals(2, findings.size());
        assertTrue(findings.stream().allMatch(finding -> finding.level() == CompatChecks.Level.WARN));
        assertTrue(findings.get(0).message().contains("java.util.ArrayList.getAllEverDeployed"));
        assertTrue(findings.get(1).message().contains("Coalition Flight Doctrine"));
    }

    @Test
    void aModThatIsNotInstalledOnlyNotesThatItsCompatIsIdle() {
        List<CompatChecks.Finding> findings = check(target(List.of("the hull mod x")), Map.of());

        assertEquals(1, findings.size());
        assertEquals(CompatChecks.Level.INFO, findings.get(0).level());
        assertTrue(findings.get(0).message().contains("isn't installed"));
    }

    @Test
    void theTestedVersionWithEverythingPresentLogsOneReassuringLine() {
        List<CompatChecks.Finding> findings = check(target(List.of()), Map.of("example", "1.0"));

        assertEquals(1, findings.size());
        assertEquals(CompatChecks.Level.INFO, findings.get(0).level());
        assertTrue(findings.get(0).message().contains("Example 1.0 matches"));
    }

    @Test
    void anUntestedVersionWarnsButStillChecksWhatIsMissing() {
        List<CompatChecks.Finding> findings = check(target(List.of("the hull mod x")), Map.of("example.next", "2.0"));

        assertEquals(2, findings.size());
        assertTrue(findings.stream().allMatch(finding -> finding.level() == CompatChecks.Level.WARN));
        assertTrue(findings.get(0).message().contains("Example 2.0 is installed") && findings.get(0).message().contains("1.0"));
        assertTrue(findings.get(1).message().contains("no longer provides the hull mod x"));
    }

    @Test
    void aSelfCheckThatThrowsIsReportedInsteadOfStoppingTheLoad() {
        CompatTarget broken = new CompatTarget("Example", List.of("example"), List.of("1.0"), () -> {
            throw new IllegalStateException("boom");
        });

        List<CompatChecks.Finding> findings = check(broken, Map.of("example", "1.0"));

        assertEquals(CompatChecks.Level.WARN, findings.get(0).level());
        assertTrue(findings.get(0).message().contains("boom"));
    }

    @Test
    void everyCompatTargetNamesItsModAndTheVersionsItWasTestedAgainst() {
        assertFalse(ExiledSectorModPlugin.compatTargets().isEmpty());
        for (CompatTarget target : ExiledSectorModPlugin.compatTargets()) {
            assertFalse(target.displayName().isBlank());
            assertFalse(target.modIds().isEmpty(), target.displayName());
            assertFalse(target.testedVersions().isEmpty(), target.displayName());
        }
    }

    @Test
    void aTargetIsEnabledWhenAnyOfItsModIdsIsEnabled() {
        assertFalse(target(List.of()).isEnabled());
        game.enableMods("example.next");
        assertTrue(target(List.of()).isEnabled());
    }

    @Test
    void aTargetIsNotEnabledWithoutAModManager() {
        when(settings.getModManager()).thenReturn(null);

        assertFalse(target(List.of()).isEnabled());
        assertFalse(SecondInCommandCompat.isModEnabled());
    }

    @Test
    void lostSectorReportsEachRequiredHullModThatIsGone() {
        when(settings.getHullModSpec(anyString())).thenReturn(mock(HullModSpecAPI.class));
        when(settings.getHullModSpec("nskr_bigBats")).thenReturn(null);

        assertEquals(List.of("the hull mod nskr_bigBats"), LostSectorCompat.TARGET.missingFeatures().get());
    }

    @Test
    void randomAssortmentReportsEachExotechHullModThatIsGone() {
        when(settings.getHullModSpec(anyString())).thenReturn(mock(HullModSpecAPI.class));
        when(settings.getHullModSpec("rat_hypatia_hullmod")).thenReturn(null);
        when(settings.getHullSpec("rat_genesis")).thenReturn(mock(ShipHullSpecAPI.class));
        when(settings.getSkillSpec("rat_abyssal_requiem")).thenReturn(mock(SkillSpecAPI.class));
        when(settings.doesVariantExist("rat_genesis_Hull")).thenReturn(true);
        when(settings.getCommoditySpec(anyString())).thenReturn(mock(CommoditySpecAPI.class));

        assertEquals(List.of("the hull mod rat_hypatia_hullmod"), RandomAssortmentCompat.TARGET.missingFeatures().get());
    }

    @Test
    void randomAssortmentReportsTheAbyssCraftingItemsAndTheGenesisWreckVariantWhenTheyAreGone() {
        when(settings.getHullModSpec(anyString())).thenReturn(mock(HullModSpecAPI.class));
        when(settings.getHullSpec("rat_genesis")).thenReturn(mock(ShipHullSpecAPI.class));
        when(settings.getSkillSpec("rat_abyssal_requiem")).thenReturn(mock(SkillSpecAPI.class));
        when(settings.getCommoditySpec("rat_abyssal_matter")).thenReturn(mock(CommoditySpecAPI.class));

        List<String> missing = RandomAssortmentCompat.TARGET.missingFeatures().get();

        assertEquals(2, missing.size(), missing.toString());
        assertTrue(missing.stream().anyMatch(feature -> feature.contains("rat_genesis_Hull")), missing.toString());
        assertTrue(missing.stream().anyMatch(feature -> feature.contains("rat_chronos_core")), missing.toString());
    }

    @Test
    void randomAssortmentReportsWhenTheSingularityHullOrRequiemSkillIsRenamed() {
        when(settings.getHullModSpec(anyString())).thenReturn(mock(HullModSpecAPI.class));
        when(settings.getHullSpec("rat_genesis")).thenThrow(new RuntimeException("no such hull"));

        List<String> missing = RandomAssortmentCompat.TARGET.missingFeatures().get();

        assertTrue(missing.stream().anyMatch(feature -> feature.contains("rat_genesis")), missing.toString());
        assertTrue(missing.stream().anyMatch(feature -> feature.contains("rat_abyssal_requiem")), missing.toString());
    }

    @Test
    void magicLibProvidesEverythingExiledSectorUses() {
        when(settings.getHullModSpec(MagicLibCompat.WARNING_HULLMOD_ID)).thenReturn(mock(HullModSpecAPI.class));

        assertEquals(List.of(), MagicLibCompat.TARGET.missingFeatures().get());
    }

    @Test
    void secondInCommandProvidesEverythingExiledSectorUses() {
        when(settings.getHullModSpec(SecondInCommandCompat.CONTROLLER_HULLMOD_ID)).thenReturn(mock(HullModSpecAPI.class));

        assertEquals(List.of(), SecondInCommandCompat.TARGET.missingFeatures().get());
    }

    @Test
    void secondInCommandReportsItsSkillApiWhenTheClassesCannotBeFound() {
        when(settings.getHullModSpec(SecondInCommandCompat.CONTROLLER_HULLMOD_ID)).thenReturn(mock(HullModSpecAPI.class));
        when(settings.getScriptClassLoader()).thenReturn(new ClassLoader(null) {
        });

        List<String> missing = SecondInCommandCompat.TARGET.missingFeatures().get();

        assertEquals(1, missing.size());
        assertTrue(missing.get(0).contains("SCData.isSkillActive"));
    }

    @Test
    void nightcrossGravityDragIsReadFromItsTimeflowModifier() {
        ShipAPI target = TestShip.ship("target").build();
        MutableStat timeMult = target.getMutableStats().getTimeMult();

        assertEquals(0f, NightcrossGravityDrag.percentOn(target), 0.0001f);
        timeMult.modifyMult("target" + NightcrossGravityDrag.MOD_SUFFIX, 0.85f);
        timeMult.modifyMult("unrelated", 0.5f);
        assertEquals(15f, NightcrossGravityDrag.percentOn(target), 0.0001f);
    }

    @Test
    void aSalvageSiteOnAPlanetCountsThroughItsSalvageSpec() throws Exception {
        SalvageSiteCompat.Source vaults = SalvageSiteCompat.SOURCES.stream().filter(source -> source.modId().equals("aotd_vok")).findFirst().orElseThrow();
        when(settings.getMergedSpreadsheetDataForMod("site", vaults.file(), "exiledSector"))
                .thenReturn(new JSONArray("[{\"site\": \"aotd_pre_collapse_fac\"}, {\"site\": \"aotd_beyond_veil\"}]"));
        when(settings.getSpec(SalvageEntityGenDataSpec.class, "aotd_pre_collapse_fac", true)).thenReturn(mock(SalvageEntityGenDataSpec.class));

        assertEquals(List.of("the salvage site aotd_beyond_veil"), vaults.target().missingFeatures().get());
    }

    @Test
    void exoticaProvidesTheRefitButtonTheSkillTreeButtonMakesRoomFor() {
        when(settings.getScriptClassLoader()).thenReturn(new ClassLoader(null) {
        });

        List<String> missing = ExoticaCompat.TARGET.missingFeatures().get();

        assertEquals(1, missing.size());
        assertTrue(missing.get(0).contains(ExoticaCompat.REFIT_BUTTON_CLASS));
    }
}
