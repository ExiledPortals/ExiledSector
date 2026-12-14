package exiledsector.officers;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import com.fs.starfarer.api.impl.campaign.ids.Ranks;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class SleeperOfficers {

    public static final String SLEEPER_KEY = "$exiledSector_sleeperOfficer";
    public static final int EXTRA_MAX_LEVEL = 1;
    public static final int EXTRA_MAX_ELITE_SKILLS = 1;
    static final List<String> PERSONALITIES = List.of(Personalities.CAUTIOUS, Personalities.STEADY, Personalities.AGGRESSIVE, Personalities.RECKLESS);

    private SleeperOfficers() {
    }

    public static boolean isSleeper(PersonAPI person) {
        MemoryAPI memory = person == null ? null : person.getMemoryWithoutUpdate();
        return memory != null && memory.getBoolean(SLEEPER_KEY);
    }

    public static void markSleeper(PersonAPI person) {
        person.getMemoryWithoutUpdate().set(SLEEPER_KEY, true);
    }

    public static PersonAPI create(long seed) {
        Random random = new Random(seed);
        FactionAPI faction = Global.getSector().getFaction(Factions.INDEPENDENT);
        PersonAPI person = faction.createRandomPerson(random);
        person.setRankId(Ranks.SPACE_LIEUTENANT);
        person.setPostId(Ranks.POST_OFFICER);
        person.setPersonality(PERSONALITIES.get(random.nextInt(PERSONALITIES.size())));
        MutableCharacterStatsAPI stats = person.getStats();
        stats.setSkipRefresh(true);
        stats.setLevel(1);
        String skillId = startingSkill(seed);
        if (skillId != null) {
            stats.setSkillLevel(skillId, 1f);
        }
        stats.setSkipRefresh(false);
        stats.refreshCharacterStatsEffects();
        markSleeper(person);
        return person;
    }

    public static String startingSkill(long seed) {
        List<OfficerSkill> skills = new ArrayList<>(OfficerSkills.all());
        if (skills.isEmpty()) {
            return null;
        }
        return skills.get(Math.floorMod(Long.hashCode(seed * 0x9E3779B97F4A7C15L), skills.size())).id();
    }

    public static List<String> unlearnedOfficerSkills(MutableCharacterStatsAPI stats) {
        List<String> unlearned = new ArrayList<>();
        for (OfficerSkill skill : OfficerSkills.all()) {
            if (stats == null || stats.getSkillLevel(skill.id()) <= 0f) {
                unlearned.add(skill.id());
            }
        }
        return unlearned;
    }

    public static List<String> withOfficerSkill(List<String> picks, MutableCharacterStatsAPI stats, int choices, Random random) {
        List<String> unlearned = unlearnedOfficerSkills(stats);
        if (unlearned.isEmpty() || picks.stream().anyMatch(unlearned::contains)) {
            return picks;
        }
        String officerSkill = unlearned.get((random == null ? new Random() : random).nextInt(unlearned.size()));
        List<String> withSkill = new ArrayList<>(picks);
        if (withSkill.size() >= Math.max(1, choices)) {
            withSkill.set(withSkill.size() - 1, officerSkill);
        } else {
            withSkill.add(officerSkill);
        }
        return withSkill;
    }
}
