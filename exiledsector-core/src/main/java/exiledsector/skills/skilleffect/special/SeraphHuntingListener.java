package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.DealtDamage;
import exiledsector.skills.skilleffect.ScaledBonus;
import exiledsector.skills.skilleffect.ShipCombatListener;

import static exiledsector.skills.skilleffect.ScaledBonus.percent;
import static exiledsector.skills.skilleffect.StatTarget.all;
import static exiledsector.skills.skilleffect.StatTarget.stat;

public final class SeraphHuntingListener extends ShipCombatListener {

    static final String HEAL_PERCENT_KEY = "exiledSector_seraphimHealPercent";
    static final String HEAL_CAP_PERCENT_KEY = "exiledSector_seraphimHealCapPercent";
    static final String DAMAGE_BONUS_PERCENT_KEY = "exiledSector_seraphimDamageBonusPercent";
    static final String FULL_BONUS_DAMAGE_KEY = "exiledSector_seraphimFullBonusDamage";
    private static final String MOD_ID_PREFIX = "exiledSector_seraphim_";
    private static final float ZERO_FLUX_ALWAYS_ON_LEVEL = 2f;
    private static final ScaledBonus DAMAGE_BONUS = new ScaledBonus(percent(all(stat(MutableShipStatsAPI::getBallisticWeaponDamageMult),
            stat(MutableShipStatsAPI::getEnergyWeaponDamageMult))));

    private final ScaledBonus.Tracker damageBonus = DAMAGE_BONUS.tracker();
    private float damageDealt;
    private float hullRepaired;
    private boolean zeroFluxUnlocked;

    SeraphHuntingListener(ShipAPI ownerShip) {
        super(ownerShip, MOD_ID_PREFIX);
        DealtDamage.registerCountingDrones(ownerShip, this::onDamageDealt);
    }

    float damageDealt() {
        return damageDealt;
    }

    float hullRepaired() {
        return hullRepaired;
    }

    void onDamageDealt(CombatEntityAPI target, ApplyDamageResultAPI result) {
        ShipAPI targetShip = CombatQueries.hostileShip(ownerShip, target);
        if (targetShip == null || targetShip.isHulk() || !ownerIsAliveNotHulk()) {
            return;
        }
        float dealt = result.getDamageToHull() + result.getTotalDamageToArmor();
        if (dealt <= 0f) {
            return;
        }
        damageDealt += dealt;
        repairHull(dealt);
        updateDamageBonus();
    }

    private void repairHull(float dealt) {
        float repairCap = ownerShip.getMaxHitpoints() * magnitude(HEAL_CAP_PERCENT_KEY) / 100f;
        float missingHull = ownerShip.getMaxHitpoints() - ownerShip.getHitpoints();
        float repair = Math.min(dealt * magnitude(HEAL_PERCENT_KEY) / 100f, Math.min(repairCap - hullRepaired, missingHull));
        if (repair > 0f) {
            ownerShip.setHitpoints(ownerShip.getHitpoints() + repair);
            hullRepaired += repair;
        }
    }

    private void updateDamageBonus() {
        float fullBonusDamage = magnitude(FULL_BONUS_DAMAGE_KEY);
        float progress = fullBonusDamage <= 0f ? 1f : Math.min(1f, damageDealt / fullBonusDamage);
        MutableShipStatsAPI stats = ownerShip.getMutableStats();
        damageBonus.apply(stats, modId, Math.round(magnitude(DAMAGE_BONUS_PERCENT_KEY) * progress));
        if (progress >= 1f && !zeroFluxUnlocked) {
            zeroFluxUnlocked = true;
            stats.getZeroFluxMinimumFluxLevel().modifyFlat(modId, ZERO_FLUX_ALWAYS_ON_LEVEL);
        }
    }
}
