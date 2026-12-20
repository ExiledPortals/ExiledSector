package exiledsector.skills.npc.audit;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.inflate.NpcOrdnance;
import exiledsector.skills.npc.inflate.NpcSlotPairs;
import exiledsector.skills.npc.inflate.NpcSlotSwap;
import exiledsector.skills.npc.ship.NpcOpCostStats;
import exiledsector.skills.npc.splash.NpcAutofitRules;
import exiledsector.skills.npc.weapon.NpcArmamentRules;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

final class NpcAuditSwapPlanner {

    static final int MAX_SWAP_GROUPS = 3;

    record ShipToPlan(ShipVariantAPI variant, ShipVariantAPI template, boolean asymmetric, Set<NpcWeaponFamily> focusFamilies, NpcOrdnance ordnance,
                      List<WeaponSpecAPI> knownWeapons, int reservedTreeOp, NpcArmamentRules armamentRules) {

        ShipToPlan {
            focusFamilies = Set.copyOf(focusFamilies);
            knownWeapons = List.copyOf(knownWeapons);
            armamentRules = armamentRules == null ? NpcArmamentRules.NONE : armamentRules;
        }

        ShipToPlan(ShipVariantAPI variant, ShipVariantAPI template, boolean asymmetric, Set<NpcWeaponFamily> focusFamilies, NpcOrdnance ordnance,
                   List<WeaponSpecAPI> knownWeapons, int reservedTreeOp) {
            this(variant, template, asymmetric, focusFamilies, ordnance, knownWeapons, reservedTreeOp, NpcArmamentRules.NONE);
        }
    }

    private record Option(List<WeaponSlotAPI> slots, WeaponSpecAPI weapon, float shortfall, boolean focus, float extraCost) {

        boolean beats(Option other) {
            if (other == null) {
                return true;
            }
            if (Math.abs(shortfall - other.shortfall) > NpcFleetAuditor.EPSILON) {
                return shortfall < other.shortfall;
            }
            if (focus != other.focus) {
                return focus;
            }
            if (slots.size() != other.slots.size()) {
                return slots.size() < other.slots.size();
            }
            return Math.abs(extraCost) < Math.abs(other.extraCost) - NpcFleetAuditor.EPSILON;
        }
    }

    private NpcAuditSwapPlanner() {
    }

    static Map<String, String> plan(NpcAuditedFleet fleet, String memberId, NpcAuditCheck goal, List<NpcAuditCheck> keptPassing, ShipToPlan ship) {
        NpcAuditShip audited = fleet.ship(memberId);
        if (audited == null || ship.variant() == null || ship.variant().getHullSpec() == null) {
            return Map.of();
        }
        ShipVariantAPI working = ship.variant().clone();
        NpcOpCostStats.refresh(working);
        NpcAuditedFleet planned = fleet;
        float startShortfall = goal.shortfall(fleet);
        float shortfall = startShortfall;
        Map<String, String> weaponIdsBySlot = new TreeMap<>();
        for (int group = 0; group < MAX_SWAP_GROUPS && shortfall > NpcFleetAuditor.EPSILON; group++) {
            Option best = bestOption(planned, audited, working, goal, keptPassing, ship, shortfall);
            if (best == null) {
                break;
            }
            NpcSlotSwap.swap(ship.ordnance(), working, best.weapon(), best.slots());
            best.slots().forEach(slot -> weaponIdsBySlot.put(slot.getId(), best.weapon().getWeaponId()));
            audited = audited.withArmament(NpcAuditArmament.of(working));
            planned = planned.withShip(audited);
            shortfall = goal.shortfall(planned);
        }
        return shortfall < startShortfall - NpcFleetAuditor.EPSILON ? weaponIdsBySlot : Map.of();
    }

    private static Option bestOption(NpcAuditedFleet fleet, NpcAuditShip audited, ShipVariantAPI working, NpcAuditCheck goal,
                                     List<NpcAuditCheck> keptPassing, ShipToPlan ship, float shortfall) {
        ShipHullSpecAPI hullSpec = working.getHullSpec();
        Map<String, WeaponSpecAPI> weaponsBySlot = NpcAuditWeapons.mainWeaponsBySlot(working);
        List<WeaponSpecAPI> moduleWeapons = NpcAuditWeapons.moduleWeapons(working);
        int interceptorWings = NpcAuditWeapons.interceptorWings(working);
        NpcSlotPairs pairs = NpcSlotPairs.of(hullSpec);
        Set<String> groupedSlotIds = new HashSet<>();
        Option best = null;
        for (Map.Entry<String, WeaponSpecAPI> slotWeapon : weaponsBySlot.entrySet()) {
            WeaponSlotAPI slot = hullSpec.getWeaponSlotAPI(slotWeapon.getKey());
            if (groupedSlotIds.contains(slotWeapon.getKey()) || !NpcSlotPairs.isFittable(slot)) {
                continue;
            }
            List<WeaponSlotAPI> slots = slotGroup(slot, slotWeapon.getValue(), hullSpec, pairs, weaponsBySlot, ship.asymmetric());
            slots.forEach(grouped -> groupedSlotIds.add(grouped.getId()));
            WeaponSpecAPI templateWeapon = ship.template() == null ? null : ship.template().getWeaponSpec(slot.getId());
            WeaponSpecAPI desired = templateWeapon != null ? templateWeapon : slotWeapon.getValue();
            for (WeaponSpecAPI candidate : ship.knownWeapons()) {
                if (!allowed(candidate, slotWeapon.getValue(), desired, slots) || stripsLastFocus(weaponsBySlot, moduleWeapons, slots, candidate, ship)
                        || !NpcSlotSwap.affordable(ship.ordnance(), working, candidate, slots, ship.reservedTreeOp())
                        || !keepsRules(ship.armamentRules(), weaponsBySlot, slots, candidate)) {
                    continue;
                }
                NpcAuditedFleet changed = fleet.withShip(audited.withArmament(armamentWith(weaponsBySlot, moduleWeapons, interceptorWings, slots, candidate)));
                float candidateShortfall = goal.shortfall(changed);
                if (candidateShortfall >= shortfall - NpcFleetAuditor.EPSILON || keptPassing.stream().anyMatch(check -> check.fails(changed))) {
                    continue;
                }
                Option option = new Option(slots, candidate, candidateShortfall, ship.focusFamilies().contains(familyOf(candidate)),
                        extraCost(ship.ordnance(), working, candidate, slots));
                if (option.beats(best)) {
                    best = option;
                }
            }
        }
        return best;
    }

