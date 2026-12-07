package exiledsector.skills.tags;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkillTagsTest {

    @Test
    void theRetiredLuddicPathTagIsNotInTheVocabulary() {
        assertFalse(SkillTags.isVolume("luddic_path"));
        assertFalse(ThemeTags.isThemeTag("luddic_path"));
        assertTrue(SkillTags.isVolume("luddic"));
    }

    @Test
    void starChartOnlyThemeTagsAreNotSkillTags() {
        assertTrue(ThemeTags.isThemeTag("enemy"));
        assertFalse(ThemeTags.allows("enemy", ThemeTagScope.SHIP));
        assertTrue(ThemeTags.allows("logistics", ThemeTagScope.SHIP));
    }

    @Test
    void isVolumeRecognisesOnlyVolumeTags() {
        assertTrue(SkillTags.isVolume("tritachyon"));
        assertFalse(SkillTags.isVolume("shield"));
        assertFalse(SkillTags.isVolume("req_shields"));
        assertFalse(SkillTags.isVolume(null));
    }

    @Test
    void theRequirementTagsHoldOnlyRequirements() {
        assertTrue(NodeRequirements.TAGS.contains("req_shields"));
        assertTrue(NodeRequirements.TAGS.contains("campaign_only"));
        assertFalse(NodeRequirements.TAGS.contains("shield"));
        assertFalse(NodeRequirements.TAGS.contains("core"));
    }
}
