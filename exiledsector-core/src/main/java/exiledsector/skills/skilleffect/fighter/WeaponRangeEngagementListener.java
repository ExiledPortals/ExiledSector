package exiledsector.skills.skilleffect.fighter;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.StatMods;
import exiledsector.skills.skilleffect.TickTimer;

public final class WeaponRangeEngagementListener extends ShipCombatListener implements AdvanceableListener {

    static final String SHARE_PERCENT_KEY = "exiledSector_weaponRangeEngagementSharePercent";
    static final float UPDATE_INTERVAL_SECONDS = 0.5f;

    private final TickTimer updateTimer = TickTimer.dueOnFirstAdvance(UPDATE_INTERVAL_SECONDS);

    WeaponRangeEngagementListener(ShipAPI ownerShip) {
        super(ownerShip, "exiledSector_weaponRangeEngagement_");
    }

    @Override
    public void advance(float amount) {
        if (updateTimer.advance(amount)) {
            MutableShipStatsAPI stats = ownerShip.getMutableStats();
            StatMods.setPercent(stats.getFighterWingRange(), modId, engagementRangePercent(stats, magnitude(SHARE_PERCENT_KEY)));
        }
    }

    public static float engagementRangePercent(MutableShipStatsAPI stats, float sharePercent) {
        float nonBeamEnergyPercent = stats.getEnergyWeaponRangeBonus().getPercentMod();
        float beamPercent = nonBeamEnergyPercent + stats.getBeamWeaponRangeBonus().getPercentMod();
        float weaponRangePercent = Math.max(stats.getBallisticWeaponRangeBonus().getPercentMod(), Math.max(nonBeamEnergyPercent, beamPercent));
        return weaponRangePercent * sharePercent / 100f;
    }
}
