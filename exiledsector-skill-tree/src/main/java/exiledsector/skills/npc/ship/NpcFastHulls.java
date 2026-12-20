package exiledsector.skills.npc.ship;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class NpcFastHulls {

    public static final float FAST_SHARE = 0.25f;
    static final Set<HullSize> COMBAT_SIZES = EnumSet.of(HullSize.FRIGATE, HullSize.DESTROYER, HullSize.CRUISER, HullSize.CAPITAL_SHIP);
    static final Set<ShipTypeHints> NON_COMBAT_HINTS = EnumSet.of(ShipTypeHints.STATION, ShipTypeHints.MODULE, ShipTypeHints.CIVILIAN);

    private static List<ShipHullSpecAPI> measuredHulls;
    private static Map<HullSize, Float> thresholdBySize = Map.of();

    private NpcFastHulls() {
    }

    public static boolean fast(String hullId) {
        SettingsAPI settings = Global.getSettings();
        return hullId != null && settings != null && fast(settings.getHullSpec(hullId));
    }

    public static boolean fast(ShipHullSpecAPI hullSpec) {
        if (hullSpec == null || !countsAsCombatHull(hullSpec)) {
            return false;
        }
        Float threshold = thresholds().get(hullSpec.getHullSize());
        return threshold != null && baseMaxSpeed(hullSpec) >= threshold;
    }

    public static Map<HullSize, Float> thresholds() {
        SettingsAPI settings = Global.getSettings();
        List<ShipHullSpecAPI> hulls = settings == null ? null : settings.getAllShipHullSpecs();
        if (hulls == null) {
            return Map.of();
        }
        if (hulls != measuredHulls) {
            measuredHulls = hulls;
            thresholdBySize = thresholdsOf(hulls);
        }
        return thresholdBySize;
    }

    static Map<HullSize, Float> thresholdsOf(List<ShipHullSpecAPI> hulls) {
        Map<HullSize, List<Float>> speedsBySize = new EnumMap<>(HullSize.class);
        for (ShipHullSpecAPI hull : hulls) {
            if (countsAsCombatHull(hull) && !hull.isDHull()) {
                speedsBySize.computeIfAbsent(hull.getHullSize(), size -> new ArrayList<>()).add(baseMaxSpeed(hull));
            }
        }
        Map<HullSize, Float> thresholds = new EnumMap<>(HullSize.class);
        speedsBySize.forEach((size, speeds) -> {
            speeds.sort((first, second) -> Float.compare(second, first));
            int fastCount = Math.max(1, (int) Math.ceil(speeds.size() * FAST_SHARE));
            thresholds.put(size, speeds.get(fastCount - 1));
        });
        return thresholds;
    }

    public static float baseMaxSpeed(ShipHullSpecAPI hullSpec) {
        return hullSpec == null || hullSpec.getEngineSpec() == null ? 0f : hullSpec.getEngineSpec().getMaxSpeed();
    }

    static boolean countsAsCombatHull(ShipHullSpecAPI hull) {
        if (hull == null || !COMBAT_SIZES.contains(hull.getHullSize()) || hull.getEngineSpec() == null) {
            return false;
        }
        Set<ShipTypeHints> hints = hull.getHints();
        return hints == null || hints.stream().noneMatch(NON_COMBAT_HINTS::contains);
    }
}
