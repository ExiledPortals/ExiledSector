package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.HitSideEffectListener;
import exiledsector.skills.skilleffect.onhit.ShotRateChance;
import org.lwjgl.util.vector.Vector2f;

import java.util.function.DoubleSupplier;

final class SystemCooldownListener extends HitSideEffectListener {

    static final String RATE_SCALED_CHANCE_KEY = "exiledSector_unlockedSystemCooldownChancePercent";
    static final String CARRIER_CHANCE_KEY = "exiledSector_unlockedCarrierSystemCooldownChancePercent";
    static final float COOLDOWN_CUT_SECONDS = 1f;

    private final DoubleSupplier roll;

    SystemCooldownListener(ShipAPI ownerShip) {
        this(ownerShip, Math::random);
    }

    SystemCooldownListener(ShipAPI ownerShip, DoubleSupplier roll) {
        super(ownerShip);
        this.roll = roll;
    }

    @Override
    protected void onHit(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        WeaponAPI weapon = CombatQueries.weaponBehind(param);
        if (weapon == null || CombatQueries.hostileShip(ownerShip, target) == null) {
            return;
        }
        float chancePercent = chancePercent(weapon);
        if (chancePercent > 0f && roll.getAsDouble() < chancePercent / 100.0) {
            cutCooldown(systemShip(ownerShip));
        }
    }

    static ShipAPI systemShip(ShipAPI firingShip) {
        ShipAPI parentStation = firingShip.getParentStation();
        return parentStation != null ? parentStation : CombatQueries.owningShip(firingShip);
    }

    private float chancePercent(WeaponAPI weapon) {
        float rateScaledPercent = localMagnitude(RATE_SCALED_CHANCE_KEY, weapon);
        float carrierPercent = localMagnitude(CARRIER_CHANCE_KEY, weapon);
        if (rateScaledPercent <= 0f) {
            return carrierPercent;
        }
        return carrierPercent + ShotRateChance.percent(rateScaledPercent, weapon.isBeam(), weapon.getDerivedStats(), weapon.getType(),
                ownerShip.getMutableStats());
    }

    static void cutCooldown(ShipAPI systemShip) {
        ShipSystemAPI system = systemShip == null ? null : systemShip.getSystem();
        if (system != null && system.getCooldownRemaining() > 0f) {
            system.setCooldownRemaining(Math.max(0f, system.getCooldownRemaining() - COOLDOWN_CUT_SECONDS));
        }
    }
}
