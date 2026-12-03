package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BeamCritsTest {

    private static final float CERTAIN = 100f;
    private static final float NEVER = 0f;

    private float now;
    private final BeamCrits beamCrits = new BeamCrits(new Random(1L), () -> now);

    private static WeaponAPI burstBeam(List<BeamAPI> firingBeams) {
        WeaponAPI weapon = CriticalHitsTest.weapon(WeaponType.ENERGY, true);
        when(weapon.isBurstBeam()).thenReturn(true);
        when(weapon.getBeams()).thenReturn(firingBeams);
        return weapon;
    }

    @Test
    void aBurstKeepsTheRollItGotOnItsFirstHitForTheWholeBurst() {
        List<BeamAPI> firingBeams = new ArrayList<>();
        WeaponAPI weapon = burstBeam(firingBeams);
        BeamAPI firstBurst = mock(BeamAPI.class);
        firingBeams.add(firstBurst);

        assertEquals(1f, beamCrits.critShare(firstBurst, weapon, CERTAIN, false), 1e-6f);
        now = 1.5f;
        assertEquals(1f, beamCrits.critShare(firstBurst, weapon, NEVER, false), 1e-6f);
    }

    @Test
    void theNextBurstRollsAgain() {
        List<BeamAPI> firingBeams = new ArrayList<>();
        WeaponAPI weapon = burstBeam(firingBeams);
        BeamAPI firstBurst = mock(BeamAPI.class);
        firingBeams.add(firstBurst);
        beamCrits.critShare(firstBurst, weapon, CERTAIN, false);

        firingBeams.clear();
        BeamAPI secondBurst = mock(BeamAPI.class);
        firingBeams.add(secondBurst);

        assertEquals(0f, beamCrits.critShare(secondBurst, weapon, NEVER, false), 1e-6f);
    }

    @Test
    void aBurstsSecondBarrelSharesTheBurstsRoll() {
        List<BeamAPI> firingBeams = new ArrayList<>();
        WeaponAPI weapon = burstBeam(firingBeams);
        BeamAPI leftBarrel = mock(BeamAPI.class);
        BeamAPI rightBarrel = mock(BeamAPI.class);
        firingBeams.add(leftBarrel);
        firingBeams.add(rightBarrel);

        beamCrits.critShare(leftBarrel, weapon, CERTAIN, false);

        assertEquals(1f, beamCrits.critShare(rightBarrel, weapon, NEVER, false), 1e-6f);
    }

    @Test
    void aContinuousCritTapersFromItsPeakToNothingOverTheRollWindow() {
        WeaponAPI weapon = CriticalHitsTest.weapon(WeaponType.ENERGY, true);
        BeamAPI beam = mock(BeamAPI.class);

        assertEquals(BeamCrits.CONTINUOUS_PEAK_SHARE, beamCrits.critShare(beam, weapon, CERTAIN, false), 1e-6f);
        now = BeamCrits.CONTINUOUS_ROLL_SECONDS / 2f;
        assertEquals(BeamCrits.CONTINUOUS_PEAK_SHARE / 2f, beamCrits.critShare(beam, weapon, NEVER, false), 1e-6f);
    }

    @Test
    void aContinuousCritAddsTheSameExtraDamageAsAFullCritOverTheWindow() {
        WeaponAPI weapon = CriticalHitsTest.weapon(WeaponType.ENERGY, true);
        BeamAPI beam = mock(BeamAPI.class);
        float tick = 1f / 60f;
        int ticks = Math.round(BeamCrits.CONTINUOUS_ROLL_SECONDS / tick);

        float summedShare = 0f;
        for (int i = 0; i < ticks; i++) {
            now = i * tick;
            summedShare += beamCrits.critShare(beam, weapon, i == 0 ? CERTAIN : NEVER, false) * tick;
        }

        assertEquals(BeamCrits.CONTINUOUS_ROLL_SECONDS, summedShare, BeamCrits.CONTINUOUS_PEAK_SHARE * tick);
    }

    @Test
    void aContinuousBeamRollsOnlyOncePerWindowAndOnTheFirstHitAfterIt() {
        WeaponAPI weapon = CriticalHitsTest.weapon(WeaponType.ENERGY, true);
        BeamAPI beam = mock(BeamAPI.class);

        assertEquals(0f, beamCrits.critShare(beam, weapon, NEVER, false), 1e-6f);
        now = BeamCrits.CONTINUOUS_ROLL_SECONDS - 0.1f;
        assertEquals(0f, beamCrits.critShare(beam, weapon, CERTAIN, false), 1e-6f);

        now = BeamCrits.CONTINUOUS_ROLL_SECONDS + 5f;
        assertEquals(BeamCrits.CONTINUOUS_PEAK_SHARE, beamCrits.critShare(beam, weapon, CERTAIN, false), 1e-6f);
    }

    @Test
    void aBurstCanSplinterOncePerBurst() {
        List<BeamAPI> firingBeams = new ArrayList<>();
        WeaponAPI weapon = burstBeam(firingBeams);
        BeamAPI firstBurst = mock(BeamAPI.class);
        firingBeams.add(firstBurst);
        beamCrits.critShare(firstBurst, weapon, CERTAIN, false);

        assertTrue(beamCrits.claimSplinter(weapon));
        assertFalse(beamCrits.claimSplinter(weapon));

        firingBeams.clear();
        BeamAPI secondBurst = mock(BeamAPI.class);
        firingBeams.add(secondBurst);
        beamCrits.critShare(secondBurst, weapon, CERTAIN, false);

        assertTrue(beamCrits.claimSplinter(weapon));
    }

    @Test
    void aContinuousBeamCanSplinterOncePerRollWindow() {
        WeaponAPI weapon = CriticalHitsTest.weapon(WeaponType.ENERGY, true);
        BeamAPI beam = mock(BeamAPI.class);

        assertFalse(beamCrits.claimSplinter(weapon));
        beamCrits.critShare(beam, weapon, CERTAIN, false);
        assertTrue(beamCrits.claimSplinter(weapon));
        now = 1f;
        beamCrits.critShare(beam, weapon, CERTAIN, false);
        assertFalse(beamCrits.claimSplinter(weapon));

        now = BeamCrits.CONTINUOUS_ROLL_SECONDS + 1f;
        beamCrits.critShare(beam, weapon, CERTAIN, false);
        assertTrue(beamCrits.claimSplinter(weapon));
    }
}
