package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.GameSpecs;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class NpcRequiredWings {

    private NpcRequiredWings() {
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
}
