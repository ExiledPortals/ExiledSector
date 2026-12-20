package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.TestTrees;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.ship.NpcWeaponShare.FittedWeapon;
import exiledsector.skills.npc.ship.NpcWeaponShare.WingShares;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.skills.tags.WeaponKind;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.Set;

import static exiledsector.skills.TestTrees.registered;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class NpcShieldLayerFirstTest {

    private static final String ROOT = "root";
    private static final String HARDENED_SHIELDS_NODE = "hardened_node";
    private static final String SHIELD_NOTABLE_NODE = "shield_notable_node";
    private static final ShipProfile SHIELDED_FRIGATE = ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.FRONT)
            .weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();
    private static final ShipProfile SHIELDLESS_FRIGATE = ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.NONE)
            .weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();
    private static final NpcWeaponShare GUNS = NpcWeaponShare.of(List.of(
            new FittedWeapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.KINETIC),
            new FittedWeapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.KINETIC)), WingShares.NONE);
    private static final NpcHullFrame GUNSHIP_FRAME = new NpcHullFrame(false, false, 0, false);
    private static final int SEEDS = 10;
    private static final int NODE_COUNT = 12;

    private static void registerTree(int pathToHardenedShields) {
        SkillTree.register(TestTrees.unregistered(ROOT, registered(type("root_type", SkillTier.ROOT).build())));
        SkillTree.register(TestTrees.unregistered(SHIELD_NOTABLE_NODE, registered(type("shield_notable", SkillTier.NOTABLE)
                .tags(List.of("shield")).build()), chain("s", 1)));
        SkillTree.register(TestTrees.unregistered(HARDENED_SHIELDS_NODE, registered(type(NpcShieldLayerFirst.HARDENED_SHIELDS, SkillTier.NOTABLE)
                .tags(List.of("shield")).build()), chain("h", pathToHardenedShields)));
    }

    private static String chain(String prefix, int length) {
        String previous = ROOT;
        for (int i = 1; i <= length; i++) {
            String nodeId = prefix + i;
            SkillTree.register(TestTrees.unregistered(nodeId, registered(type(nodeId + "_type", SkillTier.SMALL).build()), previous));
            previous = nodeId;
        }
        return previous;
    }

    private static List<String> shieldLayerPicks(ShipProfile profile, long seed) {
        NpcBuildRequest request = NpcBuildRequestFixture.of(profile, NODE_COUNT).build().withFleetBuild(GUNS, null).withHullFrame(GUNSHIP_FRAME);
        NpcTreeBuild build = NpcSkillTreeBuilder.generate(request, new Random(seed));
        return build.steps().stream().filter(step -> step.outcome().startsWith(NpcBuildStep.SHIELD_LAYER)).map(NpcBuildStep::nodeId).toList();
    }

    @Test
    void aShieldLayerShipTakesHardenedShieldsFirstEvenWhenAnotherShieldNotableIsCloser() {
        registerTree(2);
        for (long seed = 1; seed <= SEEDS; seed++) {
            List<String> picks = shieldLayerPicks(SHIELDED_FRIGATE, seed);

            assertEquals(HARDENED_SHIELDS_NODE, picks.isEmpty() ? null : picks.get(0), "seed " + seed + ": " + picks);
        }
    }

    @Test
    void aShieldlessShipTakesNoShieldLayerNodes() {
        registerTree(2);
        for (long seed = 1; seed <= SEEDS; seed++) {
            assertEquals(List.of(), shieldLayerPicks(SHIELDLESS_FRIGATE, seed), "seed " + seed);
        }
    }

    @Test
    void hardenedShieldsFartherThanTheShieldLayersShareOfTheBudgetGivesWayToACloserShieldNode() {
        registerTree(4);
        for (long seed = 1; seed <= SEEDS; seed++) {
            List<String> picks = shieldLayerPicks(SHIELDED_FRIGATE, seed);

            assertEquals(SHIELD_NOTABLE_NODE, picks.isEmpty() ? null : picks.get(0), "seed " + seed + ": " + picks);
            assertFalse(picks.contains(HARDENED_SHIELDS_NODE), "seed " + seed + ": " + picks);
        }
    }
}
