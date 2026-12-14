package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.weapon.NpcRoleProfile;
import exiledsector.skills.npc.weapon.NpcWeaponAxis;
import exiledsector.skills.npc.weapon.NpcWeaponProfile;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public final class NpcFactionWeaponProfile {

    static final float TYPE_WEIGHT = 0.2f;
    static final float DAMAGE_TYPE_WEIGHT = 0.15f;
    static final float BEAM_WEIGHT = 0.1f;
    static final float TECH_WEIGHT = 0.2f;
    static final float ROLE_WEIGHT = 0.25f;
    static final float TIER_WEIGHT = 0.1f;
    static final float STOCK_MOUNT_BOOST = 0.25f;
    static final int STOCK_MOUNTS_FOR_FULL_BOOST = 4;
    static final float ROLE_CLOSENESS_FLOOR = 0.6f;
    static final String COMMON_MANUFACTURER = "Common";

    private final Map<WeaponType, Float> typeShares;
    private final Map<DamageType, Float> damageTypeShares;
    private final float beamShare;
    private final Map<String, Float> techShares;
    private final float typicalTier;
    private final Map<RoleKey, List<WeightedRole>> ownRolesBySizeAndFamily;
    private final Map<String, Integer> stockMountsByWeapon;

    private record RoleKey(WeaponSize size, NpcWeaponFamily family) {
    }

    private record WeightedRole(NpcRoleProfile role, float weight) {
    }

    private record FamilyKey(WeaponType type, NpcWeaponFamily family, WeaponSize size, String category) {
    }

    private NpcFactionWeaponProfile(Map<WeaponType, Float> typeShares, Map<DamageType, Float> damageTypeShares, float beamShare,
                                    Map<String, Float> techShares, float typicalTier, Map<RoleKey, List<WeightedRole>> ownRolesBySizeAndFamily,
                                    Map<String, Integer> stockMountsByWeapon) {
        this.typeShares = typeShares;
        this.damageTypeShares = damageTypeShares;
        this.beamShare = beamShare;
        this.techShares = techShares;
        this.typicalTier = typicalTier;
        this.ownRolesBySizeAndFamily = ownRolesBySizeAndFamily;
        this.stockMountsByWeapon = stockMountsByWeapon;
    }

    public static NpcFactionWeaponProfile of(Collection<NpcSplashPool.ProfiledWeapon> knownWeapons, Map<String, Integer> stockMountsByWeapon) {
        Map<RoleKey, List<WeightedRole>> ownRoles = new HashMap<>();
        Set<FamilyKey> families = new HashSet<>();
        Set<FamilyKey> beamFamilies = new HashSet<>();
        float tierSum = 0f;
        for (NpcSplashPool.ProfiledWeapon known : knownWeapons) {
            NpcWeaponProfile profile = known.profile();
            FamilyKey family = familyOf(known.spec(), profile);
            families.add(family);
            if (profile.family() == NpcWeaponFamily.BEAM) {
                beamFamilies.add(family);
            }
            float mountWeight = 1f + stockMountsByWeapon.getOrDefault(known.spec().getWeaponId(), 0);
            ownRoles.computeIfAbsent(new RoleKey(profile.size(), profile.family()), key -> new ArrayList<>())
                    .add(new WeightedRole(profile.scores(), mountWeight));
            tierSum += known.spec().getTier();
        }
        int knownCount = knownWeapons.size();
        return new NpcFactionWeaponProfile(
                relativeToMost(distinctFamiliesBy(knownWeapons, WeaponSpecAPI::getType)),
                relativeToMost(distinctFamiliesBy(knownWeapons, WeaponSpecAPI::getDamageType)),
                families.isEmpty() ? 0f : beamFamilies.size() / (float) families.size(),
                relativeToMost(distinctFamiliesBy(knownWeapons, NpcFactionWeaponProfile::namedManufacturerOf)),
                knownCount == 0 ? 0f : tierSum / knownCount, ownRoles, Map.copyOf(stockMountsByWeapon));
    }

    public boolean knowsNothing() {
        return typeShares.isEmpty();
    }

    public float fitOf(WeaponSpecAPI weapon, NpcWeaponProfile profile) {
        if (knowsNothing() || weapon == null || profile == null) {
            return 0f;
        }
        boolean beam = profile.family() == NpcWeaponFamily.BEAM;
        float beamFit = relativeShare(beam ? beamShare : 1f - beamShare, Math.max(beamShare, 1f - beamShare));
        float tierFit = Math.max(0f, 1f - Math.abs(weapon.getTier() - typicalTier) / NpcSplashRates.HIGHEST_TIER);
        String manufacturer = namedManufacturerOf(weapon);
        float techWeight = manufacturer == null ? 0f : TECH_WEIGHT;
        float weighted = TYPE_WEIGHT * typeShares.getOrDefault(weapon.getType(), 0f)
                + DAMAGE_TYPE_WEIGHT * damageTypeShares.getOrDefault(weapon.getDamageType(), 0f)
                + BEAM_WEIGHT * beamFit
                + techWeight * (manufacturer == null ? 0f : techShares.getOrDefault(manufacturer, 0f))
                + ROLE_WEIGHT * roleClosenessOf(profile)
                + TIER_WEIGHT * tierFit;
        float fit = weighted / (TYPE_WEIGHT + DAMAGE_TYPE_WEIGHT + BEAM_WEIGHT + techWeight + ROLE_WEIGHT + TIER_WEIGHT);
        return Math.min(1f, fit + stockBoostOf(weapon.getWeaponId()));
    }

    float roleClosenessOf(NpcWeaponProfile profile) {
        float weightedCloseness = 0f;
        float totalWeight = 0f;
        for (WeightedRole ownRole : ownRolesBySizeAndFamily.getOrDefault(new RoleKey(profile.size(), profile.family()), List.of())) {
            weightedCloseness += ownRole.weight() * cosine(profile.scores(), ownRole.role());
            totalWeight += ownRole.weight();
        }
        float averageCloseness = totalWeight <= 0f ? 0f : weightedCloseness / totalWeight;
        return Math.max(0f, (averageCloseness - ROLE_CLOSENESS_FLOOR) / (1f - ROLE_CLOSENESS_FLOOR));
    }

    float stockBoostOf(String weaponId) {
        int mounts = stockMountsByWeapon.getOrDefault(weaponId, 0);
        return STOCK_MOUNT_BOOST * Math.min(1f, mounts / (float) STOCK_MOUNTS_FOR_FULL_BOOST);
    }

    static float cosine(NpcRoleProfile first, NpcRoleProfile second) {
        float dot = 0f;
        float firstLength = 0f;
        float secondLength = 0f;
        for (NpcWeaponAxis axis : NpcWeaponAxis.values()) {
            float firstScore = first.score(axis);
            float secondScore = second.score(axis);
            dot += firstScore * secondScore;
            firstLength += firstScore * firstScore;
            secondLength += secondScore * secondScore;
        }
        return firstLength <= 0f || secondLength <= 0f ? 0f : dot / (float) Math.sqrt(firstLength * secondLength);
    }

    static String namedManufacturerOf(WeaponSpecAPI weapon) {
        String manufacturer = weapon.getManufacturer();
        String trimmed = manufacturer == null ? "" : manufacturer.trim();
        return trimmed.isEmpty() || COMMON_MANUFACTURER.equalsIgnoreCase(trimmed) ? null : trimmed;
    }

    private static FamilyKey familyOf(WeaponSpecAPI weapon, NpcWeaponProfile profile) {
        return new FamilyKey(weapon.getType(), profile.family(), profile.size(), weapon.getAutofitCategory());
    }

    private static <K> Map<K, Float> distinctFamiliesBy(Collection<NpcSplashPool.ProfiledWeapon> knownWeapons,
                                                        Function<WeaponSpecAPI, K> attribute) {
        Map<K, Set<FamilyKey>> familiesByValue = new HashMap<>();
        for (NpcSplashPool.ProfiledWeapon known : knownWeapons) {
            K value = attribute.apply(known.spec());
            if (value != null) {
                familiesByValue.computeIfAbsent(value, key -> new HashSet<>()).add(familyOf(known.spec(), known.profile()));
            }
        }
        Map<K, Float> counts = new HashMap<>();
        familiesByValue.forEach((value, valueFamilies) -> counts.put(value, (float) valueFamilies.size()));
        return counts;
    }

    private static <K> Map<K, Float> relativeToMost(Map<K, Float> counts) {
        float most = 0f;
        for (float count : counts.values()) {
            most = Math.max(most, count);
        }
        Map<K, Float> shares = new HashMap<>();
        for (Map.Entry<K, Float> count : counts.entrySet()) {
            shares.put(count.getKey(), relativeShare(count.getValue(), most));
        }
        return shares;
    }

    private static float relativeShare(float share, float most) {
        return most <= 0f ? 0f : share / most;
    }
}
