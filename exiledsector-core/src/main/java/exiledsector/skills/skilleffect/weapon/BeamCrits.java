package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.WeaponAPI;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.DoubleSupplier;

final class BeamCrits {

    static final float CONTINUOUS_ROLL_SECONDS = 3f;
    static final float CONTINUOUS_PEAK_SHARE = 2f;

    private record BurstRoll(BeamAPI firstBeam, boolean critical) {
    }

    private record ContinuousRoll(float rolledAt, boolean critical) {
    }

    private final Random random;
    private final DoubleSupplier clock;
    private final Map<WeaponAPI, BurstRoll> burstRolls = new IdentityHashMap<>();
    private final Map<WeaponAPI, ContinuousRoll> continuousRolls = new IdentityHashMap<>();
    private final Map<WeaponAPI, Object> splinteredRolls = new IdentityHashMap<>();
    private final Map<WeaponAPI, Object> reloadedRolls = new IdentityHashMap<>();

    BeamCrits(Random random, DoubleSupplier clock) {
        this.random = random;
        this.clock = clock;
    }

    float critShare(BeamAPI beam, WeaponAPI weapon, float chancePercent, boolean lucky) {
        return weapon.isBurstBeam() ? burstShare(beam, weapon, chancePercent, lucky) : continuousShare(weapon, chancePercent, lucky);
    }

    boolean claimSplinter(WeaponAPI weapon) {
        return claimOncePerRoll(splinteredRolls, weapon);
    }

    boolean claimReload(WeaponAPI weapon) {
        return claimOncePerRoll(reloadedRolls, weapon);
    }

    private boolean claimOncePerRoll(Map<WeaponAPI, Object> claimedRolls, WeaponAPI weapon) {
        Object currentRoll = weapon.isBurstBeam() ? burstRolls.get(weapon) : continuousRolls.get(weapon);
        if (currentRoll == null || claimedRolls.get(weapon) == currentRoll) {
            return false;
        }
        claimedRolls.put(weapon, currentRoll);
        return true;
    }

    private float burstShare(BeamAPI beam, WeaponAPI weapon, float chancePercent, boolean lucky) {
        BurstRoll roll = burstRolls.get(weapon);
        if (roll == null || !isFiring(weapon, roll.firstBeam())) {
            roll = new BurstRoll(beam, CriticalHits.rollsCritical(random, chancePercent, lucky));
            burstRolls.put(weapon, roll);
        }
        return roll.critical() ? 1f : 0f;
    }

    private static boolean isFiring(WeaponAPI weapon, BeamAPI beam) {
        List<BeamAPI> firingBeams = weapon.getBeams();
        return firingBeams != null && firingBeams.contains(beam);
    }

    private float continuousShare(WeaponAPI weapon, float chancePercent, boolean lucky) {
        float now = (float) clock.getAsDouble();
        ContinuousRoll roll = continuousRolls.get(weapon);
        if (roll == null || now >= roll.rolledAt() + CONTINUOUS_ROLL_SECONDS) {
            roll = new ContinuousRoll(now, CriticalHits.rollsCritical(random, chancePercent, lucky));
            continuousRolls.put(weapon, roll);
        }
        if (!roll.critical()) {
            return 0f;
        }
        float remaining = 1f - (now - roll.rolledAt()) / CONTINUOUS_ROLL_SECONDS;
        return CONTINUOUS_PEAK_SHARE * Math.max(0f, remaining);
    }
}
