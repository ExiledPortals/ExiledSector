package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.TestCsv;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcSupplements;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcRoleChoiceTest {

    private static final ShipProfile FRIGATE = ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.FRONT).build();
    private static final int BUDGET = 20;
    private static final int SEEDS = 60;

    @BeforeEach
    void loadRoles() throws Exception {
        TestCsv.load("role", NpcRoles.DATA_PATH, new JSONArray("["
                + "{\"role\": \"brawler\", \"focus\": \"close_range:2\", \"fit\": \"small_hull:1\"},"
                + "{\"role\": \"raider\", \"focus\": \"long_range:2\", \"fit\": \"small_hull:1\"},"
                + "{\"role\": \"artillery\", \"focus\": \"long_range:2\", \"fit\": \"large_hull:1\"}]"), NpcRoles::load);
    }

    private static List<String> primaryRolesOver(String fitRoleId, Map<String, Float> roleBias) {
        List<String> chosen = new ArrayList<>();
        for (long seed = 0; seed < SEEDS; seed++) {
            NpcBuildRequest request = NpcBuildRequestFixture.of(FRIGATE, BUDGET).build();
            NpcBuildContext context = new NpcBuildContext(request, NpcTreeRoots.emptyTree(), new Random(seed));
            NpcNodeBudget budget = new NpcNodeBudget(context, BUDGET, request.freedOp());
            NpcNodeScoring scoring = new NpcNodeScoring(context, budget, new NpcFactionVolume(context, budget, request), request);
            context.installIdentity(NpcBuildIdentity.focusOf(NpcWeaponShare.NONE, new NpcHullFrame(false, false, 0, false))
                    .withRole(null, FRIGATE, false, new Random(seed), NpcSupplements.Source.NO_GAPS));
            NpcRole primary = new NpcRoleChoice(context, budget, scoring, new NpcFactionVolume(context, budget, request), roleBias, fitRoleId)
                    .choosePrimary(false);
            chosen.add(primary == null ? null : primary.id());
        }
        return chosen;
    }

    @Test
    void theRoleTheWeaponsWereFittedForBecomesTheTreesPrimaryRole() {
        assertEquals(Set.of("raider"), Set.copyOf(primaryRolesOver("raider", Map.of("brawler", 40f))));
        assertEquals(Set.of("brawler"), Set.copyOf(primaryRolesOver("brawler", Map.of())));
        assertTrue(Set.copyOf(primaryRolesOver(null, Map.of("brawler", 40f))).contains("brawler"));
    }

    @Test
    void aFitRoleTheShipCannotTakeFallsBackToTheUsualChoice() {
        Map<String, Float> leanToBrawlers = Map.of("brawler", 40f);
        List<String> usualChoice = primaryRolesOver(null, leanToBrawlers);

        assertEquals(usualChoice, primaryRolesOver("artillery", leanToBrawlers));
        assertEquals(usualChoice, primaryRolesOver("unknown_role", leanToBrawlers));
        assertTrue(Set.of("brawler", "raider").containsAll(usualChoice), usualChoice.toString());
    }
}
