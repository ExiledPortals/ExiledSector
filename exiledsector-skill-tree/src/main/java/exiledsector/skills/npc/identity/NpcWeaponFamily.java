package exiledsector.skills.npc.identity;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.WeaponKind;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;

public enum NpcWeaponFamily {
    BALLISTIC("ballistic", WeaponKind.BALLISTIC, WeaponType.BALLISTIC, WeaponType.HYBRID, WeaponType.COMPOSITE),
    NON_BEAM_ENERGY("non_beam_energy", WeaponKind.NON_BEAM_ENERGY, WeaponType.ENERGY, WeaponType.HYBRID, WeaponType.SYNERGY),
    BEAM("beam", WeaponKind.OFFENSIVE_BEAM, WeaponType.ENERGY, WeaponType.HYBRID, WeaponType.SYNERGY),
    MISSILE("missile", WeaponKind.MISSILE, WeaponType.MISSILE, WeaponType.COMPOSITE, WeaponType.SYNERGY),
    STRIKECRAFT("strikecraft", null, null, null, null);

    static final String ENERGY_TAG = "energy";
    static final float SHARED_SLOT_SHARE = 0.5f;
    static final float UNIVERSAL_SLOT_SHARE = 1f / 3f;

    private final String tag;
    private final WeaponKind weaponKind;
    private final WeaponType ownSlot;
    private final Set<WeaponType> sharedSlots;

    NpcWeaponFamily(String tag, WeaponKind weaponKind, WeaponType ownSlot, WeaponType firstSharedSlot, WeaponType secondSharedSlot) {
        this.tag = tag;
        this.weaponKind = weaponKind;
        this.ownSlot = ownSlot;
        this.sharedSlots = firstSharedSlot == null ? Set.of() : Set.of(firstSharedSlot, secondSharedSlot);
    }

    public String tag() {
        return tag;
    }

    NpcWeaponShare.MountWeights fittedMountsIn(NpcWeaponShare weaponShare) {
        return weaponKind == null ? NpcWeaponShare.MountWeights.NONE : weaponShare.offensiveMounts(weaponKind);
    }

    float shareIn(NpcWeaponShare weaponShare) {
        return weaponKind == null ? 0f : weaponShare.of(weaponKind);
    }

    public static NpcWeaponFamily byTag(String familyTag) {
        for (NpcWeaponFamily family : values()) {
            if (family.tag.equals(familyTag)) {
                return family;
            }
        }
        return null;
    }

    public float slotWeightIn(NpcHullFrame hullFrame) {
        if (ownSlot == null) {
            return 0f;
        }
        float slotWeight = hullFrame.slotWeight(ownSlot) + hullFrame.slotWeight(WeaponType.UNIVERSAL) * UNIVERSAL_SLOT_SHARE;
        for (WeaponType sharedSlot : sharedSlots) {
            slotWeight += hullFrame.slotWeight(sharedSlot) * SHARED_SLOT_SHARE;
        }
        return slotWeight;
    }

    public static Set<NpcWeaponFamily> servedBy(Collection<String> nodeKeys) {
        Set<NpcWeaponFamily> families = EnumSet.noneOf(NpcWeaponFamily.class);
        for (NpcWeaponFamily family : values()) {
            if (nodeKeys.contains(family.tag)) {
                families.add(family);
            }
        }
        if (nodeKeys.contains(ENERGY_TAG)) {
            families.add(NON_BEAM_ENERGY);
            families.add(BEAM);
        }
        return families;
    }

    public static NpcWeaponFamily of(WeaponType weaponType, boolean beam, boolean missileLike, DamageType damageType) {
        NpcWeaponFamily projectileFamily = projectileFamilyOf(weaponType, missileLike, damageType);
        if (projectileFamily == null) {
            return null;
        }
        return beam ? BEAM : projectileFamily;
    }

    private static NpcWeaponFamily projectileFamilyOf(WeaponType weaponType, boolean missileLike, DamageType damageType) {
        if (weaponType == null) {
            return null;
        }
        return switch (weaponType) {
            case BALLISTIC -> BALLISTIC;
            case ENERGY -> NON_BEAM_ENERGY;
            case MISSILE -> MISSILE;
            case COMPOSITE -> missileLike ? MISSILE : BALLISTIC;
            case SYNERGY -> missileLike ? MISSILE : NON_BEAM_ENERGY;
            case HYBRID -> gunFamilyByDamageType(damageType);
            case UNIVERSAL -> missileLike ? MISSILE : gunFamilyByDamageType(damageType);
            default -> null;
        };
    }

    private static NpcWeaponFamily gunFamilyByDamageType(DamageType damageType) {
        return damageType == DamageType.ENERGY ? NON_BEAM_ENERGY : BALLISTIC;
    }
}
