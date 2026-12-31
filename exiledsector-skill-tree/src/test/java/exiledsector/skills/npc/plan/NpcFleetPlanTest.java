package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSlot;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcFleetPlanTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void registerPlans() throws Exception {
        NpcTestPlans.register(game.settings());
    }

    @Test
    void onlyAFleetWithAnElitePlanThatHasSlotsTakesAPlan() {
        assertEquals(NpcTestPlans.GAZE, NpcFleetPlan.planFor(NpcTestPlans.GAZE).id());
        assertNull(NpcFleetPlan.planFor("plan_without_slots"));
        assertNull(NpcFleetPlan.planFor(null));
    }

    @Test
    void everyCombatShipOfAPlannedFleetGetsASlotAndCiviliansGetNone() {
        FleetMemberAPI beamCruiser = member("beam_cruiser", HullSize.CRUISER, WeaponType.ENERGY);
        FleetMemberAPI gunDestroyer = member("gun_destroyer", HullSize.DESTROYER, WeaponType.BALLISTIC);
        FleetMemberAPI freighter = TestMember.member("freighter").hullSize(HullSize.DESTROYER).civilian().build();
        CampaignFleetAPI fleet = TestFleet.fleet().faction("sindrian_diktat").members(beamCruiser, gunDestroyer, freighter).build();
        fleet.getMemoryWithoutUpdate().set(NpcElitePlanRecord.PLAN_MEMORY_KEY, NpcTestPlans.GAZE);

        NpcFleetPlan fleetPlan = NpcFleetPlan.of(fleet);

        assertEquals(NpcTestPlans.GAZE, fleetPlan.plan().id());
        assertEquals("beam_anchor", fleetPlan.slotFor(beamCruiser).slotId());
        assertEquals("line_holder", fleetPlan.slotFor(gunDestroyer).slotId());
        assertNull(fleetPlan.slotFor(freighter));
        assertEquals(NpcTestPlans.GAZE, fleetPlan.planIdFor(beamCruiser));
    }

    @Test
    void aShipsStoredSlotWinsOverTheFleetsAssignment() {
        FleetMemberAPI beamCruiser = member("beam_cruiser", HullSize.CRUISER, WeaponType.ENERGY);
        NpcShipSlot.store(beamCruiser.getVariant(), NpcTestPlans.GAZE, "line_holder", "ballistic_brawler");
        CampaignFleetAPI fleet = TestFleet.fleet().faction("hegemony").members(beamCruiser).build();
        fleet.getMemoryWithoutUpdate().set(NpcElitePlanRecord.PLAN_MEMORY_KEY, NpcTestPlans.LINE);

        NpcFleetPlan fleetPlan = NpcFleetPlan.of(fleet);

        assertEquals(NpcTestPlans.LINE, fleetPlan.plan().id());
        assertSame(NpcBuildPlans.byId(NpcTestPlans.GAZE).slot("line_holder"), fleetPlan.slotFor(beamCruiser).slot());
        assertEquals("ballistic_brawler", fleetPlan.slotFor(beamCruiser).buildId());
        assertEquals(NpcTestPlans.GAZE, fleetPlan.planIdFor(beamCruiser));
    }

    @Test
    void aSlotRememberedInFleetMemoryOutlastsItsVariantTagAndTheFleetsOwnAssignment() {
        FleetMemberAPI beamCruiser = member("beam_cruiser", HullSize.CRUISER, WeaponType.ENERGY);
        CampaignFleetAPI fleet = TestFleet.fleet().faction("hegemony").members(beamCruiser).build();
        fleet.getMemoryWithoutUpdate().set(NpcElitePlanRecord.PLAN_MEMORY_KEY, NpcTestPlans.LINE);
        NpcSlotBuild lineHolder = NpcBuildPlans.byId(NpcTestPlans.GAZE).slot("line_holder").with(NpcShipBuilds.byId("ballistic_brawler"));
        NpcShipSlot.remember(fleet.getMemoryWithoutUpdate(), beamCruiser, NpcTestPlans.GAZE, lineHolder);

        NpcFleetPlan fleetPlan = NpcFleetPlan.of(fleet);

        assertEquals("line_holder", fleetPlan.slotFor(beamCruiser).slotId());
        assertEquals("ballistic_brawler", fleetPlan.slotFor(beamCruiser).buildId());
        assertEquals(NpcTestPlans.GAZE, fleetPlan.planIdFor(beamCruiser));
    }

    @Test
    void aFleetWithoutAPlanAssignsNothing() {
        FleetMemberAPI beamCruiser = member("beam_cruiser", HullSize.CRUISER, WeaponType.ENERGY);
        CampaignFleetAPI fleet = TestFleet.fleet().faction("some_modded_faction").members(beamCruiser).build();

        NpcFleetPlan fleetPlan = NpcFleetPlan.of(fleet);

        assertSame(NpcFleetPlan.NONE, fleetPlan);
        assertNull(fleetPlan.slotFor(beamCruiser));
        assertEquals(Map.of(), NpcFleetPlan.assign(new NpcBuildPlan("empty", List.of()), List.of(beamCruiser), 1L, (buildaround, hullSpec) -> true));
    }

    @Test
    void aShipCountsOnlyTheWeaponGroupsItsTemplateVariantCarriesAndAnEmptyTemplateCountsItsHull() {
        WeaponSpecAPI pilum = TestWeaponSpec.weapon("pilum").type(WeaponType.MISSILE).size(WeaponSize.MEDIUM).build();
        WeaponSpecAPI vulcan = TestWeaponSpec.weapon("vulcan").type(WeaponType.BALLISTIC).hints(AIHints.PD).build();
        game.weapons(pilum, vulcan);
        ShipHullSpecAPI carrierHull = TestHullSpec.hullSpec("carrier").hullSize(HullSize.CRUISER).fighterBays(3)
                .weaponSlots(TestWeaponSlot.slot("WS1").type(WeaponType.BALLISTIC).build(), TestWeaponSlot.slot("WS2").type(WeaponType.BALLISTIC).build(),
                        TestWeaponSlot.slot("WS3").type(WeaponType.MISSILE).size(WeaponSize.MEDIUM).build())
                .build();
        FleetMemberAPI pureCarrier = TestMember.member("pure_carrier")
                .variant(TestVariant.variant().hullSpec(carrierHull).wings("talon_wing").weapon("WS1", vulcan).weapon("WS3", pilum).build()).build();
        FleetMemberAPI emptyTemplate = TestMember.member("empty_template").hullSpec(carrierHull).build();

        NpcPlanHull pureCarrierHull = NpcPlanHull.of(pureCarrier);

        assertEquals(0f, pureCarrierHull.mountShare(NpcWeaponFamily.BALLISTIC));
        assertTrue(pureCarrierHull.mountShare(NpcWeaponFamily.MISSILE) > 0f);
        assertEquals(1f, pureCarrierHull.mountShare(NpcWeaponFamily.STRIKECRAFT));
        assertTrue(NpcPlanHull.of(emptyTemplate).mountShare(NpcWeaponFamily.BALLISTIC) > 0f);
    }

    private static FleetMemberAPI member(String memberId, HullSize hullSize, WeaponType mountType) {
        ShipHullSpecAPI hullSpec = TestHullSpec.hullSpec("hull_" + memberId).hullSize(hullSize).suppliesToRecover(10f)
                .weaponSlots(TestWeaponSlot.slot("WS1").type(mountType).size(WeaponSize.MEDIUM).build(),
                        TestWeaponSlot.slot("WS2").type(mountType).size(WeaponSize.MEDIUM).build())
                .build();
        return TestMember.member(memberId).hullSpec(hullSpec).build();
    }
}
