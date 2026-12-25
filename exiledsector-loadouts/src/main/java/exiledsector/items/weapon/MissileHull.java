package exiledsector.items.weapon;

import exiledsector.ExiledSector;
import exiledsector.items.unlocked.spec.SpecFields;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.loading.MissileSpecAPI;
import exiledsector.compat.FirstFailureLog;
import exiledsector.skills.skilleffect.HullSpecCopies;
import exiledsector.ui.refit.UiReflection;
import exiledsector.ui.refit.UiReflection.DeclaredField;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.List;

record MissileHull(ShipHullSpecAPI spec) {

    private static final FirstFailureLog FAILURES = FirstFailureLog.warnings(Logger.getLogger(MissileHull.class));
    private static final String FAILURE_KEY = "missileHull";

    // java:S1181: copying the missile's hull reflects into the game's spec classes; a failure only costs this weapon its missile modifiers
    @SuppressWarnings("java:S1181")
    static MissileHull privateCopyFor(MissileSpecAPI missile) {
        ShipHullSpecAPI sharedHull = missile.getHullSpec();
        if (sharedHull == null) {
            return null;
        }
        try {
            ShipHullSpecAPI copiedHull = copyWithBorrowedParts(sharedHull);
            if (copiedHull == null) {
                return null;
            }
            ShipHullSpecAPI.EngineSpecAPI sharedEngine = sharedHull.getEngineSpec();
            if (sharedEngine != null && UiReflection.call(sharedEngine, "clone") instanceof ShipHullSpecAPI.EngineSpecAPI copiedEngine) {
                SpecFields.replaceIdentical(copiedHull, sharedEngine, copiedEngine);
            }
            if (copiedHull.getEngineSpec() == sharedEngine || SpecFields.replaceIdentical(missile, sharedHull, copiedHull) == 0) {
                throw new IllegalStateException("the missile's hull or engine stayed shared");
            }
            return new MissileHull(copiedHull);
        } catch (Throwable e) {
            FAILURES.report(FAILURE_KEY, ExiledSector.LOG_PREFIX + "Missile modifiers on DRM-unlocked weapons are off: the missile hull could not be copied", e);
            return null;
        }
    }

    private static ShipHullSpecAPI copyWithBorrowedParts(ShipHullSpecAPI sharedHull) throws Throwable {
        List<DeclaredField> borrowedFields = borrowMissingParts(sharedHull, shipHullOfTheSameClass(sharedHull));
        try {
            ShipHullSpecAPI copiedHull = HullSpecCopies.copyOf(sharedHull);
            if (copiedHull != null) {
                clear(copiedHull, borrowedFields);
            }
            return copiedHull;
        } finally {
            clear(sharedHull, borrowedFields);
        }
    }

    private static List<DeclaredField> borrowMissingParts(ShipHullSpecAPI missileHull, ShipHullSpecAPI shipHull) throws Throwable {
        List<DeclaredField> borrowedFields = new ArrayList<>();
        if (shipHull == null) {
            return borrowedFields;
        }
        for (DeclaredField field : UiReflection.instanceFields(missileHull.getClass())) {
            Object shipPart = field.type().isPrimitive() ? null : SpecFields.read(shipHull, field);
            if (shipPart != null && SpecFields.read(missileHull, field) == null) {
                SpecFields.write(missileHull, field, shipPart);
                borrowedFields.add(field);
            }
        }
        return borrowedFields;
    }

    private static void clear(ShipHullSpecAPI hull, List<DeclaredField> fields) throws Throwable {
        for (DeclaredField field : fields) {
            SpecFields.write(hull, field, null);
        }
    }

    private static ShipHullSpecAPI shipHullOfTheSameClass(ShipHullSpecAPI missileHull) {
        for (ShipHullSpecAPI candidate : Global.getSettings().getAllShipHullSpecs()) {
            if (candidate.getClass() == missileHull.getClass() && candidate.getShieldSpec() != null) {
                return candidate;
            }
        }
        return null;
    }

    // java:S1181: the hull spec has no hit point setter, so the field is found by its value and checked through the getter
    @SuppressWarnings("java:S1181")
    void setHitpoints(float hitpoints) {
        try {
            float current = spec.getHitpoints();
            for (DeclaredField field : UiReflection.instanceFields(spec.getClass())) {
                if (field.type() != float.class || !Float.valueOf(current).equals(SpecFields.read(spec, field))) {
                    continue;
                }
                SpecFields.write(spec, field, hitpoints);
                if (spec.getHitpoints() == hitpoints) {
                    return;
                }
                SpecFields.write(spec, field, current);
            }
            FAILURES.report(FAILURE_KEY + "Hitpoints", ExiledSector.LOG_PREFIX + "No field of missile hull " + spec.getHullId() + " holds its hit points", null);
        } catch (Throwable e) {
            FAILURES.report(FAILURE_KEY + "Hitpoints", ExiledSector.LOG_PREFIX + "Missile hit points could not be changed", e);
        }
    }
}
