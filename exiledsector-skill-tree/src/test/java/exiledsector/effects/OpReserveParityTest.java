package exiledsector.effects;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillTier;
import exiledsector.skills.TestTrees;
import exiledsector.skills.progression.SkillNodeOpCost;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.apache.log4j.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OpReserveParityTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private MockedStatic<Logger> loggerMock;
    private Logger logger;

    @BeforeEach
    void setUp() {
        game.settings();
        logger = mock(Logger.class);
        loggerMock = Mockito.mockStatic(Logger.class);
        loggerMock.when(() -> Logger.getLogger(OpReserveParity.class)).thenReturn(logger);
    }

    @AfterEach
    void tearDown() {
        loggerMock.close();
    }

    private void reserveCosts(String hullModId, int cost) {
        when(game.hullMod(hullModId).getCostFor(HullSize.CRUISER)).thenReturn(cost);
    }

    private static ShipVariantAPI cruiserWith(String... hullMods) {
        return TestVariant.variant().hullSize(HullSize.CRUISER).mods(hullMods).build();
    }

    private static FleetMemberAPI member(String id, ShipVariantAPI variant) {
        return TestMember.member(id).shipName("ISS " + id).variant(variant).build();
    }

    @Test
    void reservedOpAddsUpEveryReserveOnTheVariantAtItsHullSizeCost() {
        reserveCosts("exiledSector_opReserve_9", 9);
        reserveCosts("exiledSector_opReserve_3", 3);
        reserveCosts("heavyarmor", 20);

        assertEquals(12, OpReserveParity.reservedOp(cruiserWith("heavyarmor", "exiledSector_opReserve_9", "exiledSector_opReserve_3")));
        assertEquals(0, OpReserveParity.reservedOp(cruiserWith("heavyarmor", "exiledSector_opReserve_1000")));
    }

    @Test
    void reservedOpAddsUpEveryCoinOnTheVariant() {
        reserveCosts("exiledSector_opReserve_100", 100);
        reserveCosts("exiledSector_opReserve_30", 30);
        reserveCosts("exiledSector_opReserve_7", 7);

        assertEquals(137, OpReserveParity.reservedOp(cruiserWith("exiledSector_opReserve_100", "heavyarmor", "exiledSector_opReserve_30",
                "exiledSector_opReserve_7")));
    }

    @Test
    void aReserveThatMatchesThePaidNodesIsNotReported() {
        ShipVariantAPI variant = cruiserWith("exiledSector_opReserve_9");

        OpReserveParity.warnIfOutOfSync(member("in-sync", variant), variant, 9, 9, "while allocating nodes");

        verify(logger, never()).warn(any());
    }

    @Test
    void aMismatchIsReportedOnceWithTheShipTheCostsAndTheReservesFound() {
        ShipVariantAPI variant = cruiserWith("exiledSector_opReserve_4");
        FleetMemberAPI member = member("missing-reserve", variant);

        OpReserveParity.warnIfOutOfSync(member, variant, 12, 0, "while allocating nodes");
        OpReserveParity.warnIfOutOfSync(member, variant, 12, 0, "while allocating nodes");

        verify(logger, times(1)).warn(contains("OP reserve out of sync while allocating nodes on ISS missing-reserve"));
        verify(logger).warn(contains("its paid nodes cost 12 OP but the variant reserves 0 OP [exiledSector_opReserve_4]."));
    }

    @Test
    void aMismatchOnTheRefitScreensWorkingCopySaysSo() {
        ShipVariantAPI workingCopy = cruiserWith();
        FleetMemberAPI member = member("working-copy", cruiserWith());

        OpReserveParity.warnIfOutOfSync(member, workingCopy, 6, 0, "while allocating nodes");

        verify(logger).warn(contains("on the refit screen's working copy."));
    }

    @Test
    void theShortFormWorksOutThePaidNodeOpFromTheShipsSavedTree() {
        ShipTrees.allocate(ShipSkillDataManager.get("saved-tree"),
                TestTrees.unregistered("armor_1", TestTrees.type("t", "t", SkillTier.SMALL).effects(List.of()).build()), 1);
        ShipVariantAPI variant = cruiserWith();

        OpReserveParity.warnIfOutOfSync(member("saved-tree", variant), variant, "before the skill tree re-synced it");

        verify(logger).warn(contains("its paid nodes cost " + SkillNodeOpCost.DEFAULT_CRUISER + " OP but the variant reserves 0 OP"));
    }

    @Test
    void npcShipsAreNeverChecked() {
        ShipVariantAPI variant = cruiserWith("exiledSector_opReserve_2");
        variant.addTag("exiledSector_npcTree|bulwark|3|root_low_tech_1");
        reserveCosts("exiledSector_opReserve_2", 2);

        OpReserveParity.warnIfOutOfSync(member("npc-ship", variant), variant, "before the skill tree re-synced it");

        verify(logger, never()).warn(any());
    }
}
