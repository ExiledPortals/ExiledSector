package exiledsector.skills.npc.elitefleet;

import com.fs.starfarer.api.FactoryAPI;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;
import com.fs.starfarer.api.util.ListMap;
import exiledsector.skills.npc.plan.NpcBuildPlans;
import exiledsector.skills.npc.plan.NpcShipBuilds;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSlot;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcEliteRosterTest {

    private static final String GUN_HULL_ID = "eagle";
    private static final String BEAM_HULL_ID = "medusa";
    private static final String BEAM_VARIANT_ID = "medusa_Attack";

    @RegisterExtension
    final TestGame game = new TestGame();

    private ShipHullSpecAPI gunHull;
    private ShipHullSpecAPI beamHull;

    @BeforeEach
    void setUp() throws Exception {
        NpcShipBuilds.register(new JSONArray("[{\"build\": \"beamer\", \"main\": \"beam\", \"range\": \"mid\"},"
                + "{\"build\": \"gunship\", \"main\": \"ballistic\", \"range\": \"mid\"}]"));
        NpcBuildPlans.register(new JSONArray("[{\"plan\": \"strike\", \"slot\": \"strikers\", \"share\": \"0.35-0.6\", \"builds\": \"beamer\"},"
                + "{\"plan\": \"strike\", \"slot\": \"line\", \"share\": \"rest\", \"builds\": \"gunship\"}]"));
        gunHull = hull(GUN_HULL_ID, HullSize.CRUISER, WeaponType.BALLISTIC);
        beamHull = hull(BEAM_HULL_ID, HullSize.CRUISER, WeaponType.ENERGY);
        when(game.settings().getHullSpec(GUN_HULL_ID)).thenReturn(gunHull);
        when(game.settings().getHullSpec(BEAM_HULL_ID)).thenReturn(beamHull);
        ListMap<String> variantIdsByHull = new ListMap<>();
        variantIdsByHull.add(BEAM_HULL_ID, BEAM_VARIANT_ID);
        when(game.settings().getHullIdToVariantListMap()).thenReturn(variantIdsByHull);
        ShipVariantAPI beamVariant = TestVariant.variant().hullVariantId(BEAM_VARIANT_ID).hullSpec(beamHull).build();
        when(beamVariant.isStockVariant()).thenReturn(true);
        when(game.settings().doesVariantExist(BEAM_VARIANT_ID)).thenReturn(true);
        when(game.settings().getVariant(BEAM_VARIANT_ID)).thenReturn(beamVariant);
        FactoryAPI factory = mock(FactoryAPI.class);
        when(factory.createFleetMember(FleetMemberType.SHIP, BEAM_VARIANT_ID))
                .thenAnswer(call -> TestMember.member().hullSize(HullSize.CRUISER).hullSpec(beamHull).variant(beamVariant).build());
        game.global().when(Global::getFactory).thenReturn(factory);
    }

    @Test
    void anEliteFleetShortOfASlotMinimumSwapsItsLeastFittingShipsForKnownHullsAndKeepsFlagshipAndCaptains() {
        PersonAPI captain = mock(PersonAPI.class);
        FleetMemberAPI flagship = TestMember.member("flagship").hullSize(HullSize.CRUISER).hullSpec(gunHull).flagship().build();
        FleetMemberAPI officered = TestMember.member("gun_1").hullSize(HullSize.CRUISER).hullSpec(gunHull).captain(captain).build();
        CampaignFleetAPI fleet = plannedFleet(flagship, officered, gunShip("gun_2"), gunShip("gun_3"));

        NpcEliteRoster.fillSlots(fleet);

        List<FleetMemberAPI> members = fleet.getFleetData().getMembersListCopy();
        assertEquals(4, members.size());
        assertSame(flagship, members.get(0));
        assertEquals(2, members.stream().filter(member -> member.getHullSpec() == beamHull).count());
        assertEquals(1, members.stream().filter(member -> member.getHullSpec() == beamHull && member.getCaptain() == captain).count());
    }

    @Test
    void aCivilianShipIsSwappedForAKnownHullThatTakesASlotEvenWhenEveryMinimumIsMet() {
        FleetMemberAPI flagship = TestMember.member("flagship").hullSize(HullSize.CRUISER).hullSpec(beamHull).flagship().build();
        FleetMemberAPI tanker = TestMember.member("tanker").hullSize(HullSize.CRUISER).hullSpec(gunHull).civilian().build();
        CampaignFleetAPI fleet = plannedFleet(flagship, gunShip("gun_1"), tanker);

        NpcEliteRoster.fillSlots(fleet);

        List<FleetMemberAPI> members = fleet.getFleetData().getMembersListCopy();
        assertEquals(3, members.size());
        assertTrue(members.stream().noneMatch(member -> member == tanker));
        assertEquals(2, members.stream().filter(member -> member.getHullSpec() == beamHull).count());
    }

    @Test
    void anInflatedFleetKeepsItsShips() {
        FleetMemberAPI flagship = TestMember.member("flagship").hullSize(HullSize.CRUISER).hullSpec(gunHull).flagship().build();
        CampaignFleetAPI fleet = plannedFleet(flagship, gunShip("gun_1"), gunShip("gun_2"));
        when(fleet.isInflated()).thenReturn(true);

        NpcEliteRoster.fillSlots(fleet);

        assertEquals(0, fleet.getFleetData().getMembersListCopy().stream().filter(member -> member.getHullSpec() == beamHull).count());
    }

    private CampaignFleetAPI plannedFleet(FleetMemberAPI flagship, FleetMemberAPI... others) {
        game.sector();
        FleetMemberAPI[] members = new FleetMemberAPI[others.length + 1];
        members[0] = flagship;
        System.arraycopy(others, 0, members, 1, others.length);
        CampaignFleetAPI fleet = TestFleet.fleet().faction("hegemony").members(members).build();
        when(fleet.getId()).thenReturn("strike_fleet");
        when(fleet.getFlagship()).thenReturn(flagship);
        FactionAPI faction = fleet.getFaction();
        when(faction.getKnownShips()).thenReturn(Set.of(GUN_HULL_ID, BEAM_HULL_ID));
        fleet.getMemoryWithoutUpdate().set(NpcElitePlanRecord.PLAN_MEMORY_KEY, "strike");
        return fleet;
    }

    private FleetMemberAPI gunShip(String memberId) {
        return TestMember.member(memberId).hullSize(HullSize.CRUISER).hullSpec(gunHull).build();
    }

    private static ShipHullSpecAPI hull(String hullId, HullSize hullSize, WeaponType mountType) {
        return TestHullSpec.hullSpec(hullId).hullSize(hullSize).suppliesToRecover(20f)
                .weaponSlots(TestWeaponSlot.slot("WS1").type(mountType).size(WeaponSize.MEDIUM).build(),
                        TestWeaponSlot.slot("WS2").type(mountType).size(WeaponSize.MEDIUM).build())
                .build();
    }
}
