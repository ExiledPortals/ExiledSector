package exiledsector.skills.skilleffect.fighter;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WeaponRangeEngagementListenerTest {

    private static final float EPSILON = 1e-4f;

    @Test
    void theLargerOfTheIncreasedBallisticAndEnergyRangeCarriesOverAtTheShareAndFollowsLaterChanges() {
        ShipAPI carrier = TestShip.withDynamic(WeaponRangeEngagementListener.SHARE_PERCENT_KEY, 50f);
        MutableShipStatsAPI stats = carrier.getMutableStats();
        stats.getBallisticWeaponRangeBonus().modifyPercent("both", 40f);
        stats.getEnergyWeaponRangeBonus().modifyPercent("both", 40f);
        stats.getEnergyWeaponRangeBonus().modifyPercent("energyOnly", 20f);
        stats.getBallisticWeaponRangeBonus().modifyFlat("flat", 200f);
        stats.getBallisticWeaponRangeBonus().modifyMult("more", 1.5f);
        WeaponRangeEngagementListener listener = new WeaponRangeEngagementListener(carrier);

        listener.advance(0f);
        float before = stats.getFighterWingRange().getPercentMod();
        stats.getEnergyWeaponRangeBonus().modifyPercent("energyOnly", -100f);
        listener.advance(WeaponRangeEngagementListener.UPDATE_INTERVAL_SECONDS);

        assertEquals(30f, before, EPSILON);
        assertEquals(20f, stats.getFighterWingRange().getPercentMod(), EPSILON);
    }

    @Test
    void beamRangeCountsAsEnergyRangeLikeTheEngineDoes() {
        MutableShipStatsAPI beamBonus = TestShip.create().getMutableStats();
        beamBonus.getEnergyWeaponRangeBonus().modifyPercent("energy", 10f);
        beamBonus.getBeamWeaponRangeBonus().modifyPercent("beam", 20f);
        MutableShipStatsAPI nonBeamBonus = TestShip.create().getMutableStats();
        nonBeamBonus.getEnergyWeaponRangeBonus().modifyPercent("nonBeam", 20f);
        nonBeamBonus.getBeamWeaponRangeBonus().modifyPercent("nonBeam_nonBeamOffset", -20f);

        assertEquals(15f, WeaponRangeEngagementListener.engagementRangePercent(beamBonus, 50f), EPSILON);
        assertEquals(10f, WeaponRangeEngagementListener.engagementRangePercent(nonBeamBonus, 50f), EPSILON);
    }

    @Test
    void reductionsCarryOverToo() {
        MutableShipStatsAPI stats = TestShip.create().getMutableStats();
        stats.getBallisticWeaponRangeBonus().modifyPercent("reduced", -20f);
        stats.getEnergyWeaponRangeBonus().modifyPercent("reduced", -30f);

        assertEquals(-10f, WeaponRangeEngagementListener.engagementRangePercent(stats, 50f), EPSILON);
    }
}