    private static List<WeaponSlotAPI> slotGroup(WeaponSlotAPI slot, WeaponSpecAPI fitted, ShipHullSpecAPI hullSpec, NpcSlotPairs pairs,
                                                 Map<String, WeaponSpecAPI> weaponsBySlot, boolean asymmetric) {
        List<WeaponSlotAPI> slots = new ArrayList<>(List.of(slot));
        String partnerSlotId = asymmetric ? null : pairs.partnerOf(slot.getId());
        WeaponSpecAPI partnerWeapon = partnerSlotId == null ? null : weaponsBySlot.get(partnerSlotId);
        WeaponSlotAPI partner = partnerWeapon == null ? null : hullSpec.getWeaponSlotAPI(partnerSlotId);
        if (partner != null && NpcSlotPairs.isFittable(partner) && partnerWeapon.getWeaponId().equals(fitted.getWeaponId())) {
            slots.add(partner);
        }
        return slots;
    }

    private static boolean allowed(WeaponSpecAPI candidate, WeaponSpecAPI fitted, WeaponSpecAPI desired, List<WeaponSlotAPI> slots) {
        if (candidate.getWeaponId().equals(fitted.getWeaponId()) || candidate.getSize() != fitted.getSize()
                || NpcWeaponProfiles.of(candidate.getWeaponId()) == null || !NpcAutofitRules.rangeAllows(desired, candidate)) {
            return false;
        }
        for (WeaponSlotAPI slot : slots) {
            if (candidate.getSize() != slot.getSlotSize() || !slot.weaponFits(candidate) || !NpcAutofitRules.arcAllows(slot, candidate)) {
                return false;
            }
        }
        return true;
    }

    private static boolean stripsLastFocus(Map<String, WeaponSpecAPI> weaponsBySlot, List<WeaponSpecAPI> moduleWeapons, List<WeaponSlotAPI> slots,
                                           WeaponSpecAPI candidate, ShipToPlan ship) {
        if (ship.focusFamilies().isEmpty() || ship.focusFamilies().contains(familyOf(candidate))) {
            return false;
        }
        Set<String> swappedSlotIds = new HashSet<>();
        slots.forEach(slot -> swappedSlotIds.add(slot.getId()));
        boolean hadFocus = false;
        boolean keepsFocus = moduleWeapons.stream().anyMatch(weapon -> ship.focusFamilies().contains(familyOf(weapon)));
        for (Map.Entry<String, WeaponSpecAPI> slotWeapon : weaponsBySlot.entrySet()) {
            boolean focusWeapon = ship.focusFamilies().contains(familyOf(slotWeapon.getValue()));
            hadFocus |= focusWeapon;
            keepsFocus |= focusWeapon && !swappedSlotIds.contains(slotWeapon.getKey());
        }
        return hadFocus && !keepsFocus;
    }

    private static boolean keepsRules(NpcArmamentRules rules, Map<String, WeaponSpecAPI> weaponsBySlot, List<WeaponSlotAPI> slots,
                                      WeaponSpecAPI candidate) {
        List<WeaponSpecAPI> before = new ArrayList<>(weaponsBySlot.values());
        List<WeaponSpecAPI> after = new ArrayList<>(before);
        for (WeaponSlotAPI slot : slots) {
            after.remove(weaponsBySlot.get(slot.getId()));
            after.add(candidate);
        }
        return rules.keeps(before, after);
    }

    private static NpcAuditArmament armamentWith(Map<String, WeaponSpecAPI> weaponsBySlot, List<WeaponSpecAPI> moduleWeapons, int interceptorWings,
                                                 List<WeaponSlotAPI> slots, WeaponSpecAPI candidate) {
        Set<String> swappedSlotIds = new HashSet<>();
        slots.forEach(slot -> swappedSlotIds.add(slot.getId()));
        List<WeaponSpecAPI> weapons = new ArrayList<>(moduleWeapons);
        weaponsBySlot.forEach((slotId, weapon) -> weapons.add(swappedSlotIds.contains(slotId) ? candidate : weapon));
        return NpcAuditArmament.of(weapons, interceptorWings);
    }

    private static float extraCost(NpcOrdnance ordnance, ShipVariantAPI variant, WeaponSpecAPI candidate, List<WeaponSlotAPI> slots) {
        float extraCost = 0f;
        for (WeaponSlotAPI slot : slots) {
            WeaponSpecAPI fitted = variant.getWeaponSpec(slot.getId());
            extraCost += ordnance.weaponCost(candidate, variant) - (fitted == null ? 0f : ordnance.weaponCost(fitted, variant));
        }
        return extraCost;
    }

    private static NpcWeaponFamily familyOf(WeaponSpecAPI weapon) {
        return NpcWeaponProfiles.familyOf(weapon.getWeaponId());
    }
}
