package exiledsector.skills.npc.elite;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.skills.npc.elitefleet.NpcElitePlans;
import exiledsector.skills.npc.grant.NpcGrantAuras;
import exiledsector.skills.npc.plan.NpcBuildPlan;
import exiledsector.skills.npc.plan.NpcBuildPlans;
import exiledsector.skills.npc.plan.NpcBuildaround;
import exiledsector.skills.npc.plan.NpcBuildarounds;
import exiledsector.skills.npc.plan.NpcPlanSlot;
import exiledsector.skills.npc.plan.NpcShipBuilds;
import exiledsector.skills.npc.plan.NpcSlots;
import exiledsector.skills.npc.plan.NpcWeightedBuildaround;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.tags.RealThemeTags;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class NpcEliteAuraDataTest {

    private static final int SEEDS = 50;

    @BeforeEach
    void loadShippedPlans() throws Exception {
        RealThemeTags.load();
        TestEliteAuras.register();
        TestCsv.load("role", NpcRoles.DATA_PATH, ProjectFiles.csvRows(NpcRoles.DATA_PATH), NpcRoles::load);
        TestCsv.load(NpcElitePlans.PLAN_COLUMN, NpcElitePlans.DATA_PATH, ProjectFiles.csvRows(NpcElitePlans.DATA_PATH), NpcElitePlans::load);
        NpcShipBuilds.register(ProjectFiles.csvRows(NpcShipBuilds.DATA_PATH));
        NpcBuildarounds.register(ProjectFiles.csvRows(NpcBuildarounds.DATA_PATH));
        NpcSlots.register(ProjectFiles.csvRows(NpcSlots.DATA_PATH));
        NpcBuildPlans.register(ProjectFiles.csvRows(NpcBuildPlans.DATA_PATH));
    }

    @Test
    void elitePlansAndBuildaroundsNameOnlyAuraHullItemsAndEveryPlanNamesSome() {
        Set<String> unknownItems = new TreeSet<>();
        for (NpcElitePlan elitePlan : NpcElitePlans.all()) {
            assertFalse(elitePlan.auraWeights().isEmpty(), elitePlan.id());
            unknownItems.addAll(elitePlan.auraWeights().keySet());
        }
        NpcBuildarounds.all().forEach(buildaround -> unknownItems.addAll(buildaround.auraRule().auraWeights().keySet()));
        unknownItems.removeIf(NpcGrantAuras::available);

        assertEquals(Set.of(), unknownItems);
    }

    @Test
    void everyAuraBuildaroundReachesItsAuraCountUnderTheReservationCapInEachPlanThatUsesIt() {
        Set<String> shortBuildarounds = new TreeSet<>();
        for (NpcBuildPlan buildPlan : NpcBuildPlans.all()) {
            Map<String, Float> planAuras = NpcElitePlans.byId(buildPlan.id()).auraWeights();
            for (NpcPlanSlot slot : buildPlan.slots()) {
                for (NpcWeightedBuildaround weighted : slot.buildarounds()) {
                    NpcBuildaround buildaround = weighted.buildaround();
                    if (buildaround.auraRule().grantsAuras() && !alwaysReachesItsAuraCount(buildaround, planAuras)) {
                        shortBuildarounds.add(buildPlan.id() + " " + buildaround.id());
                    }
                }
            }
        }

        assertEquals(Set.of(), shortBuildarounds);
    }

    private static boolean alwaysReachesItsAuraCount(NpcBuildaround buildaround, Map<String, Float> planAuras) {
        List<NpcEliteShips.AuraCandidate> ships = List.of(new NpcEliteShips.AuraCandidate("ship", HullSize.CRUISER, buildaround));
        for (int seed = 0; seed < SEEDS; seed++) {
            List<String> auras = NpcEliteShips.pickAuras(ships, planAuras, Set.of(), NpcGrantAuras::available, NpcEliteShips.AURA_ITEM_RESERVATION,
                    new Random(seed)).getOrDefault("ship", List.of());
            if (auras.size() < buildaround.auraRule().auraCount()) {
                return false;
            }
        }
        return true;
    }
}
