package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.loading.BeamWeaponSpecAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.onhit.RiftStrike;
import exiledsector.skills.skilleffect.weapon.RiftExplosions;

import java.awt.Color;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

final class SolarLanceListener extends ShipCombatListener implements AdvanceableListener {

    static final String EXPLOSIONS_KEY = "exiledSector_unlockedWeaponSolarExplosions";
    static final Color BEAM_FRINGE = new Color(255, 170, 30, 255);
    static final Color BEAM_CORE = new Color(255, 245, 215, 255);
    static final Color BEAM_GLOW = new Color(255, 200, 90, 235);
    static final float IMPACT_OFFSET = 60f;

    private final List<WeaponAPI> lances = new ArrayList<>();
    private final Map<WeaponAPI, LanceShot> shotsInProgress = new IdentityHashMap<>();
    private final Random random;

    SolarLanceListener(ShipAPI ownerShip) {
        this(ownerShip, new Random());
    }

    SolarLanceListener(ShipAPI ownerShip, Random random) {
        super(ownerShip);
        this.random = random;
    }

    void track(WeaponAPI lance) {
        if (!lances.contains(lance)) {
            lances.add(lance);
        }
    }

    @Override
    public void advance(float amount) {
        for (WeaponAPI lance : lances) {
            if (lance.getChargeLevel() <= 0f) {
                shotsInProgress.remove(lance);
                continue;
            }
            LanceShot shot = shotsInProgress.computeIfAbsent(lance, firstFrame -> new LanceShot());
            shot.elapsedSeconds += amount;
            int explosions = Math.round(localMagnitude(EXPLOSIONS_KEY, lance));
            float shotSeconds = shotSeconds(lance);
            while (shot.explosionsTriggered < explosions && shot.elapsedSeconds >= triggerSeconds(shotSeconds, shot.explosionsTriggered, explosions)) {
                shot.explosionsTriggered++;
                explodeAtImpact(lance);
            }
        }
    }

    private void explodeAtImpact(WeaponAPI lance) {
        List<BeamAPI> beams = lance.getBeams();
        if (!ownerIsAliveNotHulk() || beams == null || beams.isEmpty()) {
            return;
        }
        BeamAPI beam = beams.get(0);
        if (!(beam.getDamageTarget() instanceof ShipAPI target) || target.getOwner() == ownerShip.getOwner() || !CombatQueries.isAliveNotHulk(target)) {
            return;
        }
        RiftExplosions.spawn(ownerShip, SolarRiftExplosion.MINELAYER_WEAPON_ID, Misc.getPointWithinRadiusUniform(beam.getTo(), IMPACT_OFFSET, random),
                RiftStrike.baseRiftDamage(lance.getSpec()), random);
    }

    private static float triggerSeconds(float shotSeconds, int explosionIndex, int explosions) {
        return shotSeconds * (explosionIndex + 0.5f) / explosions;
    }

    private static float shotSeconds(WeaponAPI lance) {
        if (lance.getSpec() instanceof BeamWeaponSpecAPI beamSpec) {
            return beamSpec.getChargeupTime() + beamSpec.getBurstDuration() + beamSpec.getChargedownTime();
        }
        return 0f;
    }

    private static final class LanceShot {
        private float elapsedSeconds;
        private int explosionsTriggered;
    }
}
