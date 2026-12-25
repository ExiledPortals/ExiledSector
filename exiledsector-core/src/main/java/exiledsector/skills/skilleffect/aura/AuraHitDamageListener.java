package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.Seeds;
import exiledsector.combat.CombatQueries;
import exiledsector.skills.skilleffect.damage.HitMix;
import exiledsector.skills.skilleffect.damage.HitMixListener;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.weapon.HelixBeams;
import exiledsector.skills.skilleffect.weapon.WeaponScope;
import org.lwjgl.util.vector.Vector2f;

import java.util.Random;

final class AuraHitDamageListener extends HitMixListener {

    static final String ADDED_HIGH_EXPLOSIVE_KEY = "exiledSector_auraAddedHighExplosiveDamage";
    static final String ADDED_KINETIC_KEY = "exiledSector_auraAddedKineticDamage";
    static final String EXTRA_FRAGMENTATION_PERCENT_KEY = "exiledSector_auraExtraFragmentationDamagePercent";
    static final float KINETIC_LOW_PER_SECOND = 1f;
    static final float MAX_SECONDS_PER_SHOT = 2f;

    private final Random random;

    AuraHitDamageListener(ShipAPI ownerShip) {
        this(ownerShip, new Random());
    }

    AuraHitDamageListener(ShipAPI ownerShip, Random random) {
        super(ownerShip);
        this.random = random;
    }

    static void grant(ShipAPI ship, String magnitudeKey, String modId, float value) {
        ship.getMutableStats().getDynamic().getMod(magnitudeKey).modifyFlat(modId, value);
        SkillEffectSupport.ensureListener(ship, AuraHitDamageListener.class, AuraHitDamageListener::new);
    }

    static void revoke(ShipAPI ship, String magnitudeKey, String modId) {
        ship.getMutableStats().getDynamic().getMod(magnitudeKey).unmodifyFlat(modId);
    }

    static float secondsPerShot(WeaponAPI weapon) {
        WeaponAPI.DerivedWeaponStatsAPI derivedStats = weapon.getSpec() == null ? null : weapon.getSpec().getDerivedStats();
        float damagePerSecond = derivedStats == null ? 0f : derivedStats.getDps();
        float damagePerShot = derivedStats == null ? 0f : derivedStats.getDamagePerShot();
        if (damagePerSecond <= 0f || damagePerShot <= 0f) {
            return MAX_SECONDS_PER_SHOT;
        }
        return Math.min(MAX_SECONDS_PER_SHOT, damagePerShot / damagePerSecond);
    }

    @Override
    protected void onHit(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (magnitude(EXTRA_FRAGMENTATION_PERCENT_KEY) != 0f || magnitude(ADDED_HIGH_EXPLOSIVE_KEY) > 0f || magnitude(ADDED_KINETIC_KEY) > 0f) {
            super.onHit(param, target, damage, point, shieldHit);
        }
    }

    @Override
    public void resolve(HitMix.Hit hit) {
        WeaponAPI weapon = CombatQueries.weaponBehind(hit.param());
        if (weapon == null || CombatQueries.hostileShip(ownerShip, hit.target()) == null) {
            return;
        }
        hit.gainDamage(DamageType.FRAGMENTATION, magnitude(EXTRA_FRAGMENTATION_PERCENT_KEY) / 100f);
        if (WeaponScope.MISSILE.matches(weapon) || hit.param() instanceof MissileAPI) {
            return;
        }
        float highExplosivePerSecond = magnitude(ADDED_HIGH_EXPLOSIVE_KEY);
        float kineticHighPerSecond = magnitude(ADDED_KINETIC_KEY);
        if (highExplosivePerSecond <= 0f && kineticHighPerSecond <= 0f) {
            return;
        }
        float seconds = hit.param() instanceof BeamAPI beam ? HelixBeams.strandOf(beam).perBeamEffectShare() : secondsPerShot(weapon);
        hit.addDamage(DamageType.HIGH_EXPLOSIVE, highExplosivePerSecond * seconds);
        hit.addDamage(DamageType.KINETIC, rolledKinetic(kineticHighPerSecond) * seconds);
    }

    private float rolledKinetic(float highPerSecond) {
        if (highPerSecond <= 0f) {
            return 0f;
        }
        float lowPerSecond = Math.min(KINETIC_LOW_PER_SECOND, highPerSecond);
        return Seeds.between(random, lowPerSecond, highPerSecond);
    }
}
