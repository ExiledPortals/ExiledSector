package exiledsector.items.custody;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.effectsource.SkillTreeEffectSource;
import exiledsector.items.HullItemOrigin;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.UseVerdict;
import exiledsector.items.subroutine.RadiusUniques;
import exiledsector.skills.allocation.NodeEligibility;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.skilleffect.shipsystem.SystemSwaps;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class SystemSwapSockets {

    private SystemSwapSockets() {
    }

    public static NodeEligibility.SystemSwapSources sources(ShipSkillData shipData, HullSize hullSize) {
        RadiusUniques.Shaping shaping = RadiusUniques.of(shipData);
        Set<String> swapSocketIds = new HashSet<>();
        for (Map.Entry<String, String> socketed : shipData.getSocketedItems().entrySet()) {
            if (!shaping.silences(socketed.getKey()) && swapsSystem(ItemStore.lookup(socketed.getValue()), hullSize)) {
                swapSocketIds.add(socketed.getKey());
            }
        }
        return new NodeEligibility.SystemSwapSources(swapSocketIds, shaping.silencingItemIdByNodeId().keySet());
    }

    public static UseVerdict refusal(Item item, String socketNodeId, ShipSkillData shipData, HullSize hullSize) {
        if (!swapsSystem(item, hullSize)) {
            return UseVerdict.ALLOW;
        }
        for (SystemSwaps.Swap swap : SystemSwaps.of(SkillTreeEffectSource.contributions(shipData, hullSize))) {
            if (!replacedBy(swap, item, socketNodeId)) {
                return UseVerdict.refused("socketable.socket.systemSwap");
            }
        }
        return UseVerdict.ALLOW;
    }

    private static boolean replacedBy(SystemSwaps.Swap swap, Item item, String socketNodeId) {
        return swap.origin() instanceof HullItemOrigin installed
                && (installed.socket().node().getId().equals(socketNodeId) || installed.item().id().equals(item.id()));
    }

    private static boolean swapsSystem(Item item, HullSize hullSize) {
        return item != null && hullSize != null && SystemSwaps.anySwap(item.skillEffects(hullSize));
    }
}
