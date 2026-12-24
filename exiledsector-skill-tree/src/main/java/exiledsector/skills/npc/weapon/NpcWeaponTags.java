package exiledsector.skills.npc.weapon;

import exiledsector.SpecTraits;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;

import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class NpcWeaponTags {

    public static final String BALLISTIC = "ballistic";
    public static final String ENERGY = "energy";
    public static final String MISSILE = "missile";
    public static final String BEAM = "beam";
    public static final String POINT_DEFENSE = "point_defense";
    public static final String STRIKE = "strike";
    public static final String ANTI_FIGHTER = "anti_fighter";
    public static final String LONG_RANGE = "long_range";
    public static final String SHORT_RANGE = "short_range";
    static final float STRONG_AXIS = 0.5f;
    private static final Map<String, NpcWeaponAxis> AXIS_TAGS = Map.of("burst", NpcWeaponAxis.BURST, "sustain", NpcWeaponAxis.SUSTAIN,
            "shield_pressure", NpcWeaponAxis.SHIELD_PRESSURE, "armour_cracking", NpcWeaponAxis.ARMOUR_CRACKING, "disable", NpcWeaponAxis.DISABLE);

    private NpcWeaponTags() {
    }

    public static Set<String> of(WeaponSpecAPI weapon) {
        Set<String> tags = new TreeSet<>();
        if (weapon.getType() == WeaponType.BALLISTIC) {
            tags.add(BALLISTIC);
        } else if (weapon.getType() == WeaponType.ENERGY) {
            tags.add(ENERGY);
        } else if (weapon.getType() == WeaponType.MISSILE) {
            tags.add(MISSILE);
        }
        if (weapon.isBeam()) {
            tags.add(BEAM);
        }
        if (SpecTraits.isPointDefense(weapon)) {
            tags.add(POINT_DEFENSE);
        }
        Set<AIHints> hints = weapon.getAIHints();
        if (hints != null && hints.contains(AIHints.STRIKE)) {
            tags.add(STRIKE);
        }
        if (hints != null && hints.contains(AIHints.ANTI_FTR)) {
            tags.add(ANTI_FIGHTER);
        }
        NpcWeaponProfile profile = NpcWeaponProfiles.of(weapon.getWeaponId());
        if (profile != null) {
            AXIS_TAGS.forEach((tag, axis) -> {
                if (profile.score(axis) >= STRONG_AXIS) {
                    tags.add(tag);
                }
            });
            tags.add(profile.score(NpcWeaponAxis.RANGE) >= STRONG_AXIS ? LONG_RANGE : SHORT_RANGE);
        }
        return tags;
    }
}
