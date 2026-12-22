package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.LiveCombat;
import exiledsector.skills.skilleffect.Chance;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.HitSideEffectListener;
import exiledsector.skills.skilleffect.weapon.RiftExplosions;
import org.lwjgl.util.vector.Vector2f;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Random;

public final class RiftStrikeListener extends HitSideEffectListener {

    private final String chancePercentKey;
    private final String beamChancePercentKey;
    private final Random random;
    private final Map<BeamAPI, Float> nextBeamRollSeconds = new IdentityHashMap<>();

    RiftStrikeListener(ShipAPI ownerShip, ShipAPI magnitudeHolder, String chancePercentKey, String beamChancePercentKey, Random random) {
        super(ownerShip, magnitudeHolder, null);
        this.chancePercentKey = chancePercentKey;
        this.beamChancePercentKey = beamChancePercentKey;
        this.random = random;
    }

    static RiftStrikeListener forShip(ShipAPI ownerShip) {
        return new RiftStrikeListener(ownerShip, ownerShip, RiftStrike.CHANCE_PERCENT_KEY, RiftStrike.BEAM_CHANCE_PERCENT_KEY, new Random());
    }

    public static RiftStrikeListener forStrikecraft(ShipAPI fighter, ShipAPI carrier) {
        return new RiftStrikeListener(fighter, carrier, RiftStrike.STRIKECRAFT_CHANCE_PERCENT_KEY, null, new Random());
    }

    @Override
    protected void onHit(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        WeaponAPI weapon = CombatQueries.weaponBehind(param);
        if (weapon == null || weapon.getShip() != ownerShip || CombatQueries.hostileLiveShip(ownerShip, target) == null || !ownerIsAliveNotHulk()) {
            return;
        }
        if (RiftStrike.firesRifts(weapon)) {
            rollRift(magnitude(chancePercentKey, weapon), weapon, point);
        } else if (beamChancePercentKey != null && RiftStrike.beamFiresRifts(weapon)) {
            float beamChancePercent = magnitude(beamChancePercentKey, weapon);
            if (beamChancePercent > 0f && param instanceof BeamAPI beam && beamRollIsDue(beam)) {
                rollRift(beamChancePercent, weapon, point);
            }
        }
    }

    private void rollRift(float chancePercent, WeaponAPI weapon, Vector2f point) {
        if (Chance.roll(random, chancePercent)) {
            RiftExplosions.spawn(ownerShip, point, RiftStrike.baseRiftDamage(weapon.getSpec()), random);
        }
    }

    private boolean beamRollIsDue(BeamAPI beam) {
        float nowSeconds = LiveCombat.elapsedSeconds();
        Float nextRollSeconds = nextBeamRollSeconds.get(beam);
        if (nextRollSeconds != null && nowSeconds < nextRollSeconds) {
            return false;
        }
        nextBeamRollSeconds.values().removeIf(dueSeconds -> dueSeconds <= nowSeconds);
        nextBeamRollSeconds.put(beam, nowSeconds + RiftStrike.BEAM_ROLL_INTERVAL_SECONDS);
        return true;
    }

    int trackedBeams() {
        return nextBeamRollSeconds.size();
    }
}
