package exiledsector.officers;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.OfficerLevelupPluginImpl;
import com.fs.starfarer.api.plugins.OfficerLevelupPlugin;
import com.fs.starfarer.api.util.Misc;
import org.json.JSONObject;

import java.util.List;
import java.util.Random;

public final class SleeperOfficerLevelup implements OfficerLevelupPlugin {

    private static final String CHOICES_KEY = "officerSkillChoicesBase";
    private static final String MENTORED_CHOICES_KEY = "officerSkillChoicesMentored";
    static final int OLDEST_CHOICES = 4;
    static final int OLDEST_MENTORED_CHOICES = 6;

    private final OfficerLevelupPlugin vanillaLevelup;

    public SleeperOfficerLevelup() {
        this(new OfficerLevelupPluginImpl());
    }

    SleeperOfficerLevelup(OfficerLevelupPlugin vanillaLevelup) {
        this.vanillaLevelup = vanillaLevelup;
    }

    @Override
    public long getXPForLevel(int level) {
        return vanillaLevelup.getXPForLevel(level);
    }

    @Override
    public int getMaxLevel(PersonAPI person) {
        int maxLevel = vanillaLevelup.getMaxLevel(person);
        return SleeperOfficers.isSleeper(person) ? maxLevel + SleeperOfficers.EXTRA_MAX_LEVEL : maxLevel;
    }

    @Override
    public int getMaxEliteSkills(PersonAPI person) {
        int maxEliteSkills = vanillaLevelup.getMaxEliteSkills(person);
        return SleeperOfficers.isSleeper(person) ? maxEliteSkills + SleeperOfficers.EXTRA_MAX_ELITE_SKILLS : maxEliteSkills;
    }

    @Override
    public List<String> pickLevelupSkills(PersonAPI person, Random random) {
        List<String> picks = vanillaLevelup.pickLevelupSkills(person, random);
        if (!SleeperOfficers.isSleeper(person)) {
            return picks;
        }
        return SleeperOfficers.withOfficerSkill(picks, person.getStats(), choices(Misc.isMentored(person)), random);
    }

    static int choices(boolean mentored) {
        JSONObject settings = Global.getSettings().getSettingsJSON();
        return mentored ? settings.optInt(MENTORED_CHOICES_KEY, OLDEST_MENTORED_CHOICES) : settings.optInt(CHOICES_KEY, OLDEST_CHOICES);
    }
}
