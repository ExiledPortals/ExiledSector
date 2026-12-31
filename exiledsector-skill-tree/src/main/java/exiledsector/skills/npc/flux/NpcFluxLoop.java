package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.SpecTraits;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.inflate.NpcOrdnance;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.NpcArmamentRules;
import exiledsector.skills.npc.weapon.NpcWeaponAxis;
import exiledsector.skills.npc.weapon.NpcWeaponCaps;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

final class NpcFluxLoop {

    static final int MAX_ACTIONS = 6;
    static final float MOUNT_WEIGHT_FLOOR = 0.6f;
    static final float GROUP_RULE_MARGIN = 0.1f;
    private static final float OP_ROUNDING = 0.001f;
    private static final float WEIGHT_TOLERANCE = 0.001f;
    private static final Comparator<Reading> REMOVAL_ORDER = Comparator.comparing(Reading::standing).thenComparingDouble(Reading::valuePerFlux)
            .thenComparing(reading -> reading.unit().key());

    private final ShipVariantAPI variant;
    private final List<NpcFluxUnit> units;
    private final float builtInFlux;
    private final boolean armedByBuiltIns;
    private final NpcFluxJudge judge;
    private final NpcFluxMeter meter;
    private final NpcFluxBand band;
    private final NpcFluxBand refillBand;
    private final NpcOrdnance ordnance;
    private final List<WeaponSpecAPI> palette;
    private final boolean capacitorsFirst;
    private final int reservedOp;
    private final float mountWeightFloor;
    private final Set<String> protectedSlotIds;
    private final NpcArmamentRules armamentRules;
    private final Set<NpcFluxUnit> emptiedUnits = new LinkedHashSet<>();

    record Reading(NpcFluxUnit unit, List<WeaponSpecAPI> weapons, float flux, float cost, float value, NpcFluxStanding standing) {

        float valuePerFlux() {
            return flux > 0f ? value / flux : Float.MAX_VALUE;
        }
    }

    private interface RuleCheck {
        boolean keeps(List<WeaponSpecAPI> before, List<WeaponSpecAPI> after);
    }

    record Setup(NpcFluxJudge judge, NpcFluxMeter meter, NpcFluxBand band, NpcOrdnance ordnance, List<WeaponSpecAPI> palette,
                 boolean capacitorsFirst, int reservedOp, Set<String> protectedSlotIds, NpcArmamentRules armamentRules) {

        Setup {
            protectedSlotIds = Set.copyOf(protectedSlotIds);
            armamentRules = armamentRules == null ? NpcArmamentRules.NONE : armamentRules;
        }

        Setup(NpcFluxJudge judge, NpcFluxMeter meter, NpcFluxBand band, NpcOrdnance ordnance, List<WeaponSpecAPI> palette, boolean capacitorsFirst,
              int reservedOp, Set<String> protectedSlotIds) {
            this(judge, meter, band, ordnance, palette, capacitorsFirst, reservedOp, protectedSlotIds, NpcArmamentRules.NONE);
        }

        Setup(NpcFluxJudge judge, NpcFluxMeter meter, NpcFluxBand band, NpcOrdnance ordnance, List<WeaponSpecAPI> palette, boolean capacitorsFirst,
              int reservedOp) {
            this(judge, meter, band, ordnance, palette, capacitorsFirst, reservedOp, Set.of());
        }
    }

    NpcFluxLoop(ShipVariantAPI variant, List<NpcFluxUnit> units, List<WeaponSpecAPI> builtInWeapons, Setup setup) {
        this.variant = variant;
        this.units = List.copyOf(units);
        this.judge = setup.judge();
        this.meter = setup.meter();
        this.band = setup.band();
        this.refillBand = band.balances() ? band : NpcFluxBand.UNBALANCED_REFILL;
        this.ordnance = setup.ordnance();
        this.palette = List.copyOf(setup.palette());
        this.capacitorsFirst = setup.capacitorsFirst();
        this.reservedOp = setup.reservedOp();
        this.protectedSlotIds = setup.protectedSlotIds();
        this.armamentRules = setup.armamentRules();
        float fixedFlux = 0f;
        for (WeaponSpecAPI builtIn : builtInWeapons) {
            fixedFlux += meter.fluxPerSecond(builtIn);
        }
        this.builtInFlux = fixedFlux;
        this.armedByBuiltIns = !builtInWeapons.isEmpty();
        this.mountWeightFloor = fittedMountWeight() * MOUNT_WEIGHT_FLOOR;
    }

