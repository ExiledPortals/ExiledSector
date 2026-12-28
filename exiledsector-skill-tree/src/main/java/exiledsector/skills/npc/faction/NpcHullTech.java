package exiledsector.skills.npc.faction;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;
import com.fs.starfarer.api.loading.WeaponSlotAPI;

import exiledsector.skills.ShipHullSizes;
import exiledsector.skills.npc.ship.NpcWeaponShare;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class NpcHullTech {

    private static final int ENERGY_MOUNTS = 0;
    private static final int BALLISTIC_MOUNTS = 1;
    private static final int MISSILE_MOUNTS = 2;
    private static final int SHIELD_FLUX_PER_DAMAGE = 3;
    private static final int PHASE = 4;
    private static final int ARMOUR_FOR_SIZE = 5;
    private static final int SPEED_FOR_SIZE = 6;
    private static final int FEATURE_COUNT = 7;
    private static final double SMALLEST_SCALE = 1e-3;
    private static final Set<ShieldType> SHIELDED = Set.of(ShieldType.FRONT, ShieldType.OMNI);

    private static List<ShipHullSpecAPI> measuredHulls;
    private static Measure measure;

    private record HullNorms(double meanShieldFluxPerDamage, Map<HullSize, Double> meanArmourBySize, Map<HullSize, Double> meanSpeedBySize) {
    }

    private record Measure(Map<NpcTechLevel, double[]> centroids, double[] scales, HullNorms norms) {
    }

    private NpcHullTech() {
    }

    public static NpcTechLevel of(ShipHullSpecAPI hullSpec) {
        NpcTechLevel designed = designedTech(hullSpec);
        return designed != null ? designed : nearestTech(hullSpec, currentMeasure());
    }

    static NpcTechLevel designedTech(ShipHullSpecAPI hullSpec) {
        if (hullSpec == null) {
            return null;
        }
        NpcTechLevel designed = NpcTechLevel.byDesignType(hullSpec.getManufacturer());
        ShipHullSpecAPI baseHull = hullSpec.getBaseHull();
        if (designed == null && baseHull != null && baseHull != hullSpec) {
            designed = NpcTechLevel.byDesignType(baseHull.getManufacturer());
        }
        return designed;
    }

    static boolean isCombatHull(ShipHullSpecAPI hullSpec) {
        if (hullSpec == null || !ShipHullSizes.isShipSize(hullSpec.getHullSize()) || hullSpec.isCivilianNonCarrier()) {
            return false;
        }
        Set<ShipTypeHints> hints = hullSpec.getHints();
        return hints == null || !hints.contains(ShipTypeHints.STATION);
    }

    private static Measure currentMeasure() {
        SettingsAPI settings = Global.getSettings();
        List<ShipHullSpecAPI> hulls = settings == null ? null : settings.getAllShipHullSpecs();
        if (hulls == null) {
            return null;
        }
        if (hulls != measuredHulls) {
            measuredHulls = hulls;
            measure = measureOf(hulls);
        }
        return measure;
    }

    private static Measure measureOf(List<ShipHullSpecAPI> hulls) {
        List<ShipHullSpecAPI> referenceHulls = new ArrayList<>();
        for (ShipHullSpecAPI hullSpec : hulls) {
            if (isCombatHull(hullSpec) && !hullSpec.isDHull() && designedTech(hullSpec) != null) {
                referenceHulls.add(hullSpec);
            }
        }
        if (referenceHulls.isEmpty()) {
            return null;
        }
        HullNorms norms = normsOf(referenceHulls);
        Map<NpcTechLevel, double[]> sums = new EnumMap<>(NpcTechLevel.class);
        Map<NpcTechLevel, Integer> counts = new EnumMap<>(NpcTechLevel.class);
        List<double[]> allFeatures = new ArrayList<>();
        for (ShipHullSpecAPI hullSpec : referenceHulls) {
            double[] features = featuresOf(hullSpec, norms);
            allFeatures.add(features);
            NpcTechLevel tech = designedTech(hullSpec);
            double[] sum = sums.computeIfAbsent(tech, unused -> new double[FEATURE_COUNT]);
            for (int feature = 0; feature < FEATURE_COUNT; feature++) {
                sum[feature] += features[feature];
            }
            counts.merge(tech, 1, Integer::sum);
        }
        Map<NpcTechLevel, double[]> centroids = new EnumMap<>(NpcTechLevel.class);
        sums.forEach((tech, sum) -> {
            double[] centroid = new double[FEATURE_COUNT];
            for (int feature = 0; feature < FEATURE_COUNT; feature++) {
                centroid[feature] = sum[feature] / counts.get(tech);
            }
            centroids.put(tech, centroid);
        });
        return new Measure(centroids, scalesOf(allFeatures), norms);
    }

    private static HullNorms normsOf(List<ShipHullSpecAPI> referenceHulls) {
        double shieldTotal = 0;
        int shieldedCount = 0;
        for (ShipHullSpecAPI hullSpec : referenceHulls) {
            if (shielded(hullSpec)) {
                shieldTotal += hullSpec.getShieldSpec().getFluxPerDamageAbsorbed();
                shieldedCount++;
            }
        }
        double meanShieldFluxPerDamage = shieldedCount == 0 ? 1 : shieldTotal / shieldedCount;
        return new HullNorms(meanShieldFluxPerDamage, meanBySize(referenceHulls, ShipHullSpecAPI::getArmorRating),
                meanBySize(referenceHulls, NpcHullTech::maxSpeed));
    }

    private static double[] scalesOf(List<double[]> allFeatures) {
        double[] scales = new double[FEATURE_COUNT];
        for (int feature = 0; feature < FEATURE_COUNT; feature++) {
            double mean = 0;
            for (double[] features : allFeatures) {
                mean += features[feature];
            }
            mean /= allFeatures.size();
            double variance = 0;
            for (double[] features : allFeatures) {
                variance += (features[feature] - mean) * (features[feature] - mean);
            }
            scales[feature] = Math.max(SMALLEST_SCALE, Math.sqrt(variance / allFeatures.size()));
        }
        return scales;
    }

    private static NpcTechLevel nearestTech(ShipHullSpecAPI hullSpec, Measure hullMeasure) {
        if (hullMeasure == null || !isCombatHull(hullSpec)) {
            return null;
        }
        double[] features = featuresOf(hullSpec, hullMeasure.norms());
        NpcTechLevel nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (Map.Entry<NpcTechLevel, double[]> centroid : hullMeasure.centroids().entrySet()) {
            double distance = 0;
            for (int feature = 0; feature < FEATURE_COUNT; feature++) {
                double gap = (features[feature] - centroid.getValue()[feature]) / hullMeasure.scales()[feature];
                distance += gap * gap;
            }
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = centroid.getKey();
            }
        }
        return nearest;
    }

    private static double[] featuresOf(ShipHullSpecAPI hullSpec, HullNorms norms) {
        double[] features = new double[FEATURE_COUNT];
        addMountShares(hullSpec, features);
        features[SHIELD_FLUX_PER_DAMAGE] = shielded(hullSpec) ? hullSpec.getShieldSpec().getFluxPerDamageAbsorbed() : norms.meanShieldFluxPerDamage();
        features[PHASE] = hullSpec.getShieldType() == ShieldType.PHASE ? 1 : 0;
        features[ARMOUR_FOR_SIZE] = relativeToSize(hullSpec.getArmorRating(), norms.meanArmourBySize().get(hullSpec.getHullSize()));
        features[SPEED_FOR_SIZE] = relativeToSize(maxSpeed(hullSpec), norms.meanSpeedBySize().get(hullSpec.getHullSize()));
        return features;
    }

    private static void addMountShares(ShipHullSpecAPI hullSpec, double[] features) {
        double energy = 0;
        double ballistic = 0;
        double missile = 0;
        for (WeaponSlotAPI slot : hullSpec.getAllWeaponSlotsCopy()) {
            if (slot.isBuiltIn() || slot.isDecorative() || slot.isSystemSlot() || slot.isStationModule() || slot.getWeaponType() == null) {
                continue;
            }
            double weight = NpcWeaponShare.mountWeight(slot.getSlotSize());
            switch (slot.getWeaponType()) {
                case ENERGY -> energy += weight;
                case BALLISTIC -> ballistic += weight;
                case MISSILE -> missile += weight;
                case HYBRID -> {
                    ballistic += weight / 2;
                    energy += weight / 2;
                }
                case SYNERGY -> {
                    energy += weight / 2;
                    missile += weight / 2;
                }
                case COMPOSITE -> {
                    ballistic += weight / 2;
                    missile += weight / 2;
                }
                case UNIVERSAL -> {
                    energy += weight / 3;
                    ballistic += weight / 3;
                    missile += weight / 3;
                }
                default -> {
                }
            }
        }
        double total = energy + ballistic + missile;
        if (total > 0) {
            features[ENERGY_MOUNTS] = energy / total;
            features[BALLISTIC_MOUNTS] = ballistic / total;
            features[MISSILE_MOUNTS] = missile / total;
        }
    }

    private static boolean shielded(ShipHullSpecAPI hullSpec) {
        return SHIELDED.contains(hullSpec.getShieldType()) && hullSpec.getShieldSpec() != null;
    }

    private static double maxSpeed(ShipHullSpecAPI hullSpec) {
        return hullSpec.getEngineSpec() == null ? 0 : hullSpec.getEngineSpec().getMaxSpeed();
    }

    private static double relativeToSize(double value, Double sizeMean) {
        return sizeMean == null || sizeMean <= 0 ? 1 : value / sizeMean;
    }

    private interface HullStat {
        double of(ShipHullSpecAPI hullSpec);
    }

    private static Map<HullSize, Double> meanBySize(List<ShipHullSpecAPI> hulls, HullStat stat) {
        Map<HullSize, double[]> totals = new EnumMap<>(HullSize.class);
        for (ShipHullSpecAPI hullSpec : hulls) {
            double[] total = totals.computeIfAbsent(hullSpec.getHullSize(), unused -> new double[2]);
            total[0] += stat.of(hullSpec);
            total[1]++;
        }
        Map<HullSize, Double> means = new EnumMap<>(HullSize.class);
        totals.forEach((size, total) -> means.put(size, total[0] / total[1]));
        return means;
    }
}
