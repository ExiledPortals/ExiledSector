package exiledsector.items.hull;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.items.ItemStore;
import exiledsector.skills.FittedShipProfile;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.tags.ShipProfile;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public final class SocketedHullItemRequirements {

    private record Verdicts(int dataRevision, ShipHullSpecAPI hullSpec, Set<String> hullModIds, Map<String, String> unmetBySocketId) {

        boolean currentFor(ShipSkillData data, ShipHullSpecAPI currentHullSpec, Collection<String> currentHullModIds) {
            return dataRevision == data.revision() && hullSpec == currentHullSpec && hullModIds.size() == currentHullModIds.size()
                    && hullModIds.containsAll(currentHullModIds);
        }
    }

    private static final Map<ShipSkillData, ShipVariantAPI> BOUND_VARIANTS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ShipSkillData, Verdicts> VERDICTS = Collections.synchronizedMap(new WeakHashMap<>());

    private SocketedHullItemRequirements() {
    }

    public static void bindVariant(ShipSkillData data, ShipVariantAPI variant) {
        if (data != null && variant != null) {
            BOUND_VARIANTS.put(data, variant);
        }
    }

    public static String unmetRequirement(ShipSkillData data, String socketNodeId) {
        ShipVariantAPI variant = data == null ? null : BOUND_VARIANTS.get(data);
        return variant == null ? null : unmetRequirement(data, variant, socketNodeId);
    }

    public static String unmetRequirement(ShipSkillData data, ShipVariantAPI variant, String socketNodeId) {
        ShipHullSpecAPI hullSpec = variant == null ? null : variant.getHullSpec();
        if (data == null || hullSpec == null) {
            return null;
        }
        Collection<String> hullModIds = variant.getHullMods();
        Verdicts verdicts = VERDICTS.get(data);
        if (verdicts == null || !verdicts.currentFor(data, hullSpec, hullModIds)) {
            verdicts = new Verdicts(data.revision(), hullSpec, Set.copyOf(hullModIds), unmetBySocketId(data, variant));
            VERDICTS.put(data, verdicts);
        }
        return verdicts.unmetBySocketId().get(socketNodeId);
    }

    private static Map<String, String> unmetBySocketId(ShipSkillData data, ShipVariantAPI variant) {
        Map<String, String> unmetBySocketId = new HashMap<>();
        ShipProfile fit = null;
        for (Map.Entry<String, String> socketed : data.getSocketedItems().entrySet()) {
            if (ItemStore.lookup(socketed.getValue()) instanceof HullItem hullItem && hullItem.hasRequirement()) {
                if (fit == null) {
                    fit = FittedShipProfile.profile(variant.getHullSpec(), variant, data);
                }
                String unmetRequirement = hullItem.unmetRequirement(fit);
                if (unmetRequirement != null) {
                    unmetBySocketId.put(socketed.getKey(), unmetRequirement);
                }
            }
        }
        return Map.copyOf(unmetBySocketId);
    }
}
