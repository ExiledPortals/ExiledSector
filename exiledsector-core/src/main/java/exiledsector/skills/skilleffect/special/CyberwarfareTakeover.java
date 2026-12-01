package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.compat.PrivateField;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

final class CyberwarfareTakeover {

    static final String CYBERWARFARE_SKILL = "sotf_cyberwarfare";
    static final String JUBILANT_TECH_SIREN_SKILL = "sotf_jubilantsiren";
    static final String COOLDOWN_STAT = "sotf_cyberwarfarecdmult";
    static final String PENETRATION_STAT = "sotf_cyberwarfarepenmult";
    static final String COOLDOWN_REFRESH_KEY = "sotf_cyberwarfare_refresh";
    static final String RANGE_VISUAL_KEY = "sotf_cyberwarfare_auravisual";
    static final List<CyberwarfareAttack> SOTF_ATTACKS = List.of(CyberwarfareAttack.SHIP_INTRUSION, CyberwarfareAttack.FIGHTER_OVERRIDE);
    static final float RANGE_BASE_ALPHA = 0.25f;
    static final float RANGE_PLAYER_ALPHA = 0.5f;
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
    private static final PrivateField<Object> RANGE_ALPHA = PrivateField.named(RANGE_PARAMS_CLASS, "baseAlpha", float.class, RANGE_UNREACHABLE);
    private static final PrivateField<Object> RANGE_PLAYER_ALPHA_FIELD = PrivateField.named(RANGE_PARAMS_CLASS, "playerAlpha", float.class,
            RANGE_UNREACHABLE);

    private static final Map<CyberwarfareAttack, Class<?>> SCRIPT_CLASSES = new EnumMap<>(CyberwarfareAttack.class);
    private static final Set<CyberwarfareAttack> RESOLVED_SCRIPT_CLASSES = EnumSet.noneOf(CyberwarfareAttack.class);

    private final ShipAPI ship;
    private final Set<CyberwarfareAttack> sightedScripts = EnumSet.noneOf(CyberwarfareAttack.class);

    CyberwarfareTakeover(ShipAPI ship) {
        this.ship = ship;
    }

    List<CyberwarfareAttack> takeOver(Predicate<CyberwarfareAttack> wanted) {
        if (captainHasSkill(ship, JUBILANT_TECH_SIREN_SKILL)) {
            return List.of();
        }
        List<CyberwarfareAttack> takenOver = new ArrayList<>(SOTF_ATTACKS.size());
        for (CyberwarfareAttack attack : SOTF_ATTACKS) {
            if (!hasScript(attack)) {
                sightedScripts.remove(attack);
                continue;
            }
            if (!wanted.test(attack)) {
                continue;
            }
            if (sightedScripts.add(attack) && !ship.getCustomData().containsKey(attack.ringVisualKey())) {
                continue;
            }
            removeScript(attack);
            sightedScripts.remove(attack);
            takenOver.add(attack);
        }
        return takenOver;
    }

    boolean handsBack(CyberwarfareAttack attack) {
        if (!SOTF_ATTACKS.contains(attack)) {
            return false;
        }
        if (captainHasSkill(ship, JUBILANT_TECH_SIREN_SKILL) || !captainHasSkill(ship, CYBERWARFARE_SKILL)) {
            return true;
        }
        removeScript(attack);
        return false;
    }

    private boolean hasScript(CyberwarfareAttack attack) {
        Class<?> scriptClass = scriptClass(attack);
        if (scriptClass == null) {
            return false;
        }
        List<?> scripts = ship.getListeners(scriptClass);
        return scripts != null && !scripts.isEmpty();
    }

    private void removeScript(CyberwarfareAttack attack) {
        Class<?> scriptClass = scriptClass(attack);
        if (scriptClass != null) {
            ship.removeListenerOfClass(scriptClass);
        }
    }

    static boolean captainHasSkill(ShipAPI ship, String skillId) {
        PersonAPI captain = ship.getCaptain();
        return captain != null && captain.getStats().getSkillLevel(skillId) > 0f;
    }

    static float cooldownMult(ShipAPI ship) {
        return ship.getMutableStats().getDynamic().getValue(COOLDOWN_STAT, 1f);
    }

    static float penetrationMult(ShipAPI ship) {
        return ship.getMutableStats().getDynamic().getValue(PENETRATION_STAT, 1f);
    }

    static boolean consumeCooldownRefresh(ShipAPI ship) {
        return ship.getCustomData().remove(COOLDOWN_REFRESH_KEY) != null;
    }

    static void updateRangeCircle(ShipAPI ship, float hackRange) {
        Object rangeParams = RANGE_PARAMS.read(ship.getCustomData().get(RANGE_VISUAL_KEY));
        if (rangeParams != null) {
            RANGE_RADIUS.write(rangeParams, hackRange);
            RANGE_ALPHA.write(rangeParams, RANGE_BASE_ALPHA);
            RANGE_PLAYER_ALPHA_FIELD.write(rangeParams, RANGE_PLAYER_ALPHA);
        }
    }

    static void updateRing(ShipAPI ship, CyberwarfareAttack attack, float chargedShare, boolean ready, boolean playerShip) {
        Object ringParams = RING_PARAMS.read(ship.getCustomData().get(attack.ringVisualKey()));
        if (ringParams == null) {
            return;
        }
        RING_TOTAL_ARC.write(ringParams, chargedShare);
        RING_REVERSED.write(ringParams, !playerShip);
        if (ready) {
            RING_BASE_ALPHA.write(ringParams, READY_RING_ALPHA);
        }
    }

    private static synchronized Class<?> scriptClass(CyberwarfareAttack attack) {
        if (RESOLVED_SCRIPT_CLASSES.add(attack)) {
            SCRIPT_CLASSES.put(attack, resolve(attack.sotfScriptClass()));
        }
        return SCRIPT_CLASSES.get(attack);
    }

    private static Class<?> resolve(String className) {
        if (className == null || Global.getSettings() == null) {
            return null;
        }
        try {
            return Class.forName(className, false, Global.getSettings().getScriptClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }
}
