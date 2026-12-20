package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.ship.NpcWeaponShare;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class NpcArmamentRules {

    public static final float RANGE_SPREAD = 200f;
    public static final float MAIN_FAMILY_MOUNT_SHARE = 0.6f;
    public static final Set<String> DAMAGE_MIX_JOBS = Set.of("line", "anchor", "strike");
    public static final Set<NpcWeaponAxis> DAMAGE_MIX_AXES = Set.of(NpcWeaponAxis.SHIELD_PRESSURE, NpcWeaponAxis.ARMOUR_CRACKING);
    public static final Set<NpcWeaponAxis> HULL_FINISHER_AXES = Set.of(NpcWeaponAxis.ARMOUR_CRACKING);
    public static final Set<String> FINISHER_FREE_JOBS = Set.of("pure_carrier");
    public static final NpcArmamentRules NONE = new NpcArmamentRules(Set.of(), Set.of(), NpcWeaponRange.UNMODIFIED);
    private static final float TOLERANCE = 0.001f;

    public enum Rule { RANGE_SPREAD, DAMAGE_MIX, MAIN_FAMILY }

    private final Set<NpcWeaponFamily> focusFamilies;
    private final Set<NpcWeaponAxis> neededMixAxes;
    private final NpcWeaponRange range;
    private final Map<WeaponSpecAPI, WeaponFacts> factsByWeapon = new IdentityHashMap<>();

    private record WeaponFacts(boolean antiShip, boolean focus, Set<NpcWeaponAxis> mixAxes, float mountWeight, float range) {
    }

    private NpcArmamentRules(Set<NpcWeaponFamily> focusFamilies, Set<NpcWeaponAxis> neededMixAxes, NpcWeaponRange range) {
        this.focusFamilies = focusFamilies.isEmpty() ? Set.of() : EnumSet.copyOf(focusFamilies);
        this.neededMixAxes = neededMixAxes;
        this.range = range == null ? NpcWeaponRange.UNMODIFIED : range;
    }

    public static NpcArmamentRules of(Set<NpcWeaponFamily> focusFamilies, String jobId, NpcWeaponRange range) {
        return new NpcArmamentRules(focusFamilies, neededMixAxes(jobId), range);
    }

    private static Set<NpcWeaponAxis> neededMixAxes(String jobId) {
        if (jobId == null || FINISHER_FREE_JOBS.contains(jobId)) {
            return Set.of();
        }
        return DAMAGE_MIX_JOBS.contains(jobId) ? DAMAGE_MIX_AXES : HULL_FINISHER_AXES;
    }

    public static boolean isAntiShip(WeaponSpecAPI weapon) {
        NpcWeaponProfile profile = weapon == null ? null : NpcWeaponProfiles.of(weapon.getWeaponId());
        return profile != null && !profile.missileLike() && !isPointDefense(weapon);
    }

    public static boolean isPointDefense(WeaponSpecAPI weapon) {
        Set<AIHints> hints = weapon == null ? null : weapon.getAIHints();
        return hints != null && (hints.contains(AIHints.PD) || hints.contains(AIHints.PD_ONLY));
    }

    public static Set<NpcWeaponAxis> mixAxesOf(WeaponSpecAPI weapon) {
        Set<NpcWeaponAxis> axes = EnumSet.noneOf(NpcWeaponAxis.class);
        if (!isAntiShip(weapon)) {
            return axes;
        }
        axes.addAll(NpcJobGap.strongAxesOf(NpcWeaponProfiles.of(weapon.getWeaponId())));
        axes.retainAll(DAMAGE_MIX_AXES);
        return axes;
    }

    public static List<WeaponSpecAPI> fittedWeapons(ShipVariantAPI variant) {
        List<WeaponSpecAPI> fitted = new ArrayList<>();
        ShipHullSpecAPI hullSpec = variant.getHullSpec();
        Collection<String> slotIds = variant.getFittedWeaponSlots();
        if (hullSpec == null || slotIds == null) {
            return fitted;
        }
        for (String slotId : new TreeSet<>(slotIds)) {
            WeaponSlotAPI slot = hullSpec.getWeaponSlotAPI(slotId);
            WeaponSpecAPI weapon = variant.getWeaponSpec(slotId);
            if (weapon != null && slot != null && !slot.isDecorative() && !slot.isSystemSlot() && !slot.isStationModule()) {
                fitted.add(weapon);
            }
        }
        return fitted;
    }

    private WeaponFacts factsOf(WeaponSpecAPI weapon) {
        WeaponFacts facts = factsByWeapon.get(weapon);
        if (facts == null) {
            facts = new WeaponFacts(isAntiShip(weapon), weapon != null && focusFamilies.contains(NpcWeaponProfiles.familyOf(weapon.getWeaponId())),
                    mixAxesOf(weapon), weapon == null ? 0f : NpcWeaponShare.mountWeight(weapon.getSize()), weapon == null ? 0f : range.of(weapon));
            if (this != NONE) {
                factsByWeapon.put(weapon, facts);
            }
        }
        return facts;
    }

    public boolean needsDamageMix() {
        return !neededMixAxes.isEmpty();
    }

    public float rangeOf(WeaponSpecAPI weapon) {
        return factsOf(weapon).range();
    }

    public boolean isFocus(WeaponSpecAPI weapon) {
        return factsOf(weapon).focus();
    }

    public float anchor(Collection<WeaponSpecAPI> fitted) {
        float focusAnchor = weightedRange(fitted, true);
        return focusAnchor > 0f ? focusAnchor : weightedRange(fitted, false);
    }

    private float weightedRange(Collection<WeaponSpecAPI> fitted, boolean focusOnly) {
        float weightedRange = 0f;
        float mountWeight = 0f;
        for (WeaponSpecAPI weapon : fitted) {
            WeaponFacts facts = factsOf(weapon);
            if (facts.antiShip() && (!focusOnly || facts.focus())) {
                float weaponMountWeight = facts.mountWeight();
                weightedRange += weaponMountWeight * rangeOf(weapon);
                mountWeight += weaponMountWeight;
            }
        }
        return mountWeight <= 0f ? 0f : weightedRange / mountWeight;
    }

    public boolean inWindow(WeaponSpecAPI weapon, float anchor) {
        return !factsOf(weapon).antiShip() || anchor <= 0f || distanceFromWindow(weapon, anchor) <= TOLERANCE;
    }

    public float distanceFromWindow(WeaponSpecAPI weapon, float anchor) {
        return Math.max(0f, Math.abs(rangeOf(weapon) - anchor) - RANGE_SPREAD / 2f);
    }

    public float spreadExcess(Collection<WeaponSpecAPI> fitted) {
        float shortest = Float.MAX_VALUE;
        float longest = 0f;
        for (WeaponSpecAPI weapon : fitted) {
            WeaponFacts facts = factsOf(weapon);
            if (facts.antiShip()) {
                float weaponRange = facts.range();
                shortest = Math.min(shortest, weaponRange);
                longest = Math.max(longest, weaponRange);
            }
        }
        return longest <= 0f ? 0f : Math.max(0f, longest - shortest - RANGE_SPREAD);
    }

    public Set<NpcWeaponAxis> mixCovered(Collection<WeaponSpecAPI> fitted) {
        Set<NpcWeaponAxis> covered = EnumSet.noneOf(NpcWeaponAxis.class);
        fitted.forEach(weapon -> covered.addAll(factsOf(weapon).mixAxes()));
        return covered;
    }

    public Set<NpcWeaponAxis> mixMissing(Collection<WeaponSpecAPI> fitted) {
        Set<NpcWeaponAxis> missing = EnumSet.noneOf(NpcWeaponAxis.class);
        if (fitted.stream().anyMatch(weapon -> factsOf(weapon).antiShip())) {
            missing.addAll(neededMixAxes);
            missing.removeAll(mixCovered(fitted));
        }
        return missing;
    }

    public boolean keepsMix(Collection<WeaponSpecAPI> before, Collection<WeaponSpecAPI> after) {
        Set<NpcWeaponAxis> keptAxes = EnumSet.noneOf(NpcWeaponAxis.class);
        keptAxes.addAll(neededMixAxes);
        keptAxes.retainAll(mixCovered(before));
        return mixCovered(after).containsAll(keptAxes);
    }

    public boolean fillsMixGap(WeaponSpecAPI weapon, Collection<WeaponSpecAPI> fitted) {
        if (!needsDamageMix() || isFocus(weapon)) {
            return false;
        }
        Set<NpcWeaponAxis> focusAxes = EnumSet.noneOf(NpcWeaponAxis.class);
        fitted.stream().filter(this::isFocus).forEach(focusWeapon -> focusAxes.addAll(factsOf(focusWeapon).mixAxes()));
        Set<NpcWeaponAxis> filled = EnumSet.noneOf(NpcWeaponAxis.class);
        filled.addAll(factsOf(weapon).mixAxes());
        filled.retainAll(neededMixAxes);
        filled.removeAll(focusAxes);
        return !filled.isEmpty();
    }

    public float focusShare(Collection<WeaponSpecAPI> fitted) {
        if (focusFamilies.stream().noneMatch(family -> family != NpcWeaponFamily.STRIKECRAFT)) {
            return 1f;
        }
        float focusWeight = 0f;
        float countedWeight = 0f;
        for (WeaponSpecAPI weapon : fitted) {
            WeaponFacts facts = factsOf(weapon);
            if (!facts.antiShip() || fillsMixGap(weapon, fitted)) {
                continue;
            }
            float mountWeight = facts.mountWeight();
            countedWeight += mountWeight;
            if (facts.focus()) {
                focusWeight += mountWeight;
            }
        }
        return countedWeight <= 0f ? 1f : focusWeight / countedWeight;
    }

    public Set<Rule> broken(Collection<WeaponSpecAPI> fitted) {
        Set<Rule> broken = EnumSet.noneOf(Rule.class);
        if (this == NONE) {
            return broken;
        }
        if (spreadExcess(fitted) > TOLERANCE) {
            broken.add(Rule.RANGE_SPREAD);
        }
        if (!mixMissing(fitted).isEmpty()) {
            broken.add(Rule.DAMAGE_MIX);
        }
        if (focusShare(fitted) < MAIN_FAMILY_MOUNT_SHARE - TOLERANCE) {
            broken.add(Rule.MAIN_FAMILY);
        }
        return broken;
    }

    public boolean keeps(Collection<WeaponSpecAPI> before, Collection<WeaponSpecAPI> after) {
        if (this == NONE) {
            return true;
        }
        float excessBefore = spreadExcess(before);
        if (spreadExcess(after) > excessBefore + TOLERANCE) {
            return false;
        }
        if (!keepsMix(before, after)) {
            return false;
        }
        return focusShare(after) >= Math.min(MAIN_FAMILY_MOUNT_SHARE, focusShare(before)) - TOLERANCE;
    }
}
