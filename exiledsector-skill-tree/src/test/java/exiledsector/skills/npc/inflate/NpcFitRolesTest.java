package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.TestCsv;
import exiledsector.skills.npc.role.NpcFleetDoctrine;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.scoring.NpcMobility;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.testkit.TestMember;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcFitRolesTest {

    private static final ShipProfile FRIGATE = ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.FRONT).build();
    private static final int ROLLS = 2000;

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.load("role", NpcRoles.DATA_PATH, new JSONArray("["
                + "{\"role\": \"brawler\", \"focus\": \"close_range:2\", \"fit\": \"small_hull:1\"},"
                + "{\"role\": \"artillery\", \"focus\": \"long_range:2\", \"fit\": \"large_hull:1\"},"
                + "{\"role\": \"support\", \"focus\": \"anti_fighter:2\", \"fit\": \"small_hull:1\"},"
                + "{\"role\": \"skirmisher\", \"focus\": \"mobility:2;close_range:1\", \"fit\": \"small_hull:1\"}]"), NpcRoles::load);
    }

    @Test
    void theFitRoleComesFromRolesTheTemplateFitsLeanedByTheDoctrine() {
        Random random = new Random(5L);
        Map<String, Integer> counts = new HashMap<>();
        for (int roll = 0; roll < ROLLS; roll++) {
            counts.merge(NpcFitRoles.choose(FRIGATE, NpcWeaponShare.NONE, false, Map.of("support", 4f), random), 1, Integer::sum);
        }

        assertEquals(0, counts.getOrDefault("artillery", 0));
        assertTrue(counts.get("support") > 2 * counts.get("brawler"));
    }

    @Test
    void aFastHullLeansAwayFromRolesLedByMobility() {
        Map<String, Integer> slowCounts = new HashMap<>();
        Map<String, Integer> fastCounts = new HashMap<>();
        Random slowRandom = new Random(5L);
        Random fastRandom = new Random(5L);
        for (int roll = 0; roll < ROLLS; roll++) {
            slowCounts.merge(NpcFitRoles.choose(FRIGATE, NpcWeaponShare.NONE, false, Map.of(), slowRandom), 1, Integer::sum);
            fastCounts.merge(NpcFitRoles.choose(FRIGATE, NpcWeaponShare.NONE, true, Map.of(), fastRandom), 1, Integer::sum);
        }

        assertTrue(fastCounts.get("skirmisher") * 2 < slowCounts.get("skirmisher"), slowCounts + " " + fastCounts);
        assertTrue(fastCounts.get("brawler") > slowCounts.get("brawler"), slowCounts + " " + fastCounts);
        NpcRole skirmisher = NpcRoles.byId("skirmisher");
        assertEquals(NpcMobility.FAST_HULL_FRACTION * skirmisher.fitFor(FRIGATE, NpcWeaponShare.NONE),
                skirmisher.fitFor(FRIGATE, NpcWeaponShare.NONE, true), 1e-6);
        assertEquals(NpcRoles.byId("brawler").fitFor(FRIGATE, NpcWeaponShare.NONE), NpcRoles.byId("brawler").fitFor(FRIGATE, NpcWeaponShare.NONE, true));
    }

    @Test
    void aShipsFitRoleIsRolledOnceAndKeptForEveryReinflation() {
        MemoryAPI fleetMemory = new Memory();
        FleetMemberAPI member = TestMember.member("m1").build();

        String first = NpcFitRoles.roleFor(fleetMemory, member, FRIGATE, NpcWeaponShare.NONE, NpcFleetDoctrine.NONE, new Random(1L));
        for (long seed = 2L; seed < 40L; seed++) {
            assertEquals(first, NpcFitRoles.roleFor(fleetMemory, member, FRIGATE, NpcWeaponShare.NONE, NpcFleetDoctrine.NONE, new Random(seed)));
        }
        assertEquals(first, NpcFitRoles.stored(fleetMemory, member));
    }

    @Test
    void aShipWithoutAStoredFitRoleHasNone() {
        assertNull(NpcFitRoles.stored(new Memory(), TestMember.create()));
        assertNull(NpcFitRoles.stored(null, TestMember.create()));
    }
}
