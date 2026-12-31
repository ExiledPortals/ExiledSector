package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.DerivedWeaponStatsAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.plan.NpcPlanRange;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public record NpcWeaponProperty(String id, Function<WeaponSpecAPI, Float> matchOf) {

    static final float EMP_OVER_DAMAGE = 2f;
    public static final String ALL_OF = "+";
    public static final String ONE_OF = "|";
    static final String SHIELD_SPIKE = "shield_spike";
    public static final String RANGE_OVER_PREFIX = "over_";
    private static final String ALTERNATIVES_OPEN = "(";
    private static final String ALTERNATIVES_CLOSE = ")";
    private static final Pattern ID_SEPARATORS = Pattern.compile("[+|()]");
    private static final Map<String, NpcWeaponProperty> PROPERTIES_BY_ID = index();

    public float match(WeaponSpecAPI weapon) {
        return weapon == null ? 0f : matchOf.apply(weapon);
    }

    public static NpcWeaponProperty byId(String propertyId) {
        if (propertyId == null) {
            return null;
        }
        String trimmed = propertyId.trim();
        NpcWeaponProperty property = PROPERTIES_BY_ID.get(trimmed);
        return property != null ? property : rangeOver(trimmed);
    }

    private static NpcWeaponProperty rangeOver(String propertyId) {
        if (!propertyId.startsWith(RANGE_OVER_PREFIX)) {
            return null;
        }
        float minimumRange;
        try {
            minimumRange = Integer.parseInt(propertyId.substring(RANGE_OVER_PREFIX.length()));
        } catch (NumberFormatException notANumber) {
            return null;
        }
        return minimumRange <= 0f ? null : new NpcWeaponProperty(propertyId, weapon -> weapon.getMaxRange() > minimumRange ? 1f : 0f);
    }

    public static NpcWeaponProperty parse(String expression) {
        String compact = expression == null ? "" : expression.replace(" ", "");
        if (compact.isEmpty()) {
            return null;
        }
        List<NpcWeaponProperty> allOf = new ArrayList<>();
        for (String part : compact.split("\\" + ALL_OF, -1)) {
            NpcWeaponProperty partProperty = part.startsWith(ALTERNATIVES_OPEN) && part.endsWith(ALTERNATIVES_CLOSE)
                    ? oneOf(part.substring(1, part.length() - 1)) : byId(part);
            if (partProperty == null) {
                return null;
            }
            allOf.add(partProperty);
        }
        if (allOf.size() == 1) {
            return allOf.get(0);
        }
        return new NpcWeaponProperty(compact, weapon -> {
            float match = 1f;
            for (NpcWeaponProperty partProperty : allOf) {
                match = Math.min(match, partProperty.match(weapon));
            }
            return match;
        });
    }

    public boolean asksForPointDefense() {
        return ID_SEPARATORS.splitAsStream(id).anyMatch(NpcWeaponAxis.POINT_DEFENSE.id()::equals);
    }

    public static List<String> ids() {
        return List.copyOf(PROPERTIES_BY_ID.keySet());
    }

    private static NpcWeaponProperty oneOf(String alternativesText) {
        List<NpcWeaponProperty> alternatives = new ArrayList<>();
        for (String alternative : alternativesText.split("\\" + ONE_OF, -1)) {
            NpcWeaponProperty alternativeProperty = byId(alternative);
            if (alternativeProperty == null) {
                return null;
            }
            alternatives.add(alternativeProperty);
        }
        return new NpcWeaponProperty(ALTERNATIVES_OPEN + alternativesText + ALTERNATIVES_CLOSE, weapon -> {
            float match = 0f;
            for (NpcWeaponProperty alternativeProperty : alternatives) {
                match = Math.max(match, alternativeProperty.match(weapon));
            }
            return match;
        });
    }

    private static Map<String, NpcWeaponProperty> index() {
        List<NpcWeaponProperty> properties = new ArrayList<>();
        for (NpcWeaponFamily group : List.of(NpcWeaponFamily.BALLISTIC, NpcWeaponFamily.NON_BEAM_ENERGY, NpcWeaponFamily.BEAM, NpcWeaponFamily.MISSILE)) {
            properties.add(new NpcWeaponProperty(group.tag(), weapon -> group == NpcWeaponProfiles.familyOf(weapon.getWeaponId()) ? 1f : 0f));
        }
        properties.add(new NpcWeaponProperty("energy", weapon -> isEnergy(weapon) ? 1f : 0f));
        properties.add(new NpcWeaponProperty("non_beam", weapon -> weapon.isBeam() ? 0f : 1f));
        properties.add(new NpcWeaponProperty("close", weapon -> NpcPlanRange.CLOSE.holds(weapon.getMaxRange()) ? 1f : 0f));
        properties.add(new NpcWeaponProperty("mid", weapon -> NpcPlanRange.MID.holds(weapon.getMaxRange()) ? 1f : 0f));
        properties.add(new NpcWeaponProperty("long", weapon -> NpcPlanRange.LONG.holds(weapon.getMaxRange()) ? 1f : 0f));
        properties.add(damageType("kinetic", DamageType.KINETIC));
        properties.add(damageType("high_explosive", DamageType.HIGH_EXPLOSIVE));
        properties.add(damageType("fragmentation", DamageType.FRAGMENTATION));
        properties.add(damageType("energy_damage", DamageType.ENERGY));
        properties.add(new NpcWeaponProperty("emp", weapon -> mainlyEmp(weapon) ? 1f : 0f));
        properties.add(new NpcWeaponProperty("torpedo", weapon -> isUnguidedTorpedo(weapon) ? 1f : 0f));
        properties.add(new NpcWeaponProperty("guided", weapon -> NpcWeaponMeasures.isGuided(NpcWeaponMeasures.hintsOf(weapon)) ? 1f : 0f));
        properties.add(new NpcWeaponProperty("good_tracking", weapon -> NpcWeaponMeasures.hintsOf(weapon).contains(AIHints.DO_NOT_AIM) ? 1f : 0f));
        properties.add(new NpcWeaponProperty(SHIELD_SPIKE, NpcWeaponProperty::shieldSpikeMatch));
        for (NpcWeaponAxis axis : NpcWeaponAxis.values()) {
            properties.add(new NpcWeaponProperty(axis.id(), weapon -> axisMatch(weapon, axis)));
        }
        return properties.stream().collect(Collectors.toMap(NpcWeaponProperty::id, Function.identity(), (first, second) -> first,
                LinkedHashMap::new));
    }

    private static NpcWeaponProperty damageType(String propertyId, DamageType damageType) {
        return new NpcWeaponProperty(propertyId, weapon -> weapon.getDamageType() == damageType ? 1f : 0f);
    }

    private static boolean mainlyEmp(WeaponSpecAPI weapon) {
        DerivedWeaponStatsAPI derived = weapon.getDerivedStats();
        if (derived == null || !(derived.getEmpPerShot() > 0f)) {
            return false;
        }
        float empPerSecond = derived.getEmpPerSecond();
        if (Float.isNaN(empPerSecond) || derived.getDamagePerShot() <= 0f) {
            return true;
        }
        return empPerSecond >= EMP_OVER_DAMAGE * derived.getDps();
    }

    private static boolean isUnguidedTorpedo(WeaponSpecAPI weapon) {
        Set<AIHints> hints = NpcWeaponMeasures.hintsOf(weapon);
        return NpcWeaponProfiles.familyOf(weapon.getWeaponId()) == NpcWeaponFamily.MISSILE && hints.contains(AIHints.STRIKE)
                && !NpcWeaponMeasures.isGuided(hints);
    }

    private static boolean isEnergy(WeaponSpecAPI weapon) {
        NpcWeaponFamily family = NpcWeaponProfiles.familyOf(weapon.getWeaponId());
        return family == NpcWeaponFamily.NON_BEAM_ENERGY || family == NpcWeaponFamily.BEAM || weapon.getType() == WeaponType.ENERGY;
    }

    private static float shieldSpikeMatch(WeaponSpecAPI weapon) {
        NpcWeaponProfile profile = NpcWeaponProfiles.of(weapon.getWeaponId());
        return profile == null ? 0f : profile.shieldSpike();
    }

    private static float axisMatch(WeaponSpecAPI weapon, NpcWeaponAxis axis) {
        NpcWeaponProfile profile = NpcWeaponProfiles.of(weapon.getWeaponId());
        return profile == null ? 0f : Math.max(0f, Math.min(1f, profile.score(axis)));
    }
}
