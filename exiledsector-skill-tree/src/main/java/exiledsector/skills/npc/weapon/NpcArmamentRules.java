package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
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
    public static final List<NpcWeaponAxis> DAMAGE_MIX_AXES_BY_PRIORITY = List.of(NpcWeaponAxis.SHIELD_PRESSURE, NpcWeaponAxis.ARMOUR_CRACKING);
    public static final Set<NpcWeaponAxis> MISSILE_MIX_AXES = Set.of(NpcWeaponAxis.ARMOUR_CRACKING);
    public static final Set<NpcWeaponAxis> BEAM_MIX_AXES = Set.of(NpcWeaponAxis.ARMOUR_CRACKING);
    public static final Set<String> NO_FLUX_PRESSURE_JOBS = Set.of("pure_carrier");
    public static final Set<String> ARMOUR_CRACKING_JOBS = Set.of("line", "anchor", "strike");
    public static final int FEW_GUN_FRIGATE_MOUNTS = 2;
    public static final NpcArmamentRules NONE = new NpcArmamentRules(Set.of(), null, NpcWeaponRange.UNMODIFIED, ShipFacts.GUNSHIP, null);
    private static final float TOLERANCE = 0.001f;

    public enum Rule { RANGE_SPREAD, DAMAGE_MIX, MAIN_FAMILY, BUILDAROUND }

    public record ShipFacts(boolean frigate, boolean carriesWings, boolean bombersCrackArmour) {

        public static final ShipFacts GUNSHIP = new ShipFacts(false, false, false);

        public static ShipFacts of(FleetMemberAPI member) {
            ShipHullSpecAPI hullSpec = member.getHullSpec();
            List<FighterWingSpecAPI> wings = wingsOf(member.getVariant());
            return new ShipFacts(hullSpec != null && hullSpec.getHullSize() == HullSize.FRIGATE, !wings.isEmpty(),
                    wings.stream().anyMatch(wing -> wing.getRole() == WingRole.BOMBER));
        }

        private static List<FighterWingSpecAPI> wingsOf(ShipVariantAPI variant) {
            List<String> wingIds = variant == null ? null : variant.getWings();
            List<FighterWingSpecAPI> wings = new ArrayList<>();
            if (wingIds == null || Global.getSettings() == null) {
                return wings;
            }
            for (String wingId : wingIds) {
                FighterWingSpecAPI wing = wingId == null ? null : Global.getSettings().getFighterWingSpec(wingId);
                if (wing != null) {
                    wings.add(wing);
                }
            }
            return wings;
        }
    }

    private final Set<NpcWeaponFamily> focusFamilies;
    private final NpcSlotArmament slotArmament;
    private final boolean fluxPressureNeeded;
    private final boolean armourCrackingNeeded;
    private final boolean frigate;
    private final NpcWeaponRange range;
    private final Map<WeaponSpecAPI, WeaponFacts> factsByWeapon = new IdentityHashMap<>();

    private record WeaponFacts(boolean antiShip, boolean focus, boolean offSlot, Set<NpcWeaponAxis> mixAxes, float mountWeight, float range) {
    }

    private NpcArmamentRules(Set<NpcWeaponFamily> focusFamilies, String jobId, NpcWeaponRange range, ShipFacts ship, NpcSlotArmament slotArmament) {
        this.focusFamilies = focusFamilies.isEmpty() ? EnumSet.noneOf(NpcWeaponFamily.class) : EnumSet.copyOf(focusFamilies);
        this.slotArmament = slotArmament;
        if (slotArmament == null) {
            this.fluxPressureNeeded = jobId != null && !NO_FLUX_PRESSURE_JOBS.contains(jobId);
            this.armourCrackingNeeded = jobId != null && ARMOUR_CRACKING_JOBS.contains(jobId) && !ship.bombersCrackArmour();
        } else {
            Set<NpcWeaponFamily> pressureGroups = slotArmament.pressureGroups();
            Set<NpcWeaponFamily> finisherGroups = slotArmament.finisherGroups();
            this.fluxPressureNeeded = !pressureGroups.isEmpty() && !(pressureGroups.contains(NpcWeaponFamily.STRIKECRAFT) && ship.carriesWings());
            this.armourCrackingNeeded = !finisherGroups.isEmpty()
                    && !(finisherGroups.contains(NpcWeaponFamily.STRIKECRAFT) && ship.bombersCrackArmour());
        }
        this.frigate = ship.frigate();
        this.range = range == null ? NpcWeaponRange.UNMODIFIED : range;
    }

    public static NpcArmamentRules of(Set<NpcWeaponFamily> focusFamilies, String jobId, NpcWeaponRange range) {
        return of(focusFamilies, jobId, range, ShipFacts.GUNSHIP);
    }

    public static NpcArmamentRules of(Set<NpcWeaponFamily> focusFamilies, String jobId, NpcWeaponRange range, ShipFacts ship) {
        return new NpcArmamentRules(focusFamilies, jobId, range, ship, null);
    }

    public static NpcArmamentRules forSlot(Set<NpcWeaponFamily> focusFamilies, NpcSlotArmament slotArmament, NpcWeaponRange range, ShipFacts ship) {
        return new NpcArmamentRules(focusFamilies, null, range, ship, slotArmament);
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
        NpcWeaponProfile profile = weapon == null ? null : NpcWeaponProfiles.of(weapon.getWeaponId());
        if (profile == null || isPointDefense(weapon)) {
            return axes;
        }
        axes.addAll(NpcJobGap.strongAxesOf(profile));
        axes.retainAll(mixAxesFor(weapon, profile));
        return axes;
    }

    private static Collection<NpcWeaponAxis> mixAxesFor(WeaponSpecAPI weapon, NpcWeaponProfile profile) {
        if (profile.missileLike()) {
            return MISSILE_MIX_AXES;
        }
        return weapon.isBeam() ? BEAM_MIX_AXES : DAMAGE_MIX_AXES_BY_PRIORITY;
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

    public Set<NpcWeaponAxis> coveredAxesOf(WeaponSpecAPI weapon) {
        if (slotArmament == null) {
            return mixAxesOf(weapon);
        }
        Set<NpcWeaponAxis> axes = EnumSet.noneOf(NpcWeaponAxis.class);
        NpcWeaponProfile profile = weapon == null ? null : NpcWeaponProfiles.of(weapon.getWeaponId());
        if (profile == null || profile.family() == null || isPointDefense(weapon)) {
            return axes;
        }
        Set<NpcWeaponAxis> strongAxes = NpcJobGap.strongAxesOf(profile);
        if (slotArmament.pressureGroups().contains(profile.family()) && (weapon.isBeam() || strongAxes.contains(NpcWeaponAxis.SHIELD_PRESSURE))) {
            axes.add(NpcWeaponAxis.SHIELD_PRESSURE);
        }
        if (slotArmament.finisherGroups().contains(profile.family()) && strongAxes.contains(NpcWeaponAxis.ARMOUR_CRACKING)) {
            axes.add(NpcWeaponAxis.ARMOUR_CRACKING);
        }
        return axes;
    }

    private WeaponFacts factsOf(WeaponSpecAPI weapon) {
        WeaponFacts facts = factsByWeapon.get(weapon);
        if (facts == null) {
            NpcWeaponFamily family = weapon == null ? null : NpcWeaponProfiles.familyOf(weapon.getWeaponId());
            boolean offSlot = slotArmament != null && weapon != null && !isPointDefense(weapon) && !slotArmament.admits(family)
                    && !slotArmament.weaponRules().wants(weapon);
            facts = new WeaponFacts(isAntiShip(weapon), weapon != null && focusFamilies.contains(family), offSlot, coveredAxesOf(weapon),
                    weapon == null ? 0f : NpcWeaponShare.mountWeight(weapon.getSize()), weapon == null ? 0f : range.of(weapon));
            if (this != NONE) {
                factsByWeapon.put(weapon, facts);
            }
        }
        return facts;
    }

    public boolean needsDamageMix() {
        return fluxPressureNeeded || armourCrackingNeeded;
    }

    public Set<NpcWeaponAxis> neededMixAxes(Collection<WeaponSpecAPI> fitted) {
        Set<NpcWeaponAxis> needed = EnumSet.noneOf(NpcWeaponAxis.class);
        int antiShipGuns = antiShipGunCount(fitted);
        if (antiShipGuns == 0) {
            return needed;
        }
        if (fluxPressureNeeded) {
            needed.add(NpcWeaponAxis.SHIELD_PRESSURE);
        }
        if (armourCrackingNeeded && !(frigate && antiShipGuns <= FEW_GUN_FRIGATE_MOUNTS)) {
            needed.add(NpcWeaponAxis.ARMOUR_CRACKING);
        }
        return needed;
    }

    private int antiShipGunCount(Collection<WeaponSpecAPI> fitted) {
        int antiShipGuns = 0;
        for (WeaponSpecAPI weapon : fitted) {
            if (factsOf(weapon).antiShip()) {
                antiShipGuns++;
            }
        }
        return antiShipGuns;
    }

    public float rangeOf(WeaponSpecAPI weapon) {
        return factsOf(weapon).range();
    }

    public boolean isFocus(WeaponSpecAPI weapon) {
        return factsOf(weapon).focus();
    }

    public float anchor(Collection<WeaponSpecAPI> fitted) {
        float focusAnchor = weightedRange(fitted, true);
        float anchor = focusAnchor > 0f ? focusAnchor : weightedRange(fitted, false);
        return anchor <= 0f || slotArmament == null ? anchor : slotArmament.anchorWithinBand(anchor);
    }

    public boolean isOffSlot(WeaponSpecAPI weapon) {
        return factsOf(weapon).offSlot();
    }

    public float offSlotWeight(Collection<WeaponSpecAPI> fitted) {
        float offSlotWeight = 0f;
        for (WeaponSpecAPI weapon : fitted) {
            WeaponFacts facts = factsOf(weapon);
            offSlotWeight += facts.offSlot() ? facts.mountWeight() : 0f;
        }
        return offSlotWeight;
    }

    public NpcWeaponRules weaponRules() {
        return slotArmament == null ? NpcWeaponRules.NONE : slotArmament.weaponRules();
    }

    public boolean keepsSlotGroups(Collection<WeaponSpecAPI> before, Collection<WeaponSpecAPI> after) {
        return slotArmament == null || offSlotWeight(after) <= offSlotWeight(before) + TOLERANCE && slotArmament.weaponRules().keeps(before, after);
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
        Set<NpcWeaponAxis> missing = neededMixAxes(fitted);
        missing.removeAll(mixCovered(fitted));
        return missing;
    }

    public boolean keepsMix(Collection<WeaponSpecAPI> before, Collection<WeaponSpecAPI> after) {
        return mixCovered(after).containsAll(keptMixAxes(before));
    }

    public boolean keepsFluxPressure(Collection<WeaponSpecAPI> before, Collection<WeaponSpecAPI> after) {
        Set<NpcWeaponAxis> keptAxes = keptMixAxes(before);
        keptAxes.remove(NpcWeaponAxis.ARMOUR_CRACKING);
        return mixCovered(after).containsAll(keptAxes);
    }

    private Set<NpcWeaponAxis> keptMixAxes(Collection<WeaponSpecAPI> before) {
        Set<NpcWeaponAxis> keptAxes = neededMixAxes(before);
        keptAxes.retainAll(mixCovered(before));
        return keptAxes;
    }

    public boolean fillsMixGap(WeaponSpecAPI weapon, Collection<WeaponSpecAPI> fitted) {
        if (!needsDamageMix() || isFocus(weapon)) {
            return false;
        }
        Set<NpcWeaponAxis> focusAxes = EnumSet.noneOf(NpcWeaponAxis.class);
        fitted.stream().filter(this::isFocus).forEach(focusWeapon -> focusAxes.addAll(factsOf(focusWeapon).mixAxes()));
        Set<NpcWeaponAxis> filled = EnumSet.noneOf(NpcWeaponAxis.class);
        filled.addAll(factsOf(weapon).mixAxes());
        filled.retainAll(neededMixAxes(fitted));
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
        if (!weaponRules().metBy(fitted)) {
            broken.add(Rule.BUILDAROUND);
        }
        return broken;
    }

    public boolean keeps(Collection<WeaponSpecAPI> before, Collection<WeaponSpecAPI> after) {
        return this == NONE || keepsSpreadAndFocus(before, after) && keepsMix(before, after);
    }

    public boolean keepsAllButArmourCracking(Collection<WeaponSpecAPI> before, Collection<WeaponSpecAPI> after) {
        return this == NONE || keepsSpreadAndFocus(before, after) && keepsFluxPressure(before, after);
    }

    private boolean keepsSpreadAndFocus(Collection<WeaponSpecAPI> before, Collection<WeaponSpecAPI> after) {
        if (spreadExcess(after) > spreadExcess(before) + TOLERANCE || !keepsSlotGroups(before, after)) {
            return false;
        }
        return focusShare(after) >= Math.min(MAIN_FAMILY_MOUNT_SHARE, focusShare(before)) - TOLERANCE;
    }
}