    int run() {
        spendSpareOrdnance();
        int actions = 0;
        while (true) {
            if (capacitorsFirst) {
                tradeVentsAndCapacitorsWhileOverBand();
            }
            if (actions >= MAX_ACTIONS || !lightenOneIfOver()) {
                break;
            }
            actions++;
            spendSpareOrdnance();
        }
        trimToOrdnance();
        refillEmptyMounts();
        return Math.max(0, spareOp());
    }

    boolean lightenOneIfOver() {
        List<Reading> candidates = candidates();
        return !candidates.isEmpty() && lightenOne(candidates);
    }

    List<Reading> candidates() {
        return candidates(band);
    }

    private List<Reading> candidates(NpcFluxBand checkedBand) {
        List<Reading> fitted = fittedReadings();
        float dissipation = meter.dissipationWith(variant.getNumFluxVents());
        float capacity = meter.capacityWith(variant.getNumFluxCapacitors());
        float limit = checkedBand.allowedFlux(dissipation, capacity);
        float weaponFlux = totalFlux(fitted);
        List<Reading> fluxing = new ArrayList<>(fitted);
        fluxing.removeIf(reading -> reading.flux() <= 0f);
        if (weaponFlux > limit) {
            return fluxing;
        }
        if (fitted.size() < 2 || weaponFlux < (1f - GROUP_RULE_MARGIN) * limit) {
            return List.of();
        }
        float groupBudget = checkedBand.groupBudget(dissipation, capacity);
        fluxing.removeIf(reading -> reading.standing() == NpcFluxStanding.FOCUS || reading.flux() <= groupBudget);
        return fluxing;
    }

    float weaponFlux() {
        return totalFlux(fittedReadings());
    }

    private float totalFlux(List<Reading> fitted) {
        float weaponFlux = builtInFlux;
        for (Reading reading : fitted) {
            weaponFlux += reading.flux();
        }
        return weaponFlux;
    }

    private boolean overBand() {
        return weaponFlux() > allowedFlux(variant.getNumFluxVents(), variant.getNumFluxCapacitors());
    }

    private float allowedFlux(int vents, int capacitors) {
        return band.allowedFlux(meter.dissipationWith(vents), meter.capacityWith(capacitors));
    }

    private List<Reading> fittedReadings() {
        List<Reading> readings = new ArrayList<>();
        for (NpcFluxUnit unit : units) {
            Reading reading = read(unit);
            if (!reading.weapons().isEmpty()) {
                readings.add(reading);
            }
        }
        return readings;
    }

    private Reading read(NpcFluxUnit unit) {
        List<WeaponSpecAPI> weapons = unit.weapons(variant);
        float flux = 0f;
        float cost = 0f;
        float value = 0f;
        NpcFluxStanding standing = NpcFluxStanding.STRAY;
        for (WeaponSpecAPI weapon : weapons) {
            flux += meter.fluxPerSecond(weapon);
            cost += ordnance.weaponCost(weapon, variant);
            value += judge.valueOf(weapon);
            NpcFluxStanding weaponStanding = judge.standingOf(weapon);
            if (weaponStanding.compareTo(standing) > 0) {
                standing = weaponStanding;
            }
        }
        return new Reading(unit, weapons, flux, cost, value, standing);
    }

    private boolean lightenOne(List<Reading> candidates) {
        return lightenOne(candidates, armamentRules::keeps)
                || armamentRules.needsDamageMix() && lightenOne(candidates, armamentRules::keepsAllButArmourCracking);
    }

    private boolean lightenOne(List<Reading> candidates, RuleCheck ruleCheck) {
        List<Reading> removalOrder = new ArrayList<>(candidates);
        removalOrder.sort(REMOVAL_ORDER);
        List<WeaponSpecAPI> fitted = fittedForRules();
        for (Reading candidate : removalOrder) {
            if (isProtected(candidate)) {
                continue;
            }
            boolean clearOnly = judge.clearsStrays() && candidate.standing() == NpcFluxStanding.STRAY;
            WeaponSpecAPI replacement = clearOnly ? null : replacementFor(candidate, fitted, ruleCheck);
            if (keepsFocus(candidate, replacement) && keepsMountWeight(candidate, replacement)
                    && keepsRules(fitted, candidate, replacement, ruleCheck)) {
                refit(candidate, replacement);
                return true;
            }
        }
        return false;
    }

    private boolean isProtected(Reading reading) {
        return reading.weapons().stream().anyMatch(judge::protects) || inProtectedSlot(reading);
    }

