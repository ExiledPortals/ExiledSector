package exiledsector.items.weapon;

import exiledsector.items.unlocked.SpecFields;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.WeaponAPI.DerivedWeaponStatsAPI;
import com.fs.starfarer.api.loading.Description;
import com.fs.starfarer.api.loading.ProjectileWeaponSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ui.refit.UiReflection;
import exiledsector.ui.refit.UiReflection.DeclaredField;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.LinkedHashSet;

final class WeaponSpecCopier {

    private WeaponSpecCopier() {
    }

    static WeaponSpecAPI copy(WeaponSpecAPI baseSpec, String copyId) throws Throwable {
        if (!(UiReflection.call(baseSpec, "clone") instanceof WeaponSpecAPI copiedSpec)) {
            throw new IllegalStateException("cloning weapon " + baseSpec.getWeaponId() + " did not return a weapon spec");
        }
        writeId(copiedSpec, baseSpec.getWeaponId(), copyId);
        copyDescription(baseSpec.getWeaponId(), copyId);
        SpecFields.replaceIdentical(copiedSpec, baseSpec.getTags(), new LinkedHashSet<>(baseSpec.getTags()));
        DerivedWeaponStatsAPI derivedStats = baseSpec.getDerivedStats();
        if (derivedStats != null) {
            SpecFields.replaceIdentical(copiedSpec, derivedStats, copyOfDerivedStats(derivedStats, baseSpec, copiedSpec));
        }
        if (baseSpec instanceof ProjectileWeaponSpecAPI projectileWeapon && projectileWeapon.getProjectileSpec() != null) {
            Object projectileSpec = projectileWeapon.getProjectileSpec();
            Object copiedProjectileSpec = UiReflection.call(projectileSpec, "clone");
            if (copiedProjectileSpec == null) {
                throw new IllegalStateException("the projectile of weapon " + baseSpec.getWeaponId() + " cannot be cloned");
            }
            SpecFields.replaceIdentical(copiedSpec, projectileSpec, copiedProjectileSpec);
        }
        return copiedSpec;
    }

    static String descriptionKey(String weaponId) {
        return weaponId + "_" + Description.Type.WEAPON.name();
    }

    static void describe(String weaponId, String descriptionText) {
        SettingsAPI settings = Global.getSettings();
        if (settings.getSpec(Description.class, descriptionKey(weaponId), true) instanceof Description ownDescription) {
            ownDescription.setText1(descriptionText);
            return;
        }
        Description ownDescription = new Description(weaponId, Description.Type.WEAPON);
        ownDescription.setText1(descriptionText);
        settings.putSpec(Description.class, descriptionKey(weaponId), ownDescription);
    }

    private static void copyDescription(String baseId, String copyId) {
        SettingsAPI settings = Global.getSettings();
        if (settings.getSpec(Description.class, descriptionKey(copyId), true) != null
                || !(settings.getSpec(Description.class, descriptionKey(baseId), true) instanceof Description baseDescription)) {
            return;
        }
        Description copiedDescription = new Description(copyId, Description.Type.WEAPON);
        copiedDescription.setText1(baseDescription.getText1());
        copiedDescription.setText2(baseDescription.getText2());
        copiedDescription.setText3(baseDescription.getText3());
        copiedDescription.setText4(baseDescription.getText4());
        copiedDescription.setText5(baseDescription.getText5());
        copiedDescription.setSourceMod(baseDescription.getSourceMod());
        settings.putSpec(Description.class, descriptionKey(copyId), copiedDescription);
    }

    private static void writeId(WeaponSpecAPI copiedSpec, String baseId, String copyId) throws Throwable {
        for (DeclaredField field : UiReflection.instanceFields(copiedSpec.getClass())) {
            if (field.type() != String.class || SpecFields.read(copiedSpec, field) != baseId) {
                continue;
            }
            SpecFields.write(copiedSpec, field, copyId);
            if (copyId.equals(copiedSpec.getWeaponId())) {
                return;
            }
            SpecFields.write(copiedSpec, field, baseId);
        }
        throw new IllegalStateException("no field of weapon " + baseId + " holds its id");
    }

    private static Object copyOfDerivedStats(DerivedWeaponStatsAPI derivedStats, WeaponSpecAPI baseSpec, WeaponSpecAPI copiedSpec) throws Throwable {
        Class<?> statsClass = derivedStats.getClass();
        Object copiedStats = MethodHandles.privateLookupIn(statsClass, MethodHandles.lookup())
                .findConstructor(statsClass, MethodType.methodType(void.class)).invoke();
        for (DeclaredField field : UiReflection.instanceFields(statsClass)) {
            Object value = SpecFields.read(derivedStats, field);
            SpecFields.write(copiedStats, field, value == baseSpec ? copiedSpec : value);
        }
        return copiedStats;
    }
}
