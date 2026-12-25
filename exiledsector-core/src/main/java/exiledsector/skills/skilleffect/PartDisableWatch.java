package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI.ShipEngineAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.combat.listeners.DamageListener;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import exiledsector.combat.CombatQueries;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;

public final class PartDisableWatch implements DamageTakenModifier, DamageListener {

    public interface Reaction {
        void onEnemyPartDisabled(ShipAPI enemy);
    }

    private final ShipAPI watchedShip;
    private boolean[] weaponWasDisabled = new boolean[0];
    private boolean[] engineWasDisabled = new boolean[0];

    PartDisableWatch(ShipAPI watchedShip) {
        this.watchedShip = watchedShip;
        refreshFindingNewlyDisabled();
    }

    public static void watch(ShipAPI attacker, CombatEntityAPI target) {
        if (target instanceof ShipAPI targetShip && !targetShip.isFighter() && CombatQueries.isAliveNotHulk(targetShip)
                && CombatQueries.isHostile(attacker, targetShip)) {
            SkillEffectSupport.ensureListener(targetShip, PartDisableWatch.class, PartDisableWatch::new);
        }
    }

    public static void reportDisabledBy(ShipAPI disabler, ShipAPI enemy) {
        List<PartDisableWatch> watches = enemy.getListeners(PartDisableWatch.class);
        if (watches != null) {
            for (PartDisableWatch partWatch : watches) {
                partWatch.refreshFindingNewlyDisabled();
            }
        }
        List<Reaction> reactions = disabler.getListeners(Reaction.class);
        if (reactions != null) {
            for (Reaction reaction : reactions) {
                reaction.onEnemyPartDisabled(enemy);
            }
        }
    }

    @Override
    public String modifyDamageTaken(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        refreshFindingNewlyDisabled();
        return null;
    }

    @Override
    public void reportDamageApplied(Object source, CombatEntityAPI target, ApplyDamageResultAPI result) {
        if (result.getDamageToHull() + result.getTotalDamageToArmor() + result.getEmpDamage() <= 0f || !refreshFindingNewlyDisabled()) {
            return;
        }
        ShipAPI attacker = CombatQueries.attackingShip(source, null);
        if (attacker != null && CombatQueries.isHostile(attacker, watchedShip)) {
            reportDisabledBy(attacker, watchedShip);
        }
    }

    private boolean refreshFindingNewlyDisabled() {
        boolean newlyDisabled = false;
        List<WeaponAPI> weapons = watchedShip.getAllWeapons();
        int weaponCount = weapons == null ? 0 : weapons.size();
        if (weaponWasDisabled.length != weaponCount) {
            weaponWasDisabled = new boolean[weaponCount];
        }
        for (int index = 0; index < weaponCount; index++) {
            boolean disabled = weapons.get(index).isDisabled();
            newlyDisabled |= disabled && !weaponWasDisabled[index];
            weaponWasDisabled[index] = disabled;
        }
        List<ShipEngineAPI> engines = engines(watchedShip);
        int engineCount = engines == null ? 0 : engines.size();
        if (engineWasDisabled.length != engineCount) {
            engineWasDisabled = new boolean[engineCount];
        }
        for (int index = 0; index < engineCount; index++) {
            boolean disabled = engines.get(index).isDisabled();
            newlyDisabled |= disabled && !engineWasDisabled[index];
            engineWasDisabled[index] = disabled;
        }
        return newlyDisabled;
    }

    public static boolean hasDisabledPart(ShipAPI ship) {
        List<WeaponAPI> weapons = ship.getAllWeapons();
        if (weapons != null) {
            for (WeaponAPI weapon : weapons) {
                if (weapon.isDisabled()) {
                    return true;
                }
            }
        }
        List<ShipEngineAPI> engines = engines(ship);
        if (engines != null) {
            for (ShipEngineAPI engine : engines) {
                if (engine.isDisabled()) {
                    return true;
                }
            }
        }
        return false;
    }

    private static List<ShipEngineAPI> engines(ShipAPI ship) {
        ShipEngineControllerAPI engineController = ship.getEngineController();
        return engineController == null ? null : engineController.getShipEngines();
    }
}
