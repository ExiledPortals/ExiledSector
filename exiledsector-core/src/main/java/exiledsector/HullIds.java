package exiledsector;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class HullIds {

    private HullIds() {
    }

    public static List<String> ownThenBase(ShipHullSpecAPI hullSpec) {
        List<String> hullIds = new ArrayList<>(2);
        if (hullSpec == null) {
            return hullIds;
        }
        String ownHullId = hullSpec.getHullId();
        String baseHullId = hullSpec.getBaseHullId();
        if (ownHullId != null) {
            hullIds.add(ownHullId);
        }
        if (baseHullId != null && !baseHullId.equals(ownHullId)) {
            hullIds.add(baseHullId);
        }
        return hullIds;
    }

    public static boolean isOrDerivesFrom(ShipHullSpecAPI hullSpec, String hullId) {
        return ownThenBase(hullSpec).contains(hullId);
    }

    public static boolean isOrDerivesFromAny(ShipHullSpecAPI hullSpec, Collection<String> hullIds) {
        for (String ownOrBaseHullId : ownThenBase(hullSpec)) {
            if (hullIds.contains(ownOrBaseHullId)) {
                return true;
            }
        }
        return false;
    }
}
