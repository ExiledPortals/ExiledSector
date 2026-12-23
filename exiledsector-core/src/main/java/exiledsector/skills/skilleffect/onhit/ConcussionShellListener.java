package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.HitSideEffectListener;
import exiledsector.skills.skilleffect.NearestShipPart;
import exiledsector.skills.skilleffect.weapon.WeaponScope;
import org.lwjgl.util.vector.Vector2f;

import java.util.function.DoubleSupplier;

final class ConcussionShellListener extends HitSideEffectListener {

    static final String CHANCE_PERCENT_KEY = "exiledSector_concussionShellChancePercent";
    static final String MEDIUM_CHANCE_PERCENT_KEY = "exiledSector_concussionShellMediumChancePercent";

    private final DoubleSupplier roll;

    ConcussionShellListener(ShipAPI ownerShip) {
        this(ownerShip, Math::random);
    }

    ConcussionShellListener(ShipAPI ownerShip, DoubleSupplier roll) {
        super(ownerShip);
        this.roll = roll;
    }

    @Override
    protected void onHit(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        ShipAPI hitShip = CombatQueries.hostileLiveShip(ownerShip, target);
        if (!shieldHit && param instanceof DamagingProjectileAPI projectile && hitShip != null && !hitShip.isFighter()) {
            float chancePercent = chancePercentFor(projectile.getWeapon());
            if (chancePercent > 0f && roll.getAsDouble() < chancePercent / 100.0) {
                NearestShipPart nearestPart = NearestShipPart.of(hitShip, point);
                if (nearestPart != null) {
                    nearestPart.disable();
                }
            }
        }
    }

    private float chancePercentFor(WeaponAPI weapon) {
        if (weapon == null || weapon.isBeam() || !WeaponScope.BALLISTIC.matches(weapon)) {
            return 0f;
        }
        float chancePercentPerSecond = localMagnitude(CHANCE_PERCENT_KEY, weapon) + switch (weapon.getSize()) {
            case LARGE -> magnitude(CHANCE_PERCENT_KEY);
            case MEDIUM -> magnitude(MEDIUM_CHANCE_PERCENT_KEY);
            default -> 0f;
        };
        return chancePercentPerSecond * secondsBetweenShots(weapon);
    }

    private float secondsBetweenShots(WeaponAPI weapon) {
        WeaponAPI.DerivedWeaponStatsAPI derivedStats = weapon.getDerivedStats();
        if (derivedStats == null) {
            return 0f;
        }
        float shotsPerSecond = derivedStats.getRoF() * ownerShip.getMutableStats().getBallisticRoFMult().getModifiedValue();
        return shotsPerSecond > 0f ? 1f / shotsPerSecond : 0f;
    }
}
