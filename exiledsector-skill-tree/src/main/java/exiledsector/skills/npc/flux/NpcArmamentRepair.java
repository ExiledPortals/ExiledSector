package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.SpecTraits;
import exiledsector.skills.npc.inflate.NpcOrdnance;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.NpcArmamentRules;
import exiledsector.skills.npc.weapon.NpcWeaponAxis;
import exiledsector.skills.npc.weapon.NpcWeaponCaps;
import exiledsector.skills.npc.weapon.NpcWeaponRule;
import exiledsector.skills.npc.weapon.NpcWeaponRules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

final class NpcArmamentRepair {

    private static final float OP_ROUNDING = 0.001f;

    private final ShipVariantAPI variant;
    private final List<NpcFluxUnit> units;
    private final NpcFluxJudge judge;
    private final NpcOrdnance ordnance;
    private final List<WeaponSpecAPI> palette;
    private final Set<String> protectedSlotIds;
    private final NpcArmamentRules rules;
    private final boolean capacitorsFirst;

    record Setup(NpcFluxJudge judge, NpcOrdnance ordnance, List<WeaponSpecAPI> palette, Set<String> protectedSlotIds, NpcArmamentRules rules,
                 boolean capacitorsFirst) {
    }

    NpcArmamentRepair(ShipVariantAPI variant, List<NpcFluxUnit> units, Setup setup) {
        this.variant = variant;
        this.units = List.copyOf(units);
        this.judge = setup.judge();
        this.ordnance = setup.ordnance();
        this.palette = List.copyOf(setup.palette());
        this.protectedSlotIds = Set.copyOf(setup.protectedSlotIds());
        this.rules = setup.rules();
        this.capacitorsFirst = setup.capacitorsFirst();
    }

    Set<NpcArmamentRules.Rule> repair() {
        repairCopyCaps();
        repairBuildaround();
        repairSlotGroups();
        repairSpread();
        repairMix();
        repairFocus();
        return rules.broken(NpcArmamentRules.fittedWeapons(variant));
    }

    private void repairCopyCaps() {
        for (int attempt = 0; attempt < units.size(); attempt++) {
            String cappedWeaponId = NpcWeaponCaps.overCapWeaponId(NpcArmamentRules.fittedWeapons(variant));
            if (cappedWeaponId == null) {
                return;
            }
            List<NpcFluxUnit> holding = unitsByLeastValue(unit -> unit.weapons(variant).stream()
                    .anyMatch(weapon -> weapon.getWeaponId().equals(cappedWeaponId)));
            if (holding.isEmpty()) {
                return;
            }
            NpcFluxUnit unit = holding.get(0);
            List<WeaponSpecAPI> offered = offeredFor(unit, weapon -> !weapon.getWeaponId().equals(cappedWeaponId));
            FitCheck fewerOverCap = (before, after) -> NpcWeaponCaps.copiesOverCap(after) < NpcWeaponCaps.copiesOverCap(before);
            if (!replaceWithFirst(unit, offered, (before, after) -> rules.keeps(before, after) && fewerOverCap.holds(before, after))
                    && !replaceWithFirst(unit, offered, fewerOverCap)) {
                unit.slotIds().forEach(variant::clearSlot);
            }
        }
    }

    private void repairBuildaround() {
        NpcWeaponRules weaponRules = rules.weaponRules();
        for (NpcWeaponRule rule : weaponRules.rules()) {
            for (int attempt = 0; attempt < units.size() && !rule.metBy(NpcArmamentRules.fittedWeapons(variant)); attempt++) {
                if (!moveTowards(rule, weaponRules)) {
                    break;
                }
            }
        }
    }

