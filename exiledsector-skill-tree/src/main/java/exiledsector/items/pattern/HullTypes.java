package exiledsector.items.pattern;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.GameSpecs;

public final class HullTypes {

    private HullTypes() {
    }

    public static String of(FleetMemberAPI member) {
        return member == null ? null : of(member.getHullSpec());
    }

    public static String of(ShipHullSpecAPI hullSpec) {
        ShipHullSpecAPI undamaged = undamaged(hullSpec);
        return undamaged == null ? null : undamaged.getBaseHullId();
    }

    public static String displayName(String hullType) {
        ShipHullSpecAPI hullSpec = GameSpecs.hullOrNull(hullType);
        return hullSpec == null ? String.valueOf(hullType) : hullSpec.getHullName();
    }

    private static ShipHullSpecAPI undamaged(ShipHullSpecAPI hullSpec) {
        if (hullSpec == null || !hullSpec.isDHull()) {
            return hullSpec;
        }
        ShipHullSpecAPI parent = hullSpec.getDParentHull();
        if (parent != null) {
            return parent;
        }
        return hullSpec.getBaseHull() == null ? hullSpec : hullSpec.getBaseHull();
    }
}
