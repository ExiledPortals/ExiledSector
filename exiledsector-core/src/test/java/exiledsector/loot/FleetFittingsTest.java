package exiledsector.loot;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FleetFittingsTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final WeaponSpecAPI lightMortar = TestWeaponSpec.weapon("lightmortar").build();
    private final WeaponSpecAPI hellbore = TestWeaponSpec.weapon("hellbore").build();

    private FleetMemberAPI carrierWithModule(float deploymentPoints) {
        return TestMember.member().deploymentPoints(deploymentPoints).variant(TestVariant.variant()
                .weapon("WS0001", lightMortar).weapon("WS0002", lightMortar).weapon("WS0003", hellbore).wings("talon_wing")
                .module("MS0001", TestVariant.variant().weapon("WS0001", hellbore).wings("broadsword_wing").build())
                .build()).build();
    }

    @Test
    void theWeaponsAndWingsFittedOnAShipAndItsModulesAreCountedAndFightersAreSkipped() {
        Map<String, Integer> weapons = new LinkedHashMap<>();
        Map<String, Integer> wings = new LinkedHashMap<>();

        FleetFittings.count(carrierWithModule(10f), weapons, wings);
        FleetFittings.count(TestMember.member().fighterWing().build(), weapons, wings);

        assertEquals(Map.of("lightmortar", 2, "hellbore", 2), weapons);
        assertEquals(Map.of("talon_wing", 1, "broadsword_wing", 1), wings);
    }

    @Test
    void eachDefeatedFleetKeepsItsOwnFittingsFactionAndLoss() {
        CampaignFleetAPI pirates = mock(CampaignFleetAPI.class);
        FactionAPI pirateFaction = mock(FactionAPI.class);
        when(pirateFaction.getId()).thenReturn("pirates");
        when(pirates.getFaction()).thenReturn(pirateFaction);
        CampaignFleetAPI other = mock(CampaignFleetAPI.class);
        FleetLossTally tally = new FleetLossTally();
        tally.record(new BattleEngagement(member -> pirates, 1f, 0f, List.of(carrierWithModule(10f))), anyFleet -> FleetLootRules.LEVEL_SCALED);
        tally.record(new BattleEngagement(member -> other, 1f, 0f, List.of(TestMember.member().deploymentPoints(5f).build())),
                anyFleet -> FleetLootRules.LEVEL_SCALED);

        List<FleetFittings> fittings = tally.fleetFittings(anyFleet -> FleetLootRules.FEEDSTOCK_ONLY);

        assertEquals(2, fittings.size());
        assertEquals("pirates", fittings.get(0).factionId());
        assertEquals(Map.of("lightmortar", 2, "hellbore", 2), fittings.get(0).fittedWeapons());
        assertEquals(10f, fittings.get(0).loss().deploymentPoints(), 1e-4f);
        assertEquals(FleetLootRules.FEEDSTOCK_ONLY, fittings.get(0).loss().rules());
        assertEquals(Map.of(), fittings.get(1).fittedWeapons());
    }
}
