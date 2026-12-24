package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.DerivedWeaponStatsAPI;
import com.fs.starfarer.api.loading.BeamWeaponSpecAPI;
import com.fs.starfarer.api.loading.ProjectileSpecAPI;
import com.fs.starfarer.api.loading.ProjectileWeaponSpecAPI;
import org.mockito.Mockito;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;

import static org.mockito.Mockito.mock;

public final class FakeWeaponSpecs {

    public static final class Derived implements DerivedWeaponStatsAPI {

        public float dps;
        public float sustainedDps;
        public float emp;
        public float burstDamage = -1f;
        public float fluxPerDam;
        public float rof;
        public float damageOver30Sec;
        public float baseValue;
        public float burstFireDuration;
        public float damagePerShot;
        public float empPerShot;

        @Override
        public float getEmpPerShot() {
            return empPerShot;
        }

        @Override
        public float getDamagePerShot() {
            return damagePerShot;
        }

        @Override
        public float getBurstFireDuration() {
            return burstFireDuration;
        }

        @Override
        public float getSustainedDps() {
            return sustainedDps;
        }

        @Override
        public float getEmpPerSecond() {
            return emp;
        }

        @Override
        public float getDamageOver30Sec() {
            return damageOver30Sec;
        }

        @Override
        public float getDps() {
            return dps;
        }

        @Override
        public float getBurstDamage() {
            return burstDamage;
        }

        @Override
        public float getFluxPerDam() {
            return fluxPerDam;
        }

        @Override
        public float getRoF() {
            return rof;
        }

        @Override
        public float getFluxPerSecond() {
            return dps * fluxPerDam;
        }

        @Override
        public float getSustainedFluxPerSecond() {
            return sustainedDps * fluxPerDam;
        }
    }

    private FakeWeaponSpecs() {
    }

    static <T> T fake(Class<T> type, Map<String, Object> values) {
        return mock(type, invocation -> {
            String methodName = invocation.getMethod().getName();
            if (methodName.startsWith("set") && invocation.getArguments().length == 1) {
                values.put(methodName.substring(3), invocation.getArgument(0));
                return null;
            }
            String key = methodName.startsWith("get") ? methodName.substring(3) : methodName.startsWith("is") ? methodName.substring(2) : methodName;
            if (values.containsKey(key)) {
                return values.get(key);
            }
            return Mockito.RETURNS_DEFAULTS.answer(invocation);
        });
    }

    static Map<String, Object> values(Object... keysAndValues) {
        Map<String, Object> values = new HashMap<>();
        for (int index = 0; index < keysAndValues.length; index += 2) {
            values.put((String) keysAndValues[index], keysAndValues[index + 1]);
        }
        values.putIfAbsent("AIHints", EnumSet.noneOf(AIHints.class));
        return values;
    }

    static ProjectileWeaponSpecAPI gun(float damage, float refireDelay, float energyPerShot, Derived derived) {
        DamageAPI shotDamage = fake(DamageAPI.class, values("Damage", damage));
        ProjectileSpecAPI shot = fake(ProjectileSpecAPI.class, values("Damage", shotDamage, "MaxRange", 600f, "MoveSpeed", 800f));
        return fake(ProjectileWeaponSpecAPI.class, values("ProjectileSpec", shot, "DerivedStats", derived, "RefireDelay", refireDelay,
                "BurstDelay", 0f, "BurstSize", 1, "ChargeTime", 0f, "EnergyPerShot", energyPerShot, "EnergyPerSecond", 0f, "MaxRange", 600f,
                "ProjectileSpeed", 800f, "MaxSpread", 10f, "MinSpread", 2f, "SpreadBuildup", 4f, "OrdnancePointCost", 10f, "MaxAmmo", 20,
                "usesAmmo", true, "AmmoPerSecond", 0.5f));
    }

    static BeamWeaponSpecAPI beam(float damagePerSecond, float energyPerSecond, Derived derived) {
        return fake(BeamWeaponSpecAPI.class, values("DerivedStats", derived, "DamagePerSecond", damagePerSecond,
                "EnergyPerSecond", energyPerSecond, "BurstDuration", 0f, "ChargeupTime", 0.5f, "ChargedownTime", 0.5f, "MaxRange", 1000f,
                "BeamSpeed", 1000f, "EMPPerSecond", 0f));
    }

    static Derived derived(float dps, float damagePerShot, float fluxPerDam, float rof) {
        Derived derived = new Derived();
        derived.dps = dps;
        derived.sustainedDps = dps;
        derived.damagePerShot = damagePerShot;
        derived.fluxPerDam = fluxPerDam;
        derived.rof = rof;
        return derived;
    }
}
