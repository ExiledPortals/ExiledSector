package exiledsector.skills.npc.ship;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.skills.tags.WeaponKind;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

public record NpcWeaponShare(Map<WeaponKind, Float> shareByKind, float pointDefenseShare, Map<DamageType, Float> shareByDamageType,
                             float bomberWingShare) {

    public static final NpcWeaponShare NONE = new NpcWeaponShare(Map.of(), 0f, Map.of(), 0f);
    static final float SMALL_MOUNT_WEIGHT = 1f;
    static final float MEDIUM_MOUNT_WEIGHT = 2f;
    static final float LARGE_MOUNT_WEIGHT = 4f;

    public NpcWeaponShare {
        shareByKind = shareByKind == null ? Map.of() : Map.copyOf(shareByKind);
        shareByDamageType = shareByDamageType == null ? Map.of() : Map.copyOf(shareByDamageType);
    }

    public static NpcWeaponShare of(ShipVariantAPI variant) {
        if (variant == null) {
            return NONE;
        }
        Map<WeaponKind, Float> weightByKind = new EnumMap<>(WeaponKind.class);
        Map<DamageType, Float> weightByDamageType = new EnumMap<>(DamageType.class);
        float pointDefenseWeight = 0f;
        float totalWeight = 0f;
        for (String slotId : variant.getFittedWeaponSlots()) {
            WeaponSpecAPI weaponSpec = variant.getWeaponSpec(slotId);
            Set<WeaponKind> kinds = weaponSpec == null ? Set.of() : kindsOf(weaponSpec.getType(), weaponSpec.isBeam(), isPointDefense(weaponSpec));
            if (kinds.isEmpty()) {
                continue;
            }
            float mountWeight = mountWeight(weaponSpec.getSize());
            totalWeight += mountWeight;
            for (WeaponKind kind : kinds) {
                weightByKind.merge(kind, mountWeight, Float::sum);
            }
            if (isPointDefense(weaponSpec)) {
                pointDefenseWeight += mountWeight;
            }
            if (weaponSpec.getDamageType() != null) {
                weightByDamageType.merge(weaponSpec.getDamageType(), mountWeight, Float::sum);
            }
        }
        float bomberWingShare = bomberWingShareOf(variant);
        if (totalWeight <= 0f) {
            return bomberWingShare <= 0f ? NONE : new NpcWeaponShare(Map.of(), 0f, Map.of(), bomberWingShare);
        }
        return shares(weightByKind, weightByDamageType, pointDefenseWeight, totalWeight, bomberWingShare);
    }

    static float bomberWingShareOf(ShipVariantAPI variant) {
        int wings = 0;
        int bombers = 0;
        int wingSlots = variant.getWings() == null ? 0 : variant.getWings().size();
        for (int wingIndex = 0; wingIndex < wingSlots; wingIndex++) {
            FighterWingSpecAPI wingSpec = variant.getWing(wingIndex);
            if (wingSpec == null) {
                continue;
            }
            wings++;
            if (wingSpec.getRole() == WingRole.BOMBER) {
                bombers++;
            }
        }
        return wings == 0 ? 0f : bombers / (float) wings;
    }

    public static NpcWeaponShare presenceOf(Set<WeaponKind> fittedKinds) {
        Map<WeaponKind, Float> shareByKind = new EnumMap<>(WeaponKind.class);
        for (WeaponKind kind : fittedKinds) {
            shareByKind.put(kind, 1f);
        }
        return new NpcWeaponShare(shareByKind, 0f, Map.of(), 0f);
    }

    public float of(WeaponKind kind) {
        return shareByKind.getOrDefault(kind, 0f);
    }

    public float of(DamageType damageType) {
        return shareByDamageType.getOrDefault(damageType, 0f);
    }

    public float gunShare() {
        return Math.min(1f, of(WeaponKind.BALLISTIC) + of(WeaponKind.ENERGY));
    }

    static Set<WeaponKind> kindsOf(WeaponType weaponType, boolean beam, boolean pointDefense) {
        if (weaponType == WeaponType.BALLISTIC) {
            return Set.of(WeaponKind.BALLISTIC);
        }
        if (weaponType == WeaponType.MISSILE) {
            return Set.of(WeaponKind.MISSILE);
        }
        if (weaponType != WeaponType.ENERGY) {
            return Set.of();
        }
        if (!beam) {
            return Set.of(WeaponKind.ENERGY, WeaponKind.NON_BEAM_ENERGY);
        }
        return pointDefense ? Set.of(WeaponKind.ENERGY, WeaponKind.BEAM) : Set.of(WeaponKind.ENERGY, WeaponKind.BEAM, WeaponKind.OFFENSIVE_BEAM);
    }

    static float mountWeight(WeaponSize size) {
        if (size == WeaponSize.LARGE) {
            return LARGE_MOUNT_WEIGHT;
        }
        return size == WeaponSize.MEDIUM ? MEDIUM_MOUNT_WEIGHT : SMALL_MOUNT_WEIGHT;
    }

    private static NpcWeaponShare shares(Map<WeaponKind, Float> weightByKind, Map<DamageType, Float> weightByDamageType, float pointDefenseWeight,
                                         float totalWeight, float bomberWingShare) {
        Map<WeaponKind, Float> shareByKind = new EnumMap<>(WeaponKind.class);
        weightByKind.forEach((kind, weight) -> shareByKind.put(kind, weight / totalWeight));
        Map<DamageType, Float> shareByDamageType = new EnumMap<>(DamageType.class);
        weightByDamageType.forEach((damageType, weight) -> shareByDamageType.put(damageType, weight / totalWeight));
        return new NpcWeaponShare(shareByKind, pointDefenseWeight / totalWeight, shareByDamageType, bomberWingShare);
    }

    private static boolean isPointDefense(WeaponSpecAPI weaponSpec) {
        Set<AIHints> aiHints = weaponSpec.getAIHints();
        return aiHints != null && (aiHints.contains(AIHints.PD) || aiHints.contains(AIHints.PD_ONLY));
    }
}
