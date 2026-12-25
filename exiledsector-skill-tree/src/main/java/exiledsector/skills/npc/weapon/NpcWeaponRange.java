package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.skills.hullmod.InstalledHullMods;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public record NpcWeaponRange(RangeBonus ballistic, RangeBonus energy, RangeBonus beam, float threshold, float multPastThreshold) {

    public static final NpcWeaponRange UNMODIFIED = new NpcWeaponRange(RangeBonus.NONE, RangeBonus.NONE, RangeBonus.NONE, Float.MAX_VALUE, 1f);

    public record RangeBonus(float flat, float percent, float mult) {

        static final RangeBonus NONE = new RangeBonus(0f, 0f, 1f);

        RangeBonus plus(RangeBonus other) {
            return new RangeBonus(flat + other.flat, percent + other.percent, mult * other.mult);
        }

        float applyTo(float range) {
            return (range + flat) * (1f + percent / 100f) * mult;
        }
    }

    public static NpcWeaponRange fromHullModsOf(MutableShipStatsAPI stats, ShipVariantAPI variant) {
        if (stats == null || variant == null) {
            return UNMODIFIED;
        }
        Set<String> hullModIds = new HashSet<>();
        for (String hullModId : variant.getHullMods()) {
            if (!SkillTreeHullMod.ID.equals(hullModId) && !InstalledHullMods.isInstalledBySkillTree(variant, hullModId)) {
                hullModIds.add(hullModId);
            }
        }
        return new NpcWeaponRange(bonusFrom(stats.getBallisticWeaponRangeBonus(), hullModIds), bonusFrom(stats.getEnergyWeaponRangeBonus(), hullModIds),
                bonusFrom(stats.getBeamWeaponRangeBonus(), hullModIds), thresholdFrom(stats.getWeaponRangeThreshold(), hullModIds),
                multFrom(stats.getWeaponRangeMultPastThreshold(), hullModIds));
    }

    public float of(WeaponSpecAPI weapon) {
        if (weapon == null) {
            return 0f;
        }
        RangeBonus bonus = RangeBonus.NONE;
        if (weapon.getType() == WeaponType.BALLISTIC) {
            bonus = bonus.plus(ballistic);
        } else if (weapon.getType() == WeaponType.ENERGY) {
            bonus = bonus.plus(energy);
        }
        if (weapon.isBeam()) {
            bonus = bonus.plus(beam);
        }
        float range = bonus.applyTo(weapon.getMaxRange());
        return range > threshold ? threshold + (range - threshold) * multPastThreshold : range;
    }

    private static RangeBonus bonusFrom(StatBonus bonus, Set<String> hullModIds) {
        if (bonus == null) {
            return RangeBonus.NONE;
        }
        return new RangeBonus(sum(bonus.getFlatBonuses(), hullModIds), sum(bonus.getPercentBonuses(), hullModIds), product(bonus.getMultBonuses(), hullModIds));
    }

    private static float thresholdFrom(MutableStat threshold, Set<String> hullModIds) {
        if (threshold == null) {
            return Float.MAX_VALUE;
        }
        float hullModThreshold = sum(threshold.getFlatMods(), hullModIds);
        return hullModThreshold > 0f ? hullModThreshold : Float.MAX_VALUE;
    }

    private static float multFrom(MutableStat multPastThreshold, Set<String> hullModIds) {
        return multPastThreshold == null ? 1f : product(multPastThreshold.getMultMods(), hullModIds);
    }

    private static float sum(Map<String, MutableStat.StatMod> mods, Set<String> hullModIds) {
        float total = 0f;
        if (mods != null) {
            for (Map.Entry<String, MutableStat.StatMod> mod : mods.entrySet()) {
                if (hullModIds.contains(mod.getKey())) {
                    total += mod.getValue().getValue();
                }
            }
        }
        return total;
    }

    private static float product(Map<String, MutableStat.StatMod> mods, Set<String> hullModIds) {
        float total = 1f;
        if (mods != null) {
            for (Map.Entry<String, MutableStat.StatMod> mod : mods.entrySet()) {
                if (hullModIds.contains(mod.getKey())) {
                    total *= mod.getValue().getValue();
                }
            }
        }
        return total;
    }
}
