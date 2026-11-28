package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.compat.PrivateField;

import java.util.List;

final class CyberwarfareTakeover {

    static final String CYBERWARFARE_SKILL = "sotf_cyberwarfare";
    static final String SHIP_HACK_SCRIPT_CLASS = "data.scripts.campaign.skills.SotfCyberwarfare$SotfCyberwarfareShipHackScript";
    static final String COOLDOWN_AND_PENETRATION_STAT = "sotf_cyberwarfarecdmult";
    static final String RING_VISUAL_KEY = "sotf_cyberwarfare_shipcdvisual";
    static final String RANGE_VISUAL_KEY = "sotf_cyberwarfare_auravisual";
    private static final String RING_VISUAL_CLASS = "data.scripts.combat.SotfRingTimerVisualScript";
    private static final String RING_PARAMS_CLASS = RING_VISUAL_CLASS + "$AuraParams";
    private static final String RANGE_VISUAL_CLASS = "data.scripts.combat.SotfAuraVisualScript";
    private static final String RANGE_PARAMS_CLASS = RANGE_VISUAL_CLASS + "$AuraParams";
    private static final String UNREACHABLE = "Secrets of the Frontier's cyberwarfare cooldown ring could not be reached; it stays as it was";
    private static final String RANGE_UNREACHABLE = "Secrets of the Frontier's cyberwarfare range circle could not be reached; it stays as it was";
    private static final float READY_RING_ALPHA = 0.8f;

    private static final PrivateField<Object> RING_PARAMS = PrivateField.namedOfType(RING_VISUAL_CLASS, "p", RING_PARAMS_CLASS, UNREACHABLE);
    private static final PrivateField<Object> RING_TOTAL_ARC = PrivateField.named(RING_PARAMS_CLASS, "totalArc", float.class, UNREACHABLE);
    private static final PrivateField<Object> RING_BASE_ALPHA = PrivateField.named(RING_PARAMS_CLASS, "baseAlpha", float.class, UNREACHABLE);
    private static final PrivateField<Object> RING_REVERSED = PrivateField.named(RING_PARAMS_CLASS, "reverseRing", boolean.class, UNREACHABLE);
    private static final PrivateField<Object> RANGE_PARAMS = PrivateField.namedOfType(RANGE_VISUAL_CLASS, "p", RANGE_PARAMS_CLASS, RANGE_UNREACHABLE);
    private static final PrivateField<Object> RANGE_RADIUS = PrivateField.named(RANGE_PARAMS_CLASS, "radius", float.class, RANGE_UNREACHABLE);

    private static Class<?> shipHackScriptClass;
    private static boolean shipHackScriptClassResolved;

    private CyberwarfareTakeover() {
    }

    static boolean hasShipHackScript(ShipAPI ship) {
        Class<?> scriptClass = shipHackScriptClass();
        if (scriptClass == null) {
            return false;
        }
        List<?> scripts = ship.getListeners(scriptClass);
        return scripts != null && !scripts.isEmpty();
    }

    static void removeShipHackScript(ShipAPI ship) {
        Class<?> scriptClass = shipHackScriptClass();
        if (scriptClass != null) {
            ship.removeListenerOfClass(scriptClass);
        }
    }

    static boolean captainHasCyberwarfare(ShipAPI ship) {
        PersonAPI captain = ship.getCaptain();
        return captain != null && captain.getStats().getSkillLevel(CYBERWARFARE_SKILL) > 0f;
    }

    static boolean ringVisualCreated(ShipAPI ship) {
        return ship.getCustomData().containsKey(RING_VISUAL_KEY);
    }

    static float cooldownMult(ShipAPI ship) {
        return ship.getMutableStats().getDynamic().getValue(COOLDOWN_AND_PENETRATION_STAT, 1f);
    }

    static void updateRangeCircle(ShipAPI ship, float hackRange) {
        Object rangeParams = RANGE_PARAMS.read(ship.getCustomData().get(RANGE_VISUAL_KEY));
        if (rangeParams != null) {
            RANGE_RADIUS.write(rangeParams, hackRange);
        }
    }

    static void updateRing(ShipAPI ship, float chargedShare, boolean ready, boolean playerShip) {
        Object ringParams = RING_PARAMS.read(ship.getCustomData().get(RING_VISUAL_KEY));
        if (ringParams == null) {
            return;
        }
        RING_TOTAL_ARC.write(ringParams, chargedShare);
        RING_REVERSED.write(ringParams, !playerShip);
        if (ready) {
            RING_BASE_ALPHA.write(ringParams, READY_RING_ALPHA);
        }
    }

    private static synchronized Class<?> shipHackScriptClass() {
        if (!shipHackScriptClassResolved) {
            shipHackScriptClassResolved = true;
            shipHackScriptClass = resolve(SHIP_HACK_SCRIPT_CLASS);
        }
        return shipHackScriptClass;
    }

    private static Class<?> resolve(String className) {
        if (Global.getSettings() == null) {
            return null;
        }
        try {
            return Class.forName(className, false, Global.getSettings().getScriptClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }
}
