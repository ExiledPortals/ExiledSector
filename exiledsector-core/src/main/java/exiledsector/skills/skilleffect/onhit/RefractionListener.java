package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.skills.skilleffect.Chance;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.CsvIdList;
import exiledsector.skills.skilleffect.HitDamageRestorer;
import exiledsector.skills.skilleffect.HitSideEffectListener;
import exiledsector.skills.skilleffect.WeaponLocalMagnitudes;
import exiledsector.skills.skilleffect.weapon.BallisticAsEnergy;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

final class RefractionListener extends HitSideEffectListener implements DroneSpawner {

    static final String CHANCE_KEY = "exiledSector_energyChainChance";
    static final String HULL_CHANCE_KEY = "exiledSector_energyChainHullChance";
    static final String FALLOFF_KEY = "exiledSector_energyChainFalloff";
    static final float WEAPON_LINE_FALLOFF_PERCENT = 20f;

    private final RefractionDrones drones;

    RefractionListener(ShipAPI ownerShip) {
        this(ownerShip, new RefractionDrones(ownerShip));
    }

    RefractionListener(ShipAPI ownerShip, RefractionDrones drones) {
        super(ownerShip);
        this.drones = drones;
    }

    @Override
    protected void onHit(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (param instanceof DamagingProjectileAPI projectile) {
            handleHit(projectile, target, damage, point, shieldHit);
        }
    }

    void handleHit(DamagingProjectileAPI projectile, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (!(target instanceof ShipAPI hitShip) || !canChainFrom(projectile.getWeapon())) {
            return;
        }
        RefractionLink link = RefractionLink.of(projectile, ownerShip);
        if (link.dealtMult() < 1f) {
            HitDamageRestorer.scaleDamageForThisHit(damage, link.dealtMult(), hitShip);
        }
        if (CombatQueries.isHostile(ownerShip, hitShip)) {
            tryChain(projectile.getWeapon(), hitShip, point, link, magnitude(shieldHit ? CHANCE_KEY : HULL_CHANCE_KEY, projectile.getWeapon()));
        }
    }

    private static boolean canChainFrom(WeaponAPI weapon) {
        return BallisticAsEnergy.nonBeamCountsAsEnergy(weapon)
                && !CsvIdList.REFRACTION_WEAPON_BLOCKLIST.contains(weapon.getId());
    }

    private void tryChain(WeaponAPI weapon, ShipAPI hitShip, Vector2f point, RefractionLink link, float chancePercent) {
        boolean chains = ownerShip.isAlive() && link.chainCount() < MaxRefractionCountConfig.get()
                && Chance.roll(ThreadLocalRandom.current(), chancePercent);
        if (!chains) {
            return;
        }
        RefractionLink next = link.next(hitShip, falloffPercent(weapon));
        if (next.dealtMult() <= 0f || !WeaponDroneFactory.supportsProjectile(weapon)) {
            return;
        }
        ShipAPI nextTarget = findNearestChainTarget(point, weapon.getRange(), next.hitSoFar());
        if (nextTarget != null) {
            drones.launch(this, weapon, hitShip, point, nextTarget, next);
        }
    }

    private float falloffPercent(WeaponAPI weapon) {
        float shipFalloff = magnitude(FALLOFF_KEY);
        boolean weaponRefracts = WeaponLocalMagnitudes.of(ownerShip, weapon, CHANCE_KEY) > 0f
                || WeaponLocalMagnitudes.of(ownerShip, weapon, HULL_CHANCE_KEY) > 0f;
        return weaponRefracts ? Math.max(shipFalloff, WEAPON_LINE_FALLOFF_PERCENT) : shipFalloff;
    }

    private ShipAPI findNearestChainTarget(Vector2f point, float range, List<ShipAPI> excluded) {
        List<ShipAPI> candidates = CombatQueries.hostilesNear(ownerShip, point, range, other -> !excluded.contains(other));
        return candidates.isEmpty() ? null : CombatQueries.nearestFirst(candidates, point, 1).get(0);
    }
}