    private boolean inProtectedSlot(Reading reading) {
        return reading.unit().slotIds().stream().anyMatch(protectedSlotIds::contains);
    }

    WeaponSpecAPI replacementFor(Reading candidate) {
        return replacementFor(candidate, fittedForRules(), armamentRules::keeps);
    }

    private WeaponSpecAPI replacementFor(Reading candidate, List<WeaponSpecAPI> fitted, RuleCheck ruleCheck) {
        NpcWeaponFamily family = sharedFamily(candidate.weapons());
        if (family == null) {
            return null;
        }
        Set<NpcWeaponAxis> gapFilled = EnumSet.noneOf(NpcWeaponAxis.class);
        candidate.weapons().forEach(weapon -> gapFilled.addAll(judge.gapFilledBy(weapon)));
        int mounts = candidate.weapons().size();
        WeaponSpecAPI best = null;
        float bestValuePerFlux = Float.NEGATIVE_INFINITY;
        float bestCost = Float.POSITIVE_INFINITY;
        for (WeaponSpecAPI offered : palette) {
            if (SpecTraits.isPointDefense(offered) || family != NpcFluxJudge.familyOf(offered) || judge.standingOf(offered) != candidate.standing()
                    || candidate.standing() == NpcFluxStanding.SUPPLEMENT && !judge.gapFilledBy(offered).containsAll(gapFilled)) {
                continue;
            }
            float flux = meter.fluxPerSecond(offered);
            float cost = ordnance.weaponCost(offered, variant);
            if (!Float.isFinite(flux) || cost * mounts >= candidate.cost() || flux * mounts >= candidate.flux()
                    || !candidate.unit().fitsEverySlot(variant, offered) || !keepsRules(fitted, candidate, offered, ruleCheck)) {
                continue;
            }
            float valuePerFlux = flux > 0f ? judge.valueOf(offered) / flux : Float.MAX_VALUE;
            if (valuePerFlux > bestValuePerFlux || valuePerFlux == bestValuePerFlux && cost < bestCost) {
                best = offered;
                bestValuePerFlux = valuePerFlux;
                bestCost = cost;
            }
        }
        return best;
    }

    private static NpcWeaponFamily sharedFamily(List<WeaponSpecAPI> weapons) {
        NpcWeaponFamily shared = null;
        for (WeaponSpecAPI weapon : weapons) {
            NpcWeaponFamily family = NpcFluxJudge.familyOf(weapon);
            if (family == null || shared != null && shared != family) {
                return null;
            }
            shared = family;
        }
        return shared;
    }

    private boolean keepsFocus(Reading candidate, WeaponSpecAPI replacement) {
        int focusWeapons = focusWeaponCount();
        if (focusWeapons == 0) {
            return true;
        }
        int removed = (int) candidate.weapons().stream().filter(judge::isFocus).count();
        int added = judge.isFocus(replacement) ? candidate.weapons().size() : 0;
        return focusWeapons - removed + added > 0;
    }

    private List<WeaponSpecAPI> fittedForRules() {
        return armamentRules == NpcArmamentRules.NONE ? List.of() : NpcArmamentRules.fittedWeapons(variant);
    }

    private boolean keepsRulesWithout(Reading candidate, RuleCheck ruleCheck) {
        return keepsRules(fittedForRules(), candidate, null, ruleCheck);
    }

    private boolean keepsRules(List<WeaponSpecAPI> before, Reading candidate, WeaponSpecAPI replacement, RuleCheck ruleCheck) {
        if (replacement != null && !keepsCopyCaps(candidate, replacement)) {
            return false;
        }
        if (armamentRules == NpcArmamentRules.NONE) {
            return true;
        }
        List<WeaponSpecAPI> after = new ArrayList<>(before);
        candidate.weapons().forEach(after::remove);
        if (replacement != null) {
            candidate.weapons().forEach(weapon -> after.add(replacement));
        }
        return ruleCheck.keeps(before, after);
    }

    private boolean keepsCopyCaps(Reading candidate, WeaponSpecAPI replacement) {
        List<WeaponSpecAPI> before = NpcArmamentRules.fittedWeapons(variant);
        List<WeaponSpecAPI> after = new ArrayList<>(before);
        candidate.weapons().forEach(after::remove);
        candidate.weapons().forEach(weapon -> after.add(replacement));
        return NpcWeaponCaps.keeps(before, after);
    }

