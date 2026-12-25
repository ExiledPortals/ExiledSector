package exiledsector.ui.socket;

import com.fs.starfarer.api.ui.TooltipMakerAPI;
import exiledsector.i18n.I18n;
import exiledsector.i18n.LocaleChain;
import exiledsector.i18n.RealCatalogue;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;

import java.awt.Color;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BenchGameTextTest {

    private TestGame game;

    @BeforeEach
    void installChineseOnlyForGameText() {
        game = TestGame.open();
        game.settings();
        I18n.install(RealCatalogue.of(LocaleChain.SIMPLIFIED_CHINESE), RealCatalogue.english());
    }

    @AfterEach
    void tearDown() {
        game.close();
    }

    @Test
    void theBenchDetailsAreWrittenInTheGameTextLanguageWhateverScopeTheyAreRebuiltIn() {
        TooltipMakerAPI element = mock(TooltipMakerAPI.class);
        BenchModeSupport support = mock(BenchModeSupport.class);
        when(support.emptyKey()).thenReturn("ui.craftingBench.empty");

        CraftingBenchDetails.write(element, null, support, true, false, 300f);

        ArgumentCaptor<String> written = ArgumentCaptor.forClass(String.class);
        verify(element).addPara(eq("%s"), anyFloat(), ArgumentMatchers.<Color>any(), ArgumentMatchers.<Color>any(), written.capture());
        assertEnglish(written.getValue());
    }

    @Test
    void theStoredMaterialsNoticeIsWrittenInTheGameTextLanguage() {
        assertEnglish(ItemStoragePanel.materialsNotice(3, true));
        assertEnglish(ItemStoragePanel.materialsNotice(3, false));
    }

    private static void assertEnglish(String text) {
        assertTrue(text.codePoints().noneMatch(Character::isIdeographic), text);
    }
}