    private boolean moveTowards(NpcWeaponRule rule, NpcWeaponRules weaponRules) {
        List<WeaponSpecAPI> offered = offeredFor(null, rule::favours, rule.property().asksForPointDefense());
        offered.sort(Comparator.comparingDouble(rule::fitOf).reversed());
        List<NpcFluxUnit> breaking = unitsByLeastValue(unit -> unit.weapons(variant).stream().noneMatch(rule::favours));
        List<NpcFluxUnit> improvable = unitsByLeastValue(unit -> !breaking.contains(unit) && worstFitOf(unit, rule) < 1f);
        improvable.sort(Comparator.comparingDouble(unit -> worstFitOf(unit, rule)));
        List<NpcFluxUnit> breakingFirst = new ArrayList<>(breaking);
        breakingFirst.addAll(improvable);
        for (NpcFluxUnit unit : breakingFirst) {
            List<WeaponSpecAPI> fitting = offered.stream().filter(weapon -> unit.fitsEverySlot(variant, weapon)).toList();
            if (replaceWithFirst(unit, fitting, (before, after) -> weaponRules.shortfall(after) < weaponRules.shortfall(before) - OP_ROUNDING)) {
                return true;
            }
        }
        if (rule.minimum() || breaking.isEmpty()) {
            return false;
        }
        breaking.get(0).slotIds().forEach(variant::clearSlot);
        return true;
    }

    private float worstFitOf(NpcFluxUnit unit, NpcWeaponRule rule) {
        float worstFit = 1f;
        for (WeaponSpecAPI weapon : unit.weapons(variant)) {
            worstFit = Math.min(worstFit, rule.fitOf(weapon));
        }
        return worstFit;
    }

    private void repairSlotGroups() {
        for (NpcFluxUnit unit : units) {
            List<WeaponSpecAPI> weapons = unit.weapons(variant);
            if (isProtected(unit) || weapons.isEmpty() || weapons.stream().noneMatch(rules::isOffSlot)) {
                continue;
            }
            float anchor = rules.anchor(NpcArmamentRules.fittedWeapons(variant));
            List<WeaponSpecAPI> inSlot = new ArrayList<>(offeredFor(unit, weapon -> !SpecTraits.isPointDefense(weapon) && !rules.isOffSlot(weapon)));
            inSlot.sort(Comparator.comparing((WeaponSpecAPI weapon) -> !rules.inWindow(weapon, anchor)));
            replaceWithFirst(unit, inSlot, rules::keepsMix);
        }
    }

    private void repairSpread() {
        float anchor = rules.anchor(NpcArmamentRules.fittedWeapons(variant));
        if (anchor <= 0f) {
            return;
        }
        for (NpcFluxUnit unit : units) {
            List<WeaponSpecAPI> weapons = unit.weapons(variant);
            if (isProtected(unit) || weapons.isEmpty() || weapons.stream().allMatch(weapon -> rules.inWindow(weapon, anchor))) {
                continue;
            }
            float currentDistance = rules.distanceFromWindow(weapons.get(0), anchor);
            List<WeaponSpecAPI> offered = offeredFor(unit, NpcArmamentRules::isAntiShip);
            List<WeaponSpecAPI> inWindow = offered.stream().filter(weapon -> rules.inWindow(weapon, anchor)).toList();
            if (replaceWithFirst(unit, inWindow, rules::keepsMix)) {
                continue;
            }
            List<WeaponSpecAPI> closer = new ArrayList<>(offered.stream()
                    .filter(weapon -> rules.distanceFromWindow(weapon, anchor) < currentDistance).toList());
            closer.sort(Comparator.comparingDouble(weapon -> rules.distanceFromWindow(weapon, anchor)));
            replaceWithFirst(unit, closer, rules::keepsMix);
        }
    }

    private void repairMix() {
        for (NpcWeaponAxis axis : NpcArmamentRules.DAMAGE_MIX_AXES_BY_PRIORITY) {
            if (!rules.mixMissing(NpcArmamentRules.fittedWeapons(variant)).contains(axis)) {
                continue;
            }
            boolean filled = fillMixAxis(axis, rules::keepsMix);
            if (!filled && axis == NpcWeaponAxis.SHIELD_PRESSURE) {
                fillMixAxis(axis, rules::keepsFluxPressure);
            }
        }
    }

