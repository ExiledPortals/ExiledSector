package exiledsector.skills.npc.splash;

import exiledsector.ExiledSector;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import org.apache.log4j.Logger;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class NpcStockMounts {

    private static final Logger LOG = Logger.getLogger(NpcStockMounts.class);
    private static Map<String, Map<String, Integer>> cachedMountsByHull;

    private NpcStockMounts() {
    }

    public static Map<String, Integer> onHulls(Collection<String> hullIds) {
        Map<String, Map<String, Integer>> mountsByHull = mountsByHull();
        Map<String, Integer> mounts = new HashMap<>();
        for (String hullId : hullIds) {
            mountsByHull.getOrDefault(hullId, Map.of()).forEach((weaponId, count) -> mounts.merge(weaponId, count, Integer::sum));
        }
        return mounts;
    }

    static void clearCache() {
        cachedMountsByHull = null;
    }

    private static Map<String, Map<String, Integer>> mountsByHull() {
        if (cachedMountsByHull == null) {
            SettingsAPI settings = Global.getSettings();
            List<String> variantIds = settings.getAllVariantIds();
            Map<String, Map<String, Integer>> mountsByHull = new TreeMap<>();
            for (String variantId : variantIds == null ? List.<String>of() : variantIds) {
                try {
                    countMounts(settings.getVariant(variantId), mountsByHull);
                } catch (RuntimeException e) {
                    LOG.warn(ExiledSector.LOG_PREFIX + "Skipping variant " + variantId + " when counting stock weapon mounts for splashes", e);
                }
            }
            cachedMountsByHull = mountsByHull;
        }
        return cachedMountsByHull;
    }

    private static void countMounts(ShipVariantAPI variant, Map<String, Map<String, Integer>> mountsByHull) {
        ShipHullSpecAPI hullSpec = variant == null ? null : variant.getHullSpec();
        Collection<String> slotIds = variant == null ? null : variant.getFittedWeaponSlots();
        if (hullSpec == null || slotIds == null || hullSpec.getHullSize() == HullSize.FIGHTER) {
            return;
        }
        Map<String, String> builtInWeapons = hullSpec.getBuiltInWeapons();
        Map<String, Integer> mounts = mountsByHull.computeIfAbsent(hullSpec.getHullId(), hullId -> new HashMap<>());
        for (String slotId : slotIds) {
            String weaponId = variant.getWeaponId(slotId);
            if (weaponId != null && (builtInWeapons == null || !builtInWeapons.containsKey(slotId))) {
                mounts.merge(weaponId, 1, Integer::sum);
            }
        }
    }
}
