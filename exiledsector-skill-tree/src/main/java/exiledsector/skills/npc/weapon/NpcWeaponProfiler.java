package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

final class NpcWeaponProfiler {

    static final Set<String> TAGS_KEPT_OUT_OF_POOLS = Set.of("restricted", "no_drop", "omega", "threat", "dweller");
    static final float SHORTEST_POOLED_RANGE = 50f;
    private static final Logger LOG = Logger.getLogger(NpcWeaponProfiler.class);

    private record MeasuredWeapon(WeaponSpecAPI spec, NpcWeaponFamily family, NpcWeaponMeasures measures, NpcWeaponOverride override,
                                  boolean shapesPool, NpcFireTraits fire) {

        boolean shapesHitStrengthPool() {
            return shapesPool && fire.countsHitStrength() && measures.hitStrength() > 0f;
        }
    }

    private NpcWeaponProfiler() {
    }

    static Map<String, NpcWeaponProfile> profile(Collection<WeaponSpecAPI> specs, Function<String, NpcWeaponOverride> overrideByWeaponId,
                                                 Set<String> fighterOnlyWeaponIds) {
        Map<WeaponSize, List<MeasuredWeapon>> weaponsBySize = new EnumMap<>(WeaponSize.class);
        Set<String> seenWeaponIds = new HashSet<>();
        for (WeaponSpecAPI spec : specs == null ? List.<WeaponSpecAPI>of() : specs) {
            MeasuredWeapon measured = measureOrSkip(spec, overrideByWeaponId, fighterOnlyWeaponIds);
            if (measured != null && seenWeaponIds.add(spec.getWeaponId())) {
                weaponsBySize.computeIfAbsent(spec.getSize(), size -> new ArrayList<>()).add(measured);
            }
        }
        Map<String, NpcWeaponProfile> profilesByWeaponId = new LinkedHashMap<>();
        weaponsBySize.values().forEach(sameSizeWeapons -> rankWithinSize(sameSizeWeapons, profilesByWeaponId));
        return Collections.unmodifiableMap(profilesByWeaponId);
    }

    private static MeasuredWeapon measureOrSkip(WeaponSpecAPI spec, Function<String, NpcWeaponOverride> overrideByWeaponId,
                                                Set<String> fighterOnlyWeaponIds) {
        try {
            return measure(spec, overrideByWeaponId, fighterOnlyWeaponIds);
        } catch (RuntimeException e) {
            LOG.warn(ExiledSector.LOG_PREFIX + "Skipping the role profile of weapon " + (spec == null ? null : spec.getWeaponId()) + ": its spec could not be read", e);
            return null;
        }
    }

    private static MeasuredWeapon measure(WeaponSpecAPI spec, Function<String, NpcWeaponOverride> overrideByWeaponId,
                                          Set<String> fighterOnlyWeaponIds) {
        if (spec == null || spec.getWeaponId() == null || spec.getSize() == null) {
            return null;
        }
        NpcWeaponMeasures measures = NpcWeaponMeasures.of(spec);
        NpcWeaponOverride override = overrideByWeaponId.apply(spec.getWeaponId());
        NpcWeaponFamily computedFamily = NpcWeaponFamily.of(spec.getType(), spec.isBeam(), measures.missileLike(), spec.getDamageType());
        NpcWeaponFamily family = override == null ? computedFamily : override.familyOr(computedFamily);
        if (family == null) {
            return null;
        }
        return new MeasuredWeapon(spec, family, measures, override, shapesPool(spec, fighterOnlyWeaponIds), NpcFireTraits.of(spec));
    }

    static boolean shapesPool(WeaponSpecAPI spec, Set<String> fighterOnlyWeaponIds) {
        if (fighterOnlyWeaponIds.contains(spec.getWeaponId()) || NpcWeaponMeasures.hintsOf(spec).contains(AIHints.SYSTEM)) {
            return false;
        }
        if (spec.getMaxRange() < SHORTEST_POOLED_RANGE) {
            return false;
        }
        Set<String> tags = spec.getTags();
        return tags == null || Collections.disjoint(tags, TAGS_KEPT_OUT_OF_POOLS);
    }

