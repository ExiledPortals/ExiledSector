package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.compat.FirstFailureLog;
import org.apache.log4j.Logger;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodType;

public final class HullSpecCopies {

    static final String CLONE = "clone";
    private static final FirstFailureLog FAILURES = FirstFailureLog.warnings(Logger.getLogger(HullSpecCopies.class));
    private static final PublicMethodHandles CLONERS = new PublicMethodHandles(CLONE, MethodType.methodType(Object.class));

    private HullSpecCopies() {
    }

    // java:S1181: MethodHandle.invoke declares Throwable, and a changed engine may only cost the hull change, never the ship
    @SuppressWarnings("java:S1181")
    public static ShipHullSpecAPI copyOf(ShipHullSpecAPI hullSpec) {
        MethodHandle cloner = CLONERS.find(hullSpec.getClass());
        if (cloner == null) {
            reportFailure(hullSpec.getClass().getName() + " has no public " + CLONE + "()", null);
            return null;
        }
        try {
            if (cloner.invoke(hullSpec) instanceof ShipHullSpecAPI copy && copy != hullSpec) {
                return copy;
            }
            reportFailure(hullSpec.getClass().getName() + "." + CLONE + "() no longer returns a separate hull spec", null);
        } catch (Throwable e) {
            reportFailure("copying " + hullSpec.getHullId() + " failed", e);
        }
        return null;
    }

    private static void reportFailure(String reason, Throwable cause) {
        FAILURES.report(ExiledSector.LOG_PREFIX + "Ship hulls can't be copied (" + reason + "); weapon slots and ship systems stay as the hull has them", cause);
    }
}