    private boolean fillMixAxis(NpcWeaponAxis missingAxis, FitCheck keepsOtherAxes) {
        float anchor = rules.anchor(NpcArmamentRules.fittedWeapons(variant));
        List<WeaponSpecAPI> offered = new ArrayList<>(offeredFor(null, weapon -> rules.coveredAxesOf(weapon).contains(missingAxis)));
        offered.sort(Comparator.comparing((WeaponSpecAPI weapon) -> !rules.inWindow(weapon, anchor)));
        List<NpcFluxUnit> pointDefenseLast = unitsByLeastValue(unit -> !carriesPointDefense(unit));
        pointDefenseLast.addAll(unitsByLeastValue(this::carriesPointDefense));
        for (NpcFluxUnit unit : pointDefenseLast) {
            List<WeaponSpecAPI> fitting = offered.stream().filter(weapon -> unit.fitsEverySlot(variant, weapon)).toList();
            if (replaceWithFirst(unit, fitting, (before, after) -> keepsOtherAxes.holds(before, after) && !rules.mixMissing(after).contains(missingAxis))) {
                return true;
            }
        }
        return false;
    }

    private void repairFocus() {
        for (int attempt = 0; attempt < units.size(); attempt++) {
            List<WeaponSpecAPI> fitted = NpcArmamentRules.fittedWeapons(variant);
            if (rules.focusShare(fitted) >= NpcArmamentRules.MAIN_FAMILY_MOUNT_SHARE) {
                return;
            }
            float anchor = rules.anchor(fitted);
            List<WeaponSpecAPI> offered = offeredFor(null, weapon -> NpcArmamentRules.isAntiShip(weapon) && rules.isFocus(weapon)
                    && rules.inWindow(weapon, anchor));
            boolean replaced = false;
            for (NpcFluxUnit unit : unitsByLeastValue(unit -> countsAgainstFocus(unit, fitted))) {
                List<WeaponSpecAPI> fitting = offered.stream().filter(weapon -> unit.fitsEverySlot(variant, weapon)).toList();
                if (replaceWithFirst(unit, fitting, (before, after) -> rules.keeps(before, after) && rules.focusShare(after) > rules.focusShare(before))) {
                    replaced = true;
                    break;
                }
            }
            if (!replaced) {
                return;
            }
        }
    }

    private boolean carriesPointDefense(NpcFluxUnit unit) {
        return unit.weapons(variant).stream().anyMatch(SpecTraits::isPointDefense);
    }

    private boolean countsAgainstFocus(NpcFluxUnit unit, List<WeaponSpecAPI> fitted) {
        List<WeaponSpecAPI> weapons = unit.weapons(variant);
        return !weapons.isEmpty() && weapons.stream().allMatch(weapon -> NpcArmamentRules.isAntiShip(weapon) && !rules.isFocus(weapon)
                && !rules.fillsMixGap(weapon, fitted));
    }

    private List<NpcFluxUnit> unitsByLeastValue(Predicate<NpcFluxUnit> wanted) {
        List<NpcFluxUnit> ordered = new ArrayList<>();
        for (NpcFluxUnit unit : units) {
            if (!isProtected(unit) && !unit.weapons(variant).isEmpty() && wanted.test(unit)) {
                ordered.add(unit);
            }
        }
        ordered.sort(Comparator.comparing((NpcFluxUnit unit) -> rules.isFocus(unit.weapons(variant).get(0)))
                .thenComparingDouble(unit -> judge.valueOf(unit.weapons(variant).get(0)))
                .thenComparingDouble(unit -> -mountWeightOf(unit)));
        return ordered;
    }

    private float mountWeightOf(NpcFluxUnit unit) {
        float mountWeight = 0f;
        for (WeaponSpecAPI weapon : unit.weapons(variant)) {
            mountWeight += NpcWeaponShare.mountWeight(weapon.getSize());
        }
        return mountWeight;
    }

    private List<WeaponSpecAPI> offeredFor(NpcFluxUnit unit, Predicate<WeaponSpecAPI> wanted) {
        return offeredFor(unit, wanted, false);
    }

