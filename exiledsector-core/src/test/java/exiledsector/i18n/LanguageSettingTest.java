package exiledsector.i18n;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Locale;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LanguageSettingTest {

    static Stream<Arguments> options() {
        return Stream.of(
                Arguments.of("auto on an English game", LanguageSetting.AUTO, Locale.US, false, new Languages("en_US", "en_US")),
                Arguments.of("auto on a Chinese game", LanguageSetting.AUTO, Locale.SIMPLIFIED_CHINESE, true, new Languages("zh_CN", "zh_CN")),
                Arguments.of("Chinese without Chinese fonts", LanguageSetting.SIMPLIFIED_CHINESE, Locale.US, false, new Languages("zh_CN", "en")),
                Arguments.of("Chinese with Chinese fonts", LanguageSetting.SIMPLIFIED_CHINESE, Locale.US, true, new Languages("zh_CN", "zh_CN")),
                Arguments.of("English on a Chinese game", LanguageSetting.ENGLISH, Locale.SIMPLIFIED_CHINESE, true, new Languages("en", "en")),
                Arguments.of("an unknown option", "Klingon", Locale.US, false, new Languages("en_US", "en_US")),
                Arguments.of("no option", null, Locale.US, false, new Languages("en_US", "en_US")),
                Arguments.of("a damaged option matching by prefix", "Simplified Chinese (?)", Locale.US, false, new Languages("zh_CN", "en")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("options")
    void resolvesTheModAndGameDrawnLanguages(String situation, String option, Locale gameLocale, boolean gameRendersCjk, Languages expected) {
        assertEquals(expected, LanguageSetting.resolve(option, gameLocale, gameRendersCjk));
    }

    @Test
    void aChineseGameLocaleMeansTheGameCanDrawChinese() {
        assertTrue(LanguageSetting.gameRendersCjk(Locale.SIMPLIFIED_CHINESE));
    }
}
