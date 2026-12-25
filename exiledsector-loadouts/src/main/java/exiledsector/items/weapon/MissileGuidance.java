package exiledsector.items.weapon;

import com.fs.starfarer.api.loading.MissileSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.compat.FirstFailureLog;
import exiledsector.items.unlocked.spec.SpecFields;
import exiledsector.ui.refit.UiReflection;
import exiledsector.ui.refit.UiReflection.DeclaredField;
import org.apache.log4j.Logger;

final class MissileGuidance {

    static final String UNGUIDED_TYPE = "ROCKET";
    static final String GUIDED_TYPE = "MISSILE";
    private static final FirstFailureLog FAILURES = FirstFailureLog.warnings(Logger.getLogger(MissileGuidance.class));
    private static final String FAILURE_KEY = "missileGuidance";

    private MissileGuidance() {
    }

    // java:S1181: the missile type has no setter, so the field is found by its value; a failure only leaves this weapon's missiles unguided
    @SuppressWarnings("java:S1181")
    static boolean guide(MissileSpecAPI missile) {
        try {
            for (DeclaredField field : UiReflection.instanceFields(missile.getClass())) {
                if (SpecFields.read(missile, field) instanceof Enum<?> missileType && missileType.name().equals(UNGUIDED_TYPE)) {
                    SpecFields.write(missile, field, guidedConstantOf(missileType));
                    return true;
                }
            }
            FAILURES.report(FAILURE_KEY, ExiledSector.LOG_PREFIX + "No field of a missile spec holds its " + UNGUIDED_TYPE + " type", null);
        } catch (Throwable e) {
            FAILURES.report(FAILURE_KEY, ExiledSector.LOG_PREFIX + "A DRM-unlocked weapon's missiles could not be made guided", e);
        }
        return false;
    }

    private static Object guidedConstantOf(Enum<?> unguidedType) {
        for (Object constant : unguidedType.getDeclaringClass().getEnumConstants()) {
            if (((Enum<?>) constant).name().equals(GUIDED_TYPE)) {
                return constant;
            }
        }
        throw new IllegalStateException("the missile type enum has no " + GUIDED_TYPE + " constant");
    }
}
