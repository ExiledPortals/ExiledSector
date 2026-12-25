package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.TestCsv;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.npc.scoring.NpcSynergies;
import exiledsector.skills.npc.record.NpcTreeTag;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.skills.tags.WeaponKind;
import org.json.JSONArray;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.Set;

import static exiledsector.skills.TestTrees.node;
import static exiledsector.skills.TestTrees.registered;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcFleetGrantTest {

    private static final ShipProfile BALLISTIC_FRIGATE =
            ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.FRONT).weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();
    private static final String ROOT = "root";
    private static final int SYNERGY_SEEDS = 40;

    private static SkillType registerType(SkillType.Builder builder) {
        return registered(builder.build());
    }

    private static void small(String id, String... connectedTo) {
        node(id, registerType(type(id + "_type", SkillTier.SMALL)), connectedTo);
    }

    private static void root() {
        node(ROOT, registerType(type("root_type", SkillTier.ROOT)));
    }

    private static NpcTreeBuild generate(int nodeCount, String... grantedNodeIds) {
        return NpcSkillTreeBuilder.generate(NpcBuildRequestFixture.of(BALLISTIC_FRIGATE, nodeCount).grantedNodeIds(List.of(grantedNodeIds)).build(),
                new Random(1L));
    }

    @Test
    void aGrantedVolumeNotableCountsAsTakenSoTheTreeLeansTowardsItsSynergies() throws Exception {
        root();
        small("sensor_strength", ROOT);
        small("other", ROOT);
        SkillTree.register(TestTrees.unregistered("picket", registerType(type("league_picket_targeting", SkillTier.NOTABLE)), List.of("persean_league")));
        TestCsv.load("from", NpcSynergies.DATA_PATH, new JSONArray("[{\"from\": \"league_picket_targeting\", \"to\": \"sensor_strength_type\","
                + " \"weight\": \"3\"}]"), NpcSynergies::load);
        int sensorsWithGrant = 0;
        int sensorsWithout = 0;

        for (long seed = 0; seed < SYNERGY_SEEDS; seed++) {
            NpcTreeBuild granted = NpcSkillTreeBuilder.generate(NpcBuildRequestFixture.of(BALLISTIC_FRIGATE, 1).grantedNodeIds(List.of("picket")).build(),
                    new Random(seed));
            NpcTreeBuild ungranted = NpcSkillTreeBuilder.generate(NpcBuildRequestFixture.of(BALLISTIC_FRIGATE, 1).build(), new Random(seed));
            assertTrue(granted.steps().contains(new NpcBuildStep("picket", NpcBuildStep.GRANTED)));
            sensorsWithGrant += granted.shipData().isAllocated("sensor_strength") ? 1 : 0;
            sensorsWithout += ungranted.shipData().isAllocated("sensor_strength") ? 1 : 0;
        }

        assertTrue(sensorsWithGrant > sensorsWithout, sensorsWithGrant + " with the grant, " + sensorsWithout + " without");
    }

    @Test
    void aGrantedNodeIsFreeAndTheBuilderDoesNotPathOutOfIt() {
        root();
        small("a1", ROOT);
        small("a2", "a1");
        small("a3", "a2");
        node("granted", registerType(type("granted_type", SkillTier.NOTABLE)), "beyond");
        small("beyond", "granted");

        ShipSkillData shipData = generate(2, "granted").shipData();

        assertTrue(shipData.isFleetGranted("granted"));
        assertTrue(shipData.isAllocated("a1") && shipData.isAllocated("a2"));
        assertFalse(shipData.isAllocated("beyond"));
        assertEquals(3, ShipTrees.usedNodeSlots(shipData));
    }

    @Test
    void aGrantedNodeOnTheBuildersPathIsTakenOnceAndBridgesOnward() {
        root();
        small("a1", ROOT);
        node("granted", registerType(type("granted_type", SkillTier.SMALL)), "a1", "a2");
        small("a2", "granted");

        ShipSkillData shipData = generate(2, "granted").shipData();

        assertEquals(List.of(ROOT, "granted", "a1", "a2"), List.copyOf(shipData.getAllocatedNodeIds()));
        assertEquals(3, ShipTrees.usedNodeSlots(shipData));
    }

    @Test
    void theBuilderAvoidsNodesThatConflictWithAGrant() {
        root();
        node("rival", registerType(type("rival_type", SkillTier.NOTABLE)), ROOT);
        node("granted", registerType(type("granted_type", SkillTier.NOTABLE).exclusiveSkillTypeIds(List.of("rival_type"))));

        ShipSkillData shipData = generate(1, "granted").shipData();

        assertTrue(shipData.isFleetGranted("granted"));
        assertFalse(shipData.isAllocated("rival"));
    }

    @Test
    void aGrantTheHullCannotTakeIsSkipped() {
        root();
        small("a1", ROOT);
        node("granted", registerType(type("granted_type", SkillTier.NOTABLE).requiredHullSizes(List.of(HullSize.CAPITAL_SHIP))));

        NpcTreeBuild build = generate(1, "granted");

        assertFalse(build.shipData().isAllocated("granted"));
        assertTrue(build.steps().contains(new NpcBuildStep("granted", NpcBuildStep.GRANT_SKIPPED)));
    }

    @Test
    void theTreeTagKeepsGrantsAndTheNodesBridgedThroughThem() {
        root();
        small("a1", ROOT);
        node("granted", registerType(type("granted_type", SkillTier.SMALL)), "a1", "a2");
        small("a2", "granted");
        String tag = NpcTreeTag.encode(generate(2, "granted").shipData(), null);

        ShipSkillData decoded = NpcTreeTag.decode(tag);

        assertTrue(decoded.isFleetGranted("granted"));
        assertTrue(decoded.isAllocated("a1") && decoded.isAllocated("a2"));
        assertEquals(2, NpcTreeTag.allocatedNodeCount(tag));
    }

    @Test
    void droppingGrantsReleasesThemAndTheNodesBridgedThroughThem() {
        root();
        small("a1", ROOT);
        node("granted", registerType(type("granted_type", SkillTier.SMALL)), "a1", "a2");
        small("a2", "granted");
        ShipSkillData shipData = generate(2, "granted").shipData();

        List<String> released = ShipTrees.dropFleetGrants(shipData);

        assertEquals(Set.of("granted", "a2"), Set.copyOf(released));
        assertEquals(List.of(ROOT, "a1"), List.copyOf(shipData.getAllocatedNodeIds()));
    }
}
