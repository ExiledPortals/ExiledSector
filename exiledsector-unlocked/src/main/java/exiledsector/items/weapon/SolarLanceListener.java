package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.onhit.RiftStrike;
import exiledsector.skills.skilleffect.weapon.RiftExplosions;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Random;
import java.util.Set;

final class SolarLanceListener extends ShipCombatListener implements AdvanceableListener {

    static final String EXPLOSIONS_KEY = "exiledSector_unlockedWeaponSolarExplosions";
    static final Color BEAM_FRINGE = new Color(255, 170, 30, 255);
    static final Color BEAM_CORE = new Color(255, 245, 215, 255);
    static final Color BEAM_GLOW = new Color(255, 200, 90, 235);

    private final List<WeaponAPI> lances = new ArrayList<>();
    private final Set<WeaponAPI> lancesMidShot = Collections.newSetFromMap(new IdentityHashMap<>());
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
            boolean firingAtFullCharge = lance.isFiring() && lance.getChargeLevel() >= 1f;
            if (!firingAtFullCharge) {
                lancesMidShot.remove(lance);
            } else if (lancesMidShot.add(lance) && ownerIsAliveNotHulk()) {
                explodeAlongBeam(lance);
            }
        }
    }

    private void explodeAlongBeam(WeaponAPI lance) {
        List<BeamAPI> beams = lance.getBeams();
        int explosions = Math.round(localMagnitude(EXPLOSIONS_KEY, lance));
        if (beams == null || beams.isEmpty() || explosions <= 0) {
            return;
        }
        Vector2f beamStart = beams.get(0).getFrom();
        Vector2f beamEnd = beams.get(0).getTo();
        float riftDamage = RiftStrike.baseRiftDamage(lance.getSpec());
        for (int explosion = 1; explosion <= explosions; explosion++) {
            float alongBeam = (float) explosion / explosions;
            Vector2f point = new Vector2f(beamStart.x + (beamEnd.x - beamStart.x) * alongBeam, beamStart.y + (beamEnd.y - beamStart.y) * alongBeam);
            RiftExplosions.spawn(ownerShip, SolarRiftExplosion.MINELAYER_WEAPON_ID, point, riftDamage, random);
        }
    }
}
