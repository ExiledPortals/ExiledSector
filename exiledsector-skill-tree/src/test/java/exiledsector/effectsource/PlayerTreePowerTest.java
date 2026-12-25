package exiledsector.effectsource;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.progression.ShipLevelSystem;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlayerTreePowerTest {

    private static final SkillType SMALL = TestTrees.type("small", "Small", SkillTier.SMALL).effects(List.of()).build();

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void aShipsTreePowerIsItsLevelPlusItsPaidNodes() {
        ShipSkillData shipData = levelled("veteran", 3);
        for (int node = 0; node < 5; node++) {
            ShipTrees.allocate(shipData, TestTrees.unregistered("node_" + node, SMALL), 1);
        }

        assertEquals(2, ShipTrees.paidNodeCount(shipData));
        assertEquals(5, PlayerTreePower.shipPower(shipData, 0, 1));
    }

    @Test
    void atZeroOpPerNodeTheTreeIsCountedOnceRatherThanOnTopOfTheLevel() {
        ShipSkillData shipData = levelled("free-nodes", 10);
        for (int node = 0; node < 10; node++) {
            ShipTrees.allocate(shipData, TestTrees.unregistered("node_" + node, SMALL), 0);
        }

        assertEquals(10, PlayerTreePower.shipPower(shipData, 0, 0));
        for (int node = 10; node < 14; node++) {
            ShipTrees.allocate(shipData, TestTrees.unregistered("node_" + node, SMALL), 0);
        }
        assertEquals(14, PlayerTreePower.shipPower(shipData, 0, 0));
    }

    @Test
    void unspentFreeNodesStillCountThroughTheShipsLevel() {
        assertEquals(30, PlayerTreePower.shipPower(levelled("hoarder", 30), 0, 1));
    }

    @Test
    void aShipBelowTheLevelFloorCountsAsBeingAtIt() {
        assertEquals(15, PlayerTreePower.shipPower(levelled("rookie", 4), 15, 1));
        assertEquals(15, PlayerTreePower.shipPower(null, 15, 1));
    }

    @Test
    void onlyCombatShipsCountAndTheirPowersComeBackSorted() {
        levelled("veteran", 40);
        levelled("rookie", 10);
        FleetMemberAPI freighter = TestMember.member("freighter").civilian().build();
        FleetMemberAPI mothballed = TestMember.member("mothballed").mothballed().build();

        assertEquals(List.of(10, 40), PlayerTreePower.of(List.of(member("veteran"), member("rookie"), freighter, mothballed), 0));
    }

    @Test
    void aFleetWithNoCombatShipsCountsAsOneShipAtTheLevelFloor() {
        FleetMemberAPI freighter = TestMember.member("freighter").civilian().build();

        assertEquals(List.of(12), PlayerTreePower.of(List.of(freighter), 12));
    }

    @Test
    void whileMasterSchematicsAreRequiredALockedShipCountsAsNoTreeWhateverItsLevel() {
        MasterSchematic.requiredWhen(() -> true);
        levelled("locked", 40);
        levelled("unlocked", 20).unlockSkillTree();

        assertEquals(0, PlayerTreePower.shipPower(ShipSkillDataManager.find("locked"), 15, 1));
        assertEquals(0, PlayerTreePower.shipPower(null, 15, 1));
        assertEquals(List.of(0, 20), PlayerTreePower.of(List.of(member("locked"), member("unlocked")), 15));
    }

    @Test
    void whileMasterSchematicsAreRequiredAFleetWithNoCombatShipsCountsAsNoTree() {
        MasterSchematic.requiredWhen(() -> true);
        FleetMemberAPI freighter = TestMember.member("freighter").civilian().build();

        assertEquals(List.of(0), PlayerTreePower.of(List.of(freighter), 12));
    }

    @Test
    void theAverageIsTheMeanOfTheShipPowers() {
        assertEquals(25f, PlayerTreePower.average(List.of(10, 40)), 0.0001f);
        assertEquals(0f, PlayerTreePower.average(List.of()), 0.0001f);
    }

    private static ShipSkillData levelled(String shipId, int level) {
        ShipSkillData shipData = ShipSkillDataManager.get(shipId);
        ShipLevelSystem.raiseToLevel(shipData, level, List.of());
        return shipData;
    }

    private static FleetMemberAPI member(String shipId) {
        return TestMember.member(shipId).build();
    }
}
