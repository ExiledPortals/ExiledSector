package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.skills.skilleffect.BackedSkillEffect;
import exiledsector.skills.skilleffect.ListenerEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.WeaponLocalMagnitudes;
import exiledsector.skills.skilleffect.weapon.HelixBeams;

@FunctionalInterface
public interface UnlockedWeaponCombatLine {

    float SHIELD_REFRACTION_FALLOFF_PERCENT = 20f;

    void install(ShipAPI ship, WeaponAPI weapon, float value);

    default UnlockedWeaponCombatLine alsoSetting(SkillEffect source, float fixedValue) {
        UnlockedWeaponCombatLine extra = reusing(source);
        return (ship, weapon, value) -> {
            install(ship, weapon, value);
            extra.install(ship, weapon, fixedValue);
        };
    }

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

    static UnlockedWeaponCombatLine hitMix(String key) {
        return (ship, weapon, value) -> {
            WeaponLocalMagnitudes.add(ship, weapon.getId(), key, value);
            SkillEffectSupport.ensureListener(ship, UnlockedWeaponHitMixListener.class, UnlockedWeaponHitMixListener::new);
        };
    }

    static UnlockedWeaponCombatLine partialConversion(DamageType convertedTo) {
        UnlockedWeaponCombatLine conversion = hitMix(UnlockedWeaponHitMixListener.conversionKey(convertedTo));
        return (ship, weapon, value) -> {
            if (value < UnlockedWeaponModifier.FULL_CONVERSION_PERCENT) {
                conversion.install(ship, weapon, value);
            }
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
