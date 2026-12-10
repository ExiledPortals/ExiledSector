package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.skills.skilleffect.weapon.CriticalHits;
import exiledsector.skills.skilleffect.weapon.WeaponScope;

import java.util.List;
import java.util.Set;
import java.util.function.Function;

public sealed interface StatTarget {

    StatTarget DAMAGE_TAKEN = all(liveStat(MutableShipStatsAPI::getHullDamageTakenMult), liveStat(MutableShipStatsAPI::getArmorDamageTakenMult),
            liveStat(MutableShipStatsAPI::getShieldDamageTakenMult));

    void apply(MutableShipStatsAPI stats, String modId, StatMode mode, float magnitude);

    void remove(MutableShipStatsAPI stats, String modId);

    default void applyAfterShipCreation(ShipAPI ship) {
    }

    default boolean supportsTemporaryGating() {
        return false;
    }

    default boolean supports(StatMode mode) {
        return true;
    }

    static StatTarget stat(Function<MutableShipStatsAPI, MutableStat> getter) {
        return new OfStat(getter, false);
    }

    static StatTarget bonus(Function<MutableShipStatsAPI, StatBonus> getter) {
        return new OfBonus(getter, false);
    }

    static StatTarget liveStat(Function<MutableShipStatsAPI, MutableStat> getter) {
        return new OfStat(getter, true);
    }

    static StatTarget liveBonus(Function<MutableShipStatsAPI, StatBonus> getter) {
        return new OfBonus(getter, true);
    }

    static StatTarget dynamicStat(String key) {
        return stat(stats -> stats.getDynamic().getStat(key));
    }

    static StatTarget dynamicMod(String key) {
        return bonus(stats -> stats.getDynamic().getMod(key));
    }

    static StatTarget all(StatTarget... parts) {
        return new Composite(List.of(parts));
    }

    static StatTarget scaled(StatTarget target, float factor) {
        return new Scaled(target, factor);
    }

    static StatTarget limitedTo(StatTarget target, Set<StatMode> modes) {
        return new Limited(target, modes);
    }

    record OfStat(Function<MutableShipStatsAPI, MutableStat> stat, boolean liveInCombat) implements StatTarget {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, StatMode mode, float magnitude) {
            mode.apply(stat.apply(stats), modId, magnitude);
        }

        @Override
        public void remove(MutableShipStatsAPI stats, String modId) {
            stat.apply(stats).unmodify(modId);
        }

