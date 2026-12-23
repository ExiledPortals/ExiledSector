package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.AmmoTrackerAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.skills.skilleffect.BackedSkillEffect;
import exiledsector.skills.skilleffect.ListenerEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.WeaponLocalMagnitudes;
import exiledsector.skills.skilleffect.weapon.CriticalHits;
import exiledsector.skills.skilleffect.weapon.HelixBeams;

@FunctionalInterface
public interface UnlockedWeaponCombatLine {

    void install(ShipAPI ship, WeaponAPI weapon, float value);

    static UnlockedWeaponCombatLine reusing(SkillEffect source) {
        ListenerEffect<?> listener = listenerOf(source);
        return (ship, weapon, value) -> {
            WeaponLocalMagnitudes.add(ship, weapon.getId(), listener.magnitudeKey(), value);
            ensure(ship, listener);
        };
    }

    static UnlockedWeaponCombatLine damage(String key) {
        return (ship, weapon, value) -> {
            WeaponLocalMagnitudes.add(ship, weapon.getId(), key, value);
            SkillEffectSupport.ensureListener(ship, UnlockedWeaponDamageListener.class, UnlockedWeaponDamageListener::new);
        };
    }

    static UnlockedWeaponCombatLine critical(String key) {
        return (ship, weapon, value) -> {
            WeaponLocalMagnitudes.add(ship, weapon.getId(), key, value);
            CriticalHits.install(ship);
        };
    }

    static UnlockedWeaponCombatLine rangePercent() {
        return (ship, weapon, value) -> {
            WeaponLocalMagnitudes.add(ship, weapon.getId(), UnlockedWeaponRangeListener.RANGE_PERCENT_KEY, value);
            SkillEffectSupport.ensureListener(ship, UnlockedWeaponRangeListener.class, owner -> new UnlockedWeaponRangeListener());
        };
    }

    static UnlockedWeaponCombatLine ammoCapacity() {
        return (ship, weapon, value) -> {
            int maxAmmo = weapon.getMaxAmmo();
            if (!weapon.usesAmmo() || maxAmmo <= 0 || value <= 0f) {
                return;
            }
            float mult = WeaponIncreaseStage.joinedMult(WeaponIncreaseStage.ammoPercent(ship, weapon), value);
            weapon.setMaxAmmo(Math.max(maxAmmo + 1, Math.round(maxAmmo * mult)));
            weapon.resetAmmo();
        };
    }

    static UnlockedWeaponCombatLine ammoRegeneration() {
        return (ship, weapon, value) -> {
            AmmoTrackerAPI tracker = weapon.getAmmoTracker();
            if (tracker == null || tracker.getAmmoPerSecond() <= 0f) {
                return;
            }
            float mult = WeaponIncreaseStage.joinedMult(WeaponIncreaseStage.ammoRegenerationPercent(ship, weapon), value);
            tracker.setAmmoPerSecond(tracker.getAmmoPerSecond() * mult);
        };
    }

    static UnlockedWeaponCombatLine hitMix(String key) {
        return (ship, weapon, value) -> {
            WeaponLocalMagnitudes.add(ship, weapon.getId(), key, value);
            SkillEffectSupport.ensureListener(ship, UnlockedWeaponHitMixListener.class, UnlockedWeaponHitMixListener::new);
        };
    }

    static UnlockedWeaponCombatLine armorDamage() {
        return damage(UnlockedWeaponDamageListener.ARMOR_KEY);
    }

    static UnlockedWeaponCombatLine hitConversion(DamageType convertedTo) {
        return hitMix(UnlockedWeaponHitMixListener.conversionKey(convertedTo));
    }

    static UnlockedWeaponCombatLine empConversion() {
        return hitMix(UnlockedWeaponHitMixListener.EMP_CONVERSION_KEY);
    }

    static UnlockedWeaponCombatLine addedDamage(DamageType addedType) {
        return hitMix(UnlockedWeaponHitMixListener.addedKey(addedType));
    }

    static UnlockedWeaponCombatLine addedEmp() {
        return hitMix(UnlockedWeaponHitMixListener.ADDED_EMP_KEY);
    }

    static UnlockedWeaponCombatLine partialConversion(DamageType convertedTo) {
        UnlockedWeaponCombatLine conversion = hitMix(UnlockedWeaponHitMixListener.conversionKey(convertedTo));
        return (ship, weapon, value) -> {
            if (value < UnlockedWeaponModifier.FULL_CONVERSION_PERCENT) {
                conversion.install(ship, weapon, value);
            }
        };
    }

    static UnlockedWeaponCombatLine solarExplosions() {
        return (ship, weapon, value) -> {
            WeaponLocalMagnitudes.add(ship, weapon.getId(), SolarLanceListener.EXPLOSIONS_KEY, value);
            SkillEffectSupport.ensureListener(ship, SolarLanceListener.class, SolarLanceListener::new).track(weapon);
        };
    }

    static UnlockedWeaponCombatLine hullHitArc() {
        return (ship, weapon, value) -> {
            WeaponLocalMagnitudes.add(ship, weapon.getId(), UnlockedWeaponArcListener.CHANCE_PERCENT_KEY, value);
            SkillEffectSupport.ensureListener(ship, UnlockedWeaponArcListener.class, UnlockedWeaponArcListener::new);
        };
    }

    static UnlockedWeaponCombatLine helix() {
        return (ship, weapon, value) -> HelixBeams.apply(ship, candidate -> candidate == weapon);
    }

    private static ListenerEffect<?> listenerOf(SkillEffect source) {
        if (source instanceof BackedSkillEffect backed && backed.backing() instanceof ListenerEffect<?> listener && listener.magnitudeKey() != null) {
            return listener;
        }
        throw new IllegalArgumentException(source.name() + " is not backed by a listener with a magnitude key");
    }

    private static <T> void ensure(ShipAPI ship, ListenerEffect<T> listener) {
        SkillEffectSupport.ensureListener(ship, listener.listenerType(), listener.listenerFactory());
    }
}