    private boolean keepsMountWeight(Reading candidate, WeaponSpecAPI replacement) {
        float removed = 0f;
        for (WeaponSpecAPI weapon : candidate.weapons()) {
            removed += NpcWeaponShare.mountWeight(weapon.getSize());
        }
        float added = replacement == null ? 0f : NpcWeaponShare.mountWeight(replacement.getSize()) * candidate.weapons().size();
        return fittedMountWeight() - removed + added >= mountWeightFloor - WEIGHT_TOLERANCE;
    }

    private void refit(Reading candidate, WeaponSpecAPI replacement) {
        if (replacement == null) {
            emptiedUnits.add(candidate.unit());
        }
        for (String slotId : candidate.unit().slotIds()) {
            if (variant.getWeaponSpec(slotId) == null) {
                continue;
            }
            variant.clearSlot(slotId);
            if (replacement != null) {
                variant.addWeapon(slotId, replacement.getWeaponId());
            }
        }
    }

    private int focusWeaponCount() {
        int focusWeapons = 0;
        for (NpcFluxUnit unit : units) {
            for (WeaponSpecAPI weapon : unit.weapons(variant)) {
                if (judge.isFocus(weapon)) {
                    focusWeapons++;
                }
            }
        }
        return focusWeapons;
    }

    private float fittedMountWeight() {
        float mountWeight = 0f;
        for (NpcFluxUnit unit : units) {
            for (WeaponSpecAPI weapon : unit.weapons(variant)) {
                mountWeight += NpcWeaponShare.mountWeight(weapon.getSize());
            }
        }
        return mountWeight;
    }

    int spareOp() {
        return (int) Math.floor(ordnance.spareOrdnance(variant) - reservedOp + OP_ROUNDING);
    }

    void spendSpareOrdnance() {
        int spare = spareOp();
        if (spare < 0) {
            removeVentsThenCapacitors(-spare);
            return;
        }
        if (capacitorsFirst) {
            NpcVentsAndCapacitors.addVents(variant, ordnance, spare - NpcVentsAndCapacitors.addCapacitors(variant, ordnance, spare));
        } else {
            NpcVentsAndCapacitors.addCapacitors(variant, ordnance, spare - NpcVentsAndCapacitors.addVents(variant, ordnance, spare));
        }
    }

    private void removeVentsThenCapacitors(int deficit) {
        int removedVents = Math.min(deficit, variant.getNumFluxVents());
        variant.setNumFluxVents(variant.getNumFluxVents() - removedVents);
        int removedCapacitors = Math.min(deficit - removedVents, variant.getNumFluxCapacitors());
        variant.setNumFluxCapacitors(variant.getNumFluxCapacitors() - removedCapacitors);
    }

    private void refillEmptyMounts() {
        List<NpcFluxUnit> emptyUnits = new ArrayList<>(emptiedUnits);
        List<NpcFluxUnit> leftEmptyByTheFit = new ArrayList<>();
        for (NpcFluxUnit unit : units) {
            if (!emptiedUnits.contains(unit) && unit.weapons(variant).isEmpty()) {
                leftEmptyByTheFit.add(unit);
            }
        }
        leftEmptyByTheFit.sort(Comparator.comparingDouble(this::slotWeightOf).reversed());
        emptyUnits.addAll(leftEmptyByTheFit);
        for (NpcFluxUnit unit : emptyUnits) {
            if (!unit.weapons(variant).isEmpty()) {
                continue;
            }
            for (WeaponSpecAPI offered : refillOrder(unit)) {
                if (refill(unit, offered)) {
                    break;
                }
            }
        }
    }

    private float slotWeightOf(NpcFluxUnit unit) {
        float slotWeight = 0f;
        for (String slotId : unit.slotIds()) {
            slotWeight += NpcWeaponShare.mountWeight(variant.getHullSpec().getWeaponSlotAPI(slotId).getSlotSize());
        }
        return slotWeight;
    }

    private List<WeaponSpecAPI> refillOrder(NpcFluxUnit unit) {
        List<WeaponSpecAPI> offered = new ArrayList<>();
        for (WeaponSpecAPI weapon : palette) {
            boolean clearedStray = judge.clearsStrays() && judge.standingOf(weapon) == NpcFluxStanding.STRAY
                    && !armamentRules.weaponRules().wants(weapon);
            if (!clearedStray && judge.valueOf(weapon) > 0f && Float.isFinite(meter.fluxPerSecond(weapon)) && unit.fitsEverySlot(variant, weapon)) {
                offered.add(weapon);
            }
        }
        offered.sort(Comparator.comparing(judge::standingOf).thenComparingDouble(judge::valueOf).reversed()
                .thenComparingDouble(meter::fluxPerSecond).thenComparing(WeaponSpecAPI::getWeaponId));
        return offered;
    }

