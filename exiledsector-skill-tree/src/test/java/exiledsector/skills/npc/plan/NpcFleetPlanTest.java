package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.npc.theme.NpcFleetThemeRecord;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestWeaponSlot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class NpcFleetPlanTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void registerPlans() throws Exception {
        NpcTestPlans.register(game.settings());
    }

    @Test
    void aFleetTakesItsThemesPlanElseItsFactionsDefaultPlanElseNone() {
        assertEquals(NpcTestPlans.GAZE, NpcFleetPlan.planFor(NpcTestPlans.GAZE, "hegemony").id());
        assertEquals(NpcTestPlans.HEGEMONY_DEFAULT, NpcFleetPlan.planFor("theme_without_plan", "hegemony").id());
        assertEquals(NpcTestPlans.HEGEMONY_DEFAULT, NpcFleetPlan.planFor(null, "hegemony").id());
        assertNull(NpcFleetPlan.planFor(null, "some_modded_faction"));
        assertNull(NpcFleetPlan.planFor(null, null));
    }

    @Test
    void everyCombatShipOfAPlannedFleetGetsASlotAndCiviliansGetNone() {
        FleetMemberAPI beamCruiser = member("beam_cruiser", HullSize.CRUISER, WeaponType.ENERGY);
        FleetMemberAPI gunDestroyer = member("gun_destroyer", HullSize.DESTROYER, WeaponType.BALLISTIC);
        FleetMemberAPI freighter = TestMember.member("freighter").hullSize(HullSize.DESTROYER).civilian().build();
        CampaignFleetAPI fleet = TestFleet.fleet().faction("sindrian_diktat").members(beamCruiser, gunDestroyer, freighter).build();
        fleet.getMemoryWithoutUpdate().set(NpcFleetThemeRecord.THEME_MEMORY_KEY, NpcTestPlans.GAZE);

        NpcFleetPlan fleetPlan = NpcFleetPlan.of(fleet);

        assertEquals(NpcTestPlans.GAZE, fleetPlan.plan().id());
        assertEquals("beam_anchor", fleetPlan.slotFor(beamCruiser).id());
        assertEquals("line_holder", fleetPlan.slotFor(gunDestroyer).id());
        assertNull(fleetPlan.slotFor(freighter));
        assertEquals(NpcTestPlans.GAZE, fleetPlan.planIdFor(beamCruiser));
    }

    @Test
    void aShipsStoredSlotWinsOverTheFleetsAssignment() {
        FleetMemberAPI beamCruiser = member("beam_cruiser", HullSize.CRUISER, WeaponType.ENERGY);
        NpcShipSlot.store(beamCruiser.getVariant(), NpcTestPlans.GAZE, "line_holder");
        CampaignFleetAPI fleet = TestFleet.fleet().faction("hegemony").members(beamCruiser).build();

        NpcFleetPlan fleetPlan = NpcFleetPlan.of(fleet);

        assertEquals(NpcTestPlans.HEGEMONY_DEFAULT, fleetPlan.plan().id());
        assertSame(NpcBuildPlans.byId(NpcTestPlans.GAZE).slot("line_holder"), fleetPlan.slotFor(beamCruiser));
        assertEquals(NpcTestPlans.GAZE, fleetPlan.planIdFor(beamCruiser));
    }

    @Test
    void aFleetWithoutAPlanAssignsNothing() {
        FleetMemberAPI beamCruiser = member("beam_cruiser", HullSize.CRUISER, WeaponType.ENERGY);
        CampaignFleetAPI fleet = TestFleet.fleet().faction("some_modded_faction").members(beamCruiser).build();

        NpcFleetPlan fleetPlan = NpcFleetPlan.of(fleet);

        assertSame(NpcFleetPlan.NONE, fleetPlan);
        assertNull(fleetPlan.slotFor(beamCruiser));
        assertEquals(Map.of(), NpcFleetPlan.assign(new NpcBuildPlan("empty", List.of()), List.of(beamCruiser), 1L));
    }

    private static FleetMemberAPI member(String memberId, HullSize hullSize, WeaponType mountType) {
        ShipHullSpecAPI hullSpec = TestHullSpec.hullSpec("hull_" + memberId).hullSize(hullSize).suppliesToRecover(10f)
                .weaponSlots(TestWeaponSlot.slot("WS1").type(mountType).size(WeaponSize.MEDIUM).build(),
                        TestWeaponSlot.slot("WS2").type(mountType).size(WeaponSize.MEDIUM).build())
                .build();
        return TestMember.member(memberId).hullSpec(hullSpec).build();
    }
}
