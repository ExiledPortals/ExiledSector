package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import exiledsector.LiveCombat;
import exiledsector.skills.skilleffect.Chance;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.ShipCombatListener;
import org.lwjgl.util.vector.Vector2f;

import java.util.Random;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

final class CriticalHitListener extends ShipCombatListener implements DamageDealtModifier {

    private final Random random;
    private final BeamCrits beamCrits;
    private final Supplier<CriticalHitStrength> hitStrengthSource;
    private CriticalHitStrength hitStrength;

    CriticalHitListener(ShipAPI ownerShip) {
        this(ownerShip, new Random(), LiveCombat::elapsedSeconds, CriticalHitStrength::inCombat);
    }

    CriticalHitListener(ShipAPI ownerShip, Random random, DoubleSupplier clock, Supplier<CriticalHitStrength> hitStrengthSource) {
        super(ownerShip, "exiledSector_criticalHit_");
        this.random = random;
        this.beamCrits = new BeamCrits(random, clock);
        this.hitStrengthSource = hitStrengthSource;
    }

    @Override
    public String modifyDamageDealt(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        MutableShipStatsAPI dealerStats = damage.getStats();
        if (hitStrength != null && dealerStats != null) {
            hitStrength.release(dealerStats);
        }
        WeaponAPI weapon = CombatQueries.weaponBehind(param);
        if (weapon == null || dealerStats == null) {
            return null;
        }
        MutableShipStatsAPI critStats = ownerShip.getMutableStats();
        float critShare = critShare(param, weapon, CriticalHits.chancePercent(critStats, weapon));
        if (critShare <= 0f) {
            return null;
        }
        float damageMult = 1f + critShare * CriticalHits.damageBonusPercent(critStats, weapon) / 100f;
        damage.getModifier().modifyMult(modId, damageMult);
        if (!shieldHit && holdsHitStrength()) {
            hitStrength.hold(dealerStats, target, damageMult);
        }
        return modId;
    }

    private float critShare(Object param, WeaponAPI weapon, float chancePercent) {
        if (param instanceof BeamAPI beam) {
            return beamCrits.critShare(beam, weapon, chancePercent);
        }
        return Chance.roll(random, chancePercent) ? 1f : 0f;
    }

    private boolean holdsHitStrength() {
        if (hitStrength == null) {
            hitStrength = hitStrengthSource.get();
        }
        return hitStrength != null;
    }
}
