package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.weapon.NpcWeaponProfile;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public final class NpcAutofitTags {

    public static final String KINETIC = "kinetic";
    public static final String HIGH_EXPLOSIVE = "he";
    public static final String ENERGY = "energy";
    public static final String POINT_DEFENSE = "pd";
    public static final String BEAM = "beam";
    public static final String STRIKE = "strike";
    public static final String MISSILE = "missile";
    public static final String UTILITY = "utility";
    public static final String ROCKET = "rocket";
    public static final String SWARM = "swarm";
    static final Set<String> CATEGORIES = Set.of(KINETIC, HIGH_EXPLOSIVE, ENERGY, POINT_DEFENSE, BEAM, STRIKE, MISSILE, UTILITY, ROCKET, SWARM);
    static final Set<String> MISSILE_CATEGORIES = Set.of(MISSILE, UTILITY, ROCKET, SWARM);
    static final Set<String> MISSILE_LIKE_CATEGORIES = Set.of(MISSILE, UTILITY, ROCKET, SWARM, STRIKE);
    static final Set<String> BEAM_CATEGORIES = Set.of(BEAM, POINT_DEFENSE);
    static final int HIGHEST_LEVEL = 99;
    private static final Set<AIHints> POINT_DEFENSE_HINTS = EnumSet.of(AIHints.PD, AIHints.PD_ONLY, AIHints.PD_ALSO, AIHints.ANTI_FTR);

    public record CategoryTag(String category, int level) {
    }

    private NpcAutofitTags() {
    }

    public static CategoryTag parse(String tag) {
        if (tag == null) {
            return null;
        }
        int digitsStart = tag.length();
        while (digitsStart > 0 && Character.isDigit(tag.charAt(digitsStart - 1))) {
            digitsStart--;
        }
        if (digitsStart == 0 || digitsStart == tag.length()) {
            return null;
        }
        String category = tag.substring(0, digitsStart);
        if (!CATEGORIES.contains(category)) {
            return null;
        }
        try {
            int level = Integer.parseInt(tag.substring(digitsStart));
            return level <= HIGHEST_LEVEL && tag.equals(category + level) ? new CategoryTag(category, level) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static List<String> categoriesInPriorityOrder(WeaponSpecAPI weapon) {
        List<String> categories = new ArrayList<>();
        List<String> entries = weapon == null ? null : weapon.getAutofitCategoriesInPriorityOrder();
        for (String entry : entries == null ? List.<String>of() : entries) {
            String category = CATEGORIES.contains(entry) ? entry : categoryOf(parse(entry));
            if (category != null && !categories.contains(category)) {
                categories.add(category);
            }
        }
        return categories;
    }

    public static CategoryTag tagIn(WeaponSpecAPI weapon, String category) {
        Set<String> tags = weapon == null ? null : weapon.getTags();
        for (String tag : tags == null || category == null ? Set.<String>of() : tags) {
            CategoryTag categoryTag = parse(tag);
            if (categoryTag != null && categoryTag.category().equals(category)) {
                return categoryTag;
            }
        }
        return null;
    }

    public static String usedCategory(WeaponSpecAPI desired, WeaponSpecAPI fitted) {
        for (String category : categoriesInPriorityOrder(desired)) {
            if (tagIn(fitted, category) != null) {
                return category;
            }
        }
        return null;
    }

    public static boolean agreeWith(WeaponSpecAPI weapon, NpcWeaponProfile profile) {
        List<CategoryTag> categoryTags = allOf(weapon);
        if (categoryTags.isEmpty() || profile == null || weapon.getAutofitCategory() == null || !CATEGORIES.contains(weapon.getAutofitCategory())) {
            return false;
        }
        boolean beam = profile.family() == NpcWeaponFamily.BEAM;
        boolean missileLike = profile.missileLike();
        Set<AIHints> hints = weapon.getAIHints();
        boolean pointDefense = hints != null && hints.stream().anyMatch(POINT_DEFENSE_HINTS::contains);
        boolean beamPlace = false;
        boolean missilePlace = false;
        for (CategoryTag categoryTag : categoryTags) {
            String category = categoryTag.category();
            if (BEAM.equals(category) && !beam || MISSILE_CATEGORIES.contains(category) && !missileLike || POINT_DEFENSE.equals(category) && !pointDefense) {
                return false;
            }
            beamPlace |= BEAM_CATEGORIES.contains(category);
            missilePlace |= MISSILE_LIKE_CATEGORIES.contains(category);
        }
        return (!beam || beamPlace) && (!missileLike || missilePlace);
    }

    private static List<CategoryTag> allOf(WeaponSpecAPI weapon) {
        List<CategoryTag> categoryTags = new ArrayList<>();
        Set<String> tags = weapon == null ? null : weapon.getTags();
        for (String tag : tags == null ? Set.<String>of() : tags) {
            CategoryTag categoryTag = parse(tag);
            if (categoryTag != null) {
                categoryTags.add(categoryTag);
            }
        }
        return categoryTags;
    }

    private static String categoryOf(CategoryTag categoryTag) {
        return categoryTag == null ? null : categoryTag.category();
    }
}
