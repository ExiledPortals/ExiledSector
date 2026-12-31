package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.GameSpecs;
import exiledsector.skills.npc.plan.NpcSlotBuild;
import exiledsector.skills.npc.plan.NpcWingRule;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class NpcRequiredWings {

    private NpcRequiredWings() {
    }

    static void fit(NpcOrdnance ordnance, ShipVariantAPI variant, NpcSlotBuild slotBuild, Collection<FighterWingSpecAPI> knownWings) {
        if (slotBuild == null) {
            return;
        }
        NpcWingRule wings = slotBuild.buildaround().wings();
        install(ordnance, variant, wings.wingIds());
        fillBays(ordnance, variant, wings.everyBayWingId(), wings.wingIds());
        installRole(ordnance, variant, wings.role(), knownWings);
    }

    static void install(NpcOrdnance ordnance, ShipVariantAPI variant, List<String> requiredWingIds) {
        ShipHullSpecAPI hullSpec = variant == null ? null : variant.getHullSpec();
        if (requiredWingIds.isEmpty() || hullSpec == null) {
            return;
        }
        List<String> fittedWingIds = variant.getWings() == null ? List.of() : variant.getWings();
        Set<String> carriedWingIds = new HashSet<>();
        List<Integer> freeBayIndexes = new ArrayList<>();
        List<Integer> replaceableBayIndexes = new ArrayList<>();
        for (int bayIndex = 0; bayIndex < hullSpec.getFighterBays(); bayIndex++) {
            if (hullSpec.isBuiltInWing(bayIndex)) {
                continue;
            }
            String fittedWingId = bayIndex < fittedWingIds.size() ? fittedWingIds.get(bayIndex) : null;
            if (fittedWingId == null || fittedWingId.isEmpty()) {
                freeBayIndexes.add(bayIndex);
            } else if (!requiredWingIds.contains(fittedWingId) || !carriedWingIds.add(fittedWingId)) {
                replaceableBayIndexes.add(bayIndex);
            }
        }
        freeBayIndexes.addAll(replaceableBayIndexes);
        int nextFreeBay = 0;
        for (String wingId : requiredWingIds) {
            FighterWingSpecAPI wing = carriedWingIds.contains(wingId) ? null : GameSpecs.wingOrNull(wingId);
            if (wing != null && nextFreeBay < freeBayIndexes.size()) {
                NpcSlotSwap.swapWing(ordnance, variant, freeBayIndexes.get(nextFreeBay++), wing);
                carriedWingIds.add(wingId);
            }
        }
    }

    static void fillBays(NpcOrdnance ordnance, ShipVariantAPI variant, String everyBayWingId, List<String> requiredWingIds) {
        ShipHullSpecAPI hullSpec = variant == null ? null : variant.getHullSpec();
        FighterWingSpecAPI everyBayWing = everyBayWingId == null || hullSpec == null ? null : GameSpecs.wingOrNull(everyBayWingId);
        if (everyBayWing == null) {
            return;
        }
        Set<String> otherRequiredWingIds = new HashSet<>(requiredWingIds);
        otherRequiredWingIds.remove(everyBayWingId);
        for (int bayIndex = 0; bayIndex < hullSpec.getFighterBays(); bayIndex++) {
            String fittedWingId = variant.getWingId(bayIndex);
            if (!hullSpec.isBuiltInWing(bayIndex) && !everyBayWingId.equals(fittedWingId) && !otherRequiredWingIds.remove(fittedWingId)) {
                NpcSlotSwap.swapWing(ordnance, variant, bayIndex, everyBayWing);
            }
        }
    }

    static void installRole(NpcOrdnance ordnance, ShipVariantAPI variant, WingRole wingRole, Collection<FighterWingSpecAPI> knownWings) {
        ShipHullSpecAPI hullSpec = variant == null ? null : variant.getHullSpec();
        if (wingRole == null || hullSpec == null) {
            return;
        }
        List<String> fittedWingIds = variant.getWings() == null ? List.of() : variant.getWings();
        FighterWingSpecAPI roleWing = null;
        List<Integer> otherBayIndexes = new ArrayList<>();
        for (int bayIndex = 0; bayIndex < hullSpec.getFighterBays(); bayIndex++) {
            if (hullSpec.isBuiltInWing(bayIndex)) {
                continue;
            }
            FighterWingSpecAPI fitted = bayIndex < fittedWingIds.size() ? GameSpecs.wingOrNull(fittedWingIds.get(bayIndex)) : null;
            if (fitted != null && fitted.getRole() == wingRole) {
                roleWing = roleWing == null ? fitted : roleWing;
            } else {
                otherBayIndexes.add(bayIndex);
            }
        }
        if (roleWing == null) {
            roleWing = knownWings.stream().filter(wing -> wing.getRole() == wingRole)
                    .max(Comparator.comparingInt(FighterWingSpecAPI::getTier).thenComparing(FighterWingSpecAPI::getId, Comparator.reverseOrder())).orElse(null);
        }
        if (roleWing == null) {
            return;
        }
        for (int bayIndex : otherBayIndexes) {
            NpcSlotSwap.swapWing(ordnance, variant, bayIndex, roleWing);
        }
    }
}
