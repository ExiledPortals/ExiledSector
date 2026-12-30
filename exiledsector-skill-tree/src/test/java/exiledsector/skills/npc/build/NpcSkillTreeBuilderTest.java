package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.npc.ship.NpcFreedOp;
import exiledsector.skills.npc.ship.NpcHullMods;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.skills.tags.WeaponKind;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static exiledsector.skills.TestTrees.registered;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcSkillTreeBuilderTest {

    private static final ShipProfile BALLISTIC_FRIGATE =
            ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.FRONT).weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();
    private static final String ROOT = "root";
    private static final ShipProfile STATION =
            ShipProfileFixture.of(HullSize.CAPITAL_SHIP, ShieldType.NONE).weaponKinds(Set.of(WeaponKind.BALLISTIC)).flagship(true).baseArmor(1600f)
                    .station(true).build();

    @BeforeEach
    void setUp() {
        NpcTestAnchors.install();
    }

    private static SkillNode node(String id, SkillType type, List<String> tags, String... connectedTo) {
        SkillNode node = TestTrees.unregistered(id, type, tags, connectedTo);
        SkillTree.register(node);
        return node;
    }

    private static SkillNode node(String id, SkillType type, String... connectedTo) {
        return node(id, type, List.of(), connectedTo);
    }

    private static void root() {
        node(ROOT, registered(type("root_type", SkillTier.ROOT).build()));
    }

    private static SkillNode small(String id, String... connectedTo) {
        return node(id, registered(type(id + "_type", SkillTier.SMALL).build()), connectedTo);
    }

    private static void chain(String prefix, int length, String from) {
        String previous = from;
        for (int i = 1; i <= length; i++) {
            small(prefix + i, previous);
            previous = prefix + i;
        }
    }

    private static NpcTreeBuild generate(int nodeCount) {
        return generate(nodeCount, null, NpcHullMods.NONE, NpcFreedOp.NONE, 1L);
    }

    private static NpcTreeBuild generate(int nodeCount, String factionVolume, NpcHullMods hullMods, NpcFreedOp freedOp, long seed) {
        return generate(BALLISTIC_FRIGATE, null, nodeCount, factionVolume, hullMods, freedOp, seed);
    }

    private static NpcTreeBuild generate(ShipProfile profile, String designType, int nodeCount, String factionVolume,
                                         NpcHullMods hullMods, NpcFreedOp freedOp, long seed) {
        return NpcSkillTreeBuilder.generate(NpcBuildRequestFixture.of(profile, nodeCount).designType(designType).factionVolume(factionVolume)
                .hullMods(hullMods).freedOp(freedOp).factionAnchorItemId(NpcTestAnchors.idFor(factionVolume)).build(),
                new Random(seed));
    }

    private static List<String> allocated(NpcTreeBuild build) {
        return List.copyOf(build.shipData().getAllocatedNodeIds());
    }

    @Test
    void aTreeGrownOneStepAtATimeMatchesOneGeneratedInOneGo() {
        root();
        chain("a", 6, ROOT);
        chain("b", 6, ROOT);
        NpcBuildRequest request = NpcBuildRequestFixture.of(BALLISTIC_FRIGATE, 8).factionAnchorItemId(NpcTestAnchors.idFor(null)).build();

        NpcSkillTreeBuilder.Growth growth = NpcSkillTreeBuilder.start(request, new Random(7L));
        int steps = 1;
        while (!growth.step()) {
            steps++;
        }
        NpcTreeBuild grown = growth.finish();
        NpcTreeBuild generated = NpcSkillTreeBuilder.generate(request, new Random(7L));

        assertTrue(steps > 8, "steps " + steps);
        assertEquals(allocated(generated), allocated(grown));
        assertEquals(generated.steps(), grown.steps());
    }

    @Test
    void aHullmodWhoseNodeIsOutOfReachIsPutBackAndItsOpIsNotSpent() {
        root();
        chain("n", 5, ROOT);
        node("armor_node", registered(type("armor_node_type", SkillTier.NOTABLE).exclusiveHullModIds(List.of("heavyarmor")).build()), "n5");
        NpcFreedOp freedOp = new NpcFreedOp(2, Map.of("heavyarmor", 2), 60);

        NpcTreeBuild build = generate(2, null, new NpcHullMods(Set.of("heavyarmor"), Set.of()), freedOp, 1L);

        assertTrue(NpcBuildSimulator.convertedHullModIds(build).isEmpty());
        assertTrue(build.steps().stream().anyMatch(step -> step.outcome().equals(NpcBuildStep.HULLMOD_KEPT + "heavyarmor")));
        assertEquals(3, build.shipData().getAllocatedNodeIds().size());
        assertEquals(0, ShipTrees.getSpentOp(build.shipData(), 2));
    }

    @Test
    void nodesTheShipCannotUseAreNeverTaken() {
        root();
        node("missile_notable", registered(type("missile_notable_type", SkillTier.NOTABLE).tags(List.of("req_missile")).build()), ROOT);
        node("first", registered(type("first_type", SkillTier.NOTABLE).exclusiveSkillTypeIds(List.of("second_type")).build()), ROOT);
        node("second", registered(type("second_type", SkillTier.NOTABLE).build()), ROOT);

        NpcTreeBuild build = generate(10);

        assertFalse(build.shipData().isAllocated("missile_notable"));
        assertTrue(build.shipData().isAllocated("first") ^ build.shipData().isAllocated("second"));
    }

    private static SkillType effectType(String typeId, SkillTier tier, String... effectNames) {
        List<SkillTypeEffect> effects = Arrays.stream(effectNames).map(name -> new SkillTypeEffect(SkillEffect.byName(name), 10f)).toList();
        return registered(type(typeId, tier).effects(effects).build());
    }

    private static void stationChoices() {
        root();
        node("speed", effectType("speed_type", SkillTier.NOTABLE, "TOP_SPEED_PERCENT"), ROOT);
        node("cloak", effectType("cloak_type", SkillTier.NOTABLE, "PHASE_CLOAK_COOLDOWN_PERCENT"), ROOT);
        node("system", effectType("system_type", SkillTier.NOTABLE, "SYSTEM_COOLDOWN_PERCENT"), ROOT);
        node("wings", effectType("wings_type", SkillTier.NOTABLE, "FIGHTER_WEAPON_DAMAGE_PERCENT"), ROOT);
        node("capacitors", effectType("capacitors_type", SkillTier.NOTABLE, "FLUX_CAPACITY_PERCENT"), ROOT);
        node("speed_small", effectType("speed_small_type", SkillTier.SMALL, "MANEUVERABILITY_PERCENT"), ROOT);
        node("flux_small", effectType("flux_small_type", SkillTier.SMALL, "FLUX_DISSIPATION_PERCENT"), ROOT);
    }

    @Test
    void stationsNeverTakeMovementPhaseShipSystemOrFighterNodesWithoutBays() {
        stationChoices();

        for (long seed = 1; seed <= 20; seed++) {
            List<String> allocated = allocated(generate(STATION, null, 2, null, NpcHullMods.NONE, NpcFreedOp.NONE, seed));

            assertEquals(Set.of(ROOT, "capacitors", "flux_small"), Set.copyOf(allocated), "seed " + seed);
        }
    }
}
