package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.npc.identity.NpcBuildIdentity.Frame;
import exiledsector.skills.npc.role.NpcFleetDoctrine;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class NpcShipJobsTest {

    private static final int ROLLS = 400;
    private static final NpcFleetDoctrine ARTILLERY_DOCTRINE = new NpcFleetDoctrine("artillery");
    private static final NpcFleetDoctrine CARRIER_DOCTRINE = new NpcFleetDoctrine("carrier");

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void loadRoles() throws Exception {
        TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, ProjectFiles.csvRows(NpcRoles.DATA_PATH));
        NpcRoles.load();
    }

    private static FleetMemberAPI ship(String memberId, HullSize hullSize) {
        return TestMember.member(memberId).shipName("ISS " + memberId).hullId("hull_" + hullSize.name().toLowerCase()).hullSize(hullSize).build();
    }

    private static String assigned(FleetMemberAPI member, List<FleetMemberAPI> fleet, Frame frame, NpcFleetDoctrine doctrine) {
        return NpcShipJobs.assign(member, fleet, frame, doctrine, new Random(1L));
    }

    @Test
    void theFlagshipAndTheLargestHullsAnchorAndSmallHullsEscortThem() {
        FleetMemberAPI flagship = TestMember.member("flag").hullSize(HullSize.DESTROYER).flagship().build();
        FleetMemberAPI cruiser = ship("cruiser", HullSize.CRUISER);
        FleetMemberAPI secondCruiser = ship("cruiser_2", HullSize.CRUISER);
        FleetMemberAPI destroyer = ship("destroyer", HullSize.DESTROYER);
        FleetMemberAPI frigate = ship("frigate", HullSize.FRIGATE);
        List<FleetMemberAPI> fleet = List.of(flagship, cruiser, secondCruiser, destroyer, frigate);

        assertEquals(NpcShipJobs.ANCHOR, assigned(flagship, fleet, Frame.GUNSHIP, NpcFleetDoctrine.NONE));
        assertEquals(NpcShipJobs.ANCHOR, assigned(cruiser, fleet, Frame.GUNSHIP, ARTILLERY_DOCTRINE));
        assertEquals(NpcShipJobs.ANCHOR, assigned(secondCruiser, fleet, Frame.BATTLECARRIER, ARTILLERY_DOCTRINE));
        assertEquals(NpcShipJobs.ESCORT, assigned(destroyer, fleet, Frame.GUNSHIP, ARTILLERY_DOCTRINE));
        assertEquals(NpcShipJobs.ESCORT, assigned(frigate, fleet, Frame.GUNSHIP, NpcFleetDoctrine.NONE));
    }

    @Test
    void pureCarriersTakeTheCarrierJobEvenAsFlagship() {
        FleetMemberAPI carrier = TestMember.member("carrier").hullSize(HullSize.CRUISER).flagship().build();
        FleetMemberAPI frigate = ship("frigate", HullSize.FRIGATE);

        assertEquals(NpcShipJobs.PURE_CARRIER, assigned(carrier, List.of(carrier, frigate), Frame.PURE_CARRIER, NpcFleetDoctrine.NONE));
        assertEquals(NpcShipJobs.PURE_CARRIER, assigned(frigate, List.of(carrier, frigate), Frame.PURE_CARRIER, NpcFleetDoctrine.NONE));
    }

    @Test
    void withoutLargeHullsTheDoctrineShiftsTheRestBetweenTheLineAndItsOwnJob() {
        List<FleetMemberAPI> fleet = List.of(ship("destroyer", HullSize.DESTROYER), ship("frigate", HullSize.FRIGATE));
        Map<String, Integer> artilleryFleetJobs = new HashMap<>();
        Map<String, Integer> carrierFleetJobs = new HashMap<>();
        Random random = new Random(3L);
        for (int roll = 0; roll < ROLLS; roll++) {
            FleetMemberAPI member = fleet.get(roll % fleet.size());
            artilleryFleetJobs.merge(NpcShipJobs.assign(member, fleet, Frame.BATTLECARRIER, ARTILLERY_DOCTRINE, random), 1, Integer::sum);
            carrierFleetJobs.merge(NpcShipJobs.assign(member, fleet, Frame.GUNSHIP, CARRIER_DOCTRINE, random), 1, Integer::sum);
        }

        assertEquals(Set.of("artillery", NpcShipJobs.LINE), artilleryFleetJobs.keySet());
        assertTrue(artilleryFleetJobs.get("artillery") > artilleryFleetJobs.get(NpcShipJobs.LINE), artilleryFleetJobs.toString());
        assertEquals(Map.of(NpcShipJobs.LINE, ROLLS), carrierFleetJobs);
        assertEquals(NpcShipJobs.LINE, assigned(fleet.get(0), fleet, Frame.GUNSHIP, NpcFleetDoctrine.NONE));
    }

    @Test
    void aShipsJobIsAssignedOnceFromTheRouteSeedAndKept() {
        List<String> firstJobs = jobsOf(routeFleet("a"));
        List<String> secondJobs = jobsOf(routeFleet("b"));
        CampaignFleetAPI reassigned = routeFleet("c");
        List<String> thirdJobs = jobsOf(reassigned);

        assertEquals(Set.of("artillery", NpcShipJobs.LINE), Set.copyOf(firstJobs));
        assertEquals(firstJobs, secondJobs);
        assertEquals(firstJobs, thirdJobs);
        assertEquals(thirdJobs, jobsOf(reassigned));
        FleetMemberAPI firstMember = reassigned.getFleetData().getMembersListCopy().get(0);
        assertEquals(thirdJobs.get(0), NpcShipJobs.stored(reassigned.getMemoryWithoutUpdate(), firstMember));
    }

    private CampaignFleetAPI routeFleet(String memberIdPrefix) {
        game.sector();
        List<FleetMemberAPI> members = new ArrayList<>();
        for (int index = 0; index < 8; index++) {
            members.add(TestMember.member(memberIdPrefix + index).shipName("ISS Ship " + index).hullId("hammerhead").hullSize(HullSize.DESTROYER).build());
        }
        CampaignFleetAPI fleet = TestFleet.fleet().faction("hegemony").members(members.toArray(FleetMemberAPI[]::new)).build();
        when(fleet.getId()).thenReturn("fleet_" + memberIdPrefix);
        fleet.getMemoryWithoutUpdate().set(NpcElitePlanRecord.SEED_MEMORY_KEY, "route7");
        return fleet;
    }

    private static List<String> jobsOf(CampaignFleetAPI fleet) {
        List<String> jobs = new ArrayList<>();
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            jobs.add(NpcShipJobs.jobFor(fleet, member, ARTILLERY_DOCTRINE));
        }
        return jobs;
    }
}