    private boolean refill(NpcFluxUnit unit, WeaponSpecAPI offered) {
        int vents = variant.getNumFluxVents();
        int capacitors = variant.getNumFluxCapacitors();
        boolean alreadyOverBand = !candidates(refillBand).isEmpty();
        List<WeaponSpecAPI> before = NpcArmamentRules.fittedWeapons(variant);
        for (String slotId : unit.slotIds()) {
            variant.addWeapon(slotId, offered.getWeaponId());
        }
        int deficit = -spareOp();
        if (deficit > 0 && deficit <= vents + capacitors) {
            if (capacitorsFirst) {
                removeVentsThenCapacitors(deficit);
            } else {
                removeCapacitorsThenVents(deficit);
            }
        }
        boolean addsNoFlux = meter.fluxPerSecond(offered) <= 0f && variant.getNumFluxVents() == vents;
        boolean keepsBand = candidates(refillBand).isEmpty() || alreadyOverBand && addsNoFlux;
        List<WeaponSpecAPI> after = NpcArmamentRules.fittedWeapons(variant);
        if (spareOp() < 0 || !keepsBand || !armamentRules.keeps(before, after) || !NpcWeaponCaps.keeps(before, after)) {
            unit.slotIds().forEach(variant::clearSlot);
            variant.setNumFluxVents(vents);
            variant.setNumFluxCapacitors(capacitors);
            return false;
        }
        return true;
    }

    private void removeCapacitorsThenVents(int deficit) {
        int removedCapacitors = Math.min(deficit, variant.getNumFluxCapacitors());
        variant.setNumFluxCapacitors(variant.getNumFluxCapacitors() - removedCapacitors);
        int removedVents = Math.min(deficit - removedCapacitors, variant.getNumFluxVents());
        variant.setNumFluxVents(variant.getNumFluxVents() - removedVents);
    }

    private void tradeVentsAndCapacitorsWhileOverBand() {
        boolean traded = true;
        while (traded && overBand()) {
            traded = tradeIfItAllowsMoreFlux(1) || tradeIfItAllowsMoreFlux(-1);
        }
    }

    private boolean tradeIfItAllowsMoreFlux(int ventsGained) {
        int vents = variant.getNumFluxVents() + ventsGained;
        int capacitors = variant.getNumFluxCapacitors() - ventsGained;
        if (vents < 0 || capacitors < 0 || vents > ordnance.maxVents(variant) || capacitors > ordnance.maxCapacitors(variant)
                || allowedFlux(vents, capacitors) <= allowedFlux(variant.getNumFluxVents(), variant.getNumFluxCapacitors())) {
            return false;
        }
        variant.setNumFluxVents(vents);
        variant.setNumFluxCapacitors(capacitors);
        return true;
    }

    private void trimToOrdnance() {
        spendSpareOrdnance();
        removeWhile(() -> spareOp() < 0, reading -> !isProtected(reading) && keepsArmed(reading) && keepsRulesWithout(reading, armamentRules::keeps));
        removeWhile(() -> spareOp() < 0, reading -> !isProtected(reading) && keepsArmed(reading)
                && keepsRulesWithout(reading, armamentRules::keepsAllButArmourCracking));
        removeWhile(() -> spareOp() < 0, reading -> !isProtected(reading) && keepsArmed(reading));
        removeWhile(this::overHullOrdnance, reading -> !inProtectedSlot(reading) && keepsArmed(reading));
        removeWhile(this::overHullOrdnance, this::keepsArmed);
        spendSpareOrdnance();
    }

    private boolean keepsArmed(Reading candidate) {
        return keepsFocus(candidate, null) && (armedByBuiltIns || fittedReadings().size() > 1);
    }

    private void removeWhile(BooleanSupplier overBudget, Predicate<Reading> removable) {
        while (overBudget.getAsBoolean()) {
            Reading next = fittedReadings().stream().filter(removable).min(REMOVAL_ORDER).orElse(null);
            if (next == null) {
                return;
            }
            refit(next, null);
        }
    }

    private boolean overHullOrdnance() {
        return ordnance.spareOrdnance(variant) < -OP_ROUNDING;
    }
}
