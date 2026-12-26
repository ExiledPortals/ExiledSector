package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.ArmorGridAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import exiledsector.combat.LiveCombat;
import exiledsector.combat.CombatQueries;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.aura.AuraCoverage;
import exiledsector.skills.skilleffect.weapon.MissileReloader;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

final class UnlockedWeaponDamageListener extends ShipCombatListener implements DamageDealtModifier, AdvanceableListener {

    static final String DAMAGE_KEY = "exiledSector_unlockedWeaponDamagePercent";
    static final String SHIELD_KEY = "exiledSector_unlockedWeaponShieldDamagePercent";
    static final String ARMOR_KEY = "exiledSector_unlockedWeaponArmorDamagePercent";
    static final String HULL_KEY = "exiledSector_unlockedWeaponHullDamagePercent";
    static final String MISSILE_AND_FIGHTER_KEY = "exiledSector_unlockedWeaponMissileAndFighterDamagePercent";
    static final String FLUX_LEVEL_KEY = "exiledSector_unlockedWeaponFluxLevelDamagePercent";
    static final String SPEED_KEY = "exiledSector_unlockedWeaponSpeedDamagePercent";
    static final String EARLY_BATTLE_KEY = "exiledSector_unlockedWeaponEarlyBattleDamagePercent";
    static final String PHASE_EXIT_KEY = "exiledSector_unlockedWeaponPhaseExitDamagePercent";
    static final String AURA_COUNT_KEY = "exiledSector_unlockedWeaponAuraCountDamagePercent";
    static final String RELOAD_PER_MINUTE_KEY = "exiledSector_unlockedWeaponReloadPercentPerMinute";
    static final float EARLY_BATTLE_SECONDS = 120f;
    static final float PHASE_EXIT_TAPER_SECONDS = 3f;
    static final String MOD_ID_PREFIX = "exiledSector_unlockedWeaponDamage_";
    static final String RELOAD_MOD_ID_PREFIX = "exiledSector_unlockedWeaponReload_";
    private static final float NOT_YET = -1f;

    private record Reloading(Predicate<WeaponAPI> reloaded, String modId, float percentPerMinute) {
    }

    private boolean wasPhased;
    private float phaseExitAt = NOT_YET;
    private List<Reloading> reloading;

    UnlockedWeaponDamageListener(ShipAPI ownerShip) {
        super(ownerShip, MOD_ID_PREFIX);
    }

    @Override
    public void advance(float amount) {
        boolean phased = ownerShip.isPhased();
        if (wasPhased && !phased) {
            phaseExitAt = LiveCombat.elapsedSeconds();
        }
        wasPhased = phased;
        if (reloading == null) {
            reloading = reloadingWeapons();
        }
        for (int index = 0; index < reloading.size(); index++) {
            Reloading entry = reloading.get(index);
            MissileReloader.advance(ownerShip, entry.modId(), entry.reloaded(), entry.percentPerMinute(), amount);
        }
    }

    private List<Reloading> reloadingWeapons() {
        List<Reloading> found = new ArrayList<>();
        for (WeaponAPI weapon : ownerShip.getAllWeapons()) {
            float percent = localMagnitude(RELOAD_PER_MINUTE_KEY, weapon);
            if (percent > 0f && weapon.usesAmmo()) {
                found.add(new Reloading(candidate -> candidate == weapon, RELOAD_MOD_ID_PREFIX + found.size() + "_" + ownerShip.getId(), percent));
            }
        }
        return found;
    }

    @Override
    public String modifyDamageDealt(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        WeaponAPI weapon = CombatQueries.weaponBehind(param);
        if (weapon == null || weapon.getShip() != ownerShip || target == null) {
            return null;
        }
        float percent = damagePercent(weapon, target, point, shieldHit);
        if (percent == 0f) {
            return null;
        }
        damage.getModifier().modifyMult(modId, WeaponIncreaseStage.joinedMult(WeaponIncreaseStage.damagePercent(ownerShip, weapon), percent));
        return modId;
    }

    float damagePercent(WeaponAPI weapon, CombatEntityAPI target, Vector2f point, boolean shieldHit) {
        float percent = localMagnitude(DAMAGE_KEY, weapon);
        if (shieldHit) {
            percent += localMagnitude(SHIELD_KEY, weapon);
        } else if (target instanceof ShipAPI hitShip && !hitShip.isFighter()) {
            percent += localMagnitude(hitsArmor(hitShip, point) ? ARMOR_KEY : HULL_KEY, weapon);
        }
        if (target instanceof MissileAPI || target instanceof ShipAPI hitShip && hitShip.isFighter()) {
            percent += localMagnitude(MISSILE_AND_FIGHTER_KEY, weapon);
        }
        percent += localMagnitude(FLUX_LEVEL_KEY, weapon) * ownerShip.getFluxLevel();
        percent += localMagnitude(SPEED_KEY, weapon) * ownerShip.getVelocity().length();
        if (ownerShip.getFullTimeDeployed() < EARLY_BATTLE_SECONDS) {
            percent += localMagnitude(EARLY_BATTLE_KEY, weapon);
        }
        percent += localMagnitude(PHASE_EXIT_KEY, weapon) * phaseExitShare();
        float percentPerAura = localMagnitude(AURA_COUNT_KEY, weapon);
        if (percentPerAura > 0f) {
            percent += percentPerAura * AuraCoverage.friendlyAuraCount(CombatQueries.owningShip(ownerShip));
        }
        return percent;
    }

    private float phaseExitShare() {
        if (phaseExitAt == NOT_YET || ownerShip.isPhased()) {
            return 0f;
        }
        float sinceExit = LiveCombat.elapsedSeconds() - phaseExitAt;
        return sinceExit < 0f ? 0f : Math.max(0f, 1f - sinceExit / PHASE_EXIT_TAPER_SECONDS);
    }

    static boolean hitsArmor(ShipAPI hitShip, Vector2f point) {
        ArmorGridAPI grid = hitShip.getArmorGrid();
        int[] cell = grid == null || point == null ? null : grid.getCellAtLocation(point);
        return cell != null && grid.getArmorValue(cell[0], cell[1]) > 0f;
    }
}
