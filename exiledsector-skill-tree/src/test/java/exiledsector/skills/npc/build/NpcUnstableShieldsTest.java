package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.TestCsv;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.TestTrees;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.scoring.NpcSynergies;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.ship.NpcWeaponShare.FittedWeapon;
import exiledsector.skills.npc.ship.NpcWeaponShare.WingShares;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.skills.tags.WeaponKind;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static exiledsector.skills.TestTrees.registered;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcUnstableShieldsTest {

    private static final String ROOT = "root";
    private static final String UNSTABLE_SHIELDS_NODE = "unstable_node";
    private static final String RIVAL_SHIELD_NODE = "rival_node";
    private static final ShipProfile LIGHTLY_ARMOURED_CRUISER = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).baseArmor(300f)
            .weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();
    private static final ShipProfile HEAVILY_ARMOURED_CRUISER = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).baseArmor(2000f)
            .weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();
    private static final NpcWeaponShare CANNONS = NpcWeaponShare.of(List.of(
            new FittedWeapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.KINETIC),
            new FittedWeapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.HIGH_EXPLOSIVE)), WingShares.NONE);
    private static final NpcHullFrame GUNSHIP_FRAME = new NpcHullFrame(false, false, 0, false);
    private static final int SEEDS = 40;
    private static final int NODE_COUNT = 2;

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.load("type", NpcNodeTags.DATA_PATH, NpcCohesionData.rows(NpcNodeTags.DATA_PATH), NpcNodeTags::load);
        TestCsv.load("from", NpcSynergies.DATA_PATH, NpcCohesionData.rows(NpcSynergies.DATA_PATH), NpcSynergies::load);
        SkillTree.register(TestTrees.unregistered(ROOT, registered(type("root_type", SkillTier.ROOT).build())));
        shieldNotable(UNSTABLE_SHIELDS_NODE, "unstable_shields");
        shieldNotable(RIVAL_SHIELD_NODE, "accelerated_shields");
    }

    private static void shieldNotable(String nodeId, String typeId) {
        String pathNodeId = nodeId + "_path";
        SkillTree.register(TestTrees.unregistered(pathNodeId, registered(type(pathNodeId + "_type", SkillTier.SMALL).build()), ROOT));
        SkillTree.register(TestTrees.unregistered(nodeId, registered(type(typeId, SkillTier.NOTABLE).tags(List.of("shield", "req_shields")).build()),
                pathNodeId));
    }

    private static NpcTreeBuild generate(ShipProfile profile, long seed) {
        NpcBuildRequest request = NpcBuildRequestFixture.of(profile, NODE_COUNT).build().withFleetBuild(CANNONS, null).withHullFrame(GUNSHIP_FRAME);
        return NpcSkillTreeBuilder.generate(request, new Random(seed));
    }

    @Test
    void aBuildDefendingWithShieldsAloneNeverTakesUnstableShields() {
        for (long seed = 1; seed <= SEEDS; seed++) {
            NpcTreeBuild build = generate(LIGHTLY_ARMOURED_CRUISER, seed);

            assertEquals(Set.of(NpcDefenceLayer.SHIELD), build.identity().layers(), "seed " + seed);
            assertFalse(build.shipData().isAllocated(UNSTABLE_SHIELDS_NODE), "seed " + seed + ": " + build.steps());
            assertTrue(build.shipData().isAllocated(RIVAL_SHIELD_NODE), "seed " + seed + ": " + build.steps());
        }
    }

    @Test
    void shieldedBuildsDefendingWithArmourTakeUnstableShieldsMoreOftenThanAnEquallyCloseShieldNotable() {
        int unstableShieldsTaken = 0;
        int rivalTaken = 0;
        for (long seed = 1; seed <= SEEDS; seed++) {
            NpcTreeBuild build = generate(HEAVILY_ARMOURED_CRUISER, seed);
            if (build.identity().layers().contains(NpcDefenceLayer.ARMOUR)) {
                unstableShieldsTaken += build.shipData().isAllocated(UNSTABLE_SHIELDS_NODE) ? 1 : 0;
                rivalTaken += build.shipData().isAllocated(RIVAL_SHIELD_NODE) ? 1 : 0;
            }
        }

        assertTrue(unstableShieldsTaken > rivalTaken, "unstable shields " + unstableShieldsTaken + ", rival " + rivalTaken);
    }

    @Test
    void unstableShieldsFeedsThePlainArmourNodes() {
        Map<String, Float> fed = NpcSynergies.fedBy("unstable_shields");

        assertEquals(Map.of("armor", 1.5f, "heavy_armor", 2f, "armored_weapon_mounts", 1.5f, "integrated_armor", 2f), fed);
    }
}
