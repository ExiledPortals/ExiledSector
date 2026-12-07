package exiledsector.skills;

import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.SkillEffectNames;
import exiledsector.skills.skilleffect.aura.AuraSkillEffect;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DescribedEffectsTest {

    private static List<String> plainLines(SkillTypeEffect... effects) {
        return DescribedEffects.of(List.of(effects), null).stream().map(line -> line.text().plain()).toList();
    }

    @Test
    void aParentLineShowsTheValueItsCompanionRaisesAndTheCompanionDropsOut() {
        List<String> lines = plainLines(new SkillTypeEffect(AuraSkillEffect.SMALLER_ALLY_DAMAGE_TAKEN_MULT, 10f),
                new SkillTypeEffect(AuraSkillEffect.SMALLER_ALLY_DAMAGE_TAKEN_RANGE_FLAT, 400f));

        String parentAlone = plainLines(new SkillTypeEffect(AuraSkillEffect.SMALLER_ALLY_DAMAGE_TAKEN_MULT, 10f)).get(0);
        Matcher baseRange = Pattern.compile("within (\\d+) su").matcher(parentAlone);

        assertTrue(baseRange.find(), parentAlone);
        assertEquals(1, lines.size());
        assertTrue(lines.get(0).contains("within " + (Integer.parseInt(baseRange.group(1)) + 400) + " su"), lines.get(0));
    }

    @Test
    void solarisOverdriveListsItsBonusesUnderTheDurationAndEndsOnTheCooldown() {
        List<String> lines = plainLines(new SkillTypeEffect(WeaponSkillEffect.SOLARIS_OVERDRIVE_SECONDS_FLAT, 4f),
                new SkillTypeEffect(WeaponSkillEffect.SOLARIS_OVERDRIVE_PROJECTILE_SPEED_PERCENT, 50f),
                new SkillTypeEffect(WeaponSkillEffect.SOLARIS_OVERDRIVE_RATE_OF_FIRE_PERCENT, 25f));

        assertEquals(1, lines.size());
        List<String> rows = List.of(lines.get(0).split("\n"));
        assertEquals(List.of(
                "For 4 seconds after this ship's system activates:",
                "• Weapons cost no flux to fire",
                "• 50% increased weapon projectile speed",
                "• 25% increased weapon rate of fire",
                ""), rows.subList(0, 5));
        assertEquals(6, rows.size());
        assertTrue(rows.get(5).matches("Cooldown: \\d+s"), rows.get(5));
    }

    @Test
    void aCompanionWithoutItsParentKeepsItsOwnLine() {
        List<String> lines = plainLines(new SkillTypeEffect(WeaponSkillEffect.PIRATE_FRENZY_SECONDS_FLAT, 5f));

        assertEquals(1, lines.size());
        assertTrue(lines.get(0).contains("+5"), lines.get(0));
    }

    @Test
    void everyCompanionSharesALineWithItsParents() {
        for (String name : SkillEffectNames.all()) {
            SkillEffect effect = SkillEffect.byName(name);
            for (SkillEffect parent : effect.refines()) {
                List<String> lines = plainLines(new SkillTypeEffect(parent, 10f), new SkillTypeEffect(effect, 5f));
                assertEquals(1, lines.size(), effect.name() + " should fold into " + parent.name());
            }
        }
    }
}
