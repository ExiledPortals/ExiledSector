package exiledsector.i18n;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CatalogueLintTest {

    @Test
    void flagsTranslationsWhosePlaceholdersOrTagsDifferFromEnglish() {
        Map<String, String> english = Map.of("a", "Increases {stat} by <good>{value}%</good>.");

        assertEquals(List.of(), CatalogueLint.translationProblems("zh_CN", english,
                Map.of("a", "{stat}提高<good>{value}%</good>。"), Map.of()));
        assertEquals(1, CatalogueLint.translationProblems("zh_CN", english,
                Map.of("a", "{stat}提高<good>{amount}%</good>。"), Map.of()).size());
        assertEquals(1, CatalogueLint.translationProblems("zh_CN", english,
                Map.of("a", "{stat}提高<bad>{value}%</bad>。"), Map.of()).size());
        assertEquals(1, CatalogueLint.translationProblems("zh_CN", english,
                Map.of("a", "{stat}提高{value}%。"), Map.of()).size());
    }

    @Test
    void flagsUnbalancedTagsOrphanKeysAndPercentSignsInSettings() {
        Map<String, String> english = Map.of("settings.x.name", "Chance", "b", "<hl>b</hl>");

        assertEquals(List.of(), CatalogueLint.englishProblems(english));
        assertEquals(1, CatalogueLint.englishProblems(Map.of("b", "<hl>b")).size());
        assertEquals(1, CatalogueLint.englishProblems(Map.of("settings.x.name", "Chance (%)")).size());
        assertEquals(1, CatalogueLint.translationProblems("zh_CN", english, Map.of("gone", "x"), Map.of()).size());
        assertEquals(1, CatalogueLint.translationProblems("zh_CN", english, Map.of("settings.x.name", "几率(%)"), Map.of()).size());
    }

    @Test
    void flagsDistancesWrittenWithoutASpaceBeforeSu() {
        assertEquals(List.of(), CatalogueLint.englishProblems(Map.of("a", "Within {range} su and 1000 su/second; a subsystem.")));
        assertEquals(1, CatalogueLint.englishProblems(Map.of("b", "Within {range}su.")).size());
        assertEquals(1, CatalogueLint.englishProblems(Map.of("c", "Within 1500su.")).size());
    }

    @Test
    void metadataKeysNeedNoEnglishSource() {
        assertEquals(List.of(), CatalogueLint.translationProblems("zh_CN", Map.of(),
                Map.of("meta.font", "graphics/fonts/exiledSector/notosanssc.fnt"), Map.of()));
    }

    @Test
    void checksDataTranslationsAgainstTheEnglishDataText() {
        Map<String, String> sources = Map.of("skillType.armor.effectText.0", "Adds <good>armor</good>.");

        assertEquals(List.of(), CatalogueLint.translationProblems("zh_CN", Map.of(),
                Map.of("skillType.armor.effectText.0", "增加<good>装甲</good>。"), sources));
        assertEquals(1, CatalogueLint.translationProblems("zh_CN", Map.of(),
                Map.of("skillType.armor.effectText.0", "增加装甲。"), sources).size());
    }

    @Test
    void pluralFormsCompareAgainstTheEnglishOtherForm() {
        Map<String, String> english = Map.of("n.one", "{count} node", "n.other", "{count} nodes");

        assertEquals(List.of(), CatalogueLint.englishProblems(english));
        assertEquals(1, CatalogueLint.englishProblems(Map.of("n.one", "{count} node")).size());
        assertEquals(List.of(), CatalogueLint.translationProblems("zh_CN", english, Map.of("n.other", "{count}个节点"), Map.of()));
        assertEquals(Set.of(), CatalogueLint.missing(english, Map.of("n.other", "{count}个节点"), Map.of()));
    }

    @Test
    void reportsMissingStringsAndDataText() {
        Set<String> missing = CatalogueLint.missing(Map.of("a", "A", "b", "B"), Map.of("a", "甲"),
                Map.of("skillType.x.name", "X"));

        assertEquals(Set.of("b", "skillType.x.name"), missing);
    }

    @Test
    void rejectsByteOrderMarksAndHashSigns() {
        assertEquals(1, CatalogueLint.rawFileProblems("x.json", "﻿{}").size());
        assertEquals(1, CatalogueLint.rawFileProblems("x.json", "{\"a\":\"#1\"}").size());
        assertEquals(List.of(), CatalogueLint.rawFileProblems("x.json", "{\"a\":\"b\"}"));
    }
}
