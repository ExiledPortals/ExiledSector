package exiledsector.skills.skilleffect.logistics;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.MutableFleetStatsAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestStats;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AlwaysCountingSensorStrengthTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void aShipInsideTheTopFiveAddsNothingExtra() {
        float extra = FleetWideEffects.strengthLeftOutOfTheTop(
                new float[]{100, 90, 80, 70, 60, 50}, new boolean[]{false, true, false, false, false, false}, 5);

        assertEquals(0f, extra);
    }

    @Test
    void aShipOutsideTheTopFiveAddsItsWholeStrength() {
        float extra = FleetWideEffects.strengthLeftOutOfTheTop(
                new float[]{100, 90, 80, 70, 60, 50, 40}, new boolean[]{false, false, false, false, false, false, true}, 5);

        assertEquals(40f, extra);
    }

    @Test
    void onATieTheOrdinaryShipTakesTheTopSlotSoTheMarkedShipStillAdds() {
        float extra = FleetWideEffects.strengthLeftOutOfTheTop(
                new float[]{60, 60, 60, 60, 60, 60}, new boolean[]{true, false, false, false, false, false}, 5);

        assertEquals(60f, extra);
    }

    @Test
    void severalMarkedShipsOutsideTheTopAllAdd() {
        float extra = FleetWideEffects.strengthLeftOutOfTheTop(
                new float[]{30, 100, 30, 90, 80, 70, 60}, new boolean[]{true, false, true, false, false, false, false}, 5);

        assertEquals(60f, extra);
    }

    @Test
    void theEffectMarksTheShipForTheFleetCalculation() {
        MutableShipStatsAPI stats = TestStats.create();

        LogisticsSkillEffect.SENSOR_STRENGTH_ALWAYS_COUNTS.apply(stats, "mod_id", 0f);

        assertEquals(1f, stats.getDynamic().getMod(FleetWideEffects.SENSOR_STRENGTH_ALWAYS_COUNTS_KEY).getFlatBonus());
    }

    private static FleetMemberAPI member(float sensorStrength, boolean alwaysCounts, boolean mothballed) {
        TestMember builder = TestMember.member();
        FleetMemberAPI member = mothballed ? builder.mothballed().build() : builder.build();
        member.getStats().getSensorStrength().setBaseValue(sensorStrength);
        member.getStats().getDynamic().getMod(FleetWideEffects.SENSOR_STRENGTH_ALWAYS_COUNTS_KEY).modifyFlat("test", alwaysCounts ? 1f : 0f);
        return member;
    }

    private StatBonus syncFleet(List<FleetMemberAPI> members) {
        return syncFleet(members, new StatBonus());
    }

    private StatBonus syncFleet(List<FleetMemberAPI> members, StatBonus sensorStrength) {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        MutableFleetStatsAPI fleetStats = mock(MutableFleetStatsAPI.class);
        when(fleet.getStats()).thenReturn(fleetStats);
        when(fleetStats.getSensorStrengthMod()).thenReturn(sensorStrength);
        when(game.settings().getInt("maxSensorShips")).thenReturn(5);
        FleetStat.ALWAYS_COUNTING_SENSOR_STRENGTH.apply(fleet, members);
        return sensorStrength;
    }

    @Test
    void theFleetGetsAFlatBonusForMarkedShipsLeftOutOfTheTopFive() {
        List<FleetMemberAPI> members = new ArrayList<>();
        for (float strength : new float[]{100, 90, 80, 70, 60}) {
            members.add(member(strength, false, false));
        }
        members.add(member(45, true, false));
        members.add(member(30, true, true));

        StatBonus sensorStrength = syncFleet(members);

        assertEquals(45f, sensorStrength.getFlatBonus());
    }

    @Test
    void theBonusIsRemovedOnceNoMarkedShipIsLeftOut() {
        StatBonus stale = new StatBonus();
        stale.modifyFlat("exiledSector_sensorStrengthAlwaysCounts", 45f);

        StatBonus sensorStrength = syncFleet(List.of(member(100, true, false), member(50, false, false)), stale);

        assertNull(sensorStrength.getFlatBonuses().get("exiledSector_sensorStrengthAlwaysCounts"));
    }
}
