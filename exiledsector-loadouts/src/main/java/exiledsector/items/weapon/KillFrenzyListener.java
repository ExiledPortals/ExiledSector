package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.damage.HitSideEffectListener;
import exiledsector.skills.skilleffect.KillWatch;
import exiledsector.skills.skilleffect.weapon.WeaponCycles;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

final class KillFrenzyListener extends HitSideEffectListener implements KillWatch.KillReaction, AdvanceableListener {

    static final String FIRE_RATE_KEY = "exiledSector_unlockedKillFireRatePercent";
    static final String FLUX_COST_KEY = "exiledSector_unlockedKillFluxCostPercent";
    static final float FRENZY_SECONDS = 5f;

    private final List<WeaponAPI> frenziedWeapons = new ArrayList<>(2);
    private final Map<WeaponAPI, Boolean> firingWeapons = new IdentityHashMap<>();
    private float remainingSeconds;

    KillFrenzyListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    KillFrenzyListener track(WeaponAPI weapon) {
        if (!frenziedWeapons.contains(weapon)) {
            frenziedWeapons.add(weapon);
        }
        return this;
    }

    boolean frenzied() {
        return remainingSeconds > 0f;
    }

    @Override
    protected void onHit(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        KillWatch.watch(ownerShip, target);
    }

    @Override
    public void onKill(ShipAPI victim) {
        if (!ownerIsAliveNotHulk()) {
            return;
        }
        if (!frenzied()) {
            for (WeaponAPI weapon : frenziedWeapons) {
                firingWeapons.put(weapon, weapon.isFiring());
            }
        }
        remainingSeconds = FRENZY_SECONDS;
    }

    @Override
    public void advance(float amount) {
        if (!frenzied()) {
            return;
        }
        remainingSeconds -= amount;
        float refund = 0f;
        for (WeaponAPI weapon : frenziedWeapons) {
            float extraRate = localMagnitude(FIRE_RATE_KEY, weapon) / 100f;
            if (extraRate > 0f && !WeaponCycles.isSustainedBeam(weapon)) {
                WeaponCycles.hastenCooldown(weapon, amount, extraRate);
            }
            refund += fluxRefund(weapon, localMagnitude(FLUX_COST_KEY, weapon) / 100f, amount);
        }
        WeaponCycles.refundSoftFlux(ownerShip, refund);
    }

    private float fluxRefund(WeaponAPI weapon, float fluxShare, float amount) {
        if (fluxShare <= 0f) {
            return 0f;
        }
        if (WeaponCycles.isSustainedBeam(weapon)) {
            return weapon.isFiring() ? weapon.getFluxCostToFire() * fluxShare * amount : 0f;
        }
        if (weapon.isFiring()) {
            if (!Boolean.TRUE.equals(firingWeapons.put(weapon, true))) {
                return weapon.getFluxCostToFire() * fluxShare;
            }
        } else if (!weapon.isInBurst()) {
            firingWeapons.put(weapon, false);
        }
        return 0f;
    }
}