    private List<WeaponSpecAPI> offeredFor(NpcFluxUnit unit, Predicate<WeaponSpecAPI> wanted, boolean pointDefenseToo) {
        List<WeaponSpecAPI> offered = new ArrayList<>();
        for (WeaponSpecAPI weapon : palette) {
            boolean clearedStray = judge.clearsStrays() && judge.standingOf(weapon) == NpcFluxStanding.STRAY && !rules.weaponRules().wants(weapon);
            boolean pointDefenseAllowed = pointDefenseToo || !SpecTraits.isPointDefense(weapon);
            if (!clearedStray && pointDefenseAllowed && wanted.test(weapon) && (unit == null || unit.fitsEverySlot(variant, weapon))) {
                offered.add(weapon);
            }
        }
        Comparator<WeaponSpecAPI> worstFirst = Comparator.comparing((WeaponSpecAPI weapon) -> rules.isFocus(weapon))
                .thenComparing(judge::standingOf).thenComparingDouble(judge::valueOf);
        offered.sort(worstFirst.reversed().thenComparing(WeaponSpecAPI::getWeaponId));
        return offered;
    }

    private interface FitCheck {
        boolean holds(List<WeaponSpecAPI> before, List<WeaponSpecAPI> after);
    }

    private boolean replaceWithFirst(NpcFluxUnit unit, List<WeaponSpecAPI> offered, FitCheck check) {
        List<WeaponSpecAPI> before = NpcArmamentRules.fittedWeapons(variant);
        for (WeaponSpecAPI weapon : offered) {
            if (replace(unit, weapon, before, check)) {
                return true;
            }
        }
        return false;
    }

    private boolean replace(NpcFluxUnit unit, WeaponSpecAPI offered, List<WeaponSpecAPI> before, FitCheck check) {
        List<WeaponSpecAPI> previous = unit.weapons(variant);
        if (previous.size() == unit.slotIds().size() && previous.stream().allMatch(weapon -> weapon.getWeaponId().equals(offered.getWeaponId()))) {
            return false;
        }
        List<WeaponSpecAPI> expected = new ArrayList<>(before);
        previous.forEach(expected::remove);
        unit.slotIds().forEach(slotId -> expected.add(offered));
        if (!check.holds(before, expected) || !rules.keepsSlotGroups(before, expected) || !NpcWeaponCaps.keeps(before, expected)) {
            return false;
        }
        List<String> previousIds = unit.slotIds().stream().map(variant::getWeaponId).toList();
        int vents = variant.getNumFluxVents();
        int capacitors = variant.getNumFluxCapacitors();
        for (String slotId : unit.slotIds()) {
            variant.clearSlot(slotId);
            variant.addWeapon(slotId, offered.getWeaponId());
        }
        int deficit = -spareOp();
        if (deficit > 0 && deficit <= vents + capacitors) {
            takeBack(deficit, capacitorsFirst);
        }
        if (spareOp() < 0 || !check.holds(before, NpcArmamentRules.fittedWeapons(variant))) {
            for (int index = 0; index < unit.slotIds().size(); index++) {
                String slotId = unit.slotIds().get(index);
                variant.clearSlot(slotId);
                if (previousIds.get(index) != null) {
                    variant.addWeapon(slotId, previousIds.get(index));
                }
            }
            variant.setNumFluxVents(vents);
            variant.setNumFluxCapacitors(capacitors);
            return false;
        }
        return true;
    }

    private void takeBack(int deficit, boolean ventsFirst) {
        int first = Math.min(deficit, ventsFirst ? variant.getNumFluxVents() : variant.getNumFluxCapacitors());
        int second = deficit - first;
        if (ventsFirst) {
            variant.setNumFluxVents(variant.getNumFluxVents() - first);
            variant.setNumFluxCapacitors(variant.getNumFluxCapacitors() - Math.min(second, variant.getNumFluxCapacitors()));
        } else {
            variant.setNumFluxCapacitors(variant.getNumFluxCapacitors() - first);
            variant.setNumFluxVents(variant.getNumFluxVents() - Math.min(second, variant.getNumFluxVents()));
        }
    }

    private int spareOp() {
        return (int) Math.floor(ordnance.spareOrdnance(variant) + OP_ROUNDING);
    }

    private boolean isProtected(NpcFluxUnit unit) {
        return unit.slotIds().stream().anyMatch(protectedSlotIds::contains) || unit.weapons(variant).stream().anyMatch(judge::protects);
    }
}
