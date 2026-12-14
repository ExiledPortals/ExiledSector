package exiledsector.officers;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.plugins.OfficerLevelupPlugin;
import com.fs.starfarer.api.util.Misc;
import org.apache.log4j.Logger;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;
import java.util.Random;

public final class SleeperOfficerLevelup implements OfficerLevelupPlugin {

    static final String PLUGIN_KEY = "officerLevelUp";
    static final String DELEGATE_KEY = "exiledSector_officerLevelUpDelegate";
    private static final String CHOICES_KEY = "officerSkillChoicesBase";
    private static final String MENTORED_CHOICES_KEY = "officerSkillChoicesMentored";
    static final int OLDEST_CHOICES = 4;
    static final int OLDEST_MENTORED_CHOICES = 6;
    private static final Logger LOG = Logger.getLogger(SleeperOfficerLevelup.class);

    private OfficerLevelupPlugin delegate;

    public static void install() {
        try {
            JSONObject plugins = Global.getSettings().getSettingsJSON().getJSONObject("plugins");
            String configured = plugins.optString(PLUGIN_KEY, "");
            if (configured.isEmpty() || configured.equals(SleeperOfficerLevelup.class.getName())) {
                return;
            }
            plugins.put(DELEGATE_KEY, configured);
            plugins.put(PLUGIN_KEY, SleeperOfficerLevelup.class.getName());
            if (!(Global.getSettings().getPlugin(PLUGIN_KEY) instanceof SleeperOfficerLevelup)) {
                LOG.warn("The officer level-up plugin was created before Exiled Sector could wrap it, so sleeper officers level as normal officers");
            }
        } catch (JSONException | RuntimeException e) {
            LOG.error("Failed to wrap the officer level-up plugin", e);
        }
    }

    private OfficerLevelupPlugin delegate() {
        if (delegate == null) {
            delegate = (OfficerLevelupPlugin) Global.getSettings().getPlugin(DELEGATE_KEY);
        }
        return delegate;
    }

    @Override
    public long getXPForLevel(int level) {
        return delegate().getXPForLevel(level);
    }

    @Override
    public int getMaxLevel(PersonAPI person) {
        int maxLevel = delegate().getMaxLevel(person);
        return SleeperOfficers.isSleeper(person) ? maxLevel + SleeperOfficers.EXTRA_MAX_LEVEL : maxLevel;
    }

    @Override
    public int getMaxEliteSkills(PersonAPI person) {
        int maxEliteSkills = delegate().getMaxEliteSkills(person);
        return SleeperOfficers.isSleeper(person) ? maxEliteSkills + SleeperOfficers.EXTRA_MAX_ELITE_SKILLS : maxEliteSkills;
    }

    @Override
    public List<String> pickLevelupSkills(PersonAPI person, Random random) {
        List<String> picks = delegate().pickLevelupSkills(person, random);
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
