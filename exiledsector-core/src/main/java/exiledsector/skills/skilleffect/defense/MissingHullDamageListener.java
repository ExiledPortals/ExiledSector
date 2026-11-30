package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.StatTarget;
import exiledsector.skills.skilleffect.weapon.WeaponScope;
import exiledsector.skills.skilleffect.weapon.WeaponStatFamily;

import java.util.List;

final class MissingHullDamageListener extends ShipCombatListener implements AdvanceableListener {

    static final String DAMAGE_PERCENT_KEY = "exiledSector_missingHullBallisticAndMissileDamagePercent";
    static final float MISSING_HULL_PERCENT_PER_STEP = 4f;
    static final int MAX_STEPS = 20;
    private static final String MOD_ID_PREFIX = "exiledSector_missingHullDamage_";
    private static final List<StatTarget> DAMAGE_TARGETS = List.of(
            WeaponStatFamily.DAMAGE.target(WeaponScope.BALLISTIC), WeaponStatFamily.DAMAGE.target(WeaponScope.MISSILE));

    private int appliedSteps;

    MissingHullDamageListener(ShipAPI ownerShip) {
        super(ownerShip, MOD_ID_PREFIX);
    }

    static int steps(float hullLevel) {
        float missingPercent = Math.max(0f, 1f - hullLevel) * 100f;
        return Math.min(MAX_STEPS, (int) Math.floor(missingPercent / MISSING_HULL_PERCENT_PER_STEP + 1e-4f));
    }

    @Override
    public void advance(float amount) {
        int currentSteps = ownerIsAliveNotHulk() ? steps(ownerShip.getHullLevel()) : 0;
        if (currentSteps == appliedSteps) {
            return;
        }
        appliedSteps = currentSteps;
        MutableShipStatsAPI stats = ownerShip.getMutableStats();
        float percent = magnitude(DAMAGE_PERCENT_KEY) * currentSteps;
        for (StatTarget target : DAMAGE_TARGETS) {
            if (currentSteps == 0) {
                target.remove(stats, modId);
            } else {
                target.apply(stats, modId, StatMode.PERCENT, percent);
            }
        }
    }
}
