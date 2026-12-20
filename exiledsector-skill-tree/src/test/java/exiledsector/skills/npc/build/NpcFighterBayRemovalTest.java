package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.TestTrees;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.ship.NpcWeaponShare.FittedWeapon;
import exiledsector.skills.npc.ship.NpcWeaponShare.WingShares;
import exiledsector.skills.skilleffect.fighter.FighterSkillEffect;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcFighterBayRemovalTest {

    private static final String ROOT = "root";
    private static final String BAY_REMOVAL_NODE = "bay_removal_node";
    private static final ShipProfile BUILT_IN_WING_CARRIER = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).fighterBays(3)
            .onlyBuiltInWings(true).weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();
    private static final ShipProfile BUILT_IN_WING_BAY_CRUISER = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).fighterBays(1)
            .onlyBuiltInWings(true).weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();
    private static final NpcWeaponShare GUNS_AND_FIGHTERS = NpcWeaponShare.of(List.of(
            new FittedWeapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.KINETIC),
            new FittedWeapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.HIGH_EXPLOSIVE)), new WingShares(0f, 0f));
    private static final NpcHullFrame PURE_CARRIER_FRAME = new NpcHullFrame(true, false, 3, false);
    private static final NpcHullFrame BATTLECARRIER_FRAME = new NpcHullFrame(true, true, 3, false);
    private static final NpcHullFrame TOKEN_BAY_GUNSHIP_FRAME = new NpcHullFrame(false, false, 1, false, Map.of(WeaponType.BALLISTIC, 12f));
    private static final int SEEDS = 10;
    private static final int NODE_COUNT = 4;

    @BeforeEach
    void setUp() {
        SkillTree.register(TestTrees.unregistered(ROOT, registered(type("root_type", SkillTier.ROOT).build())));
        SkillTree.register(TestTrees.unregistered("bay_path", registered(type("bay_path_type", SkillTier.SMALL).build()), ROOT));
        SkillTree.register(TestTrees.unregistered(BAY_REMOVAL_NODE, registered(type("converted_fighter_bay_missile", SkillTier.KEYSTONE).tags(List.of("ballistic"))
                .effects(List.of(new SkillTypeEffect(FighterSkillEffect.REMOVE_ALL_FIGHTER_BAYS, 1f))).build()), "bay_path"));
    }

    private static boolean takesTheBayRemoval(ShipProfile profile, NpcHullFrame hullFrame, long seed) {
        NpcBuildRequest request = NpcBuildRequestFixture.of(profile, NODE_COUNT).build().withFleetBuild(GUNS_AND_FIGHTERS, null)
                .withHullFrame(hullFrame);
        return NpcSkillTreeBuilder.generate(request, new Random(seed)).shipData().isAllocated(BAY_REMOVAL_NODE);
    }

    @Test
    void carriersNeverTakeANodeThatRemovesTheirFighterBays() {
        for (long seed = 1; seed <= SEEDS; seed++) {
            assertFalse(takesTheBayRemoval(BUILT_IN_WING_CARRIER, PURE_CARRIER_FRAME, seed), "pure carrier, seed " + seed);
            assertFalse(takesTheBayRemoval(BUILT_IN_WING_CARRIER, BATTLECARRIER_FRAME, seed), "battlecarrier, seed " + seed);
        }
    }

    @Test
    void aGunshipWithATokenBayMayStillTakeIt() {
        boolean taken = false;
        for (long seed = 1; seed <= SEEDS; seed++) {
            taken |= takesTheBayRemoval(BUILT_IN_WING_BAY_CRUISER, TOKEN_BAY_GUNSHIP_FRAME, seed);
        }
        assertTrue(taken);
    }
}
