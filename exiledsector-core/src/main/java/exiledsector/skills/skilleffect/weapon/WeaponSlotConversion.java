package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.VariantSource;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import exiledsector.skills.skilleffect.HullSpecCopies;
import exiledsector.skills.skilleffect.PublicMethodHandles;
import org.apache.log4j.Logger;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodType;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class WeaponSlotConversion {

    static final String HULL_TAG = "exiledSector_slotConversion";
    static final String SLOT_TAG_PREFIX = HULL_TAG + ":";
    static final char ORIGINAL_TYPE_SEPARATOR = ':';
    static final String SET_WEAPON_TYPE = "setWeaponType";
    private static final Logger LOG = Logger.getLogger(WeaponSlotConversion.class);
    private static final PublicMethodHandles TYPE_SETTERS = new PublicMethodHandles(SET_WEAPON_TYPE,
            MethodType.methodType(void.class, WeaponType.class));
    private static boolean failureReported;

    public record Rule(WeaponType fromType, WeaponSize slotSize, WeaponType toType) {

        boolean matches(WeaponType originalType, WeaponSize size) {
            return (fromType == null || fromType == originalType) && (slotSize == null || slotSize == size) && toType != originalType;
        }
    }

    private WeaponSlotConversion() {
    }

    public static boolean converted(ShipHullSpecAPI hullSpec) {
        return hullSpec != null && hullSpec.hasTag(HULL_TAG);
    }

    public static void sync(ShipVariantAPI variant, List<Rule> rules) {
        ShipHullSpecAPI hullSpec = variant == null ? null : variant.getHullSpec();
        if (hullSpec == null) {
            return;
        }
        Map<String, WeaponType> originalTypes = originalTypes(hullSpec);
        Map<String, WeaponType> targetTypes = variant.getSource() == VariantSource.STOCK ? Map.of() : targetTypes(hullSpec, originalTypes, rules);
        rewrite(variant, hullSpec, originalTypes, targetTypes);
    }

    public static void add(ShipVariantAPI variant, Rule rule) {
        ShipHullSpecAPI hullSpec = variant == null ? null : variant.getHullSpec();
        if (hullSpec == null || rule == null || variant.getSource() == VariantSource.STOCK) {
            return;
        }
        Map<String, WeaponType> originalTypes = originalTypes(hullSpec);
        Map<String, WeaponType> targetTypes = currentTypes(hullSpec, originalTypes);
        for (WeaponSlotAPI slot : hullSpec.getAllWeaponSlotsCopy()) {
            WeaponType originalType = originalTypes.getOrDefault(slot.getId(), slot.getWeaponType());
            if (slot.isWeaponSlot() && rule.matches(originalType, slot.getSlotSize())
                    && (!originalTypes.containsKey(slot.getId()) || morePermissive(rule.toType(), slot.getWeaponType()))) {
                targetTypes.put(slot.getId(), rule.toType());
            }
        }
        rewrite(variant, hullSpec, originalTypes, targetTypes);
    }

    public static void restore(ShipVariantAPI variant) {
        sync(variant, List.of());
    }

    public static Set<WeaponType> conflicts(ShipHullSpecAPI hullSpec, List<Rule> rules) {
        Set<WeaponType> conflicting = EnumSet.noneOf(WeaponType.class);
        if (hullSpec == null) {
            return conflicting;
        }
        Map<String, WeaponType> originalTypes = originalTypes(hullSpec);
        for (WeaponSlotAPI slot : hullSpec.getAllWeaponSlotsCopy()) {
            if (!slot.isWeaponSlot()) {
                continue;
            }
            WeaponType originalType = originalTypes.getOrDefault(slot.getId(), slot.getWeaponType());
            WeaponType winner = winningTarget(originalType, slot.getSlotSize(), rules);
            for (Rule rule : rules) {
                if (rule.matches(originalType, slot.getSlotSize()) && !mountableTypes(winner).containsAll(mountableTypes(rule.toType()))) {
                    conflicting.add(originalType);
                }
            }
        }
        return conflicting;
    }

    static Map<String, WeaponType> targetTypes(ShipHullSpecAPI hullSpec, Map<String, WeaponType> originalTypes, List<Rule> rules) {
        Map<String, WeaponType> targetTypes = new LinkedHashMap<>();
        for (WeaponSlotAPI slot : hullSpec.getAllWeaponSlotsCopy()) {
            if (!slot.isWeaponSlot()) {
                continue;
            }
            WeaponType winner = winningTarget(originalTypes.getOrDefault(slot.getId(), slot.getWeaponType()), slot.getSlotSize(), rules);
            if (winner != null) {
                targetTypes.put(slot.getId(), winner);
            }
        }
        return targetTypes;
    }

    private static WeaponType winningTarget(WeaponType originalType, WeaponSize slotSize, List<Rule> rules) {
        WeaponType winner = null;
        for (Rule rule : rules) {
            if (rule.matches(originalType, slotSize) && (winner == null || morePermissive(rule.toType(), winner))) {
                winner = rule.toType();
            }
        }
        return winner;
    }

    private static boolean morePermissive(WeaponType candidate, WeaponType current) {
        return mountableTypes(candidate).size() > mountableTypes(current).size();
    }

    private static Set<WeaponType> mountableTypes(WeaponType slotType) {
        return switch (slotType) {
            case UNIVERSAL -> EnumSet.of(WeaponType.BALLISTIC, WeaponType.ENERGY, WeaponType.MISSILE);
            case HYBRID -> EnumSet.of(WeaponType.BALLISTIC, WeaponType.ENERGY);
            case SYNERGY -> EnumSet.of(WeaponType.ENERGY, WeaponType.MISSILE);
            case COMPOSITE -> EnumSet.of(WeaponType.BALLISTIC, WeaponType.MISSILE);
            default -> EnumSet.of(slotType);
        };
    }

    static Map<String, WeaponType> originalTypes(ShipHullSpecAPI hullSpec) {
        Map<String, WeaponType> originalTypes = new LinkedHashMap<>();
        for (String tag : hullSpec.getTags()) {
            if (tag.startsWith(SLOT_TAG_PREFIX)) {
                String slotAndType = tag.substring(SLOT_TAG_PREFIX.length());
                int separator = slotAndType.lastIndexOf(ORIGINAL_TYPE_SEPARATOR);
                WeaponType originalType = separator < 0 ? null : weaponType(slotAndType.substring(separator + 1));
                if (originalType != null) {
                    originalTypes.put(slotAndType.substring(0, separator), originalType);
                }
            }
        }
        return originalTypes;
    }

    private static WeaponType weaponType(String name) {
        for (WeaponType weaponType : WeaponType.values()) {
            if (weaponType.name().equals(name)) {
                return weaponType;
            }
        }
        return null;
    }

    private static Map<String, WeaponType> currentTypes(ShipHullSpecAPI hullSpec, Map<String, WeaponType> originalTypes) {
        Map<String, WeaponType> currentTypes = new LinkedHashMap<>();
        for (String slotId : originalTypes.keySet()) {
            WeaponSlotAPI slot = hullSpec.getWeaponSlotAPI(slotId);
            if (slot != null) {
                currentTypes.put(slotId, slot.getWeaponType());
            }
        }
        return currentTypes;
    }

    private static boolean isConversionTag(String tag) {
        return tag.equals(HULL_TAG) || tag.startsWith(SLOT_TAG_PREFIX);
    }

    private static void rewrite(ShipVariantAPI variant, ShipHullSpecAPI hullSpec, Map<String, WeaponType> originalTypes,
                                Map<String, WeaponType> targetTypes) {
        if (targetTypes.equals(currentTypes(hullSpec, originalTypes))) {
            return;
        }
        ShipHullSpecAPI copy = HullSpecCopies.copyOf(hullSpec);
        if (copy == null) {
            return;
        }
        for (Map.Entry<String, WeaponType> original : originalTypes.entrySet()) {
            WeaponSlotAPI slot = copy.getWeaponSlotAPI(original.getKey());
            if (slot != null && !retype(slot, original.getValue())) {
                return;
            }
        }
        copy.getTags().removeIf(WeaponSlotConversion::isConversionTag);
        for (Map.Entry<String, WeaponType> target : targetTypes.entrySet()) {
            WeaponSlotAPI slot = copy.getWeaponSlotAPI(target.getKey());
            WeaponType originalType = slot == null ? null : slot.getWeaponType();
            if (slot == null || !retype(slot, target.getValue())) {
                return;
            }
            copy.addTag(SLOT_TAG_PREFIX + target.getKey() + ORIGINAL_TYPE_SEPARATOR + originalType.name());
        }
        if (!targetTypes.isEmpty()) {
            copy.addTag(HULL_TAG);
        }
        variant.setHullSpecAPI(copy);
    }

    // java:S1181: MethodHandle.invoke declares Throwable, and a changed engine may only cost the slot change, never the ship
    @SuppressWarnings("java:S1181")
    private static boolean retype(WeaponSlotAPI slot, WeaponType weaponType) {
        MethodHandle setter = slot == null ? null : TYPE_SETTERS.find(slot.getClass());
        if (setter == null) {
            if (slot != null) {
                reportFailure(slot.getClass().getName() + " has no public " + SET_WEAPON_TYPE + "()", null);
            }
            return false;
        }
        try {
            setter.invoke(slot, weaponType);
            return true;
        } catch (Throwable e) {
            reportFailure("retyping slot " + slot.getId() + " failed", e);
            return false;
        }
    }

    private static void reportFailure(String reason, Throwable cause) {
        if (failureReported) {
            return;
        }
        failureReported = true;
        LOG.warn("Weapon slots can't change type (" + reason + "); ships keep their original slots", cause);
    }
}