    private static void rankWithinSize(List<MeasuredWeapon> sameSizeWeapons, Map<String, NpcWeaponProfile> profilesByWeaponId) {
        Map<NpcWeaponAxis, float[]> sortedPoolByAxis = new EnumMap<>(NpcWeaponAxis.class);
        for (NpcWeaponAxis axis : NpcWeaponAxis.values()) {
            sortedPoolByAxis.put(axis, sortedNonZeroPool(sameSizeWeapons, axis));
        }
        float[] sortedHitStrengthPool = sortedPool(sameSizeWeapons, MeasuredWeapon::shapesHitStrengthPool, weapon -> weapon.measures().hitStrength());
        float[] sortedShieldSpikePool = sortedPool(sameSizeWeapons, weapon -> weapon.shapesPool() && weapon.measures().shieldSpike() > 0f,
                weapon -> weapon.measures().shieldSpike());
        for (MeasuredWeapon weapon : sameSizeWeapons) {
            Map<NpcWeaponAxis, Float> percentileByAxis = new EnumMap<>(NpcWeaponAxis.class);
            sortedPoolByAxis.forEach((axis, sortedPool) -> percentileByAxis.put(axis, percentile(weapon.measures().raw(axis), sortedPool)));
            NpcRoleProfile scores = new NpcRoleProfile(percentileByAxis);
            float shieldSpike = percentile(weapon.measures().shieldSpike(), sortedShieldSpikePool);
            if (weapon.override() != null) {
                scores = weapon.override().applyTo(scores);
                shieldSpike = weapon.override().shieldSpikeOr(shieldSpike);
            }
            NpcWeaponMeasures measures = weapon.measures();
            float hitStrengthPercentile = weapon.fire().countsHitStrength() ? percentile(measures.hitStrength(), sortedHitStrengthPool) : 0f;
            profilesByWeaponId.put(weapon.spec().getWeaponId(), new NpcWeaponProfile(weapon.spec().getWeaponId(), weapon.spec().getSize(),
                    weapon.family(), scores, measures.missileLike(), measures.guided(), measures.limitedAmmo(),
                    weapon.fire().withHitStrengthPercentile(hitStrengthPercentile), shieldSpike));
        }
    }

    private static float[] sortedNonZeroPool(List<MeasuredWeapon> sameSizeWeapons, NpcWeaponAxis axis) {
        return sortedPool(sameSizeWeapons, weapon -> weapon.shapesPool() && weapon.measures().raw(axis) > 0f, weapon -> weapon.measures().raw(axis));
    }

    private static float[] sortedPool(List<MeasuredWeapon> sameSizeWeapons, Predicate<MeasuredWeapon> pooled, ToDoubleFunction<MeasuredWeapon> rawValueOf) {
        List<Float> rawValues = new ArrayList<>();
        for (MeasuredWeapon weapon : sameSizeWeapons) {
            if (pooled.test(weapon)) {
                rawValues.add((float) rawValueOf.applyAsDouble(weapon));
            }
        }
        float[] pool = new float[rawValues.size()];
        for (int index = 0; index < pool.length; index++) {
            pool[index] = rawValues.get(index);
        }
        Arrays.sort(pool);
        return pool;
    }

    static float percentile(float rawValue, float[] sortedNonZeroPool) {
        if (rawValue <= 0f) {
            return 0f;
        }
        int poolSize = sortedNonZeroPool.length;
        if (poolSize == 0) {
            return 1f;
        }
        int lowerCount = firstIndexNotBelow(sortedNonZeroPool, rawValue);
        int equalCount = firstIndexAbove(sortedNonZeroPool, rawValue) - lowerCount;
        return Math.min(1f, (lowerCount + (equalCount + 1) / 2f) / poolSize);
    }

    private static int firstIndexNotBelow(float[] sortedPool, float value) {
        int low = 0;
        int high = sortedPool.length;
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (sortedPool[middle] < value) {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        return low;
    }

    private static int firstIndexAbove(float[] sortedPool, float value) {
        int low = 0;
        int high = sortedPool.length;
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (sortedPool[middle] <= value) {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        return low;
    }
}
