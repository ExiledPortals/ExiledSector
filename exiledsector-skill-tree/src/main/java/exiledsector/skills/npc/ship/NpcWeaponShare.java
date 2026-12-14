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

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record NpcWeaponShare(Map<WeaponKind, Float> shareByKind, float pointDefenseShare, Map<DamageType, Float> shareByDamageType,
                             float bomberWingShare, float escortWingShare, Map<WeaponKind, MountWeights> offensiveMountsByKind,
                             float fittedMountWeight, NpcFitFacts fitFacts) {

    public static final NpcWeaponShare NONE = new NpcWeaponShare(Map.of(), 0f, Map.of(), 0f, 0f);
    static final float SMALL_MOUNT_WEIGHT = 1f;
    static final float MEDIUM_MOUNT_WEIGHT = 2f;
    public static final float LARGE_MOUNT_WEIGHT = 4f;

    public record MountWeights(float small, float medium, float large) {

        public static final MountWeights NONE = new MountWeights(0f, 0f, 0f);

        public float total() {
            return small + medium + large;
        }

        public MountWeights scaled(float factor) {
            return new MountWeights(small * factor, medium * factor, large * factor);
        }

        MountWeights plus(WeaponSize size) {
            float weight = mountWeight(size);
            if (size == WeaponSize.LARGE) {
                return new MountWeights(small, medium, large + weight);
            }
            return size == WeaponSize.MEDIUM ? new MountWeights(small, medium + weight, large) : new MountWeights(small + weight, medium, large);
        }
    }

    public record FittedWeapon(WeaponType type, WeaponSize size, boolean beam, boolean pointDefense, DamageType damageType) {
    }

    public record WingShares(float bomber, float escort) {

        public static final WingShares NONE = new WingShares(0f, 0f);

        boolean none() {
            return bomber <= 0f && escort <= 0f;
        }
    }

    public NpcWeaponShare {
        shareByKind = shareByKind == null ? Map.of() : Map.copyOf(shareByKind);
        shareByDamageType = shareByDamageType == null ? Map.of() : Map.copyOf(shareByDamageType);
        offensiveMountsByKind = offensiveMountsByKind == null ? Map.of() : Map.copyOf(offensiveMountsByKind);
        fitFacts = fitFacts == null ? NpcFitFacts.NONE : fitFacts;
    }

    public NpcWeaponShare(Map<WeaponKind, Float> shareByKind, float pointDefenseShare, Map<DamageType, Float> shareByDamageType,
                          float bomberWingShare, float escortWingShare) {
        this(shareByKind, pointDefenseShare, shareByDamageType, bomberWingShare, escortWingShare, Map.of(), 0f, NpcFitFacts.NONE);
    }

    public NpcWeaponShare withFitFacts(NpcFitFacts surveyedFitFacts) {
        return new NpcWeaponShare(shareByKind, pointDefenseShare, shareByDamageType, bomberWingShare, escortWingShare, offensiveMountsByKind,
                fittedMountWeight, surveyedFitFacts);
    }

    public static NpcWeaponShare of(ShipVariantAPI variant) {
        if (variant == null) {
            return NONE;
        }
        List<FittedWeapon> weapons = new ArrayList<>();
        addFittedWeapons(weapons, variant);
        if (variant.getModuleSlots() != null) {
            for (String moduleSlotId : variant.getModuleSlots()) {
                addFittedWeapons(weapons, variant.getModuleVariant(moduleSlotId));
            }
        }
        return of(weapons, wingSharesOf(variant));
    }

    private static void addFittedWeapons(List<FittedWeapon> weapons, ShipVariantAPI variant) {
        if (variant == null || variant.getFittedWeaponSlots() == null) {
            return;
        }
        for (String slotId : variant.getFittedWeaponSlots()) {
            WeaponSpecAPI weaponSpec = variant.getWeaponSpec(slotId);
            if (weaponSpec != null) {
                weapons.add(new FittedWeapon(weaponSpec.getType(), weaponSpec.getSize(), weaponSpec.isBeam(), isPointDefense(weaponSpec),
                        weaponSpec.getDamageType()));
            }
        }
    }

    public static NpcWeaponShare of(List<FittedWeapon> weapons, WingShares wingShares) {
        Map<WeaponKind, Float> weightByKind = new EnumMap<>(WeaponKind.class);
        Map<WeaponKind, MountWeights> offensiveMountsByKind = new EnumMap<>(WeaponKind.class);
        Map<DamageType, Float> weightByDamageType = new EnumMap<>(DamageType.class);
        float pointDefenseWeight = 0f;
        float totalWeight = 0f;
        for (FittedWeapon weapon : weapons) {
            Set<WeaponKind> kinds = kindsOf(weapon.type(), weapon.beam(), weapon.pointDefense());
            if (kinds.isEmpty()) {
                continue;
            }
            float mountWeight = mountWeight(weapon.size());
            totalWeight += mountWeight;
            for (WeaponKind kind : kinds) {
                weightByKind.merge(kind, mountWeight, Float::sum);
                if (!weapon.pointDefense()) {
                    offensiveMountsByKind.put(kind, offensiveMountsByKind.getOrDefault(kind, MountWeights.NONE).plus(weapon.size()));
                }
            }
            if (weapon.pointDefense()) {
                pointDefenseWeight += mountWeight;
            }
            if (weapon.damageType() != null) {
                weightByDamageType.merge(weapon.damageType(), mountWeight, Float::sum);
            }
        }
        if (totalWeight <= 0f) {
            return wingShares.none() ? NONE : new NpcWeaponShare(Map.of(), 0f, Map.of(), wingShares.bomber(), wingShares.escort());
        }
        Map<WeaponKind, Float> shareByKind = new EnumMap<>(WeaponKind.class);
        float weaponWeight = totalWeight;
        weightByKind.forEach((kind, weight) -> shareByKind.put(kind, weight / weaponWeight));
        Map<DamageType, Float> shareByDamageType = new EnumMap<>(DamageType.class);
        weightByDamageType.forEach((damageType, weight) -> shareByDamageType.put(damageType, weight / weaponWeight));
        return new NpcWeaponShare(shareByKind, pointDefenseWeight / totalWeight, shareByDamageType, wingShares.bomber(), wingShares.escort(),
                offensiveMountsByKind, totalWeight, NpcFitFacts.NONE);
    }

    public static WingShares wingSharesOf(ShipVariantAPI variant) {
        int wings = 0;
        int bombers = 0;
        int escorts = 0;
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
            if (wingSpec.getRange() <= 0f) {
                escorts++;
            }
        }
        return wings == 0 ? WingShares.NONE : new WingShares(bombers / (float) wings, escorts / (float) wings);
    }

    public static NpcWeaponShare presenceOf(Set<WeaponKind> fittedKinds) {
        Map<WeaponKind, Float> shareByKind = new EnumMap<>(WeaponKind.class);
        for (WeaponKind kind : fittedKinds) {
            shareByKind.put(kind, 1f);
        }
        return new NpcWeaponShare(shareByKind, 0f, Map.of(), 0f, 0f);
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

    public boolean knowsMountWeights() {
        return fittedMountWeight > 0f;
    }

    public MountWeights offensiveMounts(WeaponKind kind) {
        return offensiveMountsByKind.getOrDefault(kind, MountWeights.NONE);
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

    public static float mountWeight(WeaponSize size) {
        if (size == WeaponSize.LARGE) {
            return LARGE_MOUNT_WEIGHT;
        }
        return size == WeaponSize.MEDIUM ? MEDIUM_MOUNT_WEIGHT : SMALL_MOUNT_WEIGHT;
    }

    private static boolean isPointDefense(WeaponSpecAPI weaponSpec) {
        Set<AIHints> aiHints = weaponSpec.getAIHints();
        return aiHints != null && (aiHints.contains(AIHints.PD) || aiHints.contains(AIHints.PD_ONLY));
    }
}
