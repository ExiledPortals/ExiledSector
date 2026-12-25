package exiledsector.items.modifier;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;

import java.util.EnumMap;
import java.util.Map;

public record ScaleContext(HullSize hullSize, int tier, WeaponSize weaponSize) {

    public static final ScaleContext NONE = new ScaleContext(null, TierRange.NO_TIER);
    private static final Map<HullSize, ScaleContext> BY_HULL_SIZE = byHullSize();
    private static final Map<WeaponSize, ScaleContext> BY_WEAPON_SIZE = byWeaponSize();
    private static final int CACHED_TIERS = 32;
    private static final ScaleContext[] BY_TIER = byTier();

    public ScaleContext(HullSize hullSize, int tier) {
        this(hullSize, tier, null);
    }

    public static ScaleContext ofHullSize(HullSize hullSize) {
        return hullSize == null ? NONE : BY_HULL_SIZE.get(hullSize);
    }

    public static ScaleContext ofWeaponSize(WeaponSize weaponSize) {
        return weaponSize == null ? NONE : BY_WEAPON_SIZE.get(weaponSize);
    }

    public static ScaleContext ofTier(int tier) {
        if (tier == TierRange.NO_TIER) {
            return NONE;
        }
        return tier > 0 && tier <= CACHED_TIERS ? BY_TIER[tier] : new ScaleContext(null, tier);
    }

    public static ScaleContext of(HullSize hullSize, int tier) {
        if (tier == TierRange.NO_TIER) {
            return ofHullSize(hullSize);
        }
        return hullSize == null ? ofTier(tier) : new ScaleContext(hullSize, tier);
    }

    private static ScaleContext[] byTier() {
        ScaleContext[] contexts = new ScaleContext[CACHED_TIERS + 1];
        for (int tier = 1; tier <= CACHED_TIERS; tier++) {
            contexts[tier] = new ScaleContext(null, tier);
        }
        return contexts;
    }

    private static Map<HullSize, ScaleContext> byHullSize() {
        Map<HullSize, ScaleContext> contexts = new EnumMap<>(HullSize.class);
        for (HullSize hullSize : HullSize.values()) {
            contexts.put(hullSize, new ScaleContext(hullSize, TierRange.NO_TIER));
        }
        return contexts;
    }

    private static Map<WeaponSize, ScaleContext> byWeaponSize() {
        Map<WeaponSize, ScaleContext> contexts = new EnumMap<>(WeaponSize.class);
        for (WeaponSize weaponSize : WeaponSize.values()) {
            contexts.put(weaponSize, new ScaleContext(null, TierRange.NO_TIER, weaponSize));
        }
        return contexts;
    }
}