        @Override
        public boolean supportsTemporaryGating() {
            return liveInCombat;
        }
    }

    record OfBonus(Function<MutableShipStatsAPI, StatBonus> bonus, boolean liveInCombat) implements StatTarget {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, StatMode mode, float magnitude) {
            mode.apply(bonus.apply(stats), modId, magnitude);
        }

        @Override
        public void remove(MutableShipStatsAPI stats, String modId) {
            bonus.apply(stats).unmodify(modId);
        }

        @Override
        public boolean supportsTemporaryGating() {
            return liveInCombat;
        }
    }

    record Composite(List<StatTarget> parts) implements StatTarget {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, StatMode mode, float magnitude) {
            for (StatTarget part : parts) {
                part.apply(stats, modId, mode, magnitude);
            }
        }

        @Override
        public void remove(MutableShipStatsAPI stats, String modId) {
            for (StatTarget part : parts) {
                part.remove(stats, modId);
            }
        }

        @Override
        public void applyAfterShipCreation(ShipAPI ship) {
            for (StatTarget part : parts) {
                part.applyAfterShipCreation(ship);
            }
        }

        @Override
        public boolean supportsTemporaryGating() {
            return parts.stream().allMatch(StatTarget::supportsTemporaryGating);
        }

        @Override
        public boolean supports(StatMode mode) {
            return parts.stream().allMatch(part -> part.supports(mode));
        }
    }

    record Scaled(StatTarget target, float factor) implements StatTarget {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, StatMode mode, float magnitude) {
            target.apply(stats, modId, mode, magnitude * factor);
        }

        @Override
        public void remove(MutableShipStatsAPI stats, String modId) {
            target.remove(stats, modId);
        }

        @Override
        public void applyAfterShipCreation(ShipAPI ship) {
            target.applyAfterShipCreation(ship);
        }

        @Override
        public boolean supportsTemporaryGating() {
            return target.supportsTemporaryGating();
        }

        @Override
        public boolean supports(StatMode mode) {
            return mode != StatMode.MULT && target.supports(mode);
        }
    }

    record Limited(StatTarget target, Set<StatMode> modes) implements StatTarget {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, StatMode mode, float magnitude) {
            target.apply(stats, modId, mode, magnitude);
        }

        @Override
        public void remove(MutableShipStatsAPI stats, String modId) {
            target.remove(stats, modId);
        }

        @Override
        public void applyAfterShipCreation(ShipAPI ship) {
            target.applyAfterShipCreation(ship);
        }

        @Override
        public boolean supportsTemporaryGating() {
            return target.supportsTemporaryGating();
        }

        @Override
        public boolean supports(StatMode mode) {
            return modes.contains(mode) && target.supports(mode);
        }
    }

    record Compensated(StatTarget plus, StatTarget offset, Set<StatMode> modes) implements StatTarget {

        static final String OFFSET_SUFFIX = "_nonBeamOffset";

        @Override
        public void apply(MutableShipStatsAPI stats, String modId, StatMode mode, float magnitude) {
            plus.apply(stats, modId, mode, magnitude);
            offset.apply(stats, modId + OFFSET_SUFFIX, mode, mode.inverse(magnitude));
        }

        @Override
        public void remove(MutableShipStatsAPI stats, String modId) {
            plus.remove(stats, modId);
            offset.remove(stats, modId + OFFSET_SUFFIX);
        }

        @Override
        public boolean supportsTemporaryGating() {
            return plus.supportsTemporaryGating() && offset.supportsTemporaryGating();
        }

        @Override
        public boolean supports(StatMode mode) {
            return modes.contains(mode);
        }
    }

    record PercentagePoints(Function<MutableShipStatsAPI, MutableStat> stat) implements StatTarget {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, StatMode mode, float magnitude) {
            stat.apply(stats).modifyFlat(modId, magnitude / 100f);
        }

        @Override
        public void remove(MutableShipStatsAPI stats, String modId) {
            stat.apply(stats).unmodify(modId);
        }

        @Override
        public boolean supports(StatMode mode) {
            return mode == StatMode.PERCENT;
        }
    }

    record BonusPercentagePoints(Function<MutableShipStatsAPI, StatBonus> bonus) implements StatTarget {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, StatMode mode, float magnitude) {
            bonus.apply(stats).modifyFlat(modId, magnitude / 100f);
        }

        @Override
        public void remove(MutableShipStatsAPI stats, String modId) {
            bonus.apply(stats).unmodify(modId);
        }

        @Override
        public boolean supports(StatMode mode) {
            return mode == StatMode.PERCENT;
        }
    }

    record ShipMass() implements StatTarget {

        static final String KEY = "exiledSector_SHIP_MASS";
        static final String BASE_MASS_KEY = "exiledSector_baseMass";
        static final float MIN_MASS_FRACTION = 0.1f;

        @Override
        public void apply(MutableShipStatsAPI stats, String modId, StatMode mode, float magnitude) {
            mode.apply(stats.getDynamic().getMod(KEY), modId, magnitude);
        }

        @Override
        public void remove(MutableShipStatsAPI stats, String modId) {
            stats.getDynamic().getMod(KEY).unmodify(modId);
        }

        @Override
        public void applyAfterShipCreation(ShipAPI ship) {
            float baseMass;
            if (ship.getCustomData().get(BASE_MASS_KEY) instanceof Float stored) {
                baseMass = stored;
            } else {
                baseMass = ship.getMass();
                ship.setCustomData(BASE_MASS_KEY, baseMass);
            }
            float massFactor = ship.getMutableStats().getDynamic().getMod(KEY).computeEffective(1f);
            ship.setMass(baseMass * Math.max(MIN_MASS_FRACTION, massFactor));
        }

        @Override
        public boolean supports(StatMode mode) {
            return mode != StatMode.FLAT;
        }
    }

    record PerWeaponAmmo(WeaponScope scope, boolean regeneration) implements StatTarget {

        private String key() {
            return "exiledSector_" + scope.name() + (regeneration ? "_AMMO_REGEN" : "_AMMO");
        }

        @Override
        public void apply(MutableShipStatsAPI stats, String modId, StatMode mode, float magnitude) {
            mode.apply(stats.getDynamic().getMod(key()), modId, magnitude);
        }

        @Override
        public void remove(MutableShipStatsAPI stats, String modId) {
            stats.getDynamic().getMod(key()).unmodify(modId);
        }

        @Override
        public void applyAfterShipCreation(ShipAPI ship) {
            MutableShipStatsAPI stats = ship.getMutableStats();
            StatBonus child = stats.getDynamic().getMod(key());
            for (WeaponAPI weapon : ship.getAllWeapons()) {
                if (scope.matches(weapon) && weapon.usesAmmo()) {
                    overrideWeapon(weapon, stats, child);
                }
            }
        }

        private void overrideWeapon(WeaponAPI weapon, MutableShipStatsAPI stats, StatBonus child) {
            if (regeneration) {
                MutableStat energy = stats.getEnergyAmmoRegenMult();
                float base = energy.getBaseValue();
                float pooled = (base + base * (energy.getPercentMod() + child.getPercentMod()) / 100f + energy.getFlatMod())
                        * energy.getMult() * child.getMult();
                float current = energy.getModifiedValue();
                if (current > 0f) {
                    weapon.getAmmoTracker().setAmmoPerSecond(weapon.getSpec().getAmmoPerSecond() * pooled / current);
                }
                return;
            }
            StatBonus energy = stats.getEnergyAmmoBonus();
            float pooledMult = (1f + (energy.getPercentMod() + child.getPercentMod()) / 100f) * energy.getMult() * child.getMult();
            int maxAmmo = (int) (weapon.getSpec().getMaxAmmo() * pooledMult);
            maxAmmo = (int) (maxAmmo + energy.getFlatBonus() + child.getFlatBonus());
            weapon.setMaxAmmo(maxAmmo);
            weapon.resetAmmo();
        }

        @Override
        public boolean supports(StatMode mode) {
            return !regeneration || mode != StatMode.FLAT;
        }
    }

    record CriticalHit(WeaponScope scope, CriticalHits.Stat stat) implements StatTarget {

        @Override
        public void apply(MutableShipStatsAPI stats, String modId, StatMode mode, float magnitude) {
            mode.apply(stat.bonus(stats, scope), modId, magnitude);
        }

        @Override
        public void remove(MutableShipStatsAPI stats, String modId) {
            stat.bonus(stats, scope).unmodify(modId);
        }

        @Override
        public void applyAfterShipCreation(ShipAPI ship) {
            if (stat.dealerSide()) {
                CriticalHits.install(ship);
            }
        }

        @Override
        public boolean supportsTemporaryGating() {
            return true;
        }
    }
}
