package exiledsector.skills.npc.role;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.TestCsv;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.skills.tags.WeaponKind;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcFleetDoctrineTest {

    private static final ShipProfile FRIGATE = ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.FRONT).weaponKinds(Set.of(WeaponKind.BALLISTIC))
            .build();
    private static final int ROLLS = 2000;

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.load("role", NpcRoles.DATA_PATH, new JSONArray("["
                + "{\"role\": \"brawler\", \"focus\": \"close_range:2\", \"fit\": \"small_hull:1\", \"complements\": \"artillery\", \"intents\": \"push\"},"
                + "{\"role\": \"artillery\", \"focus\": \"long_range:2\", \"fit\": \"large_hull:1\"},"
                + "{\"role\": \"support\", \"focus\": \"anti_fighter:2\", \"fit\": \"small_hull:0.1\"}]"), NpcRoles::load);
    }

    private static Map<String, Integer> rollCounts(ShipProfile flagship, String commanderIntent) {
        Random random = new Random(7L);
        Map<String, Integer> counts = new HashMap<>();
        NpcWeaponShare weapons = flagship == null ? NpcWeaponShare.NONE : NpcWeaponShare.presenceOf(flagship.weaponKinds());
        for (int i = 0; i < ROLLS; i++) {
            counts.merge(NpcFleetDoctrine.roll(flagship, weapons, List.of(), commanderIntent, random).doctrineRoleId(), 1, Integer::sum);
        }
        return counts;
    }

    @Test
    void theDoctrineComesFromRolesTheFlagshipFits() {
        Map<String, Integer> counts = rollCounts(FRIGATE, null);

        assertEquals(0, counts.getOrDefault("artillery", 0));
        assertTrue(counts.get("brawler") > counts.get("support"));
    }

    @Test
    void theCommanderIntentLeansTheDoctrine() {
        Map<String, Integer> counts = rollCounts(null, "push");

        assertTrue(counts.get("brawler") > counts.get("artillery"));
        assertTrue(counts.get("brawler") > counts.get("support"));
    }

    @Test
    void theFleetThemeLeansTheDoctrine() {
        Random random = new Random(5L);
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < ROLLS; i++) {
            NpcFleetDoctrine doctrine = NpcFleetDoctrine.roll(null, NpcWeaponShare.NONE, List.of(), null, Map.of("support", 20f), random);
            counts.merge(doctrine.doctrineRoleId(), 1, Integer::sum);
        }

        assertTrue(counts.get("support") > counts.get("brawler") + counts.get("artillery"));
    }

    @Test
    void theFlagshipBuildsTheDoctrineAtFullBias() {
        NpcFleetDoctrine doctrine = new NpcFleetDoctrine("brawler");

        assertEquals(Map.of("brawler", NpcFleetDoctrine.FLAGSHIP_DOCTRINE_BIAS), doctrine.roleBiasFor(true, new Random(1L)));
    }

    @Test
    void escortsMostlyFollowTheDoctrineAndSometimesComplementIt() {
        NpcFleetDoctrine doctrine = new NpcFleetDoctrine("brawler");
        Map<String, Float> complement = Map.of("artillery", NpcFleetDoctrine.COMPLEMENT_BIAS, "support", NpcFleetDoctrine.COMPLEMENT_BIAS);
        Random random = new Random(3L);
        int complementing = 0;
        for (int i = 0; i < ROLLS; i++) {
            Map<String, Float> bias = doctrine.roleBiasFor(false, random);
            if (bias.equals(complement)) {
                complementing++;
            } else {
                assertEquals(Map.of("brawler", NpcFleetDoctrine.ESCORT_DOCTRINE_BIAS), bias);
            }
        }

        float share = complementing / (float) ROLLS;
        assertEquals(NpcFleetDoctrine.COMPLEMENT_CHANCE, share, 0.05f);
    }

    @Test
    void withoutADoctrineNoShipIsBiased() {
        assertTrue(NpcFleetDoctrine.NONE.roleBiasFor(true, new Random(1L)).isEmpty());
        assertTrue(new NpcFleetDoctrine("unknown").roleBiasFor(false, new Random(1L)).isEmpty());
    }
}
