package exiledsector.ui;

import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkillTreeReadoutXpRulesTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static String lossSentence() {
        return "Losing combat awards " + Math.round(ShipLevelConfig.xpLossMultiplier() * 100f) + "% of the XP.";
    }

    private static String withoutDifficulty() {
        return "Earn XP by destroying enemy ships. The larger the hull, the more XP gained. " + lossSentence();
    }

    private void configure(float strength, float maxMultiplier) {
        game.luna().set(ShipLevelConfig.XP_DIFFICULTY_STRENGTH_FIELD_ID, strength)
                .set(ShipLevelConfig.XP_DIFFICULTY_MAX_MULTIPLIER_FIELD_ID, maxMultiplier);
    }

    @Test
    void atDefaultsTheReadoutLeavesOutTheDifficultyBonus() {
        assertEquals(withoutDifficulty(), SkillTreeChrome.xpRulesText());
    }

    @Test
    void atFullStrengthTheReadoutQuotesVanillasFullDifficultyBonus() {
        configure(1f, 6f);
        String rules = SkillTreeChrome.xpRulesText();

        assertTrue(rules.contains("Harder battles give up to 500% more XP"), rules);
        assertTrue(rules.endsWith(lossSentence()), rules);
    }

    @Test
    void theQuotedBonusFollowsTheStrengthAndCapSettings() {
        configure(0.5f, 6f);
        assertTrue(SkillTreeChrome.xpRulesText().contains("up to 250% more XP"));

        configure(1f, 2f);
        assertTrue(SkillTreeChrome.xpRulesText().contains("up to 100% more XP"));
    }

    @Test
    void theReadoutDropsTheDifficultySentenceWhenTheBonusIsTurnedOff() {
        configure(0f, 6f);
        assertEquals(withoutDifficulty(), SkillTreeChrome.xpRulesText());

        configure(1f, 1f);
        assertEquals(withoutDifficulty(), SkillTreeChrome.xpRulesText());
    }
}
