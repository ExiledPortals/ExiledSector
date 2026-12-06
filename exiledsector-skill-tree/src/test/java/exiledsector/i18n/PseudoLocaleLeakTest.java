package exiledsector.i18n;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.econ.CommoditySpecAPI;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PseudoLocaleLeakTest {

    private static final String EXTERNAL_NAME = "0";

    private static TestGame game;

    @BeforeAll
    static void setUp() throws Exception {
        game = TestGame.open();
        SettingsAPI settings = game.settings();
        HullModSpecAPI hullMod = mock(HullModSpecAPI.class);
        when(hullMod.getDisplayName()).thenReturn(EXTERNAL_NAME);
        when(settings.getHullModSpec(Mockito.anyString())).thenReturn(hullMod);
        CommoditySpecAPI commodity = mock(CommoditySpecAPI.class);
        when(commodity.getName()).thenReturn(EXTERNAL_NAME);
        when(settings.getCommoditySpec(Mockito.anyString())).thenReturn(commodity);
        when(game.modManager().isModEnabled(Mockito.anyString())).thenReturn(true);
        RealSkillData.load();
    }

    @AfterAll
    static void tearDown() {
        game.close();
    }

    @Test
    void everyDescriptionComesFromTheCatalogueOrData() {
        I18n.install(RealCatalogue.of(PseudoLocale.LOCALE), RealCatalogue.of(PseudoLocale.LOCALE));
        List<String> leaks = new ArrayList<>();
        for (String line : DescriptionGoldenTest.generate()) {
            String[] columns = line.split("\t", 3);
            String markup = columns[2].replace("\\n", "\n").replace("\\t", "\t").replace("\\\\", "\\");
            if (PseudoLeaks.hasLeak(markup)) {
                leaks.add(columns[0] + ": " + PseudoLeaks.unbracketed(markup));
            }
        }
        assertEquals(List.of(), leaks);
    }

    @Test
    void everyDescriptionRendersInChineseWithNoMissingKeysOrUnfilledPlaceholders() throws IOException {
        I18n.install(RealCatalogue.of(LocaleChain.SIMPLIFIED_CHINESE), RealCatalogue.of(LocaleChain.SIMPLIFIED_CHINESE));
        List<String> problems = new ArrayList<>();
        for (String line : DescriptionGoldenTest.generate()) {
            String[] columns = line.split("\t", 3);
            String text = columns[2];
            boolean translated = text.codePoints().anyMatch(Character::isIdeographic);
            if (!translated || text.contains("[[") || text.matches("(?s).*\\{[A-Za-z]+}.*")) {
                problems.add(columns[0] + ": " + text);
            }
        }
        Path review = ProjectFiles.projectRoot().resolve("target/i18n/descriptions.zh_CN.txt");
        Files.createDirectories(review.getParent());
        Files.writeString(review, String.join("\n", DescriptionGoldenTest.generate()) + "\n", StandardCharsets.UTF_8);
        assertEquals(List.of(), problems);
    }

    @Test
    void theLeakCheckSpotsTextOutsideThePseudoBrackets() {
        assertFalse(PseudoLeaks.hasLeak("[Increases [armor~] by <good>10%</good>.~]"));
        assertFalse(PseudoLeaks.hasLeak("12, 0 - 3%"));
        assertEquals(" leaked", PseudoLeaks.unbracketed("[ok~] leaked"));
    }
}
