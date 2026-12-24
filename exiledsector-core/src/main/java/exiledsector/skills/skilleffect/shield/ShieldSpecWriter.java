package exiledsector.skills.skilleffect.shield;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShieldSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.compat.FirstFailureLog;
import exiledsector.skills.skilleffect.PublicMethodHandles;
import org.apache.log4j.Logger;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodType;

final class ShieldSpecWriter {

    private static final FirstFailureLog FAILURES = FirstFailureLog.warnings(Logger.getLogger(ShieldSpecWriter.class));
    private static final PublicMethodHandles TYPE_SETTERS = new PublicMethodHandles("setType", MethodType.methodType(void.class, ShieldType.class));
    private static final PublicMethodHandles ARC_SETTERS = floatSetters("setArc");
    private static final PublicMethodHandles UPKEEP_SETTERS = floatSetters("setUpkeepCost");
    private static final PublicMethodHandles EFFICIENCY_SETTERS = floatSetters("setFluxPerDamageAbsorbed");

    private ShieldSpecWriter() {
    }

    record Shield(ShieldType type, float arc, float upkeep, float efficiency) {

        static Shield of(ShieldSpecAPI spec) {
            return new Shield(spec.getType(), spec.getArc(), spec.getUpkeepCost(), spec.getFluxPerDamageAbsorbed());
        }
    }

    // java:S1181: MethodHandle.invoke declares Throwable, and a changed engine may only cost the shield change, never the ship
    @SuppressWarnings("java:S1181")
    static boolean write(ShieldSpecAPI spec, Shield shield) {
        Class<?> owner = spec.getClass();
        MethodHandle typeSetter = TYPE_SETTERS.find(owner);
        MethodHandle arcSetter = ARC_SETTERS.find(owner);
        MethodHandle upkeepSetter = UPKEEP_SETTERS.find(owner);
        MethodHandle efficiencySetter = EFFICIENCY_SETTERS.find(owner);
        if (typeSetter == null || arcSetter == null || upkeepSetter == null || efficiencySetter == null) {
            reportFailure(owner.getName() + " no longer has public shield setters", null);
            return false;
        }
        try {
            typeSetter.invoke(spec, shield.type());
            arcSetter.invoke(spec, shield.arc());
            upkeepSetter.invoke(spec, shield.upkeep());
            efficiencySetter.invoke(spec, shield.efficiency());
            return true;
        } catch (Throwable e) {
            reportFailure("writing " + owner.getName() + " failed", e);
            return false;
        }
    }

    private static PublicMethodHandles floatSetters(String methodName) {
        return new PublicMethodHandles(methodName, MethodType.methodType(void.class, float.class));
    }

    private static void reportFailure(String reason, Throwable cause) {
        FAILURES.report(ExiledSector.LOG_PREFIX + "Ship shields can't be rewritten (" + reason + "); phase ships keep their phase cloak", cause);
    }
}
